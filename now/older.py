"""older.py [--stop]: the Builds of a branch that has already a newer one waiting or at work; with --stop they give it their place.
Never those of main, of a release, or of the candidate."""
import json, subprocess, sys
def api(*a): return subprocess.run(["gh","api",*a],capture_output=True,text=True,timeout=40).stdout
runs=[r for r in json.loads(api("repos/SirioNero/myGlass/actions/runs?per_page=100"))["workflow_runs"] if r["name"]=="Build" and r["status"]!="completed" and r["event"]=="push"]
by={}
for r in runs: by.setdefault(r["head_branch"],[]).append(r)
for b,rs in by.items():
    if b=="main" or b.startswith(("release/","try/v0.7.0")): continue
    rs.sort(key=lambda r:r["created_at"],reverse=True)
    for r in rs[1:]:
        print(b, r["id"], r["head_sha"][:8], r["status"], r["created_at"][11:16], "->", rs[0]["head_sha"][:8])
        if "--stop" in sys.argv: api("-X","POST",f"repos/SirioNero/myGlass/actions/runs/{r['id']}/cancel")
# And of two branches at the same commit, one Build is enough: that of the union, or of the branch that has the shorter name.
same={}
for r in runs: same.setdefault(r["head_sha"],[]).append(r)
for sha,rs in same.items():
    rs=[r for r in rs if r["head_branch"]!="main" and not r["head_branch"].startswith("release/")] if len(rs)>1 else []
    rs.sort(key=lambda r:(not r["head_branch"].endswith("-next"), len(r["head_branch"])))
    for r in rs[1:]:
        print("double:", r["head_branch"], r["id"], sha[:8], "->", rs[0]["head_branch"])
        if "--stop" in sys.argv: api("-X","POST",f"repos/SirioNero/myGlass/actions/runs/{r['id']}/cancel")
