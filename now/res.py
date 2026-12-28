"""res.py <workflow run> [words of the label] [max length]: what the agents that have finished gave back."""
import json, sys
base="@P@/subagents/workflows/"
run=sys.argv[1]; words=sys.argv[2] if len(sys.argv)>2 else ""; most=int(sys.argv[3]) if len(sys.argv)>3 else 20000
names={}
for l in open(base+run+"/journal.jsonl"):
    d=json.loads(l)
    if d.get("type")=="started": names[d["agentId"]]=d.get("label")
    if d.get("type")=="result":
        n=names.get(d.get("agentId")) or "?"
        if words and words not in n: continue
        r=d.get("result")
        print("=====",n)
        print((r if isinstance(r,str) else json.dumps(r,ensure_ascii=False,indent=1))[:most])
