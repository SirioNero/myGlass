"""install.py <scratchpad> <trailer.txt> [session folder]: puts the helpers in the scratchpad, with its path, the last lines of the commits of
this session (the file: Co-Authored-By and Claude-Session) and the folder where Claude Code keeps what the agents say."""
import glob, os, shutil, sys
here = os.path.dirname(os.path.abspath(__file__)); S = os.path.abspath(sys.argv[1]); trailer = open(sys.argv[2], encoding="utf-8").read().strip()
if len(sys.argv) > 3: P = sys.argv[3]
else:
    known = sorted((d for d in glob.glob("/root/.claude/projects/-home-user-myGlass/*") if os.path.isdir(d)), key=os.path.getmtime)
    P = known[-1] if known else "/root/.claude/projects/-home-user-myGlass/SESSION"
for top in ("now", "launch", "msg", "edit-mine"):
    for d, _, files in os.walk(os.path.join(here, top)):
        to = os.path.join(S, os.path.relpath(d, here)); os.makedirs(to, exist_ok=True)
        for f in files:
            src, dst = os.path.join(d, f), os.path.join(to, f)
            t = open(src, encoding="utf-8").read().replace("@S@", S).replace("@P@", P).replace("@TRAILER@", trailer)
            open(dst, "w", encoding="utf-8").write(t); shutil.copymode(src, dst)
os.makedirs(os.path.join(S, "msg"), exist_ok=True); open(os.path.join(S, "msg", "trailer.txt"), "w").write(trailer + "\n")
for d in ("now/logs", "now/whole", "now/saved", "now/bench-f/trees"): os.makedirs(os.path.join(S, d), exist_ok=True)
runs = os.path.join(S, "now", "runs.txt")
if not os.path.exists(runs): open(runs, "w").close()
print("in", S, "| agents in", P)
