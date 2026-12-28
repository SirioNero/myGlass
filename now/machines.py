"""machines.py: who holds the machines of GitHub now, and who waits, oldest first."""
import json, subprocess
from concurrent.futures import ThreadPoolExecutor
def api(p): return json.loads(subprocess.run(["gh","api",p],capture_output=True,text=True,timeout=40).stdout)
runs=[r for r in api("repos/SirioNero/myGlass/actions/runs?per_page=100")["workflow_runs"] if r["status"]!="completed"]
def jobs(r): return r, api(f"repos/SirioNero/myGlass/actions/runs/{r['id']}/jobs?per_page=100")["jobs"]
with ThreadPoolExecutor(8) as p: got=list(p.map(jobs, runs))
now=[(j["started_at"][11:16],r["head_branch"],r["name"],j["name"]) for r,js in got for j in js if j["status"]=="in_progress"]
wait=[(j["created_at"][11:16],r["head_branch"],r["name"],j["name"]) for r,js in got for j in js if j["status"]=="queued"]
print(f"== {len(now)} at work"); [print("  ",*x) for x in sorted(now)]
print(f"== {len(wait)} waiting")
by={}
for t,b,n,j in sorted(wait): by.setdefault((b,n),[t,[]])[1].append(j)
for (b,n),(t,js) in by.items(): print("  ",t,b,n,len(js),":"," ".join(js)[:110])
print("== whole runs that wait their turn:", ", ".join(f"{r['head_branch']} ({r['name']})" for r,js in got if r["status"]=="pending"))
