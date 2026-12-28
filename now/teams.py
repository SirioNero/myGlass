"""teams.py: every agent of the running teams, whether it is done, when it last did something, and the last thing it said."""
import json, os, time, datetime
base="@P@/subagents/workflows/"
runs=dict((l.split(None,1)+["?"])[:2] for l in open("@S@/now/runs.txt") if l.strip()); runs={k:v.strip() for k,v in runs.items()}
import sys
for x in sys.argv[1:]:
    k,_,v=x.partition("="); runs[k]=v or k
for w,name in runs.items():
    d=base+w
    if not os.path.exists(d+"/journal.jsonl"): print("no",w); continue
    names={}; done={}
    for l in open(d+"/journal.jsonl"):
        j=json.loads(l)
        if j.get("type")=="started": names[j["agentId"]]=j.get("label")
        if j.get("type")=="result": done[j["agentId"]]=j
    for a,l in names.items():
        p=f"{d}/agent-{a}.jsonl"
        if not os.path.exists(p): print(name,l,"no transcript"); continue
        last=datetime.datetime.fromtimestamp(os.path.getmtime(p),datetime.timezone.utc).strftime("%H:%M")
        if a in done: print(f"{name:14} {l:40} DONE  {last}"); continue
        said=""; n=0
        for line in open(p):
            try: j=json.loads(line)
            except Exception: continue
            m=j.get("message") or {}
            if m.get("role")=="assistant" and isinstance(m.get("content"),list):
                n+=1
                for c in m["content"]:
                    if c.get("type")=="text" and c["text"].strip(): said=c["text"].strip().replace("\n"," ")
        print(f"{name:14} {l:40} works {last} ({n}) {said[:260]}")
