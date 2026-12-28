# How many machines work now, in every repository of the account, and since when the oldest job waits.
import json,subprocess,collections,concurrent.futures as cf
R=["myGlass","MyCar","MusicAssistantServer-on_Android","Home-Assistant-on-Gearslip"]
def api(p):
    r=subprocess.run(["gh","api",p],capture_output=True,text=True)
    try: return json.loads(r.stdout)
    except Exception: return {}
runs=[]
for r in R:
    for st in ("in_progress","queued","pending","waiting"):
        for page in (1,2):
            d=api(f"repos/SirioNero/{r}/actions/runs?status={st}&per_page=100&page={page}").get("workflow_runs",[])
            runs+= [(r,x) for x in d]
            if len(d)<100: break
seen={}
for r,x in runs: seen[x["id"]]=(r,x)
def jobs(i):
    r,x=seen[i]; out=[]
    for page in (1,2,3):
        d=api(f"repos/SirioNero/{r}/actions/runs/{i}/jobs?per_page=100&page={page}").get("jobs",[])
        out+=d
        if len(d)<100: break
    return i,out
work=[];wait=[]
with cf.ThreadPoolExecutor(8) as ex:
    for i,js in ex.map(jobs,list(seen)):
        r,x=seen[i]
        for j in js:
            if j["status"]=="in_progress": work.append((r,x["head_branch"],x["name"],j["name"],j["started_at"][11:16]))
            elif j["status"]=="queued": wait.append((j["created_at"][11:16],r,x["head_branch"],x["name"],j["name"]))
print("at work",len(work),dict(collections.Counter(w[0] for w in work)))
for w in sorted(work,key=lambda w:w[4]): print("  ",*w)
print("waiting",len(wait))
c=collections.Counter((w[1],w[2],w[3]) for w in wait)
first={}
for w in sorted(wait): first.setdefault((w[1],w[2],w[3]),w[0])
for k,n in sorted(c.items(),key=lambda k:first[k[0]]): print("  ",first[k],n,*k)
