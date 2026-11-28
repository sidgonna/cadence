"""Capture Cadence user-flow screenshots via adb. No unmasked keys."""
import os, re, subprocess, time, xml.etree.ElementTree as ET

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "flows")
os.makedirs(OUT, exist_ok=True)
REMOTE = "/sdcard/Download/cadence_flow.png"
DUMP = "/sdcard/Download/cadence_ui.xml"
LOCAL_DUMP = os.path.join(OUT, "_ui.xml")

def adb(*args, timeout=30):
    return subprocess.run(["adb", *args], capture_output=True, timeout=timeout)

def shot(name):
    time.sleep(0.7)
    adb("shell", "screencap", "-p", REMOTE)
    dest = os.path.join(OUT, name + ".png")
    adb("pull", REMOTE, dest)
    print("SHOT", name, "ok" if os.path.exists(dest) else "FAIL")

def dump_nodes():
    adb("shell", "uiautomator", "dump", DUMP)
    adb("pull", DUMP, LOCAL_DUMP)
    raw = open(LOCAL_DUMP, encoding="utf-8").read()
    nodes = []
    for m in re.finditer(r"<node[^>]*>", raw):
        n = m.group(0)
        def attr(k):
            mm = re.search(k + r'="([^"]*)"', n)
            return mm.group(1) if mm else ""
        b = attr("bounds")
        mm = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", b)
        if not mm:
            continue
        x1, y1, x2, y2 = map(int, mm.groups())
        nodes.append({
            "text": attr("text"),
            "desc": attr("content-desc"),
            "click": attr("clickable") == "true",
            "cx": (x1 + x2) // 2,
            "cy": (y1 + y2) // 2,
            "w": x2 - x1,
            "h": y2 - y1,
            "bounds": b,
        })
    return nodes

def tap_match(pred, nodes=None):
    nodes = nodes or dump_nodes()
    for n in nodes:
        if pred(n):
            adb("shell", "input", "tap", str(n["cx"]), str(n["cy"]))
            print("TAP", n["desc"] or n["text"], n["bounds"], f"{n['w']}x{n['h']}")
            return n
    print("MISS tap")
    return None

def tap_desc(s):
    return tap_match(lambda n: s.lower() in (n["desc"] or "").lower())

def tap_text(s):
    return tap_match(lambda n: s.lower() in (n["text"] or "").lower() and n["click"])

def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(0.4)

def main():
    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
    adb("shell", "am", "start", "-n", "com.gemini.voicetype/.ui.settings.MainActivity")
    time.sleep(1.5)
    shot("01_settings_home")

    tap_desc("Toggle Light/Dark Theme")
    time.sleep(2.2)
    shot("02_theme_toggled")
    tap_desc("Toggle Light/Dark Theme")
    time.sleep(2.2)
    shot("03_theme_restored")

    tap_desc("Security Architecture")
    time.sleep(0.8)
    shot("04_security_dialog")
    tap_text("Understood")
    time.sleep(0.5)
    if tap_text("Understood") is None:
        back()

    n = dump_nodes()
    tap_match(lambda x: x["desc"] == "Expand", n)
    time.sleep(0.6)
    shot("05_getting_started_expanded")
    tap_match(lambda x: "collapse" in (x["desc"] or "").lower() or x["desc"] == "Expand")

    shot("06_engines_list")
    tap_desc("Configure Google Gemini")
    time.sleep(0.8)
    shot("07_gemini_config_masked")
    back()
    time.sleep(0.4)

    tap_desc("Configure Groq Cloud")
    time.sleep(0.8)
    shot("08_groq_config_masked")
    back()
    time.sleep(0.4)

    tap_desc("Configure On-Device Speech")
    time.sleep(0.8)
    shot("09_ondevice_config")
    back()
    time.sleep(0.4)

    tap_text("Smart")
    time.sleep(0.4)
    shot("10_mode_smart")
    tap_text("Verbatim")
    time.sleep(0.4)
    shot("11_mode_verbatim")
    tap_text("Translate")
    time.sleep(0.4)
    shot("12_mode_translate")

    adb("shell", "input", "swipe", "540", "1900", "540", "700", "400")
    time.sleep(0.5)
    shot("13_dictation_scrolled")
    nodes = dump_nodes()
    field = tap_match(lambda x: "dictate" in (x["text"] or "").lower() or "dictation" in (x["text"] or "").lower(), nodes)
    if field is None:
        adb("shell", "input", "tap", "540", "2200")
    time.sleep(1.2)
    shot("14_ime_or_field_focus")

    # IME overlays if capsule visible — tap upper-left-ish mode area of keyboard
    adb("shell", "ime", "set", "com.gemini.voicetype/.service.GeminiInputMethodService")
    time.sleep(0.4)
    adb("shell", "input", "tap", "540", "2200")
    time.sleep(1.0)
    shot("15_ime_second_try")

    print("DONE")
    print("files", sorted(os.listdir(OUT)))

if __name__ == "__main__":
    main()
