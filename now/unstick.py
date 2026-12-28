"""unstick.py [minutes]: a new Preview of a branch waits "pending" until the publish of the one it replaced has had a machine. Every minute:
the older run of the same branch that a newer pending one has already cancelled is ended at once. Only Preview runs of this repository."""
import json, subprocess, sys, time
def api(path, *more):
    r=subprocess.run(["gh","api",*more,path],capture_output=True,text=True,timeout=60)
    return json.loads(r.stdout) if r.returncode==0 and r.stdout.strip() else ({} if r.returncode==0 else None)
end=time.time()+60*float(sys.argv[1] if len(sys.argv)>1 else 115)
while time.time()<end:
    for status in ("pending",):
        got=api(f"repos/SirioNero/myGlass/actions/workflows/preview.yml/runs?status={status}&per_page=30") or {}
        for new in got.get("workflow_runs",[]):
            same=api(f"repos/SirioNero/myGlass/actions/workflows/preview.yml/runs?branch={new['head_branch']}&per_page=6") or {}
            for old in same.get("workflow_runs",[]):
                if old["id"]<new["id"] and old["status"] in ("queued","in_progress") and old["head_branch"]==new["head_branch"]:
                    jobs=(api(f"repos/SirioNero/myGlass/actions/runs/{old['id']}/jobs?per_page=100") or {}).get("jobs",[])
                    left=[j["name"] for j in jobs if j["status"]!="completed"]
                    hurt=[j["name"] for j in jobs if j["conclusion"]=="cancelled"]
                    # Only one that was cancelled already: what is left of it is its publish.
                    if hurt and left in (["publish"],[]):
                        r=subprocess.run(["gh","api","-X","POST",f"repos/SirioNero/myGlass/actions/runs/{old['id']}/force-cancel"],capture_output=True,text=True)
                        print(time.strftime("%H:%M:%S",time.gmtime()),"ended",old["id"],old["head_branch"],"for",new["id"],"" if r.returncode==0 else r.stderr[:120],flush=True)
    time.sleep(45)
