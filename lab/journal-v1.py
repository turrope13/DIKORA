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
FISH="LAB05Fishing"
HUNT="LAB05Hunting"
REST="LAB05Rest"
def journal_open():
    home()
    tap("Открыть меню")
    tap("Дневник")
    wait_marker("История","journal-"+str(len(results)))
def scan(label,name,scroll=True,reverse=False):
    for i in range(18 if scroll else 5):
        tree=ET.fromstring(dump())
        nodes=[n for n in tree.iter("node") if n.get("package")==PKG and any((n.get(k) or "").strip()==label for k in ("text","content-desc"))]
        if nodes: return nodes[0]
        if scroll:
            a,b=("700","1450") if reverse else ("1450","700")
            adb("shell","input","swipe","540",a,"540",b,"450")
        time.sleep(1)
    snapshot(name+"-missing")
    raise RuntimeError("Not visible: "+label)
def press(label,name,scroll=True,reverse=False):
    n=scan(label,name,scroll,reverse)
    b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
    if len(b)!=4 or b[2]<=b[0] or b[3]<=b[1]: raise RuntimeError("Invalid bounds: "+label)
    adb("shell","input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2))
    time.sleep(2)
def verify(label,name,scroll=True,reverse=False):
    scan(label,name,scroll,reverse)
    foreground()
    snapshot(name)
def write_field(label,value):
    press(label,"field-"+str(len(results)),True)
    adb("shell","input","text",value)
    time.sleep(1)
    if not any(n.get("text")==value and n.get("package")==PKG for n in ET.fromstring(dump()).iter("node")):
        raise RuntimeError("Field value not confirmed: "+label)
    adb("shell","input","keyevent","4")
    time.sleep(1)
def start(kind,title):
    journal_open()
    press("Начать выезд","new-"+title)
    verify("Название выезда *","form-"+title,False)
    press(kind,"kind-"+title,False)
    write_field("Название выезда *",title)
    press("Сохранить","save-"+title)
    verify(title,"detail-"+title,False)
    verify("ИДЁТ","status-"+title,False)
def active_detail(title):
    journal_open()
    verify(title,"active-"+title)
    press("Подробнее","open-active-"+title)
    verify(title,"active-detail-"+title,False)
def fish_create():
    start("Рыбалка",FISH)
def pause_resume():
    active_detail(FISH)
    press("Пауза","pause")
    journal_open()
    verify("ВЫЕЗД НА ПАУЗЕ","paused-persisted")
    press("Продолжить","resume")
    verify("АКТИВНЫЙ ВЫЕЗД","resumed")
def fishing_event():
    active_detail(FISH)
    press("Добавить событие","fish-add")
    press("Результат рыбалки","fish-type")
    write_field("Название (необязательно)","LAB05Catch")
    write_field("Вид рыбы","Perch")
    write_field("Количество","2")
    write_field("Вес, кг","1.5")
    press("Сохранить","fish-save")
    verify("LAB05Catch","fish-event")
    verify("Количество: 2","fish-count")
    verify("Вес: 1.5 кг","fish-weight")
def edit_event():
    active_detail(FISH)
    verify("LAB05Catch","fish-event-reopened")
    press("Изменить","fish-edit")
    verify("Изменить событие","fish-edit-dialog",False)
    # Enter the existing text field directly via its actual visible value.
    press("2","fish-edit-count")
    adb("shell","input","keyevent","KEYCODE_MOVE_END")
    adb("shell","input","keyevent","KEYCODE_DEL")
    adb("shell","input","text","3")
    time.sleep(1)
    if not any(n.get("text")=="3" for n in ET.fromstring(dump()).iter("node")): raise RuntimeError("Edited count not confirmed")
    adb("shell","input","keyevent","4")
    press("Сохранить","fish-edit-save")
    verify("Количество: 3","fish-edited-count")
    active_detail(FISH)
    verify("Количество: 3","fish-edited-persisted")
def finish(title,comment):
    active_detail(title)
    press("Завершить выезд","finish-"+title)
    verify("Завершить выезд?","finish-dialog-"+title,False)
    write_field("Итоговый комментарий",comment)
    press("Завершить","finish-confirm-"+title,False)
    journal_open()
    verify(title,"history-"+title)
    press(title,"history-detail-"+title)
    verify("ЗАВЕРШЁН","completed-"+title,False)
    verify(comment,"final-comment-"+title)
def fish_finish():
    finish(FISH,"LAB05FishSummary")
def hunt_create():
    start("Охота",HUNT)
def hunt_event():
    active_detail(HUNT)
    press("Добавить событие","hunt-add")
    press("Наблюдение / добыча","hunt-type")
    write_field("Название (необязательно)","LAB05Observation")
    write_field("Вид животного","Moose")
    press("Наблюдение","hunt-observation",True)
    press("Сохранить","hunt-save")
    verify("LAB05Observation","hunt-event")
    verify("Вид животного: Moose","hunt-species")
    verify("Тип: Наблюдение","hunt-outcome")
def hunt_finish():
    finish(HUNT,"LAB05HuntSummary")
def rest_create():
    start("Отдых",REST)
def rest_note():
    active_detail(REST)
    press("Добавить событие","rest-add")
    press("Заметка","rest-note-type",False)
    write_field("Название (необязательно)","LAB05Nature")
    write_field("Наблюдение природы / погода / заметка","LAB05NatureNote")
    press("Сохранить","rest-save")
    verify("LAB05Nature","rest-event")
    verify("LAB05NatureNote","rest-note")
def rest_finish():
    finish(REST,"LAB05RestSummary")
def history_analytics():
    journal_open()
    verify("Завершённые выезды · 3","history-three")
    verify(FISH,"history-fish",True)
    journal_open()
    verify(HUNT,"history-hunt")
    journal_open()
    verify(REST,"history-rest")
    journal_open()
    press("Аналитика","analytics-open",False)
    verify("Статистика выездов","analytics-header",False)
    verify("Всего записей: 3","analytics-total")
    verify("Завершено: 3","analytics-completed")
def favorite_filter():
    journal_open()
    press("Рыбалка","fish-filter")
    verify(FISH,"filter-fish")
    verify("Завершённые выезды · 1","filter-one",True,True)
    press("Добавить в избранное","fish-favorite",True)
    verify("Убрать из избранного","fish-favorited")
    journal_open()
    press("Рыбалка","fish-filter-reset")
    verify("Убрать из избранного","favorite-persisted")
def delete_rest():
    journal_open()
    press(REST,"rest-detail")
    press("Удалить выезд","delete-rest")
    verify("Удалить выезд?","delete-confirm",False)
    press("Отмена","delete-cancel",False)
    journal_open()
    verify(REST,"cancel-preserved")
    press(REST,"delete-rest-reopen")
    press("Удалить выезд","delete-rest-again")
    verify("Удалить выезд?","delete-again",False)
    press("Удалить","delete-confirm-button",False)
    journal_open()
    verify("Завершённые выезды · 2","delete-count")
    enter_ascii("Поиск по выездам",REST)
    verify("Завершённые выезды · 0","deleted-not-found")
try:
    adb("logcat","-c")
    adb("shell","wm","size","1080x2160")
    adb("shell","wm","density","440")
    check("install",install)
    check("launch",launch,("install",))
    check("guest-onboarding",guest,("launch",))
    for name,fn,deps in [
        ("fish-create",fish_create,()),
        ("pause-resume-persistence",pause_resume,("fish-create",)),
        ("fish-result",fishing_event,("fish-create",)),
        ("edit-fish-result",edit_event,("fish-result",)),
        ("fish-complete",fish_finish,("fish-create",)),
        ("hunt-create",hunt_create,("fish-complete",)),
        ("hunt-observation",hunt_event,("hunt-create",)),
        ("hunt-complete",hunt_finish,("hunt-create",)),
        ("rest-create",rest_create,("hunt-complete",)),
        ("rest-nature-note",rest_note,("rest-create",)),
        ("rest-complete",rest_finish,("rest-create",)),
        ("history-analytics",history_analytics,("fish-complete","hunt-complete","rest-complete")),
        ("favorite-filter",favorite_filter,("fish-complete",)),
        ("delete-cancel-confirm",delete_rest,("history-analytics",))]:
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
if len(results)!=18 or any(r["status"]!="PASS" for r in results): raise SystemExit(1)
