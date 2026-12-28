"""names.py <worktree> [--write]: the description of `only` in preview.yml, and how many groups prove.md says, as the scripts have them."""
import re,sys,ast
W=sys.argv[1].rstrip("/")+"/"
src=open(W+".github/preview-release.py").read(); tree=ast.parse(src)
groups=[]; by=[]
for node in tree.body:
    if isinstance(node,ast.Assign) and getattr(node.targets[0],"id","")=="STEPS":
        for el in node.value.elts:
            if isinstance(el,ast.Call) and getattr(el.func,"id","")=="group": groups.append(el.args[0].value)
    if isinstance(node,ast.Assign) and getattr(node.targets[0],"id","")=="BY_NAME":
        by=[e.value for e in ast.walk(node.value) if isinstance(e,ast.Constant)]
    if isinstance(node,ast.AugAssign) and getattr(node.target,"id","")=="BY_NAME":
        by+=[e.value for e in ast.walk(node.value) if isinstance(e,ast.Constant)]
debug=re.search(r'^groups="([^"]*)"',open(W+".github/preview.sh").read(),re.M)[1]
usual=[g for g in groups if g not in by]; named=[g for g in groups if g in by]
print(len(usual),"groups, and",len(named),"by name"); 
if set(by)-set(groups): print("by name and nowhere:",set(by)-set(groups))
new=f'release: only these groups of checks, with spaces between ({" ".join(usual)}; and {" ".join(named)}, which run only when they are named here). debug: only the pictures of these ({debug})'
p=W+".github/workflows/preview.yml"; t=open(p).read()
old=re.search(r'description: "(release: only these groups of checks[^"]*)"',t)[1]
a=set(re.findall(r"[a-z-]+",old)); b=set(re.findall(r"[a-z-]+",new)); print("were missing:",sorted(b-a),"; were too many:",sorted(a-b))
if "--write" in sys.argv: open(p,"w").write(t.replace(old,new))
