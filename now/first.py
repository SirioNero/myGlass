"""first.py [minutes]: waits until one more agent of the running teams has given its result, or a new one has begun, and says which."""
import json, os, sys, time, subprocess
base="@P@/subagents/workflows/"
runs=[l.split()[0] for l in open("@S@/now/runs.txt") if l.strip()]
def now():
    names={}; done=set()
    for w in runs:
        p=base+w+"/journal.jsonl"
        if not os.path.exists(p): continue
        for l in open(p):
            d=json.loads(l)
            if d.get("type")=="started": names[d["agentId"]]=d.get("label")
            if d.get("type")=="result": done.add(d["agentId"])
    return names, done
n0,d0=now(); end=time.time()+60*float(sys.argv[1] if len(sys.argv)>1 else 110)
while time.time()<end:
    n,d=now()
    if d-d0:
        time.sleep(20); n,d=now()
        print("DONE:", "; ".join(n[a] for a in d-d0)); print("begun:", "; ".join(n[a] for a in n if a not in n0)); break
    time.sleep(15)
else: print("TIME IS OVER: nobody has finished")
subprocess.run(["date","-u"])
