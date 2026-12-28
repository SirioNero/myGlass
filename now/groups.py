import json,subprocess,sys
for run in sys.argv[1:]:
    r=json.loads(subprocess.run(["gh","api",f"repos/SirioNero/myGlass/actions/runs/{run}"],capture_output=True,text=True).stdout)
    js=json.loads(subprocess.run(["gh","api",f"repos/SirioNero/myGlass/actions/runs/{run}/jobs?per_page=100"],capture_output=True,text=True).stdout)["jobs"]
    ok=[j["name"] for j in js if j["conclusion"]=="success"]; bad=[j["name"] for j in js if j["conclusion"] not in ("success","skipped",None)]
    now=[j["name"] for j in js if j["status"]=="in_progress"]; wait=[j["name"] for j in js if j["status"]=="queued"]
    print(f"{run} {r['head_branch']} {r['status']} {r['conclusion'] or ''}\n  green {len(ok)}: {' '.join(ok)}\n  RED {len(bad)}: {' '.join(bad)}\n  now {len(now)}: {' '.join(now)}\n  waiting {len(wait)}")
