"""pics.py <branch without ci/preview-> <outdir> <regex of names>: downloads the pictures of a branch of results whose name matches."""
import json,subprocess,base64,os,re,sys
from urllib.parse import quote
from concurrent.futures import ThreadPoolExecutor
R="repos/SirioNero/myGlass"
def api(p): return subprocess.run(["gh","api",p],capture_output=True,timeout=120).stdout
b="ci/preview-"+sys.argv[1]; out=sys.argv[2]; rx=re.compile(sys.argv[3])
os.makedirs(out,exist_ok=True)
t=json.loads(api(f"{R}/git/trees/{quote(b,safe='')}?recursive=1"))["tree"]
want=[x for x in t if x["path"].endswith(".png") and rx.search(x["path"])]
def one(x):
    f=os.path.join(out,x["path"].replace("/","_"))
    open(f,"wb").write(base64.b64decode(json.loads(api(f"{R}/git/blobs/{x['sha']}"))["content"])); return f
with ThreadPoolExecutor(6) as ex:
    for f in ex.map(one,want): print(f)
