"""settle.py <file> <index of the conflict, from 0> ours|theirs|both|both-reversed|text:<file with the text>  — settles one conflict of a file, and leaves the others."""
import sys,re
p,i,how=sys.argv[1],int(sys.argv[2]),sys.argv[3]
t=open(p,encoding="utf-8").read()
pat=re.compile(r"<<<<<<< [^\n]*\n(.*?)(?:\|\|\|\|\|\|\| [^\n]*\n.*?)?=======\n(.*?)>>>>>>> [^\n]*\n",re.S)
found=list(pat.finditer(t))
m=found[i]; a,b=m.group(1),m.group(2)
new={"ours":a,"theirs":b,"both":a+b,"both-reversed":b+a}.get(how)
if new is None: new=open(how[5:],encoding="utf-8").read()
t=t[:m.start()]+new+t[m.end():]
open(p,"w",encoding="utf-8").write(t); print(p,"left:",len(found)-1)
