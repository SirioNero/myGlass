"""whole09.py <run> [known group,…]: every group of a whole run that is over: its red and unseen checks, from the log of its machine."""
import json, re, subprocess, sys, os
run=sys.argv[1]; out=f"@S@/now/red09/{run}"; os.makedirs(out, exist_ok=True)
jobs=[]
for page in (1,2):
    got=json.loads(subprocess.run(["gh","api",f"repos/SirioNero/myGlass/actions/runs/{run}/jobs?per_page=100&page={page}"],capture_output=True,text=True).stdout or '{"jobs":[]}')["jobs"]
    jobs+=got
    if len(got)<100: break
over=[j for j in jobs if j["status"]=="completed"]; work=[j["name"] for j in jobs if j["status"]=="in_progress"]
print(f"{run}: {len(over)}/{len(jobs)} over; at work {len(work)}; red: {[j['name'] for j in over if j['conclusion']=='failure']}")
ok=bad=0; secs=[]
for j in over:
    if j["name"] in ("build","publish","groups"): continue
    p=f"{out}/{j['name']}.log"
    if not os.path.exists(p) or os.path.getsize(p)<2000:
        r=subprocess.run(["gh","api",f"repos/SirioNero/myGlass/actions/jobs/{j['id']}/logs"],capture_output=True)
        open(p,"wb").write(r.stdout)
    t=open(p,encoding="utf-8",errors="replace").read()
    for l in t.splitlines():
        m=re.search(r"\[\s*(\d+) s\] (ok|FAIL|not seen)\s+(\S+?): (.*)",l)
        if not m: continue
        if m[2]=="ok": ok+=1
        else: bad+=1; print(f"  {j['name']}: {m[2]} {m[3]} at {m[1]} s: …{m[4][-420:]}")
        last=int(m[1])
    secs.append((last if 'last' in dir() else 0,j["name"]))
print(f"{ok} ok, {bad} not; the slowest: {sorted(secs)[-6:]}")
