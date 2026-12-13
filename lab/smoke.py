import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

OUT = Path("emulator-evidence")
OUT.mkdir(exist_ok=True)
PKG = "ru.dikora.app"
ACTIVITY = PKG + "/.MainActivity"
results = []

def adb(*args, binary=False):
    return subprocess.check_output(["adb", *args], timeout=60, stderr=subprocess.STDOUT, text=not binary)

def snapshot(name):
    adb("shell", "uiautomator", "dump", "/sdcard/dalveter.xml")
    xml = adb("shell", "cat", "/sdcard/dalveter.xml")
    (OUT / (name + ".xml")).write_text(xml, encoding="utf-8")
    (OUT / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p", binary=True))
    return ET.fromstring(xml)

def foreground():
    status = adb("shell", "dumpsys", "activity", "activities")
    if not any(PKG in line and ("mResumedActivity" in line or "topResumedActivity" in line) for line in status.splitlines()):
        raise RuntimeError("DALVETER not in foreground")
    if not adb("shell", "pidof", PKG).strip():
        raise RuntimeError("DALVETER process missing")

def tab(label, name):
    tree = snapshot(name + "-before")
    candidates = [n for n in tree.iter("node") if label in (n.get("text"), n.get("content-desc")) and n.get("package") == PKG]
    if not candidates:
        raise RuntimeError("Navigation label missing: " + label)
    coords = list(map(int, re.findall(r"\d+", candidates[-1].get("bounds", ""))))
    if len(coords) != 4 or coords[2] <= coords[0] or coords[3] <= coords[1]:
        raise RuntimeError("Invalid navigation bounds: " + label)
    adb("shell", "input", "tap", str((coords[0]+coords[2])//2), str((coords[1]+coords[3])//2))
    time.sleep(3)
    foreground()
    after = snapshot(name)
    selected = [n for n in after.iter("node") if n.get("selected") == "true" and n.get("package") == PKG and any(label in (child.get("text"), child.get("content-desc")) for child in n.iter("node"))]
    if not selected:
        raise RuntimeError("Selected navigation state not confirmed: " + label)

def check(name, fn):
    try:
        fn()
        results.append({"name": name, "status": "PASS"})
    except Exception as exc:
        results.append({"name": name, "status": "FAIL", "reason": str(exc)})
        print(name, str(exc), flush=True)

def launch():
    adb("shell", "am", "force-stop", PKG)
    value = adb("shell", "am", "start", "-W", "-n", ACTIVITY)
    (OUT / "launch.txt").write_text(value, encoding="utf-8")
    if "Status: ok" not in value:
        raise RuntimeError(value)
    time.sleep(7)
    foreground()
    tree = snapshot("launch")
    if not any(n.get("package") == PKG for n in tree.iter("node")):
        raise RuntimeError("App window not exposed")

def offline():
    adb("shell", "svc", "wifi", "disable")
    adb("shell", "svc", "data", "disable")
    try:
        launch()
        snapshot("offline-launch")
    finally:
        adb("shell", "svc", "wifi", "enable")
        adb("shell", "svc", "data", "enable")

try:
    adb("logcat", "-c")
    check("install", lambda: None if "Success" in adb("install", "-g", "apk/DALVETER_FINAL_01.apk") else (_ for _ in ()).throw(RuntimeError("Installation failed")))
    check("launch", launch)
    for label, name in [("Дневник", "journal"), ("Карта", "map"), ("Профиль", "profile"), ("Главная", "home")]:
        check("root-tab-" + name, lambda label=label, name=name: tab(label, name))
    check("offline-relaunch", offline)
finally:
    try:
        log = adb("logcat", "-d", "-v", "threadtime")
        (OUT / "logcat.txt").write_text(log, encoding="utf-8")
        crash = adb("logcat", "-b", "crash", "-d")
        (OUT / "crash.txt").write_text(crash, encoding="utf-8")
        if "Process: " + PKG in crash or any("ANR in " + PKG in line for line in log.splitlines()):
            results.append({"name": "crash-anr", "status": "FAIL"})
        else:
            results.append({"name": "crash-anr", "status": "PASS"})
    except Exception as exc:
        results.append({"name": "crash-anr", "status": "FAIL", "reason": str(exc)})
    (OUT / "results.json").write_text(json.dumps(results, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(results, ensure_ascii=False, indent=2))
if len(results) != 8 or any(r["status"] != "PASS" for r in results):
    raise SystemExit(1)
