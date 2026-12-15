"""P0.1: real Android integration, strictly disposable CI emulators only."""
import json
import pathlib
import re
import shlex
import subprocess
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

def adb(*args, binary=False, timeout=45):
    return subprocess.check_output(["adb", *args], text=not binary, timeout=timeout)

def shell(*args, timeout=45):
    return adb("shell", shlex.join(args), timeout=timeout)

def capture(name):
    (OUT / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p", binary=True))

def ui():
    global LAST_UI
    last_error = None
    for attempt in range(3):
        try:
            shell("uiautomator", "dump", "/sdcard/folio-acceptance.xml", timeout=15)
            raw = shell("cat", "/sdcard/folio-acceptance.xml", timeout=10)
            root = ET.fromstring(raw)
            LAST_UI = raw
            return root, raw
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired, ET.ParseError) as error:
            last_error = error
            time.sleep(.25 * (attempt + 1))
    raise AssertionError("Unable to read Android accessibility tree: " + repr(last_error))

def find(root, text):
    return next((n for n in root.iter("node") if text in n.get("text", "") or text in n.get("content-desc", "")), None)

def wait_text(text, name, seconds=20):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        root, raw = ui()
        node = find(root, text)
        if node is not None:
            (OUT / (name + ".xml")).write_text(raw)
            capture(name)
            return node
        time.sleep(.15)
    visible = [n.get("text", "") for n in root.iter("node") if n.get("text")]
    (OUT / (name + "-timeout.xml")).write_text(raw)
    raise AssertionError("Expected text not visible: " + text + "; visible=" + repr(visible[:80]))

def tap(node):
    x1,y1,x2,y2 = map(int,re.findall(r"\d+",node.get("bounds","")))
    shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))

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
    # The system-recommended accessibility timeout keeps interactive actions
    # available during XML inspection. It does not modify Folio's timer.
    shell("settings","put","secure","accessibility_interactive_ui_timeout_ms","30000")
    share("Folio acceptance fixture A\n\nOffline shared text.", "Folio acceptance fixture A")
    node=wait_text("Abrir agora","01-share-success")
    wait_foreground(PKG)
    check("offline text committed and compact confirmation visible")
    tap(node)
    wait_foreground(MAIN, 20)
    wait_text("Offline shared text.","02-open-reader",30)
    check("open exact saved article and rendered body")
    share("Folio acceptance fixture B\n\nLibrary navigation.", "Folio acceptance fixture B")
    tap(wait_text("Ver biblioteca","03-share-library"))
    wait_foreground(MAIN, 20)
    wait_text("Folio acceptance fixture B","04-library",30)
    check("library action and saved article visible")
    share("Folio acceptance fixture C\n\nReturn to originating app.")
    tap(wait_text("Fechar","05-share-close"))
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
    shell("settings","delete","secure","accessibility_interactive_ui_timeout_ms")
    share("Folio acceptance fixture D\n\nAutomatic morph and dismissal.")
    wait_text("Artigo salvo","09-morph-expanded",20)
    time.sleep(6.6)
    wait_text("Toque para abrir","10-morph-capsule",5)
    wait_foreground("com.android.settings",20)
    capture("11-auto-dismiss")
    check("automatic dismissal returns to origin; intermediate capture for review")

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
        (OUT/"results.json").write_text(json.dumps({"checks_passed":checks,"failure":FAILURE,"environment":"Android emulator; SwiftShader; no physical GPU claim"},indent=2))
