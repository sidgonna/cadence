"""Device capture helper. Run from repo root with python."""
import subprocess, time, xml.etree.ElementTree as ET, re, sys
from pathlib import Path

OUT = Path(__file__).resolve().parent / "flows"
OUT.mkdir(parents=True, exist_ok=True)
SD = "/sdcard/Download/cadence_qa.png"
XML = "/sdcard/Download/cadence_ui.xml"

def adb(*args, timeout=30):
    r = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    return r.returncode, (r.stdout or b"") + (r.stderr or b"")

def sh(cmd, timeout=30):
    return adb("shell", cmd, timeout=timeout)

def wake():
    sh("input keyevent KEYCODE_WAKEUP")
    sh("wm dismiss-keyguard")
    sh("cmd statusbar collapse")
    time.sleep(0.3)

def cap(name):
    wake()
    sh(f"screencap -p {SD}")
    dest = OUT / f"{name}.png"
    code, out = adb("pull", SD, str(dest))
    sz = dest.stat().st_size if dest.exists() else 0
    print(f"CAP {name} {sz} bytes")
    return dest, sz

def dump():
    code, out = sh(f"uiautomator dump {XML}")
    local = OUT / "_ui.xml"
    adb("pull", XML, str(local))
    if not local.exists():
        raise RuntimeError(f"ui dump missing: {out[:200]}")
    return local

def nodes():
    p = dump()
    tree = ET.parse(p)
    hits = []
    for n in tree.iter("node"):
        b = n.attrib.get("bounds") or ""
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", b)
        if not m:
            continue
        x1,y1,x2,y2 = map(int, m.groups())
        hits.append({
            "text": n.attrib.get("text") or "",
            "desc": n.attrib.get("content-desc") or "",
            "cls": n.attrib.get("class") or "",
            "click": n.attrib.get("clickable") == "true",
            "bounds": (x1,y1,x2,y2),
            "cx": (x1+x2)//2, "cy": (y1+y2)//2,
        })
    return hits

def tap(x,y):
    sh(f"input tap {x} {y}")
    time.sleep(0.7)

def swipe(x1,y1,x2,y2,ms=400):
    sh(f"input swipe {x1} {y1} {x2} {y2} {ms}")
    time.sleep(0.5)

def find(nodes_list, *needles):
    needles = [n.lower() for n in needles]
    for h in nodes_list:
        blob = f"{h['text']} {h['desc']}".lower()
        if any(n in blob for n in needles):
            return h
    return None

if __name__ == "__main__":
    print("ok")
