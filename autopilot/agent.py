import json, os, re, subprocess, time, urllib.request, pathlib, hashlib, difflib
BASE=pathlib.Path(__file__).resolve().parent
OUT=pathlib.Path("autopilot-evidence").resolve()
OUT.mkdir(exist_ok=True)
WORK=OUT/"work"
WORK.mkdir(exist_ok=True)
KOTLINC=os.environ["KOTLINC"]
ENV={k:os.environ[k] for k in ("PATH","HOME","JAVA_HOME","LANG","LC_ALL","TMPDIR") if k in os.environ}
TASKS=[
 ("mass","unit mass in grams a and quantity b are signed Ints. Treat negative inputs as zero. Return the total mass in grams as Long, without Int overflow.","(a * b).toLong()"),
 ("remaining","a is an initial quantity and b is the used quantity. Both are signed Ints; independently treat negative values as zero. Return remaining nonnegative quantity as Long.","(a - b).toLong()"),
 ("duration","a is distance in metres and b is speed in metres per minute, both Int. If speed is zero or negative, return -1L. Otherwise treat negative distance as zero and return whole minutes rounded up, without Int overflow.","if (b == 0) 0L else (a / b).toLong()")
]
def run(cmd,timeout=90):
    p=subprocess.run(cmd,cwd=WORK,env=ENV,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,timeout=timeout)
    return p.returncode,p.stdout
def code(expr):
    return "fun calc(a: Int, b: Int): Long = "+expr+"\n"
def verify(expr,task,tag):
    source=WORK/"Candidate.kt"
    source.write_text(code(expr),encoding="utf-8")
    jar=WORK/"candidate.jar"
    jar.unlink(missing_ok=True)
    rc,log=run([KOTLINC,str(source),str(BASE/"Acceptance.kt"),"-include-runtime","-d",str(jar)])
    (OUT/(tag+"-compile.txt")).write_text(log,encoding="utf-8")
    if rc!=0: return False,"Compilation failed: "+log[-1000:],None
    rc,log=run(["java","-Xmx256m","-jar",str(jar),task],30)
    (OUT/(tag+"-tests.txt")).write_text(log,encoding="utf-8")
    m=re.search(r"CHECKS=(\d+) FAILURES=(\d+)",log)
    counts={"checks":int(m[1]),"failures":int(m[2])} if m else None
    return rc==0 and counts=={"checks":500,"failures":0},log[-1000:],counts
def validate(raw):
    s=raw.strip()
    if s.startswith("\x60\x60\x60"):
        m=re.fullmatch(r"\x60\x60\x60(?:kotlin)?\s*\n(.*?)\n\x60\x60\x60",s,re.S|re.I)
        if not m: raise ValueError("Invalid code fence")
        s=m[1].strip()
    if "\n" in s or len(s)>400 or not s: raise ValueError("Expected one short expression")
    if not re.fullmatch(r"[a-zA-Z0-9_().,+*/%<>=!&| \-]+",s): raise ValueError("Character outside allowed grammar")
    if any(x in s for x in ("//","/*","*/","..","++","--")): raise ValueError("Forbidden operator")
    allowed={"a","b","if","else","toLong","coerceAtLeast","coerceAtMost","coerceIn","maxOf","minOf","L","l"}
    for token in re.findall(r"[A-Za-z_][A-Za-z_0-9]*",s):
        if token not in allowed: raise ValueError("Identifier outside allowed grammar: "+token)
    return s
def ask(task,description,old,feedback,attempt):
    prompt=("Repair this Kotlin function. Return ONLY the replacement expression after '=' on one line. "
            "Do not return the function signature or explanations. Use only inputs a and b, integer literals, "
            "arithmetic, comparisons, if/else, minOf, maxOf, coerceAtLeast, coerceAtMost, and toLong(). "
            "Return a Long. Requirement: "+description+"\nCurrent function: "+code(old)+
            "\nPrevious compiler/test feedback: "+feedback[:1000])
    payload={"model":"local","messages":[{"role":"system","content":"You are a Kotlin developer. Output a single Kotlin expression."},{"role":"user","content":prompt}],"temperature":0.1 if attempt==1 else 0.3,"seed":2026+attempt,"max_tokens":160}
    request=urllib.request.Request("http://127.0.0.1:8080/v1/chat/completions",data=json.dumps(payload).encode(),headers={"Content-Type":"application/json"})
    start=time.monotonic()
    with urllib.request.urlopen(request,timeout=180) as f: answer=json.load(f)
    elapsed=round(time.monotonic()-start,3)
    (OUT/f"{task}-{attempt}-response.json").write_text(json.dumps(answer,ensure_ascii=False,indent=2),encoding="utf-8")
    return answer["choices"][0]["message"]["content"],elapsed,answer.get("usage")
results=[]
try:
    for task,desc,broken in TASKS:
        row={"task":task,"status":"FAIL","attempts":[]}
        results.append(row)
        (OUT/f"{task}-before.kt").write_text(code(broken))
        ok,feedback,baseline=verify(broken,task,task+"-baseline")
        row["baseline"]=baseline
        if ok or baseline is None or baseline["failures"]==0:
            row["reason"]="Independent baseline failed to demonstrate known defect"
            continue
        for i in range(1,4):
            item={"attempt":i}
            row["attempts"].append(item)
            try:
                raw,elapsed,usage=ask(task,desc,broken,feedback,i)
                item.update({"elapsed_seconds":elapsed,"usage":usage})
                expr=validate(raw)
                item["expression"]=expr
                ok,feedback,counts=verify(expr,task,f"{task}-{i}")
                item["test_counts"]=counts
                item["feedback"]=feedback
                if ok:
                    row["status"]="PASS"
                    row["accepted_attempt"]=i
                    (OUT/f"{task}-accepted.kt").write_text(code(expr))
                    patch="".join(difflib.unified_diff(code(broken).splitlines(True),code(expr).splitlines(True),fromfile="before/"+task+".kt",tofile="after/"+task+".kt"))
                    (OUT/f"{task}.patch").write_text(patch)
                    break
            except Exception as e:
                feedback=str(e)
                item["error"]=feedback
        if row["status"]!="PASS": row["reason"]="No independently verified repair in three attempts"
        print(json.dumps(row,ensure_ascii=False),flush=True)
finally:
    report={"experiment":"DALVETER AUTOPILOT 01","model":"Qwen2.5-Coder-1.5B-Instruct Q4_K_M","test_sha256":hashlib.sha256((BASE/"Acceptance.kt").read_bytes()).hexdigest(),"results":results,"accepted":sum(r["status"]=="PASS" for r in results),"scope":"Synthetic Kotlin functions only; no application files modified"}
    (OUT/"report.json").write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding="utf-8")
    print(json.dumps(report,ensure_ascii=False,indent=2),flush=True)
if len(results)!=3 or any(r["status"]!="PASS" for r in results): raise SystemExit(1)
