"""watch.py run… [--known name,name]: waits until every run is over, or until a job fails that is not among the known ones; says how it went."""
import json, subprocess, sys, time
args=sys.argv[1:]; known=set()
if "--known" in args:
    at=args.index("--known"); known=set(args[at+1].split(",")); args=args[:at]
def api(path):
    for _ in range(4):
        r=subprocess.run(["gh","api",path],capture_output=True,text=True,timeout=60)
        if r.returncode==0: return json.loads(r.stdout)
        time.sleep(15)
    return None
end=time.time()+110*60
while time.time()<end:
    over, failed, lines = True, [], []
    for run in args:
        r=api(f"repos/SirioNero/myGlass/actions/runs/{run}")
        js=api(f"repos/SirioNero/myGlass/actions/runs/{run}/jobs?per_page=100")
        if not r or not js: over=False; continue
        jobs=js["jobs"]; done=[j for j in jobs if j["status"]=="completed"]
        bad=[j["name"] for j in done if j["conclusion"] not in ("success","skipped")]
        failed+=[f"{r['head_branch']}:{n}" for n in bad if f"{r['head_branch']}:{n}" not in known]
        lines.append(f"{run} {r['head_branch']}: {r['status']} {r['conclusion'] or ''} {len(done)}/{len(jobs)} jobs over; red: {', '.join(bad) or 'none'}")
        over&=r["status"]=="completed"
    if over or failed:
        print("ALL OVER" if over else "A JOB IS RED"); print("\n".join(lines)); break
    time.sleep(60)
else: print("TIME IS OVER"); print("\n".join(lines))
subprocess.run(["date","-u"])
