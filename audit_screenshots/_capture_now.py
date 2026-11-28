import time, sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent))
from _cap import adb, sh, wake, cap, nodes, tap, swipe, find, OUT

PKG = "com.gemini.voicetype"
IME = "com.gemini.voicetype/.service.GeminiInputMethodService"

def start_settings():
    wake()
    sh(f"am force-stop {PKG}")
    time.sleep(0.4)
    sh(f"am start -n {PKG}/.ui.settings.MainActivity")
    time.sleep(1.2)

def tap_label(*needles):
    ns = nodes()
    h = find(ns, *needles)
    if not h:
        print("MISS", needles)
        for n in ns:
            if n["click"] or n["text"] or n["desc"]:
                t = (n["text"] or n["desc"])[:60]
                if t:
                    print(" ", t, n["bounds"], "click" if n["click"] else "")
        return False
    print("TAP", needles, h["cx"], h["cy"], h["text"] or h["desc"])
    tap(h["cx"], h["cy"])
    return True

def back():
    sh("input keyevent KEYCODE_BACK")
    time.sleep(0.6)

def main():
    wake()
    sh("cmd uimode night yes")
    time.sleep(0.4)
    start_settings()
    cap("now_01_settings_dark")
    swipe(540, 1600, 540, 700, 350)
    time.sleep(0.4)
    cap("now_02_settings_dark_scrolled")

    # Engine configs — tap Configure *
    if tap_label("Configure Google Gemini"):
        time.sleep(0.5)
        cap("now_03_gemini_config_dark")
        if not tap_label("Cancel"):
            back()
        time.sleep(0.4)

    if tap_label("Configure Groq Cloud"):
        time.sleep(0.5)
        cap("now_04_groq_config_dark")
        if not tap_label("Cancel"):
            back()
        time.sleep(0.4)

    if tap_label("Configure On-Device") or tap_label("Configure Local") or tap_label("Configure On device"):
        time.sleep(0.5)
        cap("now_05_local_config_dark")
        if not tap_label("Cancel"):
            back()
        time.sleep(0.4)

    start_settings()
    if tap_label("Security"):
        time.sleep(0.5)
        cap("now_06_security_dark")
        back()

    start_settings()
    if tap_label("Toggle Light/Dark Theme"):
        time.sleep(0.8)
        cap("now_07_settings_light")
        swipe(540, 1600, 540, 700, 350)
        cap("now_08_settings_light_scrolled")
        if tap_label("Configure Google Gemini"):
            time.sleep(0.5)
            cap("now_09_gemini_config_light")
            if not tap_label("Cancel"):
                back()
        if tap_label("Configure Groq Cloud"):
            time.sleep(0.5)
            cap("now_10_groq_config_light")
            if not tap_label("Cancel"):
                back()
        if tap_label("Configure On-Device") or tap_label("Configure Local"):
            time.sleep(0.5)
            cap("now_11_local_config_light")
            if not tap_label("Cancel"):
                back()

    # IME dark
    sh("cmd uimode night yes")
    time.sleep(0.3)
    sh(f"ime enable {IME}")
    sh(f"ime set {IME}")
    sh(f"am force-stop {PKG}")
    time.sleep(0.3)
    sh("monkey -p com.google.android.keep -c android.intent.category.LAUNCHER 1")
    time.sleep(1.5)
    ns = nodes()
    h = find(ns, "Search Keep", "Search")
    if h:
        tap(h["cx"], h["cy"])
        time.sleep(1.0)
    cap("now_12_ime_keep_dark")

    sh("cmd uimode night no")
    time.sleep(0.5)
    sh(f"ime set {IME}")
    sh("input tap 540 80")  # search again if needed
    time.sleep(0.8)
    cap("now_13_ime_keep_light")

    # Messages composer
    sh("monkey -p com.google.android.apps.messaging -c android.intent.category.LAUNCHER 1")
    time.sleep(1.5)
    cap("now_14_messages")

    print("DONE files:")
    for p in sorted(OUT.glob("now_*.png")):
        print(p.name, p.stat().st_size)

if __name__ == "__main__":
    main()
