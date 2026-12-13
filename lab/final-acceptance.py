import json, os, pathlib, urllib.request, zipfile, io
ROOT=pathlib.Path("evidence")
OUT=pathlib.Path("final-report")
OUT.mkdir(exist_ok=True)
TOKEN=os.environ["GH_TOKEN"]
REPO=os.environ["GITHUB_REPOSITORY"]
previous=[
("01",49099345934,"DALVETER_LAB01_NAVIGATION_V2",12),
("02",49102901374,"DALVETER_LAB02_INTERNAL_CONTROLS",17),
("02",49104557877,"DALVETER_LAB02_INTERNAL_CONTROLS",8),
("03",49107071956,"DALVETER_LAB03_MAPS_GPS_GPX",15),
("04",49109910802,"DALVETER_LAB04_KNOWLEDGE_AI",14),
("05",49110367282,"DALVETER_LAB05_JOURNAL",18),
("06",49112048040,"DALVETER_LAB06_PLANNER_GEAR",16)]
expected={"01":12,"02":17,"03":15,"04":14,"05":18,"06":16,"07":11,"08":9,"09":6,"10":8,"11-api26":6,"11-api30":6,"11-api35":6}
data={}
issues=[]
def get(url):
    # urllib removes Authorization on cross-host redirect only with explicit handler.
    class SafeRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self,req,fp,code,msg,headers,newurl):
            new=super().redirect_request(req,fp,code,msg,headers,newurl)
            if new is not None and not newurl.startswith("https://api.github.com/"):
                new.remove_header("Authorization")
            return new
    opener=urllib.request.build_opener(SafeRedirect())
    req=urllib.request.Request(url,headers={"Authorization":"Bearer "+TOKEN,"Accept":"application/vnd.github+json","User-Agent":"DALVETER-LAB"})
    with opener.open(req,timeout=60) as f: return f.read()
def record(stage,rows,origin,count):
    if not isinstance(rows,list) or len(rows)!=count: raise ValueError(f"{origin}: expected {count} rows")
    if len({r["name"] for r in rows})!=count: raise ValueError("Duplicate scenario names")
    d=data.setdefault(stage,{})
    for r in rows:
        if r["status"] not in ("PASS","FAIL","BLOCKED"): raise ValueError("Invalid status")
        d[r["name"]]={**r,"origin":origin}
for stage,run,name,count in previous:
    try:
        api=f"https://api.github.com/repos/{REPO}/actions/runs/{run}"
        status=json.loads(get(api))
        if status["status"]!="completed": raise RuntimeError("Run not complete")
        arts=json.loads(get(api+"/artifacts?per_page=100"))["artifacts"]
        a=next(x for x in arts if x["name"]==name and not x["expired"])
        with zipfile.ZipFile(io.BytesIO(get(a["archive_download_url"]))) as z:
            p=next(x for x in z.namelist() if x.endswith("results.json"))
            record(stage,json.loads(z.read(p)),f"run {run}",count)
    except Exception as e: issues.append(f"LAB {stage}, run {run}: {type(e).__name__}: {e}")
for name,stage,count in [("04-retest-api35","04",6),("07-api35","07",11),("08-api35","08",9),("09-api35","09",6),("10-api35","10",8),("11-api26","11-api26",6),("11-api30","11-api30",6),("11-api35","11-api35",6)]:
    try:
        f=next((ROOT/("DALVETER_FULL_"+name)).rglob("results.json"))
        record(stage,json.loads(f.read_text()),name,count)
    except Exception as e: issues.append(f"{name}: missing or invalid evidence: {e}")
lines=["# DALVETER FINAL 01 — LAB 12 acceptance report","","| Suite | PASS | FAIL | BLOCKED | Missing |","|---|---:|---:|---:|---:|"]
gate=True
for stage,total in expected.items():
    rows=list(data.get(stage,{}).values())
    p=sum(r["status"]=="PASS" for r in rows)
    f=sum(r["status"]=="FAIL" for r in rows)
    b=sum(r["status"]=="BLOCKED" for r in rows)
    missing=max(0,total-len(rows))
    lines.append(f"| {stage} | {p} | {f} | {b} | {missing} |")
    gate=gate and p==total and not f and not b and not missing
lines+=["","## Failed or blocked scenarios"]
for stage,rows in data.items():
    for r in rows.values():
        if r["status"]!="PASS": lines.append(f"- LAB {stage}: {r['name']} — {r['status']}: {r.get('reason','')}")
lines+=["","## Evidence collection issues"]+["- "+i for i in issues]
lines+=["","## Scope limitations","- Diagnostic debug APK, native AI disabled.","- Actual Mapsforge rendering, physical GPS accuracy, actual Bluetooth/USB hardware, production signing, full restore, field performance and manual visual comparison are not certified.","- No payment, live emergency call or real private data was used.","- Visual evidence capture is not a visual design acceptance.","","Automated scenario gate: "+("PASS" if gate and not issues else "NOT PASSED"),"RuStore release gate: NOT CERTIFIED"]
report="\n".join(lines)+"\n"
(OUT/"REPORT.md").write_text(report,encoding="utf-8")
(OUT/"results.json").write_text(json.dumps({"stages":data,"evidence_issues":issues,"automated_gate":gate and not issues,"release_certified":False},ensure_ascii=False,indent=2),encoding="utf-8")
with open(os.environ["GITHUB_STEP_SUMMARY"],"a",encoding="utf-8") as f: f.write(report)
print(report)
if not gate or issues: raise SystemExit(1)
