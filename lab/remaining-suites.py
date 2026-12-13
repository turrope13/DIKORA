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
import sys, statistics, zipfile
STAGE=sys.argv[1]
def scan(pattern,name,scroll=False,reverse=False,tries=18):
    for _ in range(tries if scroll else 5):
        tree=ET.fromstring(dump())
        for n in tree.iter("node"):
            if n.get("package")==PKG and any(re.fullmatch(pattern,(n.get(k) or "").strip(),re.I|re.S) for k in ("text","content-desc")):
                return n
        if scroll:
            a,b=("700","1450") if reverse else ("1450","700")
            adb("shell","input","swipe","540",a,"540",b,"450")
        time.sleep(1)
    snapshot(name+"-missing")
    raise RuntimeError("Not visible: "+pattern)
def press(pattern,name,scroll=False,reverse=False):
    n=scan(pattern,name,scroll,reverse)
    b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
    if len(b)!=4 or b[2]<=b[0] or b[3]<=b[1]: raise RuntimeError("Invalid bounds: "+pattern)
    adb("shell","input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2))
    time.sleep(2)
def verify(pattern,name,scroll=False,reverse=False):
    scan(pattern,name,scroll,reverse)
    foreground()
    snapshot(name)
def field(pattern,value):
    press(pattern,"field-"+str(len(results)),True)
    adb("shell","input","text",value)
    time.sleep(1)
    if not any(n.get("text")==value and n.get("package")==PKG for n in ET.fromstring(dump()).iter("node")):
        raise RuntimeError("Input not confirmed: "+pattern)
    adb("shell","input","keyevent","4")
    time.sleep(1)
def module(label,marker):
    home()
    press(label,"module-"+str(len(results)),True)
    verify(marker,"module-open-"+str(len(results)))
def weather():
    module("Погода","Погода и личные наблюдения · локально")
def weather_diary():
    weather()
    press("Дневник","weather-diary")
    verify("Наблюдений пока нет","weather-empty",True)
    press("Записать наблюдение","weather-editor",True,True)
    snapshot("weather-form")
    press("Отмена","weather-cancel",True)
    verify("Наблюдений пока нет","weather-cancelled",True)
def weather_places():
    weather()
    press("Места","weather-places")
    verify("Места не выбраны","weather-empty-places",True)
def safety():
    module("Безопасность","Личная безопасность · хранится на устройстве")
def safety_reminder():
    safety()
    press("Настроить напоминания","reminder-open",True)
    verify("Локальные напоминания","reminder-dialog")
    verify(".*доставка может задержаться или не состояться.*","reminder-disclosure",True)
    press("Позже","reminder-dismiss")
    verify("Личная безопасность · хранится на устройстве","reminder-closed")
def safety_plan():
    safety()
    press("Создать план безопасности","safety-new",True)
    field(r"Название(?: \*)?","LAB07Safety")
    press("Сохранить","safety-save",True)
    safety()
    verify("LAB07Safety","safety-persisted",True)
def safety_checklist():
    safety()
    press("Чек-листы","checklists",True)
    press("Восстановить стандартные","checklist-restore",True)
    verify("Вернуть стандартные чек-листы\\?","checklist-confirm")
    press("Отмена","checklist-cancel")
    verify("Восстановить стандартные","checklist-preserved",True)
def connect():
    open_tab("Карта","Карты и офлайн")
    press("Устройства","connect-open")
    verify("Устройства","connect-panel")
def connect_diagnostics():
    connect()
    press("Диагностика оборудования","diag-open",True)
    press("Проверить возможности телефона","diag-test",True)
    verify("USB Host: .*Bluetooth LE: .*","diag-hardware",True)
    verify("USB-устройств: .*Обнаружение не подтверждает совместимость\\.","diag-limit",True)
def connect_profile():
    connect()
    field("Кличка собаки","LAB07Dog")
    press("Добавить профиль","dog-save",True)
    verify("Профилей: 1","dog-count",True)
    connect()
    verify("Профилей: 1","dog-persisted",True)
    verify(".*LAB07Dog.*","dog-name",True)
def backup():
    open_tab("Профиль","Личный кабинет")
    press("Резервное копирование","backup-entry",True)
    verify("Создание и проверка архива данных","backup")
def backup_restore_guard():
    backup()
    verify("Восстановление временно недоступно\\..*","restore-disclosure",True)
    press("Восстановить из архива \\(временно отключено\\)","restore-attempt",True,True)
    verify("Создание и проверка архива данных","restore-blocked",True,True)
def backup_preview():
    backup()
    press("Создать копию","backup-preview",True)
    verify("Состав локального архива","backup-composition")
    verify(".*архив не зашифрован.*","backup-privacy-warning",True)
    press("Отмена","backup-cancel",True)
    verify("Создание и проверка архива данных","backup-cancelled",True,True)
def system_tap(label):
    for _ in range(5):
        for n in ET.fromstring(dump()).iter("node"):
            if label not in (n.get("text"),n.get("content-desc")) or "documentsui" not in n.get("package",""): continue
            b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
            if len(b)==4 and b[2]>b[0] and b[3]>b[1]:
                adb("shell","input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2))
                time.sleep(2)
                return True
        time.sleep(1)
    return False
def backup_invalid():
    p=OUT/"invalid-backup.zip"
    with zipfile.ZipFile(p,"w") as z: z.writestr("not-a-backup.txt","LAB08 invalid fixture")
    adb("push",str(p),"/sdcard/Download/invalid-backup.zip")
    backup()
    press("Проверить архив","backup-picker",True)
    if not system_tap("invalid-backup.zip"):
        if not (system_tap("Show roots") or system_tap("Open navigation drawer") or system_tap("Показать корневые папки")): raise RuntimeError("Document roots unavailable")
        if not (system_tap("Downloads") or system_tap("Загрузки")): raise RuntimeError("Downloads unavailable")
        if not system_tap("invalid-backup.zip"): raise RuntimeError("Fixture not selectable")
    verify("Результат проверки архива","invalid-report",True)
    verify("Общий итог: INVALID","invalid-rejected",True)
def no_network():
    for _ in range(20):
        state=adb("shell","dumpsys","connectivity")
        if re.search(r"Active default network:\s*(?:none|null)\s*$",state,re.I|re.M): return state
        time.sleep(2)
    raise RuntimeError("No-default-network status not confirmed")
def offline_run(fn):
    adb("shell","svc","wifi","disable")
    adb("shell","svc","data","disable")
    try:
        (OUT/"offline-before.txt").write_text(no_network(),encoding="utf-8")
        fn()
        (OUT/"offline-after.txt").write_text(no_network(),encoding="utf-8")
    finally:
        adb("shell","svc","wifi","enable")
        adb("shell","svc","data","enable")
def offline_core():
    def run():
        home()
        open_tab("Знания","База знаний")
        verify("684 материалов · 684 офлайн","offline-catalog")
        open_tab("Карта","Карты и офлайн")
        verify("Настоящая карта пока не подключена","offline-map-empty")
        open_tab("План","Путешествия и подготовка к выездам")
        verify("Создать план","offline-planner",True)
    offline_run(run)
def offline_calculator():
    def run():
        module("Полевой режим","Полевой режим")
        verify(".*Калькулятор.*","field-calculator",True)
        press(".*Калькулятор.*","field-calculator-open",True)
        verify("Расход топлива","fuel-control",True)
    offline_run(run)
def ai_open():
    module("ИИ-помощник","Ответы, источники и история диалогов")
def assistant_answer():
    def run():
        ai_open()
        press("Как ловить щуку на спиннинг?","ai-question")
        verify(r"История \([1-9]\d*\)","ai-recorded")
        # Chat content may be in a separate scrollable region. Walk both directions.
        for direction in (False,True):
            try:
                verify(r".*Локальный эксперт Core 3\.0.*","ai-local-source",True,direction)
                break
            except RuntimeError: pass
        else: raise RuntimeError("Local response source not found in conversation")
        verify("Полезно","ai-rating",True)
        press("Полезно","ai-rating-press")
        verify("✓ Полезно","ai-rated")
    offline_run(run)
def assistant_history():
    ai_open()
    press(r"История \([1-9]\d*\)","ai-history")
    verify("История диалогов · только устройство","ai-history-dialog")
    press("Как ловить щуку на спиннинг\\?","ai-history-question",True)
    verify(".*Локальный эксперт Core 3\\.0.*","ai-reopened",True)
    verify("✓ Полезно","ai-rating-persist",True)
def performance():
    times=[]
    for i in range(10):
        adb("shell","am","force-stop",PKG)
        data=adb("shell","am","start","-W","-n",PKG+"/.MainActivity")
        m=re.search(r"TotalTime:\s*(\d+)",data)
        if "Status: ok" not in data or not m: raise RuntimeError("Cold launch timing unavailable")
        times.append(int(m.group(1)))
        wait_marker("Открыть меню","perf-launch-"+str(i))
    out={"cold_start_ms":times,"median_ms":statistics.median(times),"max_ms":max(times),"diagnostic_threshold_ms":15000}
    (OUT/"performance.json").write_text(json.dumps(out,indent=2))
    if max(times)>15000: raise RuntimeError("Cold start above diagnostic threshold")
def navigation_load():
    home()
    for i in range(5):
        for label,marker in [("Карта","Карты и офлайн"),("Знания","База знаний"),("Профиль","Личный кабинет"),("Главная","Открыть меню")]:
            tap(label,nav=True)
            wait_marker(marker,"load-"+str(i)+"-"+label)
    (OUT/"memory.txt").write_text(adb("shell","dumpsys","meminfo",PKG),encoding="utf-8")
    (OUT/"gfxinfo.txt").write_text(adb("shell","dumpsys","gfxinfo",PKG),encoding="utf-8")
def visual():
    for label,marker in [("Главная","Открыть меню"),("Карта","Карты и офлайн"),("Знания","База знаний"),("Профиль","Личный кабинет"),("План","Путешествия и подготовка к выездам")]:
        if label=="Главная": home()
        else: open_tab(label,marker)
        tree=snapshot("visual-light-"+label)
        if not any(n.get("package")==PKG and (n.get("text") or n.get("content-desc")) for n in tree.iter("node")): raise RuntimeError("No app UI exposed")
def theme_visual():
    open_tab("Профиль","Личный кабинет")
    verify("Выключена","visual-theme-before")
    press("Тёмная тема","visual-dark")
    verify("Включена","visual-dark-enabled")
    try:
        for label,marker in [("Главная","Открыть меню"),("Карта","Карты и офлайн"),("Знания","База знаний"),("Профиль","Личный кабинет")]:
            if label=="Главная": home()
            else: open_tab(label,marker)
            snapshot("visual-dark-"+label)
    finally:
        open_tab("Профиль","Личный кабинет")
        press("Тёмная тема","visual-light-reset")
    verify("Выключена","visual-light-restored")
def compact_layout():
    adb("shell","wm","size","720x1280")
    adb("shell","wm","density","320")
    try:
        home()
        snapshot("compact-home")
        open_tab("Знания","База знаний")
        snapshot("compact-knowledge")
        open_tab("Профиль","Личный кабинет")
        snapshot("compact-profile")
    finally:
        adb("shell","wm","size","1080x2160")
        adb("shell","wm","density","440")
def accessibility_font():
    old=adb("shell","settings","get","system","font_scale").strip()
    adb("shell","settings","put","system","font_scale","1.3")
    try:
        home()
        snapshot("large-font-home")
        open_tab("Знания","База знаний")
        snapshot("large-font-knowledge")
    finally:
        adb("shell","settings","put","system","font_scale",old if old not in ("null","") else "1.0")
def compatibility():
    actual=int(adb("shell","getprop","ro.build.version.sdk").strip())
    expected=int(sys.argv[2])
    if actual!=expected: raise RuntimeError(f"Expected API {expected}, got {actual}")
    (OUT/"device.txt").write_text(adb("shell","getprop"),encoding="utf-8")
    home()
    for label,marker in [("Карта","Карты и офлайн"),("Знания","База знаний"),("Профиль","Личный кабинет"),("План","Путешествия и подготовка к выездам")]:
        open_tab(label,marker)
        snapshot("compat-"+label)
    persistent()
def permissions():
    for p in ("android.permission.ACCESS_FINE_LOCATION","android.permission.ACCESS_COARSE_LOCATION"):
        adb("shell","pm","revoke",PKG,p)
    open_tab("Карта","Карты и офлайн")
    snapshot("location-denied-map")
    verify("Настоящая карта пока не подключена","location-denied-safe-state")
    foreground()
SUITES={
"04-retest":[("assistant-offline-local-answer",assistant_answer,()),("assistant-history-and-rating",assistant_history,("assistant-offline-local-answer",))],
"07":[("weather-observation-cancel",weather_diary,()),("weather-places-empty",weather_places,()),("safety-reminder-disclosure",safety_reminder,()),("safety-plan-persistence",safety_plan,()),("safety-checklist-cancel",safety_checklist,()),("connect-hardware-diagnostic",connect_diagnostics,()),("connect-profile-persistence",connect_profile,())],
"08":[("backup-restore-guard",backup_restore_guard,()),("backup-preview-cancel",backup_preview,()),("invalid-backup-rejected",backup_invalid,()),("offline-core",offline_core,()),("offline-field-calculator",offline_calculator,())],
"09":[("cold-start-timing",performance,()),("navigation-load-memory-gfx",navigation_load,())],
"10":[("light-visual-evidence",visual,()),("dark-visual-evidence",theme_visual,()),("compact-layout-evidence",compact_layout,()),("large-font-evidence",accessibility_font,())],
"11":[("api-compatibility",compatibility,()),("location-permission-revoked",permissions,())]
}
if STAGE not in SUITES: raise SystemExit("Unknown suite")
try:
    adb("logcat","-c")
    adb("shell","wm","size","1080x2160")
    adb("shell","wm","density","440")
    check("install",install)
    check("launch",launch,("install",))
    check("guest-onboarding",guest,("launch",))
    for name,fn,deps in SUITES[STAGE]:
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
if len(results)!=len(SUITES[STAGE])+4 or any(r["status"]!="PASS" for r in results): raise SystemExit(1)
