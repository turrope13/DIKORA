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
import threading
def marker_prefix(prefix,name,tries=8):
    for _ in range(tries):
        tree=ET.fromstring(dump())
        hits=[n.get("text","") for n in tree.iter("node") if n.get("package")==PKG and n.get("text","").startswith(prefix)]
        if hits:
            foreground()
            snapshot(name)
            return hits[0]
        time.sleep(2)
    snapshot(name+"-missing")
    raise RuntimeError("Missing prefix: "+prefix)
def map_open():
    open_tab("Карта","Карты и офлайн")
def layers():
    map_open()
    tap("Слои карты")
    expect("Доступные слои","layers")
    tree=ET.fromstring(dump())
    label=next((n.get("text") for n in tree.iter("node") if n.get("text","").startswith(("☑ Сохранённые места","☐ Сохранённые места"))),None)
    if not label: raise RuntimeError("Layer toggle missing")
    other=("☐" if label.startswith("☑") else "☑")+label[1:]
    tap(label)
    expect(other,"layer-toggled")
    tap(other)
    expect(label,"layer-restored")
    tap("Готово")
    expect("Карты и офлайн","layers-closed")
def catalog():
    map_open()
    tap("Карты и офлайн")
    expect("Каталог пуст. Импортируйте файл через SAF.","catalog-empty",True)
    expect("Импорт .map","catalog-import")
    tap("Готово")
    expect("Карты и офлайн","catalog-closed")
def places_open():
    map_open()
    tap("Сохранённое")
    expect("Поиск по названию и описанию","places")
def field(label,value):
    press_visible(label,"field-"+str(len(results)),True)
    adb("shell","input","text",value)
    time.sleep(1)
    if not any(n.get("text")==value and n.get("package")==PKG for n in ET.fromstring(dump()).iter("node")):
        raise RuntimeError("Field value missing: "+label)
    adb("shell","input","keyevent","4")
    time.sleep(1)
def place_new():
    places_open()
    press_visible("Добавить место","place-add",True)
    expect("Новое место","place-editor")
def invalid_place():
    place_new()
    field("Название *","LAB03Invalid")
    field("Широта","95")
    field("Долгота","37.62")
    tap("Сохранить")
    expect("Широта: от −90 до 90, долгота: от −180 до 180.","invalid-coordinates",True)
    tap("Отмена")
    expect("Все · 0","invalid-not-saved")
def saved_place():
    place_new()
    field("Название *","LAB03Point")
    field("Широта","55.75")
    field("Долгота","37.62")
    tap("Сохранить")
    expect("LAB03Point","place-detail")
    expect("55.750000° N, 37.620000° E","place-saved-coordinates",True)
    tap("Закрыть")
    expect("Все · 1","place-count",True)
    expect("LAB03Point","place-saved",True)
def place_persist():
    places_open()
    expect("Все · 1","place-persist-count")
    enter_ascii("Поиск по названию и описанию","LAB03Point")
    expect("LAB03Point","place-persisted",True)
def gps():
    map_open()
    adb("shell","pm","grant",PKG,"android.permission.ACCESS_COARSE_LOCATION")
    adb("shell","pm","grant",PKG,"android.permission.ACCESS_FINE_LOCATION")
    adb("shell","cmd","location","set-location-enabled","true")
    stop=threading.Event()
    failures=[]
    def inject():
        while not stop.is_set():
            try:
                ans=adb("emu","geo","fix","37.62","55.75","160")
                if "OK" not in ans: failures.append(ans)
            except Exception as e: failures.append(str(e))
            stop.wait(2)
    t=threading.Thread(target=inject,daemon=True)
    t.start()
    try:
        tap("Моё местоположение")
        # No successful GPS claim from mere injection or a timeout message.
        for _ in range(6):
            tree=ET.fromstring(dump())
            if any(n.get("text","").startswith("Разовый GPS-фикс от ") for n in tree.iter("node")): break
            adb("shell","input","swipe","540","1550","540","650","500")
            time.sleep(3)
        marker_prefix("Разовый GPS-фикс от ","gps-fix",tries=10)
        if failures: raise RuntimeError("GPS injection reported an error: "+failures[0])
    finally:
        stop.set()
        t.join(timeout=5)
def routes_open():
    map_open()
    tap("Маршруты")
    marker_prefix("Сохранённые маршруты · ","routes")
def empty_route():
    routes_open()
    expect("Сохранённые маршруты · 0","routes-empty")
    press_visible("Новый маршрут","route-new",True)
    expect("Редактор маршрута","route-editor")
    expect("Полная длина пока неизвестна","route-no-length")
    field("Название","LAB03EmptyRoute")
    snapshot("empty-route-before-save")
    tap("Сохранить")
    snapshot("empty-route-save-attempt")
    # The outcome matters, not whether the accessibility node is disabled.
    routes_open()
    expect("Сохранённые маршруты · 0","empty-route-not-saved")
    absent("LAB03EmptyRoute")
def system_tap(label):
    for _ in range(6):
        tree=ET.fromstring(dump())
        for n in tree.iter("node"):
            if label not in (n.get("text"),n.get("content-desc")): continue
            if "documentsui" not in n.get("package",""): continue
            b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
            if len(b)==4 and b[2]>b[0] and b[3]>b[1]:
                adb("shell","input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2))
                time.sleep(2)
                return True
        time.sleep(1)
    return False
def pick_fixture(filename):
    # System SAF picker, not a bypass of the app's import path.
    if system_tap(filename): return
    if not (system_tap("Show roots") or system_tap("Open navigation drawer") or system_tap("Показать корневые папки")):
        snapshot("picker-roots-missing")
        raise RuntimeError("Document picker roots unavailable")
    if not (system_tap("Downloads") or system_tap("Загрузки")): raise RuntimeError("Downloads unavailable")
    if not system_tap(filename):
        snapshot("picker-file-missing")
        raise RuntimeError("Fixture not selectable: "+filename)
def fixture(filename,invalid=False):
    lat="95" if invalid else "55.75"
    data=f'<?xml version="1.0" encoding="UTF-8"?><gpx xmlns="http://www.topografix.com/GPX/1/1" version="1.1" creator="DALVETER-LAB"><rte><name>LAB03Route</name><rtept lat="{lat}" lon="37.62"><name>LAB03A</name></rtept><rtept lat="55.76" lon="37.63"><name>LAB03B</name></rtept></rte></gpx>'
    path=OUT/filename
    path.write_text(data,encoding="utf-8")
    adb("push",str(path),"/sdcard/Download/"+filename)
def gpx_invalid():
    fixture("lab03-invalid.gpx",True)
    routes_open()
    press_visible("Импорт GPX","invalid-gpx-picker",True)
    pick_fixture("lab03-invalid.gpx")
    expect("Координаты GPX вне диапазона","gpx-rejected")
    expect("Сохранённые маршруты · 0","gpx-no-mutation")
def gpx_save():
    fixture("lab03-valid.gpx")
    routes_open()
    press_visible("Импорт GPX","valid-gpx-picker",True)
    pick_fixture("lab03-valid.gpx")
    expect("Редактор маршрута","gpx-preview")
    expect("LAB03Route","gpx-title")
    expect("2 остановок · не расчёт времени или проходимости","gpx-stops",True)
    distance=next((n.get("text") for n in ET.fromstring(dump()).iter("node") if re.fullmatch(r"[0-9]+\.[0-9]{2} км по прямой",n.get("text",""))),None)
    if not distance or not 1.25<float(distance.split()[0])<1.35: raise RuntimeError("Unexpected route distance: "+str(distance))
    tap("Сохранить")
    expect("Сохранённые маршруты · 1","route-saved")
    expect("LAB03Route","route-list",True)
def gpx_persist():
    routes_open()
    expect("Сохранённые маршруты · 1","route-persist-count")
    expect("LAB03Route","route-persist-title",True)
    expect("2 остановок · 1.28 км по прямой","route-persist-distance",True)
def offline_data():
    adb("shell","svc","wifi","disable")
    adb("shell","svc","data","disable")
    try:
        place_persist()
        gpx_persist()
        snapshot("offline-route")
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
        ("map-layer-toggle",layers,()),
        ("offline-catalog-empty",catalog,()),
        ("invalid-place-coordinate",invalid_place,()),
        ("save-place",saved_place,()),
        ("place-persistence",place_persist,("save-place",)),
        ("simulated-gps-fix",gps,()),
        ("empty-route-guard",empty_route,()),
        ("invalid-gpx-rejected",gpx_invalid,()),
        ("gpx-import-save",gpx_save,()),
        ("route-persistence",gpx_persist,("gpx-import-save",)),
        ("offline-saved-data",offline_data,("place-persistence","route-persistence"))]:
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
if len(results)!=15 or any(r["status"]!="PASS" for r in results): raise SystemExit(1)
