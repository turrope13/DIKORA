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
def profile_open():
    open_tab("Профиль","Личный кабинет")
def theme():
    profile_open()
    expect("Выключена","theme-before")
    tap("Тёмная тема")
    expect("Включена","theme-enabled")
    try:
        profile_open()
        expect("Включена","theme-persisted")
    finally:
        if any(matches(n,"Включена") for n in ET.fromstring(dump()).iter("node")):
            tap("Тёмная тема")
    expect("Выключена","theme-reset")
def privacy():
    profile_open()
    tap("Данные и доступ")
    expect("На устройстве","privacy-dialog")
    tap("Закрыть")
    expect("Личный кабинет","privacy-dismissed")
    absent("На устройстве")
def profile_center():
    profile_open()
    tap("Центр управления")
    expect("Настройки, данные и состояние функций","control-center")
def profile_offline():
    profile_open()
    press_visible("Офлайн-центр","offline-center-entry",True)
    expect("Данные на устройстве и доступность модулей","offline-center")
def profile_backup():
    profile_open()
    press_visible("Резервное копирование","backup-entry",True)
    expect("Создание и проверка архива данных","backup-screen")
    expect("Проверить архив","backup-check-control",True)
    expect("Восстановить из архива (временно отключено)","backup-restore-disabled",True)
def global_search():
    home()
    tap("Поиск по приложению")
    expect("Что найти?","global-search")
    enter_ascii("Что найти?","zzlabnomatch0926")
    # Search state, not a claim about all data sources.
    expect("Сбросить фильтры","global-search-filters",True)
    tap("Сбросить фильтры")
    snapshot("global-search-reset")
def knowledge_search():
    open_tab("Знания","База знаний")
    tap("Поиск и фильтры")
    expect("Поиск по энциклопедии","knowledge-search")
    enter_ascii("Поиск по энциклопедии","zzlabnomatch0926")
    expect("Материалы не найдены","knowledge-empty",True)
    press_visible("Сбросить поиск и фильтры","knowledge-reset-entry",True)
    snapshot("knowledge-search-reset")
def knowledge_identifier():
    open_tab("Знания","База знаний")
    press_visible("Определитель по признакам","identifier-entry",True)
    expect("Распознавание по фото пока недоступно.","identifier-limitation",True)
    expect("Фильтры поиска","identifier-filters",True)
def plan_form():
    open_tab("План","Путешествия и подготовка к выездам")
    press_visible("Создать план","plan-new-entry",True)
    expect("Новый план","plan-form")
    enter_ascii("Название *","LAB02PlanDraft")
    tap("Отмена")
    expect("Путешествия и подготовка к выездам","plan-cancel")
    absent("LAB02PlanDraft")
def journal_open():
    home()
    tap("Открыть меню")
    tap("Дневник")
    expect("Начать выезд","journal-open")
def journal_form():
    journal_open()
    tap("Начать выезд")
    expect("Название выезда *","journal-form")
    enter_ascii("Название выезда *","LAB02OutingDraft")
    tap("Отмена")
    expect("Завершённые выезды · 0","journal-cancel")
    absent("LAB02OutingDraft")
def journal_analytics():
    journal_open()
    tap("Аналитика")
    expect("Аналитика","analytics")
    tree=ET.fromstring(dump())
    if not any(n.get("selected")=="true" and any(matches(x,"Аналитика") for x in n.iter("node")) for n in tree.iter("node")):
        raise RuntimeError("Analytics selected state not proven")
    tap("История")
    expect("Начать выезд","history-return")
def gear_kits():
    home()
    tap("Снаряжение")
    expect("Личный каталог снаряжения","gear-inventory")
    tap("Комплекты · 0")
    press_visible("Создать комплект","gear-new-kit",True)
    expect("Новый комплект","gear-kit-form")
    tap("Отмена")
    expect("Комплекты · 0","gear-kit-cancel")
def map_empty():
    open_tab("Карта","Карты и офлайн")
    expect("Настоящая карта пока не подключена","map-honest-empty")
    tap("Маршруты")
    snapshot("map-routes")
    # Require return to known empty map state after using the inner tab.
    tap("Карта")
    expect("Настоящая карта пока не подключена","map-return")
try:
    adb("logcat","-c")
    adb("shell","wm","size","1080x2160")
    adb("shell","wm","density","440")
    check("install",install)
    check("launch",launch,("install",))
    check("guest-onboarding",guest,("launch",))
    for name,fn in [("theme-persistence",theme),("privacy-dialog",privacy),("control-center",profile_center),("offline-center",profile_offline),("backup-screen",profile_backup),("global-search-controls",global_search),("knowledge-empty-search",knowledge_search),("identifier-disclosure",knowledge_identifier),("planner-cancel-draft",plan_form),("journal-cancel-draft",journal_form),("journal-analytics",journal_analytics),("gear-kit-cancel-draft",gear_kits),("map-empty-state",map_empty)]:
        check(name,fn,("guest-onboarding",))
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
if len(results)!=17 or any(r["status"]!="PASS" for r in results): raise SystemExit(1)
