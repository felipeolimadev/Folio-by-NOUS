"""P0.1: real Android integration, strictly disposable CI emulators only."""
import json
import hashlib
import struct
import zlib
import http.server
import threading
import pathlib
import re
import shlex
import subprocess
import sqlite3
import tempfile
import sys
import time
import xml.etree.ElementTree as ET

OUT = pathlib.Path(sys.argv[1])
PKG = "com.felipeserver.nous_readitlater"
OVERLAY = PKG + "/.ShareOverlayActivity"
MAIN = PKG + "/.MainActivity"
checks = []
LAST_UI = ""
LAST_ACTIVITY = ""
FAILURE = None
EXTERNAL_LAUNCHER_ANRS = 0
EXTERNAL_SYSTEM_UI_ANRS = 0
REBOOT_IN_PROGRESS = False
UI_TREE_RETRIES = 0

class UiTreeUnavailable(AssertionError):
    """Transient transport/dump failure, never a failed app assertion."""

def adb(*args, binary=False, timeout=45):
    return subprocess.check_output(["adb", *args], text=not binary, timeout=timeout)

def shell(*args, timeout=45):
    return adb("shell", shlex.join(args), timeout=timeout)

def capture(name):
    (OUT / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p", binary=True))

def ui():
    global LAST_UI, EXTERNAL_LAUNCHER_ANRS, EXTERNAL_SYSTEM_UI_ANRS
    last_error = None
    for attempt in range(3):
        try:
            shell("rm", "-f", "/sdcard/folio-acceptance.xml")
            shell("uiautomator", "dump", "/sdcard/folio-acceptance.xml", timeout=15)
            raw = shell("cat", "/sdcard/folio-acceptance.xml", timeout=10)
            root = ET.fromstring(raw)
            LAST_UI = raw
            # The disposable Google APIs image can show a background Pixel
            # Launcher ANR over a healthy, resumed capture window. Record it,
            # dismiss only that exact system dialog, then re-read the real UI.
            # Never dismiss a Folio ANR/crash or an unidentified error.
            launcher_anr = next((n for n in root.iter("node")
                if n.get("package") == "android" and n.get("text") == "Pixel Launcher isn't responding"), None)
            if launcher_anr is not None:
                close = next((n for n in root.iter("node")
                    if n.get("package") == "android" and n.get("text") == "Close app"), None)
                if close is None or EXTERNAL_LAUNCHER_ANRS >= 2:
                    raise AssertionError("Repeated or unclosable external launcher ANR")
                EXTERNAL_LAUNCHER_ANRS += 1
                name = "external-launcher-anr-" + str(EXTERNAL_LAUNCHER_ANRS)
                (OUT / (name + ".xml")).write_text(raw)
                capture(name)
                print("INFRASTRUCTURE:", name, flush=True)
                tap(close)
                time.sleep(1)
                continue
            # Only after the explicit disposable-emulator reboot: Android
            # System UI can temporarily obscure an otherwise resumed Folio.
            # Wait for the OS; never kill System UI or dismiss a Folio ANR.
            system_anr = next((n for n in root.iter("node")
                if n.get("package") == "android"
                and n.get("resource-id") == "android:id/alertTitle"
                and n.get("text") == "System UI isn't responding"), None)
            if system_anr is not None:
                wait = next((n for n in root.iter("node")
                    if n.get("package") == "android"
                    and n.get("resource-id") == "android:id/aerr_wait"
                    and n.get("text") == "Wait" and n.get("clickable") == "true"), None)
                if not REBOOT_IN_PROGRESS or wait is None or EXTERNAL_SYSTEM_UI_ANRS >= 2:
                    raise AssertionError("Unexpected or repeated System UI ANR")
                EXTERNAL_SYSTEM_UI_ANRS += 1
                name = "external-system-ui-anr-" + str(EXTERNAL_SYSTEM_UI_ANRS)
                (OUT / (name + ".xml")).write_text(raw)
                capture(name)
                print("INFRASTRUCTURE:", name, flush=True)
                tap(wait)
                time.sleep(5)
                continue
            # App ANRs are acceptance failures, never external infrastructure
            # dialogs to dismiss or hide with a relaunch.
            if any(n.get("package") == "android" and
                   n.get("text") == "Folio isn't responding" for n in root.iter("node")):
                (OUT / "folio-anr.xml").write_text(raw)
                capture("folio-anr")
                raise AssertionError("Folio ANR detected in disposable emulator")
            return root, raw
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired, ET.ParseError) as error:
            last_error = error
            time.sleep(.25 * (attempt + 1))
    raise UiTreeUnavailable("Unable to read Android accessibility tree: " + repr(last_error))

def find(root, text):
    return next((n for n in root.iter("node") if text in n.get("text", "") or text in n.get("content-desc", "")), None)

def wait_text(text, name, seconds=20):
    global UI_TREE_RETRIES
    deadline = time.monotonic() + seconds
    root, raw = None, None
    last_error = None
    while time.monotonic() < deadline:
        try:
            root, raw = ui()
        except UiTreeUnavailable as error:
            # A failed dump has no semantic evidence. Retry only within the
            # original deadline; never substitute a stale tree or screenshot.
            UI_TREE_RETRIES += 1
            last_error = error
            print("INFRASTRUCTURE: transient accessibility dump", name, repr(error), flush=True)
            time.sleep(1)
            continue
        node = find(root, text)
        if node is not None:
            (OUT / (name + ".xml")).write_text(raw)
            capture(name)
            return node
        time.sleep(.15)
    if root is None:
        raise AssertionError("No valid accessibility tree before deadline: " + name + "; " + repr(last_error))
    visible = [n.get("text", "") for n in root.iter("node") if n.get("text")]
    (OUT / (name + "-timeout.xml")).write_text(raw)
    raise AssertionError("Expected text not visible: " + text + "; visible=" + repr(visible[:80]))


def tap(node):
    x1,y1,x2,y2 = map(int,re.findall(r"\d+",node.get("bounds","")))
    shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))

def tap_stable_action(label, seconds=15):
    """Tap the current clickable parent after two matching accessibility
    snapshots. Capture-sheet geometry animates when saved metadata arrives.
    A stale coordinate is not evidence of a failed application action."""
    end = time.monotonic() + seconds
    previous = None
    while time.monotonic() < end:
        root, _ = ui()
        parents = {child: parent for parent in root.iter() for child in parent}
        node = next((n for n in root.iter("node") if n.get("package") == PKG and
                     (n.get("text") == label or n.get("content-desc") == label)), None)
        while node is not None and node.get("clickable") != "true":
            node = parents.get(node)
        if node is None or node.get("enabled") != "true" or node.get("package") != PKG:
            previous = None
            continue
        bounds = node.get("bounds")
        if bounds and bounds == previous:
            print("STABLE_ACTION:", label, bounds, flush=True)
            tap(node)
            return
        previous = bounds
        time.sleep(.35)
    raise AssertionError("No stable clickable action: " + label)


def foreground():
    return shell("dumpsys", "activity", "activities")

def component_matches(line, component):
    if "/" not in component:
        return component in line
    package, activity = component.split("/", 1)
    simple_activity = activity.rsplit(".", 1)[-1].lstrip(".")
    return package in line and simple_activity in line

def wait_foreground(component, seconds=15):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        resumed = [line for line in foreground().splitlines() if "mResumedActivity" in line or "topResumedActivity" in line]
        if any(component_matches(line, component) for line in resumed):
            return
        time.sleep(.3)
    global LAST_ACTIVITY
    LAST_ACTIVITY = foreground()
    raise AssertionError("Not resumed: " + component + "\\n" + LAST_ACTIVITY[-6000:])

def wait_reboot_launch_ready(seconds=90):
    deadline = time.monotonic() + seconds
    last = None
    while time.monotonic() < deadline:
        try:
            # Match the ActivityManager state used by Android CTS. The
            # cmd user is-user-unlocked subcommand is unavailable here.
            user_state = shell("am", "get-started-user-state", "0", timeout=10).strip()
            unlocked = user_state == "RUNNING_UNLOCKED"
            resolved = shell("cmd", "package", "resolve-activity", "--brief", "--user", "0",
                             "-n", MAIN, timeout=10)
            resumed = [line for line in foreground().splitlines()
                       if "mResumedActivity" in line or "topResumedActivity" in line]
            launcher = any("com.google.android.apps.nexuslauncher/" in line for line in resumed)
            last = (user_state, resolved[-500:], launcher)
            if unlocked and component_matches(resolved, MAIN) and launcher:
                print("REBOOT_LAUNCH_READY:", repr(last), flush=True)
                return
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired) as error:
            last = (repr(error), repr(getattr(error, "output", None)))
        time.sleep(2)
    raise AssertionError("Android user/package/launcher not ready after reboot: " + repr(last))


def share(text, title=None):
    shell("am", "start", "-W", "-a", "android.settings.SETTINGS")
    wait_foreground("com.android.settings")
    # Resolve ACTION_SEND independently above, then target the resolved component
    # explicitly so repeated shares never fall back to the already-running launcher task.
    args = ["am","start","-W","-n",OVERLAY,"-a","android.intent.action.SEND","-t","text/plain","--es","android.intent.extra.TEXT",text]
    if title:
        args.extend(["--es","android.intent.extra.SUBJECT",title])
    result = shell(*args, timeout=60)
    print("SHARE_INTENT_RESULT:", result[-1200:], flush=True)
    wait_foreground(OVERLAY, 15)
    root, raw = ui()
    print("SHARE_OVERLAY_TEXTS:", [n.get("text", "") for n in root.iter("node") if n.get("text")], flush=True)
    capture("00-share-launched")

def check(name):
    checks.append(name)
    print("PASS",name,flush=True)

class CaptureFixture(http.server.BaseHTTPRequestHandler):
    """Deterministic HTTP fixture, accessible only through this emulator's adb reverse."""
    status = 404
    requests = 0
    title = "Folio local link acceptance"
    body = "A uniquely identifiable passage for the Folio extraction integration test."
    def do_GET(self):
        type(self).requests += 1
        status = type(self).status
        if self.path != "/article":
            status = 404
        if status == 200:
            paragraphs = "".join("<p>" + self.body + " This local article exercises the real HTML downloader and Markdown extraction without contacting external websites.</p>" for _ in range(8))
            payload = ('<!doctype html><html lang="en"><head><title>' + self.title + '</title></head><body><main><article><h1>' + self.title + '</h1>' + paragraphs + '</article></main></body></html>').encode()
        else:
            payload = b"Not found"
        self.send_response(status)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

def verify_link_retry():
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), CaptureFixture)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    port = server.server_address[1]
    forwarded = "tcp:" + str(port)
    url = "http://127.0.0.1:" + str(port) + "/article"
    try:
        adb("reverse", forwarded, forwarded)
        shell("svc", "wifi", "enable")
        shell("svc", "data", "enable")
        shell("cmd", "uimode", "night", "yes")
        shell("settings", "put", "system", "font_scale", "1.3")
        time.sleep(1)
        share(url, "Local fixture")
        wait_text("Não foi possível salvar", "12-link-error-dark", 75)
        retry = wait_text("Tentar novamente", "13-link-retry-dark")
        assert CaptureFixture.requests == 1, "Permanent HTTP error should not be retried automatically"
        check("real HTTP error and retry action in dark theme with large text")
        CaptureFixture.status = 200
        tap(retry)
        opened = wait_text("Abrir agora", "14-link-saved-dark", 75)
        wait_text(CaptureFixture.title, "15-link-metadata-dark")
        assert CaptureFixture.requests == 2, "Explicit retry should perform exactly one successful fetch"
        tap_stable_action("Abrir agora")
        wait_foreground(MAIN, 20)
        wait_text(CaptureFixture.body, "16-link-reader-dark", 40)
        check("retry extracts real HTML, persists Markdown and opens exact article")
        share(url, "Repeated local fixture")
        wait_text(CaptureFixture.title, "17-link-duplicate-dark", 30)
        assert CaptureFixture.requests == 2, "Duplicate saved URL should reuse article without fetching"
        wait_text("Fechar", "18-link-duplicate-close-dark")
        tap_stable_action("Fechar")
        wait_foreground("com.android.settings")
        check("repeated link reuses stored article without network and returns to origin")
    finally:
        adb("reverse", "--remove", forwarded)
        server.shutdown()
        server.server_close()
        shell("settings", "put", "system", "font_scale", "1.0")
        shell("cmd", "uimode", "night", "no")

def verify_offline_resume():
    CaptureFixture.status = 200
    CaptureFixture.requests = 0
    CaptureFixture.title = "Folio offline queue recovery"
    CaptureFixture.body = "A persistent capture survives a closed Activity and process stop."
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), CaptureFixture)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    port = server.server_address[1]
    forwarded = "tcp:" + str(port)
    url = "http://127.0.0.1:" + str(port) + "/article"
    try:
        adb("reverse", forwarded, forwarded)
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
        time.sleep(3)
        share(url, "Offline queue fixture")
        wait_text("Na fila de captura", "19-offline-queued", 45)
        assert CaptureFixture.requests == 0, "Network-constrained capture must wait offline"
        tap(wait_text("Continuar depois", "20-offline-continue-later"))
        wait_foreground("com.android.settings")
        check("offline link accepted durably; closing returns to origin without claiming saved")
        shell("am", "force-stop", PKG)
        shell("am", "start", "-W", "-n", MAIN, "--es", PKG + ".CAPTURE_DESTINATION", "")
        wait_foreground(MAIN, 30)
        shell("svc", "wifi", "enable")
        shell("svc", "data", "enable")
        wait_text(CaptureFixture.title, "21-offline-recovered-library", 120)
        assert CaptureFixture.requests == 1, "Recovered capture should fetch exactly once"
        check("queued link survives process force-stop and resumes after reopen and network restoration")
    finally:
        adb("reverse", "--remove", forwarded)
        server.shutdown()
        server.server_close()


def verify_queue_manager():
    shell("svc", "wifi", "disable")
    shell("svc", "data", "disable")
    time.sleep(3)
    # Use a non-network fixture URL; no server contact is needed because this
    # item must remain queued until it is cancelled.
    tap(wait_text("Adicionar artigo", "22-manual-entry"))
    field = wait_text("https://exemplo.com/artigo", "23-manual-link-form")
    tap(field)
    type_verified_links("https://example.invalid/folio-queue-cancel")
    shell("input", "keyevent", "4")
    tap(wait_text("Adicionar à fila", "24-manual-submit"))
    wait_text("Na fila", "25-manual-queued", 45)
    wait_text("example.invalid", "26-queue-manager")
    tap(wait_text("Cancelar captura", "27-queue-cancel-action"))
    wait_text("Cancelar captura?", "28-queue-confirmation")
    tap(wait_text("Manter", "29-queue-keep"))
    wait_text("example.invalid", "30-queue-still-present")
    tap(wait_text("Cancelar captura", "31-queue-cancel-again"))
    tap(wait_text("Sim, cancelar", "32-queue-confirm"))
    wait_text("Tudo em dia", "33-queue-empty")
    tap(wait_text("Histórico", "34-queue-history"))
    wait_text("Cancelado", "35-queue-cancelled")
    check("manual offline capture enters manager; cancel requires confirmation and appears in history")
    shell("svc", "wifi", "enable")
    shell("svc", "data", "enable")


def type_verified_links(expected):
    """Paced shell input: verify the actual editable value, not just the
    distinct count or the enabled button. A dropped tail in a synthetic input burst is not a
    successful duplicate test. Only resume a verified prefix."""
    def read_field():
        # Never mistake an old dump for the current value when Android
        # reports a transient null root during keyboard/layout changes.
        root, _ = ui()
        fields = [n for n in root.iter("node") if n.get("package") == PKG
                  and n.get("class") == "android.widget.EditText"]
        assert len(fields) == 1, "Expected exactly one editable link field"
        return fields[0].get("text", "")

    value = read_field()
    assert value in ("", "https://exemplo.com/artigo"), "Link field is not empty"
    value = ""
    while len(value) < len(expected):
        target = expected[:min(len(value) + 12, len(expected))]
        for attempt in range(4):
            missing = target[len(value):]
            shell("input", "text", missing.replace(" ", "%s"))
            time.sleep(.45)
            observed = read_field()
            if observed == value:
                time.sleep(.5)
                observed = read_field()
            assert target.startswith(observed) and observed.startswith(value), (
                "Unexpected editable value during link entry: " + repr(observed))
            value = observed
            if value == target:
                break
        else:
            raise AssertionError("Link input did not converge to the expected prefix")
    assert read_field() == expected, "Complete link input including any duplicate must be present before submit"


def verify_manual_batch():
    shell("svc", "wifi", "disable")
    shell("svc", "data", "disable")
    time.sleep(3)
    shell("am", "force-stop", PKG)
    shell("am", "start", "-W", "-n", MAIN, "--es", PKG + ".CAPTURE_DESTINATION", "")
    wait_foreground(MAIN, 30)
    tap(wait_text("Adicionar artigo", "36-batch-entry"))
    tap(wait_text("https://exemplo.com/artigo", "37-batch-form"))
    # Synthetic key bursts on a busy software-GPU emulator can lose events.
    # Verify the complete value (including the duplicate) before submission.
    type_verified_links("https://batch-one.invalid/a https://batch-two.invalid/b https://batch-one.invalid/a")
    shell("input", "keyevent", "4")
    wait_text("2 links válidos", "38-batch-valid")
    tap(wait_text("Adicionar 2 à fila", "39-batch-submit"))
    wait_text("Pendentes · 2", "40-batch-pending", 45)
    wait_text("batch-one.invalid", "41-batch-first")
    wait_text("batch-two.invalid", "42-batch-second")
    tap(wait_text("Cancelar captura", "43-batch-cancel"))
    tap(wait_text("Sim, cancelar", "44-batch-confirm"))
    wait_text("Pendentes · 1", "45-batch-one-left")
    tap(wait_text("Cancelar captura", "46-batch-cancel-second"))
    tap(wait_text("Sim, cancelar", "47-batch-confirm-second"))
    wait_text("Tudo em dia", "48-batch-empty")
    check("manual batch validates distinct links, persists both offline and cancels each independently")
    shell("svc", "wifi", "enable")
    shell("svc", "data", "enable")


def verify_history_cleanup_and_reboot():
    global REBOOT_IN_PROGRESS
    # The preceding batch left two cancelled records. History removal must
    # never remove an existing article or an offline capture.
    tap(wait_text("Histórico", "49-history-before-cleanup"))
    wait_text("Cancelado", "50-history-cancelled")
    tap(wait_text("Limpar histórico", "51-history-clear"))
    wait_text("Limpar histórico?", "52-history-confirm")
    tap(wait_text("Manter", "53-history-keep"))
    wait_text("Cancelado", "54-history-preserved")
    tap(wait_text("Limpar histórico", "55-history-clear-again"))
    # Match the exact button, not the dialog title.
    root, _ = ui()
    confirm = next((n for n in root.iter("node") if n.get("text") == "Limpar" or n.get("content-desc") == "Limpar"), None)
    assert confirm is not None, "Clear-history confirmation action missing"
    tap(confirm)
    wait_text("Nenhuma captura registrada", "56-history-empty")
    check("history cleanup requires confirmation and removes only terminal records")

    CaptureFixture.status = 200
    CaptureFixture.requests = 0
    CaptureFixture.title = "Folio reboot queue recovery"
    CaptureFixture.body = "A durable queued link remains available after Android restarts."
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), CaptureFixture)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    forwarded = "tcp:" + str(server.server_address[1])
    url = "http://127.0.0.1:" + str(server.server_address[1]) + "/article"
    try:
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
        time.sleep(3)
        adb("reverse", forwarded, forwarded)
        share(url, "Reboot queue fixture")
        wait_text("Na fila de captura", "57-reboot-queued", 45)
        tap(wait_text("Continuar depois", "58-reboot-close"))
        wait_foreground("com.android.settings")
        assert CaptureFixture.requests == 0
        # Only this disposable Actions emulator can reach this point.
        assert shell("getprop", "ro.kernel.qemu").strip() == "1"
        REBOOT_IN_PROGRESS = True
        adb("reboot")
        adb("wait-for-device", timeout=150)
        end = time.monotonic() + 180
        while time.monotonic() < end:
            try:
                if shell("getprop", "sys.boot_completed", timeout=10).strip() == "1":
                    break
            except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
                pass
            time.sleep(2)
        else:
            raise AssertionError("Emulator did not complete reboot")
        adb("reverse", forwarded, forwarded)
        shell("input", "keyevent", "82")
        shell("svc", "wifi", "enable")
        shell("svc", "data", "enable")
        # sys.boot_completed alone does not establish that user 0 and its
        # installed activities are ready. Wait for the actual user, package
        # resolver and launcher, without launching/relaunching Folio on a crash.
        wait_reboot_launch_ready()
        try:
            output = shell("am", "start", "-W", "-n", MAIN, "--es", PKG + ".CAPTURE_DESTINATION", "")
        except subprocess.CalledProcessError as error:
            print("REBOOT_LAUNCH_FAILURE:", repr(error.output), flush=True)
            raise
        print("REBOOT_LAUNCH_RESULT:", output[-1200:], flush=True)
        wait_foreground(MAIN, 30)
        wait_text(CaptureFixture.title, "59-reboot-recovered-library", 150)
        wait_text("Folio offline queue recovery", "60-existing-article-preserved", 30)
        assert CaptureFixture.requests == 1, "Reboot recovery must fetch exactly once"
        check("queued link survives Android reboot, restores connection and preserves existing articles")
    finally:
        REBOOT_IN_PROGRESS = False
        adb("reverse", "--remove", forwarded)
        server.shutdown()
        server.server_close()


class LegacyEncodingFixture(http.server.BaseHTTPRequestHandler):
    requests = []
    title = "Folio — ciência e atenção"
    body = "A ciência exige atenção, reflexão e curiosidade."
    def do_GET(self):
        type(self).requests.append(self.path)
        if self.path == "/redirect":
            self.send_response(302)
            self.send_header("Location", "/encoded")
            self.end_headers()
            return
        if self.path != "/encoded":
            self.send_error(404)
            return
        paragraphs = "".join("<p>" + self.body + " Este artigo local verifica a extração de conteúdo em uma codificação legada sem depender de serviços externos.</p>" for _ in range(8))
        payload = ('<!doctype html><html lang="pt-BR"><head><meta charset="windows-1252"><title>' + self.title + '</title></head><body><article><h1>' + self.title + '</h1>' + paragraphs + '</article></body></html>').encode("cp1252")
        self.send_response(200)
        self.send_header("Content-Type", "text/html")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

def verify_legacy_encoding_redirect():
    LegacyEncodingFixture.requests = []
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), LegacyEncodingFixture)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    forwarded = "tcp:" + str(server.server_address[1])
    base = "http://127.0.0.1:" + str(server.server_address[1])
    try:
        adb("reverse", forwarded, forwarded)
        share(base + "/redirect", "Legacy encoding fixture")
        opened = wait_text("Abrir agora", "61-encoding-saved", 75)
        wait_text(LegacyEncodingFixture.title, "62-encoding-title", 30)
        tap_stable_action("Abrir agora")
        wait_foreground(MAIN, 30)
        wait_text(LegacyEncodingFixture.body, "63-encoding-reader", 45)
        assert LegacyEncodingFixture.requests == ["/redirect", "/encoded"], LegacyEncodingFixture.requests
        check("relative redirect and HTML-declared Windows-1252 preserve Portuguese title and body")
    finally:
        adb("reverse", "--remove", forwarded)
        server.shutdown()
        server.server_close()


def read_fixture_db(query, args):
    # Stop only the disposable CI app; capture the synthetic fixture's database
    # and WAL into an ephemeral directory, never upload the database.
    shell("am", "force-stop", PKG)
    with tempfile.TemporaryDirectory() as tmp:
        db = pathlib.Path(tmp) / "nous-articles.db"
        for suffix in ("", "-wal"):
            try:
                payload = adb("exec-out", "run-as", PKG, "cat", "databases/nous-articles.db" + suffix, binary=True)
                pathlib.Path(str(db) + suffix).write_bytes(payload)
            except subprocess.CalledProcessError:
                if not suffix:
                    raise
        with sqlite3.connect(db) as conn:
            return conn.execute(query, args).fetchall()


class StructuredHtmlFixture(http.server.BaseHTTPRequestHandler):
    requests = []
    title = "Folio structured article"
    body = "A structured article preserves meaningful text and technical examples."
    def do_GET(self):
        type(self).requests.append(self.path)
        if self.path != "/structured":
            self.send_error(404)
            return
        # Missing td/tr/p closing tags are intentional and legal/recoverable HTML.
        paragraphs = "".join("<p>" + self.body + " This local fixture validates preservation of useful information without external services." for _ in range(7))
        payload = ("""<!doctype html><html><head><title>Folio structured article</title></head><body>
          <nav>FixtureNavigationNoise</nav><article><h1>Folio structured article</h1>
          <p>A structured article preserves meaningful text and technical examples.</p>
          <table><thead><tr><th>Metric<th>Value</thead>
          <tbody><tr><td>SampleMetric<td>42<tr><td>SecondMetric<td>84</tbody></table>
          <h2>Code example</h2><pre><code class="language-kotlin">val folioSample = 42
    println(folioSample)</code></pre>""" + paragraphs +
          "</article><footer>FixtureFooterNoise</footer></body></html>").encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)


def verify_structured_html():
    StructuredHtmlFixture.requests = []
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), StructuredHtmlFixture)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    forwarded = "tcp:" + str(server.server_address[1])
    url = "http://127.0.0.1:" + str(server.server_address[1]) + "/structured"
    try:
        adb("reverse", forwarded, forwarded)
        share(url, "Structured HTML fixture")
        opened = wait_text("Abrir agora", "64-structured-saved", 75)
        tap_stable_action("Abrir agora")
        wait_foreground(MAIN, 30)
        wait_text("SampleMetric", "65-structured-table", 45)
        rows = read_fixture_db("SELECT primaryMarkdown FROM articles WHERE url = ?", (url,))
        assert len(rows) == 1, "Fixture article must be persisted exactly once"
        markdown = rows[0][0]
        (OUT / "structured-fixture-markdown.txt").write_text(markdown)
        assert re.search(r"(?m)^\s*\|?\s*:?-{3,}:?\s*\|\s*:?-{3,}:?\s*\|?\s*$", markdown), "Table delimiter missing in persisted Markdown"
        assert "SampleMetric" in markdown and "SecondMetric" in markdown
        assert re.search(r"(?ms)^ {0,3}(`{3,}|~{3,})[^\n]*\n.*?val folioSample = 42.*?^ {0,3}\1[ \t]*$", markdown), "Code fence missing in persisted Markdown"
        assert "println(folioSample)" in markdown
        assert "FixtureNavigationNoise" not in markdown and "FixtureFooterNoise" not in markdown
        assert StructuredHtmlFixture.requests == ["/structured"], StructuredHtmlFixture.requests
        check("malformed HTML table and fenced code are persisted by actual extraction; navigation and footer excluded")
    finally:
        adb("reverse", "--remove", forwarded)
        server.shutdown()
        server.server_close()


class DynamicHtmlFixture(http.server.BaseHTTPRequestHandler):
    requests = []
    title = "Folio inline dynamic fixture"
    body = "The rendered public article is available without another network request."
    def do_GET(self):
        type(self).requests.append(self.path)
        if self.path not in ("/dynamic", "/dynamic-timeout"):
            self.send_error(404)
            return
        # A local HTML shell: the article exists only after its inline script runs.
        # A separate network probe must never reach this fixture.
        paragraph = self.body + " The Folio reader must preserve the generated visible text while leaving hidden elements out of the extracted article."
        script = ("const root=document.getElementById('app');"
                  "setTimeout(()=>{root.innerHTML=" + json.dumps("<article><h1>" + self.title + "</h1>" +
                  ("<p>" + paragraph + "</p>")*5 +
                  "<p style='display:none'>DynamicHiddenNoise</p></article>") +
                  ";fetch('http://127.0.0.1:" + str(self.server.server_address[1]) + "/blocked-probe').catch(()=>{});},300);")
        if self.path == "/dynamic-timeout":
            script = "setTimeout(()=>{document.getElementById('app').textContent='Too late';},20000);"
        payload = ("<!doctype html><html><head><title>" + self.title + "</title></head>"
                   "<body><main id='app'></main><noscript>Enable JavaScript</noscript><script>" +
                   script + "</script></body></html>").encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)


def verify_dynamic_html():
    DynamicHtmlFixture.requests = []
    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), DynamicHtmlFixture)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    forwarded = "tcp:" + str(server.server_address[1])
    url = "http://127.0.0.1:" + str(server.server_address[1]) + "/dynamic"
    try:
        adb("reverse", forwarded, forwarded)
        share(url, "Dynamic HTML fixture")
        wait_text("Abrir agora", "66-dynamic-saved", 75)
        tap_stable_action("Abrir agora")
        wait_foreground(MAIN, 30)
        wait_text(DynamicHtmlFixture.body, "67-dynamic-reader", 45)
        root, _ = ui()
        assert find(root, "DynamicHiddenNoise") is None, "Hidden text must not be visible"
        rows = read_fixture_db(
            "SELECT a.primaryMarkdown, p.warnings FROM articles a JOIN processing_results p "
            "ON p.articleId = a.id AND p.processorId = a.primaryProcessor WHERE a.url = ?", (url,))
        assert len(rows) == 1, "Dynamic fixture must be persisted exactly once"
        markdown, warnings = rows[0]
        (OUT / "dynamic-fixture-markdown.txt").write_text(markdown)
        assert DynamicHtmlFixture.body in markdown, "Visible generated article must be persisted"
        assert "DynamicHiddenNoise" not in markdown and "Enable JavaScript" not in markdown
        assert "renderizado localmente" in warnings, "Persisted provenance must identify the fallback"
        assert DynamicHtmlFixture.requests == ["/dynamic"], DynamicHtmlFixture.requests
        check("inline dynamic HTML rendered locally; public content persisted, provenance recorded, network probe blocked")

        timeout_url = url + "-timeout"
        share(timeout_url, "Dynamic timeout fixture")
        wait_text("Não foi possível salvar", "68-dynamic-timeout", 75)
        root, _ = ui()
        assert find(root, "Abrir agora") is None, "An empty dynamic page must not claim a saved article"
        tap_stable_action("Fechar")
        wait_foreground("com.android.settings", 30)
        assert read_fixture_db("SELECT id FROM articles WHERE url = ?", (timeout_url,)) == [], "Timed-out HTML must not create an article"
        assert DynamicHtmlFixture.requests == ["/dynamic", "/dynamic-timeout"], DynamicHtmlFixture.requests
        check("dynamic rendering timeout leaves no empty article and returns safely to the origin")

        # A failed capture is intentionally durable. Verify that it remains
        # actionable after reopening, then cancel only this fixture through
        # the real UI before scenarios that require an empty pending queue.
        shell("am", "start", "-W", "-n", MAIN, "--es", PKG + ".CAPTURE_DESTINATION", "")
        wait_foreground(MAIN, 30)
        wait_text("1 captura pendente", "69-dynamic-timeout-pending", 45)
        tap_stable_action("Ver fila")
        wait_text("Pendentes · 1", "70-dynamic-queue-count")
        wait_text("Dynamic timeout fixture", "71-dynamic-failed-row")
        wait_text("Precisa de atenção", "72-dynamic-failed-state")
        tap_stable_action("Cancelar captura")
        wait_text("Cancelar captura?", "73-dynamic-cancel-dialog")
        tap_stable_action("Sim, cancelar")
        wait_text("Tudo em dia", "74-dynamic-queue-clean", 30)
        assert DynamicHtmlFixture.requests == ["/dynamic", "/dynamic-timeout"], DynamicHtmlFixture.requests
        check("failed dynamic capture survives process stop and is explicitly cancelled before independent queue scenarios")
    finally:
        adb("reverse", "--remove", forwarded)
        server.shutdown()
        server.server_close()



def verify_persistent_offline_image():
    global REBOOT_IN_PROGRESS
    # CI fixture only. Seed the exact on-disk contract after a real shared-text
    # capture. This proves persistence/renderer, not network acquisition.
    title = "Folio persistent image fixture"
    reference = "offline-fixture.png"
    body = title + "\n\nImagem de teste persistente.\n\n![Ilustracao offline](" + reference + ")"
    # PNG with a distinctive solid color, no external image tooling.
    rgb = bytes((0, 207, 154))
    def chunk(kind, payload):
        return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload) & 0xffffffff)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 240, 128, 8, 2, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress((b"\x00" + rgb * 240) * 128)) + chunk(b"IEND", b""))
    digest = hashlib.sha256(png).hexdigest()
    sha = lambda value: hashlib.sha256(value.encode()).hexdigest()
    shell("cmd", "connectivity", "airplane-mode", "enable")
    shell("svc", "wifi", "disable")
    shell("svc", "data", "disable")
    try:
        share(body, title)
        wait_text("Abrir agora", "75-persistent-image-captured", 30)
        tap_stable_action("Abrir agora")
        wait_foreground(MAIN, 30)
        wait_text("Imagem de teste persistente.", "76-persistent-image-before", 30)
        rows = read_fixture_db("SELECT id,primaryMarkdown FROM articles WHERE title=?", (title,))
        assert len(rows) == 1 and rows[0][1] == body, rows
        article_id = rows[0][0]
        root = "files/offline-images-v1"
        refdir = root + "/refs/" + sha(article_id)
        shell("run-as", PKG, "mkdir", "-p", root + "/blobs", refdir)
        def write_private(path, payload):
            subprocess.run(["adb", "shell", "run-as", PKG, "tee", path],
                input=payload, stdout=subprocess.DEVNULL, check=True)
        write_private(root + "/blobs/" + digest, png)
        write_private(refdir + "/" + sha(reference),
            ("1\n" + digest + "\n" + str(len(png)) + "\nimage/png").encode())
        shell("run-as", PKG, "rm", "-rf", "cache", "code_cache")
        assert shell("settings", "get", "global", "airplane_mode_on").strip() == "1"
        shell("am", "start", "-W", "-n", MAIN, "--es", PKG + ".CAPTURE_DESTINATION", article_id)
        wait_foreground(MAIN, 30)
        wait_text("Imagem de teste persistente.", "77-persistent-image-reopened", 45)
        def verify_pixels(name):
            # Raw screencap has width/height/format and optional colorspace.
            # Count the fixture color, not merely an accessibility label.
            deadline = time.monotonic() + 35
            matches = 0
            while time.monotonic() < deadline:
                raw = adb("exec-out", "screencap", binary=True)
                w, h, fmt = struct.unpack_from("<III", raw)
                if fmt in (1, 2) and len(raw) - w*h*4 in (12, 16):
                    pixels = raw[len(raw)-w*h*4:]
                    matches = max(pixels.count(rgb + b"\xff"), pixels.count(rgb + b"\x00"))
                if matches > 10000:
                    break
                time.sleep(1)
            capture(name)
            assert matches > 10000, "Persistent fixture pixels absent: " + str(matches)
            assert shell("settings", "get", "global", "airplane_mode_on").strip() == "1"

        verify_pixels("78-persistent-image-airplane")
        check("persistent image renders after process stop/cache eviction in airplane mode (seeded fixture)")
        # Reboot the disposable OS with airplane mode already enabled.
        # Do not rewrite the fixture or restore connectivity after boot.
        assert shell("getprop", "ro.kernel.qemu").strip() == "1"
        shell("am", "force-stop", PKG)
        shell("run-as", PKG, "rm", "-rf", "cache", "code_cache")
        boot_before = shell("cat", "/proc/sys/kernel/random/boot_id").strip()
        REBOOT_IN_PROGRESS = True
        adb("reboot")
        adb("wait-for-device", timeout=150)
        end = time.monotonic() + 180
        while time.monotonic() < end:
            try:
                if shell("getprop", "sys.boot_completed", timeout=10).strip() == "1":
                    break
            except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
                pass
            time.sleep(2)
        else:
            raise AssertionError("Emulator did not complete offline-media reboot")
        assert shell("cat", "/proc/sys/kernel/random/boot_id").strip() != boot_before
        shell("input", "keyevent", "82")
        assert shell("settings", "get", "global", "airplane_mode_on").strip() == "1"
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
        wait_reboot_launch_ready()
        # Confirm on-disk bytes before opening the renderer. Never reseed.
        actual = adb("exec-out", "run-as", PKG, "cat", root + "/blobs/" + digest, binary=True)
        assert hashlib.sha256(actual).hexdigest() == digest
        shell("am", "start", "-W", "-n", MAIN, "--es", PKG + ".CAPTURE_DESTINATION", article_id)
        wait_foreground(MAIN, 45)
        wait_text("Imagem de teste persistente.", "79-persistent-image-reboot", 90)
        verify_pixels("80-persistent-image-reboot-airplane")
        check("persistent image survives full Android reboot, cache eviction and airplane mode (seeded fixture)")
    finally:
        REBOOT_IN_PROGRESS = False
        shell("cmd", "connectivity", "airplane-mode", "disable")
        shell("svc", "wifi", "enable")
        shell("svc", "data", "enable")


def main():
    assert shell("getprop","ro.kernel.qemu").strip() == "1", "Only emulators"
    assert shell("getprop","ro.product.model").strip(), "Device missing"
    install_result = adb("install","-r",str(OUT/"Folio.apk"),timeout=180)
    print("APK_INSTALL:", install_result.strip(), flush=True)
    print("APK_PATH:", adb("shell","pm","path",PKG).strip(), flush=True)
    shell("am","force-stop",PKG)
    resolvers = shell("cmd","package","query-activities","--brief","-a","android.intent.action.SEND","-t","text/plain")
    print("TEXT_SHARE_RESOLVERS:", resolvers.strip(), flush=True)
    assert "ShareOverlayActivity" in resolvers, "Folio ShareOverlayActivity is not resolved for ACTION_SEND text/plain"
    shell("svc","wifi","disable")
    shell("svc","data","disable")
    shell("wm","size","1080x2400")
    shell("wm","density","440")
    # Disable tutorial only in this fresh test installation.
    shell("run-as",PKG,"mkdir","-p","shared_prefs")
    subprocess.run(["adb","shell","run-as",PKG,"tee","shared_prefs/first_launch_onboarding.xml"],input=b'<?xml version="1.0" encoding="utf-8"?><map><boolean name="complete" value="true"/></map>',stdout=subprocess.DEVNULL,check=True)
    # Prevent unrelated first-run external downloads from competing with the
    # deterministic fixture for the repository capture mutex.
    starter_xml = '<map><set name="imported_urls">' + ''.join(
        '<string>' + url + '</string>' for url in (
            'https://ourworldindata.org/technology-long-run',
            'https://ourworldindata.org/data-insights/internet-use-became-the-norm-for-humanity-only-very-recently',
            'https://www.theguardian.com/science/2024/feb/20/solar-storms-ice-cores-and-nuns-teeth-inside-the-new-science-of-history',
            'https://www.theguardian.com/science/2024/apr/27/we-live-in-a-golden-time-of-exploration-astronomer-lisa-kaltenegger-on-the-hunt-for-signs-of-extraterrestrial-life',
            'https://waitbutwhy.com/2017/04/neuralink.html',
        )) + '</set></map>'
    subprocess.run(["adb","shell","run-as",PKG,"tee","shared_prefs/starter_articles.xml"],
        input=starter_xml.encode(),stdout=subprocess.DEVNULL,check=True)
    shell("cmd", "uimode", "night", "no")
    # The system-recommended accessibility timeout keeps interactive actions
    # available during XML inspection. It does not modify Folio's timer.
    shell("settings","put","secure","accessibility_interactive_ui_timeout_ms","30000")
    share("Folio acceptance fixture A\n\nOffline shared text.", "Folio acceptance fixture A")
    node=wait_text("Abrir agora","01-share-success")
    wait_foreground(PKG)
    check("offline text committed and compact confirmation visible")
    tap_stable_action("Abrir agora")
    wait_foreground(MAIN, 20)
    wait_text("Offline shared text.","02-open-reader",30)
    check("open exact saved article and rendered body")
    share("Folio acceptance fixture B\n\nLibrary navigation.", "Folio acceptance fixture B")
    wait_text("Ver biblioteca","03-share-library")
    tap_stable_action("Ver biblioteca")
    wait_foreground(MAIN, 20)
    wait_text("Folio acceptance fixture B","04-library",30)
    check("library action and saved article visible")
    share("Folio acceptance fixture C\n\nReturn to originating app.")
    wait_text("Fechar","05-share-close")
    tap_stable_action("Fechar")
    wait_foreground("com.android.settings")
    capture("06-origin-return")
    check("close returns to origin")
    share("")
    wait_text("Não foi possível salvar","07-invalid-input")
    root,_=ui()
    assert find(root,"Tentar novamente") is None, "Invalid input must not retry"
    tap(wait_text("Fechar","08-invalid-close"))
    wait_foreground("com.android.settings")
    check("invalid input and safe dismissal")
    # uiautomator can take longer than the default 1.8s capsule lifetime.
    # Use Android's real accessibility timeout instead of changing app timers.
    shell("settings","put","secure","accessibility_interactive_ui_timeout_ms","10000")
    share("Folio acceptance fixture D\n\nAutomatic morph and dismissal.")
    wait_text("Artigo salvo","09-morph-expanded",20)
    wait_text("Toque para abrir","10-morph-capsule",20)
    wait_foreground("com.android.settings",25)
    capture("11-auto-dismiss")
    check("automatic dismissal returns to origin; expanded and contracted frames captured")
    shell("settings","put","secure","accessibility_interactive_ui_timeout_ms","30000")
    verify_link_retry()
    # Exercise the active feature before the expensive reboot regression.
    # The entire suite still must pass, including all subsequent checks.
    verify_dynamic_html()
    verify_offline_resume()
    verify_queue_manager()
    verify_manual_batch()
    verify_history_cleanup_and_reboot()
    verify_legacy_encoding_redirect()
    verify_structured_html()
    verify_persistent_offline_image()
    shell("settings","delete","secure","accessibility_interactive_ui_timeout_ms")

if __name__ == "__main__":
    assert shell("getprop","ro.kernel.qemu").strip()=="1", "Emulator only"
    try:
        main()
    except Exception as error:
        FAILURE = repr(error)
        raise
    finally:
        if FAILURE:
            if LAST_UI:
                (OUT/"last-ui.xml").write_text(LAST_UI)
            try: capture("failure-screen")
            except Exception as error: print("FAILURE_SCREEN_CAPTURE:", repr(error), flush=True)
            try:
                root, raw = ui()
                (OUT/"failure-ui.xml").write_text(raw)
                print("FAILURE_UI_TEXTS:", [n.get("text", "") for n in root.iter("node") if n.get("text")], flush=True)
            except Exception as error: print("FAILURE_UI_DUMP:", repr(error), flush=True)
            try: LAST_ACTIVITY = foreground()
            except Exception as error: LAST_ACTIVITY = repr(error)
            (OUT/"activity-stack.txt").write_text(LAST_ACTIVITY)
            try: (OUT/"package-info.txt").write_text(adb("shell","dumpsys","package",PKG,timeout=60))
            except Exception as error: (OUT/"package-info.txt").write_text(repr(error))
            try: (OUT/"package-path.txt").write_text(adb("shell","pm","path",PKG))
            except Exception as error: (OUT/"package-path.txt").write_text(repr(error))
            try: (OUT/"logcat.txt").write_text(adb("logcat","-d","-v","threadtime","-t","12000",timeout=60))
            except Exception as error: (OUT/"logcat.txt").write_text(repr(error))
            try: (OUT/"app-logcat.txt").write_text(adb("logcat","-d","-v","threadtime","-s","AndroidRuntime:E","ActivityTaskManager:I","ActivityManager:I","System.err:E",timeout=60))
            except Exception as error: (OUT/"app-logcat.txt").write_text(repr(error))
            # DropBox can include the actual main-thread stack from an ANR.
            # These reports come exclusively from the disposable CI emulator.
            try:
                reports = shell("dumpsys", "dropbox", "--print", "data_app_anr", timeout=60)
                sections = re.split(r"(?m)^={10,}\s*$", reports)
                relevant = [section for section in sections if PKG in section]
                (OUT/"folio-anr-report.txt").write_text("\n".join(relevant)[:2_000_000])
            except Exception as error:
                (OUT/"folio-anr-report.txt").write_text(repr(error))
        try: (OUT/"rendered-diagnostics.txt").write_text(adb("logcat","-d","-v","threadtime","-s","FolioRenderedArticle:D",timeout=30))
        except Exception as error: print("RENDER_DIAGNOSTICS:", repr(error), flush=True)
        (OUT/"results.json").write_text(json.dumps({"checks_passed":checks,"failure":FAILURE,"external_launcher_anrs":EXTERNAL_LAUNCHER_ANRS,"external_system_ui_anrs":EXTERNAL_SYSTEM_UI_ANRS,"ui_tree_retries":UI_TREE_RETRIES,"environment":"Android emulator; SwiftShader; no physical GPU claim"},indent=2))
