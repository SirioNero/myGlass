# publish-wait.py [minutes]: ends when the user publishes something: a new Release run of a tag of myGlass, a new commit on Xonos's main, or a
# new Release of myCar or Plancia. Says what.
import json, subprocess, sys, time
end = time.time() + 60 * float(sys.argv[1] if len(sys.argv) > 1 else 110)
def get(path, jq):
    out = subprocess.run(["gh", "api", path, "--jq", jq], capture_output=True, text=True)
    return out.stdout.strip() if out.returncode == 0 else None
ASK = {
    "myGlass, tag v0.9.0": ("repos/SirioNero/myGlass/git/matching-refs/tags/v0.9", ".[].ref"),
    "Xonos, main": ("repos/SirioNero/MusicAssistantServer-on_Android/branches/main", ".commit.sha[:8]"),
    "myCar, newest Release": ("repos/SirioNero/MyCar/releases?per_page=1", ".[0].tag_name"),
    "Plancia, newest Release": ("repos/SirioNero/Plancia/releases?per_page=1", ".[0].tag_name"),
}
was = {}
while time.time() < end:
    for name, (path, jq) in ASK.items():
        now = get(path, jq)
        if now is None: continue
        if name in was and was[name] != now:
            print(time.strftime("%H:%M", time.gmtime()), name, ":", was[name] or "nothing", "->", now); sys.exit(0)
        was.setdefault(name, now)
    time.sleep(20)
print("TIME IS OVER:", was)
