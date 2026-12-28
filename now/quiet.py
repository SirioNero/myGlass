"""quiet.py <branch> <most waiting> [key=value for the Preview…]: waits until no more than so many jobs wait for a machine, then gives
<branch> the commit that the union has at that moment, and dispatches a Preview of it; the Build of the twin is stopped, the union has its own."""
import json, subprocess, sys, time
from concurrent.futures import ThreadPoolExecutor
S="@S@"; REPO="repos/SirioNero/myGlass/actions"
branch, most, inputs = sys.argv[1], int(sys.argv[2]), sys.argv[3:]
def sh(*a): return subprocess.run(a,capture_output=True,text=True,timeout=120)
def api(p): return json.loads(sh("gh","api",p).stdout)
def waiting():
    runs=[r for r in api(f"{REPO}/runs?per_page=100")["workflow_runs"] if r["status"]!="completed"]
    with ThreadPoolExecutor(8) as p: got=list(p.map(lambda r: api(f"{REPO}/runs/{r['id']}/jobs?per_page=100")["jobs"], runs))
    return sum(j["status"]=="queued" for js in got for j in js)
end=time.time()+115*60; many=None
while time.time()<end:
    try: many=waiting()
    except Exception as e: many=None
    if many is not None and many<=most: break
    time.sleep(60)
else: print("TIME IS OVER, still waiting:", many); sys.exit()
head=sh("git","-C",f"{S}/now/eight","rev-parse","HEAD").stdout.strip()
r=sh("git","-C",f"{S}/now/eight","push","-f","origin",f"{head}:refs/heads/{branch}"); print("push", r.returncode, r.stderr.strip()[-200:])
time.sleep(5)
args=["gh","api","-X","POST",f"{REPO}/workflows/preview.yml/dispatches","-f",f"ref={branch}"]
for i in inputs: args+=["-f",f"inputs[{i.split('=')[0]}]={i.split('=',1)[1]}"]
r=sh(*args); print("dispatch", r.returncode, r.stderr[-200:])
time.sleep(25)
for run in api(f"{REPO}/runs?branch={branch}&per_page=6")["workflow_runs"]:
    if run["status"]!="completed": print(run["id"], run["name"], run["head_sha"][:8], run["status"])
    if run["name"]=="Build" and run["status"]!="completed": sh("gh","api","-X","POST",f"{REPO}/runs/{run['id']}/cancel")
print(many,"were waiting"); subprocess.run(["date","-u"])
