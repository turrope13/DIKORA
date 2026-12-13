import json, re, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path
OUT=Path("emulator-evidence")
OUT.mkdir(exist_ok=True)
PKG="ru.dikora.app"
results=[]
def adb(*args,binary=False):
    return subprocess.check_output(["adb",*args],timeout=60,stderr=subprocess.STDOUT,text=not binary)
def dump():
    adb("shell","uiautomator","dump","/sdcard/dalveter.xml")
    return adb("shell","cat","/sdcard/dalveter.xml")
def snapshot(name):
    xml=dump()
    (OUT/(name+".xml")).write_text(xml,encoding="utf-8")
    (OUT/(name+".png")).write_bytes(adb("exec-out","screencap","-p",binary=True))
    tree=ET.fromstring(xml)
    labels=[(n.get("text"),n.get("content-desc"),n.get("selected"),n.get("bounds")) for n in tree.iter("node") if n.get("text") or n.get("content-desc")]
    print(name, json.dumps(labels,ensure_ascii=False),flush=True)
    return tree
def foreground():
    status=adb("shell","dumpsys","activity","activities")
    if not any(PKG in line and ("mResumedActivity" in line or "topResumedActivity" in line) for line in status.splitlines()):
        raise RuntimeError("Not foreground")
    if not adb("shell","pidof",PKG).strip(): raise RuntimeError("Process missing")
def matches(node,label):
    return node.get("package")==PKG and label in (node.get("text"),node.get("content-desc"))
def wait_marker(label,name,tries=6):
    for _ in range(tries):
        tree=ET.fromstring(dump())
        if any(matches(n,label) for n in tree.iter("node")):
            foreground()
            return snapshot(name)
        time.sleep(2)
    snapshot(name+"-missing")
    raise RuntimeError("Expected marker absent: "+label)
def tap(label,nav=False):
    for _ in range(5):
        tree=ET.fromstring(dump())
        hits=[]
        for n in tree.iter("node"):
            if not matches(n,label): continue
            b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
            if len(b)==4 and b[2]>b[0] and b[3]>b[1]: hits.append(b)
        if hits:
            b=max(hits,key=lambda v:v[3]) if nav else hits[0]
            adb("shell","input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2))
            time.sleep(2)
            return
        time.sleep(2)
    raise RuntimeError("Button absent: "+label)
def selected(label,name):
    tree=wait_marker(label,name)
    for n in tree.iter("node"):
        if n.get("selected")=="true" and any(matches(x,label) for x in n.iter("node")): return
    raise RuntimeError("Selected navigation state not confirmed: "+label)
def tab(label,marker,name):
    tap(label,nav=True)
    wait_marker(marker,name)
    selected(label,name+"-selected")
def launch():
    adb("shell","am","force-stop",PKG)
    value=adb("shell","am","start","-W","-n",PKG+"/.MainActivity")
    (OUT/"launch.txt").write_text(value,encoding="utf-8")
    if "Status: ok" not in value: raise RuntimeError(value)
    time.sleep(4)
    foreground()
def install():
    if "Success" not in adb("install","-g","apk/DALVETER_FINAL_01.apk"): raise RuntimeError("Install failed")
def guest():
    wait_marker("Продолжить как гость","welcome")
    tap("Продолжить как гость")
    wait_marker("Открыть меню","guest-home")
    selected("Главная","guest-home-selected")
def planner():
    tap("План",nav=True)
    wait_marker("Путешествия и подготовка к выездам","planner")
    adb("shell","input","keyevent","4")
    wait_marker("Открыть меню","planner-back")
def journal():
    tap("Открыть меню")
    wait_marker("Дневник","drawer")
    tap("Дневник")
    wait_marker("Начать выезд","journal")
def persistent():
    launch()
    wait_marker("Главная","relaunch")
    tree=ET.fromstring(dump())
    if any(matches(n,"Продолжить как гость") for n in tree.iter("node")): raise RuntimeError("Guest state lost")
def offline():
    adb("shell","svc","wifi","disable")
    adb("shell","svc","data","disable")
    try:
        persistent()
        snapshot("offline")
    finally:
        adb("shell","svc","wifi","enable")
        adb("shell","svc","data","enable")
def check(name,fn,requires=()):
    if any(not any(r["name"]==dep and r["status"]=="PASS" for r in results) for dep in requires):
        results.append({"name":name,"status":"BLOCKED","reason":"Prerequisite not passed"})
        return
    try:
        fn()
        results.append({"name":name,"status":"PASS"})
    except Exception as e:
        results.append({"name":name,"status":"FAIL","reason":str(e)})
        print(name,str(e),flush=True)
        try: snapshot(name+"-failure")
        except Exception: pass
try:
    adb("logcat","-c")
    adb("shell","wm","size","1080x2160")
    adb("shell","wm","density","440")
    check("install",install)
    check("launch",launch,("install",))
    check("guest-onboarding",guest,("launch",))
    check("map",lambda:tab("Карта","Карты и офлайн","map"),("guest-onboarding",))
    check("knowledge",lambda:tab("Знания","Поиск и фильтры","knowledge"),("guest-onboarding",))
    check("profile",lambda:tab("Профиль","Личный кабинет","profile"),("guest-onboarding",))
    check("home",lambda:tab("Главная","Открыть меню","home"),("guest-onboarding",))
    check("planner",planner,("home",))
    check("journal",journal,("planner",))
    check("guest-persistence",persistent,("guest-onboarding",))
    check("offline-relaunch",offline,("guest-persistence",))
finally:
    try:
        log=adb("logcat","-d","-v","threadtime")
        (OUT/"logcat.txt").write_text(log,encoding="utf-8")
        crash=adb("logcat","-b","crash","-d")
        (OUT/"crash.txt").write_text(crash,encoding="utf-8")
        results.append({"name":"crash-anr","status":"FAIL" if ("Process: "+PKG in crash or any("ANR in "+PKG in line for line in log.splitlines())) else "PASS"})
    except Exception as e:
        results.append({"name":"crash-anr","status":"FAIL","reason":str(e)})
    (OUT/"results.json").write_text(json.dumps(results,ensure_ascii=False,indent=2),encoding="utf-8")
    print(json.dumps(results,ensure_ascii=False,indent=2),flush=True)
if len(results)!=12 or any(r["status"]!="PASS" for r in results): raise SystemExit(1)
