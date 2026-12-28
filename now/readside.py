# readside.py: when did each running agent last read a side file (patto, punti, primo, xonos, prova-vera)?
import json,glob,os,re,sys
root="@P@/subagents/workflows"
runs=dict((l.split(None,1)+["?"])[:2] for l in open("@S@/now/runs.txt") if l.strip()); runs={k:v.strip() for k,v in runs.items()}
names=["patto.md","punti.md","primo.txt","xonos.md","prova-vera.md","da-fare.md"]
for wf,short in runs.items():
    d=f"{root}/{wf}"
    started={};done=set()
    for line in open(f"{d}/journal.jsonl"):
        try: e=json.loads(line)
        except Exception: continue
        if e.get("type")=="started": started[e.get("agentId")]=1
        if e.get("type")=="result": done.add(e.get("agentId"))
    for a in started:
        if a in done: continue
        f=f"{d}/agent-{a}.jsonl"
        if not os.path.exists(f): continue
        last={}
        lab=""
        for line in open(f):
            try: e=json.loads(line)
            except Exception: continue
            t=e.get("timestamp","")[11:16]
            m=e.get("message",{})
            c=m.get("content") if isinstance(m,dict) else None
            if isinstance(c,list):
                for x in c:
                    if x.get("type")=="tool_use":
                        s=json.dumps(x.get("input",{}))
                        for n in names:
                            if n in s: last[n]=t
        print(short,a[:12],{k:v for k,v in last.items()})
