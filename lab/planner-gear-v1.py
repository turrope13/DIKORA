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
def home():
    launch()
    wait_marker("Открыть меню","reset-home")
def open_tab(label,marker):
    home()
    tap(label,nav=True)
    wait_marker(marker,"open-"+str(len(results)))
def find_visible(label, name, scroll=False):
    for i in range(7 if scroll else 3):
        tree=ET.fromstring(dump())
        if any(matches(n,label) for n in tree.iter("node")):
            return tree
        if scroll:
            adb("shell","input","swipe","540","1550","540","650","500")
        time.sleep(1.5)
    snapshot(name+"-missing")
    raise RuntimeError("Marker not visible: "+label)
def press_visible(label,name,scroll=False):
    find_visible(label,name,scroll)
    tap(label)
def expect(label,name,scroll=False):
    find_visible(label,name,scroll)
    foreground()
    snapshot(name)
def absent(label):
    if any(matches(n,label) for n in ET.fromstring(dump()).iter("node")):
        raise RuntimeError("Unexpected visible label: "+label)
def enter_ascii(label,value):
    tap(label)
    adb("shell","input","text",value)
    time.sleep(2)
    if not any(n.get("text")==value and n.get("package")==PKG for n in ET.fromstring(dump()).iter("node")):
        raise RuntimeError("Input value not confirmed: "+value)
    adb("shell","input","keyevent","4")
    time.sleep(2)
PLAN="LAB06Weekend"
ITEM="LAB06Tent"
KIT="LAB06Pack"
def plan_open():
    open_tab("План","Путешествия и подготовка к выездам")
def gear_open():
    home()
    tap("Снаряжение")
    expect("Личный каталог снаряжения","gear-open")
def scan(pattern,name,scroll=True,reverse=False):
    for _ in range(14 if scroll else 5):
        tree=ET.fromstring(dump())
        for n in tree.iter("node"):
            if n.get("package")==PKG and any(re.fullmatch(pattern,(n.get(k) or "").strip(),re.I) for k in ("text","content-desc")):
                return n
        if scroll:
            a,b=("700","1450") if reverse else ("1450","700")
            adb("shell","input","swipe","540",a,"540",b,"450")
        time.sleep(1)
    snapshot(name+"-missing")
    raise RuntimeError("Not visible: "+pattern)
def press(pattern,name,scroll=True,reverse=False):
    n=scan(pattern,name,scroll,reverse)
    b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
    if len(b)!=4 or b[2]<=b[0] or b[3]<=b[1]: raise RuntimeError("Invalid bounds: "+pattern)
    adb("shell","input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2))
    time.sleep(2)
def verify(pattern,name,scroll=True,reverse=False):
    scan(pattern,name,scroll,reverse)
    foreground()
    snapshot(name)
def field(pattern,value):
    press(pattern,"field-"+str(len(results)))
    adb("shell","input","text",value)
    time.sleep(1)
    if not any(n.get("text")==value and n.get("package")==PKG for n in ET.fromstring(dump()).iter("node")):
        raise RuntimeError("Input not confirmed: "+pattern)
    adb("shell","input","keyevent","4")
    time.sleep(1)
def all_plans():
    plan_open()
    press(r"Все планы · \d+","all-plans",False)
def create_plan():
    plan_open()
    press("Создать план","new-plan")
    verify("Новый план","plan-editor",False)
    field(r"Название \*",PLAN)
    press("Отдых","plan-kind",False)
    press("Сохранить","save-plan")
    all_plans()
    verify(PLAN,"saved-plan")
def plan_persist():
    all_plans()
    verify(PLAN,"persisted-plan")
    press(PLAN,"plan-detail")
    verify(PLAN,"opened-plan")
def plan_search():
    all_plans()
    field("Название, место, цели или заметки","LAB06Weekend")
    verify(PLAN,"plan-search-hit")
    all_plans()
    field("Название, место, цели или заметки","zzLAB06NoMatch")
    verify(r"Найдено: 0","plan-search-empty")
    absent(PLAN)
def plan_calendar():
    plan_open()
    press(r"Календарь · \d+","calendar",False)
    snapshot("calendar-open")
    verify(r".*(?:календарь|декабрь|событий).*","calendar-marker",False)
    press(r"Все планы · \d+","calendar-exit",False)
    verify(PLAN,"calendar-return")
def gear_create():
    gear_open()
    press("Добавить предмет","add-gear")
    verify(r"Новый предмет|Добавить предмет","gear-form",False)
    field(r"Название(?: \*)?",ITEM)
    # Enter the documented numeric fields only when actually visible.
    field(r"Количество(?:, шт\.?)?","2")
    field(r"Вес(?:, г| единицы, г| \(г\))","1250")
    press("Сохранить","gear-save")
    gear_open()
    verify(ITEM,"gear-created")
def gear_persist():
    gear_open()
    verify(ITEM,"gear-persist")
    press(ITEM,"gear-item-detail")
    verify(ITEM,"gear-detail")
    verify(r".*(?:1250|1[,.]25)\s*(?:г|кг).*","gear-unit-weight")
def gear_search():
    gear_open()
    field("Название, бренд, модель, описание или заметки",ITEM)
    verify(ITEM,"gear-search-hit")
    gear_open()
    field("Название, бренд, модель, описание или заметки","zzLAB06NoMatch")
    verify(r"Найдено: 0 из 1","gear-search-empty")
    absent(ITEM)
def kit_open():
    gear_open()
    press(r"Комплекты · \d+","kit-tab",False)
def kit_create():
    kit_open()
    press("Создать комплект","kit-create")
    verify("Новый комплект","kit-editor",False)
    field(r"Название(?: \*)?",KIT)
    press("Сохранить","kit-save")
    kit_open()
    verify(KIT,"kit-created")
def kit_persist():
    kit_open()
    verify(KIT,"kit-persisted")
    press(KIT,"kit-detail")
    verify(KIT,"kit-opened")
def kit_assign():
    kit_open()
    press(KIT,"kit-detail-add")
    press(r"Добавить предмет|Добавить из инвентаря","kit-add-item")
    press(ITEM,"kit-select-item")
    # Some editor variants apply immediately; do not silently accept a missing item.
    tree=ET.fromstring(dump())
    if any(matches(n,"Добавить") for n in tree.iter("node")): tap("Добавить")
    elif any(matches(n,"Сохранить") for n in tree.iter("node")): tap("Сохранить")
    verify(ITEM,"kit-linked-item")
    kit_open()
    press(KIT,"kit-reopen")
    verify(ITEM,"kit-linked-persisted")
def kit_weight():
    kit_open()
    press(KIT,"kit-weight-detail")
    verify(ITEM,"kit-weight-item")
    # 2 x 1250 g is 2500 g. This scenario requires the actual aggregate.
    verify(r".*(?:2500\s*г|2[,.]5(?:0+)?\s*кг).*","kit-total-weight",True,True)
def offline_persist():
    adb("shell","svc","wifi","disable")
    adb("shell","svc","data","disable")
    try:
        for _ in range(20):
            state=adb("shell","dumpsys","connectivity")
            if re.search(r"Active default network:\s*(?:none|null)\s*$",state,re.I|re.M): break
            time.sleep(2)
        else: raise RuntimeError("No-default-network status not confirmed")
        (OUT/"offline-before.txt").write_text(state,encoding="utf-8")
        plan_persist()
        gear_persist()
        kit_persist()
        state=adb("shell","dumpsys","connectivity")
        (OUT/"offline-after.txt").write_text(state,encoding="utf-8")
        if not re.search(r"Active default network:\s*(?:none|null)\s*$",state,re.I|re.M): raise RuntimeError("Network returned")
    finally:
        adb("shell","svc","wifi","enable")
        adb("shell","svc","data","enable")
try:
    adb("logcat","-c")
    adb("shell","wm","size","1080x2160")
    adb("shell","wm","density","440")
    check("install",install)
    check("launch",launch,("install",))
    check("guest-onboarding",guest,("launch",))
    for name,fn,deps in [
        ("plan-create",create_plan,()),
        ("plan-persistence",plan_persist,("plan-create",)),
        ("plan-search",plan_search,("plan-create",)),
        ("plan-calendar-navigation",plan_calendar,("plan-create",)),
        ("gear-create",gear_create,()),
        ("gear-persistence",gear_persist,("gear-create",)),
        ("gear-search",gear_search,("gear-create",)),
        ("kit-create",kit_create,()),
        ("kit-persistence",kit_persist,("kit-create",)),
        ("kit-link-inventory",kit_assign,("kit-create","gear-create")),
        ("kit-weight-total",kit_weight,("kit-link-inventory",)),
        ("offline-plan-gear-kit",offline_persist,("plan-persistence","gear-persistence","kit-persistence"))]:
        check(name,fn,("guest-onboarding",)+deps)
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
if len(results)!=16 or any(r["status"]!="PASS" for r in results): raise SystemExit(1)
