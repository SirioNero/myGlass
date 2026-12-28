"""touched.py <commit of the run> <commit now> [worktree]: which groups of the release have to be run again, and why.
Looks at the functions of preview-release.py that changed (and at who calls them), and lists the app's files that changed."""
import ast, re, subprocess, sys
old, new = sys.argv[1:3]
tree = sys.argv[3] if len(sys.argv) > 3 else "@S@/now/eight"
def git(*a): return subprocess.run(["git","-C",tree,*a],capture_output=True,text=True,check=True).stdout
P=".github/preview-release.py"
def parts(c):
    src=git("show",f"{c}:{P}"); mod=ast.parse(src); lines=src.splitlines()
    fn,rest={},[]
    for n in mod.body:
        text="\n".join(lines[(min([d.lineno for d in getattr(n,"decorator_list",[])]+[n.lineno]))-1:n.end_lineno])
        if isinstance(n,(ast.FunctionDef,ast.ClassDef)): fn[n.name]=(ast.dump(n),n)
        else: rest.append((ast.dump(n),n,text))
    return fn,rest,src
a,ra,sa=parts(old); b,rb,sb=parts(new)
def nodoc(d): return d
changed={k for k in b if k not in a or a[k][0]!=b[k][0]}
# Only the words of the docstring?
def body(n):
    c=ast.parse(ast.unparse(n)).body[0]
    if c.body and isinstance(c.body[0],ast.Expr) and isinstance(getattr(c.body[0],"value",None),ast.Constant): c.body=c.body[1:] or [ast.Pass()]
    return ast.dump(c)
words={k for k in changed if k in a and body(a[k][1])==body(b[k][1])}
changed-=words
olds={d for d,_,_ in ra}
globs=[t.split("\n")[0][:110] for d,_,t in rb if d not in olds]
print("functions changed:", ", ".join(sorted(changed)) or "none"); print("only their words:", ", ".join(sorted(words)) or "none")
print("at the top level:"); [print("   ",g) for g in globs]
# Who calls them.
calls={k:{x.id for x in ast.walk(n) if isinstance(x,ast.Name)} for k,(_,n) in b.items()}
reach=set(changed); grew=True
while grew:
    grew=False
    for k,c in calls.items():
        if k not in reach and c & reach: reach.add(k); grew=True
print("reached:", len(reach), "of", len(b))
m=re.search(r"^GROUPS\s*=.*?^}",sb,re.S|re.M)
print("files of the app:"); print(git("diff","--stat",old,new,"--","app/src/main","app/build.gradle.kts"))
sys.modules["reach"]=reach
open("@S@/now/reached.txt","w").write("\n".join(sorted(reach)))
