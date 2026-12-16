package com.felipeserver.nous_readitlater.processing

import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import android.util.Log
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.fleeksoft.ksoup.Ksoup
import com.felipeserver.nous_readitlater.data.ProcessingOutput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/** Limited fallback for an already downloaded public HTML shell. Never loads the
 * original URL in a browser, follows browser redirects, or fetches scripts/assets.
 * External-script/API-dependent sites intentionally remain unsupported.
 */
internal object RenderedArticlePolicy {
    const val MAX_HTML_CHARS = 1_000_000
    private val jsNotice = Regex("(?i)(?:enable|turn on|requires?|activate|ative|habilite|necess.rio)[^.!?]{0,45}javascript|javascript[^.!?]{0,35}(?:required|necess.rio|desativado|disabled)")
    private val restrictedText = Regex("(?i)(?:subscribe to (?:read|continue)|sign in to (?:read|continue)|log in to (?:read|continue)|assine para (?:ler|continuar)|fa.a login para (?:ler|continuar))")
    private val csp = "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'none'; frame-src 'none'; form-action 'none'; base-uri 'none'; object-src 'none'"

    fun isPlaceholder(markdown: String): Boolean =
        markdown.length < 500 && jsNotice.containsMatchIn(markdown)

    fun eligible(html: String, url: String): Boolean {
        if (html.length > MAX_HTML_CHARS || SemanticArticleFallback.hasRestrictionMarkers(html) ||
            restrictedText.containsMatchIn(html)) return false
        val doc = Ksoup.parse(html, url)
        if (doc.select("input[type=password], iframe, frame, meta[http-equiv=refresh], [data-paywall], [data-requires-subscription]").isNotEmpty()) return false
        val inline = doc.select("script:not([src])").any {
            it.attr("type").trim().lowercase() in setOf("", "text/javascript", "application/javascript")
        }
        if (!inline) return false
        val roots = doc.select("article, main, [role=main], #app, #root, #__next")
        if (roots.isEmpty()) return false
        val explicitNotice = doc.select("noscript").any { jsNotice.containsMatchIn(it.text()) }
        val emptyMount = roots.any { it.text().isBlank() }
        if (!explicitNotice && !emptyMount && !jsNotice.containsMatchIn(doc.body()?.text().orEmpty())) return false
        doc.select("script, style, template, noscript, nav, footer, aside, [hidden], [aria-hidden=true]").forEach { it.remove() }
        // Do not replace short but genuine articles or pages with existing body content.
        if (doc.select("article p, main p, [role=main] p, article pre, main pre, article table, main table").any {
                it.text().isNotBlank() && !jsNotice.containsMatchIn(it.text())
            }) return false
        val body = doc.body()?.text().orEmpty()
        return body.length < 120 || (body.length < 500 && jsNotice.containsMatchIn(body))
    }

    fun guardedHtml(html: String): String {
        val meta = """<meta http-equiv="Content-Security-Policy" content="$csp">"""
        // Never search untrusted markup for a head tag: a match inside a
        // comment or script is not the document head. Insert the policy
        // before all author markup, retaining only a leading HTML5 doctype.
        // The HTML parser creates the implicit head for this meta element.
        val doctype = Regex("""(?i)^\uFEFF?\s*<!doctype\s+html\s*>""").find(html)
        val at = doctype?.range?.last?.plus(1) ?: 0
        return html.substring(0, at) + meta + html.substring(at)
    }
}

/** This callback is injectable for JVM testing; actual WebView evidence comes from Android CI. */
internal fun interface RenderedArticleSource {
    suspend fun render(html: String, sourceUrl: String): String?
}

internal suspend fun extractWithRenderedFallback(
    html: String,
    url: String,
    renderer: RenderedArticleSource?,
    extract: suspend (String, String) -> ProcessingOutput,
): ProcessingOutput {
    var initial: ProcessingOutput? = null
    var failure: Exception? = null
    try {
        initial = extract(html, url)
        if (initial.markdown.length >= 120 && !RenderedArticlePolicy.isPlaceholder(initial.markdown)) return initial
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (exception: Exception) {
        failure = exception
    }
    if (renderer == null || !withContext(Dispatchers.Default) { RenderedArticlePolicy.eligible(html, url) }) {
        if (renderer != null && initial?.let { RenderedArticlePolicy.isPlaceholder(it.markdown) } == true)
            throw IllegalStateException("A página depende de conteúdo dinâmico indisponível. Abra o site original.")
        return initial ?: throw requireNotNull(failure)
    }
    val rendered = renderer.render(html, url)
        ?: throw IllegalStateException("A página depende de conteúdo dinâmico indisponível. Abra o site original.", failure)
    val scoped = withContext(Dispatchers.Default) { SemanticArticleFallback.scopedHtml(rendered, url) }
        ?: throw IllegalStateException("Não foi possível recuperar conteúdo público legível.")
    val output = extract(scoped, url)
    require(output.markdown.isNotBlank() && !RenderedArticlePolicy.isPlaceholder(output.markdown)) {
        "Não foi possível recuperar conteúdo dinâmico legível."
    }
    return output.copy(warnings = output.warnings + "Extração alternativa de HTML renderizado localmente.")
}

/** The sole permitted intercepted resource is the exact in-memory document
 * generated by this invocation. No external origin or subsequent navigation
 * is allowed, even when the page generates another data URL. */
internal class InitialRenderedDocument(private val documentUrl: String) {
    private val consumed = AtomicBoolean(false)

    fun allow(mainFrame: Boolean, method: String, decodedUrl: String): Boolean =
        mainFrame && method == "GET" && decodedUrl == documentUrl &&
            consumed.compareAndSet(false, true)
}

/** No bridge, no storage, no network, no file/content access. Each attempt gets a
 * fresh opaque data origin. The renderer is never displayed or reused.
 */
internal class LocalWebViewArticleSource(context: Context) : RenderedArticleSource {
    private val appContext = context.applicationContext

    @SuppressLint("SetJavaScriptEnabled")
    override suspend fun render(html: String, sourceUrl: String): String? = withContext(Dispatchers.Main.immediate) {
        val payload = Base64.encodeToString(RenderedArticlePolicy.guardedHtml(html).toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val documentUrl = "data:text/html;charset=UTF-8;base64,$payload"
        val initialDocument = InitialRenderedDocument(documentUrl)
        val view = WebView(appContext)
        var gone = false
        var finished = false
        var lastStatus = "not_polled"
        Log.d(TAG, "render_start")
        try {
            view.settings.apply {
                javaScriptEnabled = true
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                allowFileAccess = false
                allowContentAccess = false
                domStorageEnabled = false
                databaseEnabled = false
                setGeolocationEnabled(false)
                blockNetworkLoads = true
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
            android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(view, false)
            view.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                    // Android also intercepts data URLs. Let only the exact
                    // initial document proceed through Chromium's local decoder.
                    if (initialDocument.allow(request.isForMainFrame, request.method,
                            android.net.Uri.decode(request.url.toString()))) {
                        Log.d(TAG, "initial_document_allowed")
                        return null
                    }
                    // Log only a fixed category, never a URL or article content.
                    val category = when (request.url.scheme) {
                        "data" -> "data"
                        "http", "https" -> "network"
                        else -> "other"
                    }
                    Log.d(TAG, "resource_blocked:main=" + request.isForMainFrame + ",kind=" + category)
                    return WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(byteArrayOf()))
                }
                override fun onPageFinished(view: WebView, url: String) {
                    finished = true
                    Log.d(TAG, "page_finished")
                }
                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) Log.w(TAG, "main_frame_error:" + error.errorCode)
                }
                override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                    gone = true
                    Log.w(TAG, "renderer_gone:crashed=" + detail.didCrash())
                    return true
                }
            }
            // A compact software-backed viewport avoids allocating a full
            // high-density offscreen surface merely to inspect the DOM.
            view.setLayerType(android.view.View.LAYER_TYPE_SOFTWARE, null)
            val density = appContext.resources.displayMetrics.density
            val width = (393 * density).toInt().coerceIn(393, 768)
            val height = (700 * density).toInt().coerceIn(700, 1200)
            view.measure(android.view.View.MeasureSpec.makeMeasureSpec(width, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(height, android.view.View.MeasureSpec.EXACTLY))
            view.layout(0, 0, width, height)
            // A data URL has an opaque origin and needs no synthetic HTTP
            // main-frame request; base64 preserves literal HTML and charset.
            view.loadUrl(documentUrl)
            val result = withTimeoutOrNull(6_000) {
                var article: String? = null
                while (!gone && article == null) {
                    // The document's readyState is authoritative. An offscreen
                    // WebView may delay/omit onPageFinished on some providers.
                    val encoded = suspendCancellableCoroutine<String?> { cont ->
                        view.evaluateJavascript(VISIBLE_ARTICLE) { value ->
                            if (cont.isActive) cont.resume(value)
                        }
                    }
                    val decoded = encoded?.takeIf { it.length <= 2 * RenderedArticlePolicy.MAX_HTML_CHARS }
                        ?.let { runCatching { JSONTokener(it).nextValue() as? org.json.JSONObject }.getOrNull() }
                    val status = decoded?.optString("status")?.takeIf {
                        it in setOf("waiting", "restricted", "no_root", "ambiguous", "hidden", "short", "ready", "oversized")
                    } ?: "no_result"
                    if (status != lastStatus) {
                        Log.d(TAG, "dom_status:" + status)
                        lastStatus = status
                    }
                    if (status == "restricted" || status == "oversized") return@withTimeoutOrNull null
                    if (status == "ready") article = decoded?.optString("html")
                        ?.takeIf { it.isNotBlank() && it.length <= RenderedArticlePolicy.MAX_HTML_CHARS }
                    if (article == null) delay(250)
                }
                article
            }
            Log.d(TAG, "render_end:success=" + (result != null) + ",page_finished=" + finished + ",status=" + lastStatus)
            result
        } finally {
            if (!gone) view.stopLoading()
            view.destroy()
        }
    }

    private companion object {
        const val TAG = "FolioRenderedArticle"
        // Read only a single visible semantic article. Reject known restriction
        // markers before pruning. No extraction from script blobs or hidden DOM.
        val VISIBLE_ARTICLE = """
            (() => {
              if (!document.body || document.readyState !== 'complete') return {status:'waiting'};
              const whole = document.documentElement.outerHTML;
              if (whole.length > 1000000) return {status:'oversized'};
              if (
                  /"isAccessibleForFree"\s*:\s*(false|"false")|\b(paywall|metered-wall|subscription-wall|login-wall|registration-wall|consent-wall)\b/i.test(whole) ||
                  /subscribe to (read|continue)|sign in to (read|continue)|log in to (read|continue)|assine para (ler|continuar)/i.test(document.body.innerText) ||
                  document.querySelector('input[type=password],iframe,frame,meta[http-equiv=refresh],[data-paywall],[data-requires-subscription]')) return {status:'restricted'};
              const articles = document.querySelectorAll('article');
              const roots = articles.length ? articles : document.querySelectorAll('main,[role=main]');
              if (roots.length === 0) return {status:'no_root'};
              if (roots.length !== 1) return {status:'ambiguous'};
              const root = roots[0];
              function visible(el) {
                const s = getComputedStyle(el);
                return !el.hidden && !el.inert && el.getAttribute('aria-hidden') !== 'true' &&
                       s.display !== 'none' && s.visibility !== 'hidden' && s.visibility !== 'collapse' &&
                       s.contentVisibility !== 'hidden' && Number(s.opacity) !== 0;
              }
              for (let p = root; p; p = p.parentElement) if (!visible(p)) return {status:'hidden'};
              if (root.innerText.trim().length < 120) return {status:'short'};
              const omit = 'script,style,template,noscript,nav,footer,aside,form,dialog,iframe,object,embed';
              const allowed = 'article,main,section,div,span,p,h1,h2,h3,h4,h5,h6,blockquote,pre,code,ul,ol,li,dl,dt,dd,table,thead,tbody,tfoot,tr,td,th,caption,a,img,figure,figcaption,strong,b,em,i,u,s,del,br,hr,sup,sub,kbd,mark,details,summary';
              const clone = document.createElement('article');
              function copy(from, to) {
                for (const child of from.childNodes) {
                  if (child.nodeType === 3) to.appendChild(child.cloneNode());
                  else if (child.nodeType === 1 && !child.matches(omit) && visible(child)) {
                    if (!child.matches(allowed)) { copy(child, to); continue; }
                    const el = document.createElement(child.tagName.toLowerCase());
                    for (const a of Array.from(child.attributes))
                      if (/^(href|src|alt|title|colspan|rowspan|lang|dir|start|class)$/i.test(a.name))
                        el.setAttribute(a.name, a.value);
                    to.appendChild(el); copy(child, el);
                  }
                }
              }
              copy(root, clone);
              const title = document.createElement('title');
              title.textContent = document.title;
              const output = '<html><head>' + title.outerHTML + '</head><body>' + clone.outerHTML + '</body></html>';
              return output.length <= 1000000 ? {status:'ready',html:output} : {status:'oversized'};
            })()
        """.trimIndent()
    }
}
