# last_words.py <workflow> "<label>" [how many] — the last things an agent did, with what it runs in the background.
import json,glob,sys
B="@P@/subagents/workflows/"
run,label,n=sys.argv[1],sys.argv[2],int(sys.argv[3]) if len(sys.argv)>3 else 12
for f in glob.glob(B+run+"/agent-*.meta.json"):
    if json.load(open(f)).get("description")!=label: continue
    out=[]
    for l in open(f.replace(".meta.json",".jsonl"),encoding="utf-8"):
        try: e=json.loads(l)
        except: continue
        x=e.get("message",{}); at=e.get("timestamp","")[11:16]
        c=x.get("content",[])
        if isinstance(c,str): out.append((at,"USER "+c[:400])); continue
        for p in c:
            if not isinstance(p,dict): continue
            if p.get("type")=="text" and p["text"].strip(): out.append((at,"SAYS "+p["text"].strip()[:600]))
            elif p.get("type")=="tool_use": out.append((at,"DOES "+json.dumps(p["input"],ensure_ascii=False)[:420]))
            elif p.get("type")=="tool_result":
                r=p.get("content"); r=r if isinstance(r,str) else " ".join(q.get("text","") for q in r if isinstance(q,dict))
                out.append((at,"  -> "+r.strip()[-300:].replace("\n"," | ")))
    print("=====",label)
    for a,b in out[-n:]: print(a,b)
