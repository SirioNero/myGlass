# passes.py <repo> <run> [<repo> <run>...]: tells each step of the runs that publish, until all of them end.
import json, subprocess, sys, time
pairs = list(zip(sys.argv[1::2], sys.argv[2::2]))
seen = {}
def get(path):
    out = subprocess.run(["gh", "api", path], capture_output=True, text=True)
    try: return json.loads(out.stdout)
    except ValueError: return {}
over = set()
while len(over) < len(pairs):
    for repo, run in pairs:
        if run in over: continue
        for job in get(f"repos/SirioNero/{repo}/actions/runs/{run}/jobs").get("jobs", []):
            now = (job["status"], job["conclusion"])
            if seen.get((run, job["name"])) != now:
                seen[(run, job["name"])] = now
                print(time.strftime("%H:%M:%S", time.gmtime()), repo, run, job["name"], *now, flush=True)
        r = get(f"repos/SirioNero/{repo}/actions/runs/{run}")
        if r.get("status") == "completed":
            print(time.strftime("%H:%M:%S", time.gmtime()), repo, run, "OVER", r.get("conclusion"), flush=True)
            over.add(run)
    if len(over) < len(pairs): time.sleep(8)
