"""The reader of myCar's door against the services' real search pages in other languages than English, in the runner's
Chrome with a computer's user agent and no account: what the reader of this branch reads there and what the reader as
it went out before (myCar 0.8.5-alpha) reads of the same page, how the page writes its links, and what in it looks like
a check that a person is there. Spotify's page is asked as the door asks it: its wordless search page, then the words
by its own router. The words are the test's own.

    python3 -I languages.py <read.js> <read.js as it was>
"""
import base64, json, os, re, socket, struct, subprocess, sys, time, urllib.parse, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
_pages = open(os.path.join(HERE, "pages.py"), encoding="utf-8").read()
exec(_pages[_pages.index("class Tab:"):_pages.index("LOOK = r")])  # the one Tab, from pages.py

WORDS = "bohemian rhapsody"
# What Android gives a web page of an app in that language: the language, then the phone's own.
LANGUAGES = {"en-US": "en-US,en", "it-IT": "it-IT,it,en-US,en", "it": "it,en-US,en", "de-DE": "de-DE,de,en-US,en", "it-XP": "it-XP,it,en-US,en"}
OTHERS = {
    "youtube-music": "https://music.youtube.com/search?q={q}",
    "soundcloud": "https://soundcloud.com/search/sounds?q={q}",
    "cinema:youtube.com": "https://www.youtube.com/results?search_query={q}",
}
CHECKS = r"""
(function () {
  var out = [];
  document.querySelectorAll('iframe[src*="captcha" i], iframe[title*="captcha" i], #challenge-form, #captcha-form, [class*="g-recaptcha"]').forEach(function (el) {
    var b = el.getBoundingClientRect(), s = getComputedStyle(el), src = el.getAttribute('src') || '';
    out.push(el.tagName.toLowerCase() + (typeof el.className === 'string' && el.className ? '.' + el.className.split(' ')[0] : '') +
      (src ? ' ' + src.split('?')[0].split('/').slice(-3).join('/') + (/size=invisible/.test(src) ? ' (size=invisible)' : '') : '') +
      (el.title ? ' "' + el.title.slice(0, 40) + '"' : '') + ' · ' + Math.round(b.width) + 'x' + Math.round(b.height) + ' at ' + Math.round(b.left) + ',' + Math.round(b.top) +
      ' · visibility ' + s.visibility + ', display ' + s.display + ' · ' + (el.closest('.grecaptcha-badge') ? 'in the badge' : 'not in the badge'));
  });
  return out.join('\n') || 'nothing that looks like a check';
})()
"""
LINKS = r"""
(function () {
  var rows = document.querySelectorAll('[data-testid="tracklist-row"]'), how = {};
  rows.forEach(function (r) { r.querySelectorAll('a[href]').forEach(function (a) {
    var h = a.getAttribute('href').replace(/[A-Za-z0-9]{22}.*$/, '…');
    how[h] = (how[h] || 0) + 1;
  }); });
  return rows.length + ' rows in the page; their links: ' + (Object.keys(how).map(function (k) { return k + ' x' + how[k]; }).join(', ') || 'none');
})()
"""


def said(tab, reader, name):
    """What a reader says of the page now: its state, and its rows."""
    value = tab.js(reader + f"\n__door({json.dumps(name)}, 10)") or "none"
    records = value.split("\x1e")
    return records[0], [(r.split("\x1f") + [""] * 5)[:5] for r in records[1:]]


def wait_rows(tab, reader, name, seconds):
    """The rows once they are ten or have stopped coming, and when the first came."""
    started, first, last, same, rows, state = time.time(), None, -1, 0, [], "none"
    while time.time() - started < seconds:
        time.sleep(0.3)
        state, rows = said(tab, reader, name)
        if rows and first is None:
            first = time.time() - started
        same = same + 1 if len(rows) == last else 0
        last = len(rows)
        if len(rows) >= 10 or (rows and same >= 5):
            break
    return state, rows, first


def loaded(tab, seconds=20):
    started = time.time()
    while time.time() - started < seconds:
        time.sleep(0.3)
        if tab.js("document.readyState") == "complete":
            break
    time.sleep(2.5)


def line(rows):
    if not rows:
        return "nothing"
    title, by, length, art, href = rows[0]
    return f"{len(rows)} rows, the first {title[:40]!r} · {by[:30]!r} · {length} · {href[:64]}"


now, before = open(sys.argv[1], encoding="utf-8").read(), open(sys.argv[2], encoding="utf-8").read()
chrome = "google-chrome"
number = re.search(r"[\d.]+", subprocess.run([chrome, "--version"], capture_output=True, text=True).stdout).group()
UA = f"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{number} Safari/537.36"
print("Chrome", number)
bad = 0
for at, (language, accepts) in enumerate(LANGUAGES.items()):
    port = 9340 + at
    proc = subprocess.Popen([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", f"--remote-debugging-port={port}", "--window-size=1280,1800",
                             f"--user-agent={UA}", f"--lang={language}", f"--accept-lang={accepts}", f"--user-data-dir=/tmp/door-chrome-{language}", "about:blank"],
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        for _ in range(50):
            try:
                urllib.request.urlopen(f"http://127.0.0.1:{port}/json/version", timeout=1)
                break
            except OSError:
                time.sleep(0.2)
        info = json.load(urllib.request.urlopen(urllib.request.Request(f"http://127.0.0.1:{port}/json/new?about:blank", method="PUT"), timeout=5))
        tab = Tab(info["webSocketDebuggerUrl"])
        tab.send("Emulation.setUserAgentOverride", userAgent=UA, acceptLanguage=accepts)
        print(f"\n=== {language}", flush=True)

        # Spotify, as the door asks it.
        tab.send("Page.navigate", url="https://open.spotify.com/search")
        loaded(tab)
        languages = tab.js("navigator.languages.join(',')")
        print(f"  the page says its languages are {languages}; Spotify's search page is at {tab.js('location.pathname')}, <html lang={tab.js('document.documentElement.lang')!r}>")
        print(f"  with no words yet, the reader before says {said(tab, before, 'spotify')[0]!r}, this one {said(tab, now, 'spotify')[0]!r}; what looks like a check there:")
        print("    " + (tab.js(CHECKS) or "?").replace("\n", "\n    "))
        tab.js("history.pushState(null,'','/search/' + encodeURIComponent(%s) + '/tracks');window.dispatchEvent(new PopStateEvent('popstate',{state:null}));" % json.dumps(WORDS))
        state, rows, first = wait_rows(tab, now, "spotify", 12)
        way = "by the page's own router"
        if not rows and (tab.js(LINKS) or "0 rows").startswith("0 rows"):
            # As the door does when the router doesn't take the words: the address with the words in it.
            tab.send("Page.navigate", url="https://open.spotify.com/search/" + urllib.parse.quote(WORDS) + "/tracks")
            state, rows, first = wait_rows(tab, now, "spotify", 12)
            way = "at the results' own address (its router didn't take the words)"
        old_state, old_rows = said(tab, before, "spotify")
        print(f"  the words {way}, now at {tab.js('location.pathname')[:60]}: {tab.js(LINKS)}")
        print(f"  this reader: {state}, {line(rows)}" + (f", the first after {first:.1f} s" if first else ""))
        print(f"  the reader before, of the same page: {old_state}, {line(old_rows)}")
        sung = sum(1 for r in rows if r[1])
        if len(rows) >= 5 and sung == len(rows):
            print(f"  OK    Spotify in {language}: {len(rows)} songs, each with who sings it")
        else:
            bad += 1
            print(f"  FAIL  Spotify in {language}: {len(rows)} songs, {sung} with who sings them")

        for name, where in OTHERS.items():
            tab.send("Page.navigate", url=where.replace("{q}", urllib.parse.quote(WORDS)))
            state, rows, first = wait_rows(tab, now, name, 12)
            old_state, old_rows = said(tab, before, name)
            print(f"  {name}: this reader {state}, {line(rows)}; the reader before {old_state}, {len(old_rows)} rows; at {tab.js('location.host + location.pathname')[:60]}")
            if not rows:
                print("    what looks like a check there: " + (tab.js(CHECKS) or "?").replace("\n", "\n    "))
        urllib.request.urlopen(f"http://127.0.0.1:{port}/json/close/{info['id']}", timeout=5).read()
    except Exception as e:  # one language that fails says so, and the others go on
        bad += 1
        print(f"  !! {type(e).__name__}: {e}", flush=True)
    finally:
        proc.terminate()
print(f"\nSpotify's songs were not read in {bad} of {len(LANGUAGES)} languages")
sys.exit(1 if bad else 0)
