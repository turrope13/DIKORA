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
    for i in range(32 if scroll else 3):
        tree=ET.fromstring(dump())
        if any(matches(n,label) for n in tree.iter("node")):
            return tree
        if scroll:
            adb("shell","input","swipe","540","1400","540","800","600")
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
TITLE="Окунь речной"
NOTE="LAB04FieldNote"
def scroll_up():
    for _ in range(7):
        adb("shell","input","swipe","540","550","540","1570","350")
        time.sleep(.4)
def knowledge_open():
    open_tab("Знания","База знаний")
    expect("684 материалов · 684 офлайн","catalog-count")
def article():
    knowledge_open()
    tap("Поиск и фильтры")
    expect("Поиск по энциклопедии","article-search")
    enter_ascii("Поиск по энциклопедии","Perca")
    press_visible(TITLE,"perch-result",True)
    expect("Perca fluviatilis","perch-scientific",True)
    expect("Краткое описание","perch-summary",True)
def article_open():
    knowledge_open()
    tap("Поиск и фильтры")
    enter_ascii("Поиск по энциклопедии","Perca")
    press_visible(TITLE,"article-entry",True)
    expect("Perca fluviatilis","article-opened",True)
def favorite():
    article_open()
    press_visible("☆ В избранное","favorite-before",True)
    expect("★ В избранном","favorite-added")
    article_open()
    expect("★ В избранном","favorite-persisted",True)
def favorite_filter():
    knowledge_open()
    tap("Поиск и фильтры")
    press_visible("Избранное","favorite-filter",True)
    expect(TITLE,"favorite-result",True)
def offline_collection():
    article_open()
    press_visible("В офлайн-коллекцию","offline-add",True)
    expect("В офлайн-коллекции","offline-added")
    article_open()
    expect("В офлайн-коллекции","offline-persisted",True)
def note():
    article_open()
    press_visible("Твои наблюдения","note-field",True)
    adb("shell","input","text",NOTE)
    time.sleep(2)
    if not any(n.get("text")==NOTE for n in ET.fromstring(dump()).iter("node")):
        raise RuntimeError("Note input not confirmed")
    adb("shell","input","keyevent","4")
    time.sleep(2)
    press_visible("Сохранить заметку","note-save",True)
    article_open()
    expect(NOTE,"note-persisted",True)
def reader_font():
    article_open()
    scroll_up()
    expect("Размер основного текста: 100 процентов","font-before",True)
    tap("Увеличить размер основного текста")
    tree=snapshot("font-increased")
    values=[n.get("content-desc","") for n in tree.iter("node")]
    if not any(re.fullmatch(r"Размер основного текста: (1[1-9]\d|2\d\d) процентов",v) for v in values):
        raise RuntimeError("Larger font value not confirmed")
    tap("Обычный размер текста: 100 процентов")
    expect("Размер основного текста: 100 процентов","font-reset")
def ai_open():
    home()
    press_visible("ИИ-помощник","assistant-entry",True)
    expect("Ответы, источники и история диалогов","assistant-home")
def ai_privacy():
    ai_open()
    expect("Личные данные выключены · доступен справочник","assistant-default-privacy")
    tap("Доступ")
    expect("AI · приватность и доступ","assistant-privacy")
    expect("Разрешить анализ личных данных","assistant-privacy-switch")
    tap("Отмена")
    expect("Личные данные выключены · доступен справочник","assistant-privacy-unchanged")
def ai_answer():
    ai_open()
    expect("Личные данные выключены · доступен справочник","assistant-before-answer")
    tap("Как ловить щуку на спиннинг?")
    wait_marker("DALVETER AI · Локальный эксперт Core 3.0","assistant-local-answer",tries=16)
    expect("Полезно","assistant-rating",True)
    tap("Полезно")
    expect("✓ Полезно","assistant-rated",True)
def ai_history():
    ai_open()
    tree=ET.fromstring(dump())
    label=next((n.get("text") for n in tree.iter("node") if re.fullmatch(r"История \([1-9]\d*\)",n.get("text",""))),None)
    if not label: raise RuntimeError("Nonempty dialogue history absent")
    tap(label)
    expect("История диалогов · только устройство","assistant-history")
    expect("Как ловить щуку на спиннинг?","assistant-history-title",True)
    tap("Как ловить щуку на спиннинг?")
    expect("DALVETER AI · Локальный эксперт Core 3.0","assistant-reopened",True)
    expect("✓ Полезно","assistant-rating-persisted",True)
def offline(fn):
    adb("shell","svc","wifi","disable")
    adb("shell","svc","data","disable")
    try:
        # Capture actual connectivity evidence; don't infer solely from command success.
        for _ in range(20):
            state=adb("shell","dumpsys","connectivity")
            (OUT/("connectivity-"+str(len(results))+".txt")).write_text(state,encoding="utf-8")
            if re.search(r"Active default network:\s*(?:none|null)\s*$",state,re.I|re.M): break
            time.sleep(2)
        else: raise RuntimeError("No-default-network status not confirmed after waiting")
        fn()
        after=adb("shell","dumpsys","connectivity")
        (OUT/("connectivity-after-"+str(len(results))+".txt")).write_text(after,encoding="utf-8")
        if not re.search(r"Active default network:\s*(?:none|null)\s*$",after,re.I|re.M): raise RuntimeError("Network returned during offline scenario")
    finally:
        adb("shell","svc","wifi","enable")
        adb("shell","svc","data","enable")
def offline_read():
    article_open()
    expect("В офлайн-коллекции","offline-collection-present",True)
    scroll_up()
    expect("Краткое описание","offline-readable",True)
    expect(NOTE,"offline-note",True)
try:
    adb("logcat","-c")
    adb("shell","wm","size","1080x2160")
    adb("shell","wm","density","440")
    check("install",install)
    check("launch",launch,("install",))
    check("guest-onboarding",guest,("launch",))
    for name,fn,deps in [
        ("catalog-positive-search",article,()),
        ("favorite-persistence",favorite,("catalog-positive-search",)),
        ("favorite-filter",favorite_filter,("favorite-persistence",)),
        ("offline-collection-persistence",offline_collection,("catalog-positive-search",)),
        ("article-note-persistence",note,("catalog-positive-search",)),
        ("reader-font-controls",reader_font,("catalog-positive-search",)),
        ("offline-article-and-note",lambda:offline(offline_read),("offline-collection-persistence","article-note-persistence")),
        ("assistant-default-privacy",ai_privacy,()),
        ("assistant-offline-local-answer",lambda:offline(ai_answer),("assistant-default-privacy",)),
        ("assistant-history-and-rating",ai_history,("assistant-offline-local-answer",))]:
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
if len(results)!=14 or any(r["status"]!="PASS" for r in results): raise SystemExit(1)
