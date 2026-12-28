"""The reader of myCar's door (app/src/main/assets/door/read.js of its branch) against the services' real search pages,
in the runner's Chrome with a computer's user agent and no account: what it reads, how soon, and, where it reads
nothing, what a result looks like in that page, to write its line. The words are the test's own.

    python3 -I pages.py <read.js> [service ...]
"""
import base64, json, os, re, socket, struct, subprocess, sys, time, urllib.parse, urllib.request

WORDS = ["bohemian rhapsody", "dancing queen"]
PAGES = {
    "spotify": "https://open.spotify.com/search/{q}/tracks",
    "youtube-music": "https://music.youtube.com/search?q={q}",
    "apple-music": "https://music.apple.com/us/search?term={q}",
    "amazon-music": "https://music.amazon.com/search/{q}",
    "deezer": "https://www.deezer.com/search/{q}/track",
    "soundcloud": "https://soundcloud.com/search/sounds?q={q}",
    "cinema:youtube.com": "https://www.youtube.com/results?search_query={q}",
    "cinema:raiplay.it": "https://www.raiplay.it/ricerca.html?q={q}",
    "cinema:dailymotion.com": "https://www.dailymotion.com/search/{q}/videos",
    "cinema:twitch.tv": "https://www.twitch.tv/search?term={q}",
    "cinema:ted.com": "https://www.ted.com/search?q={q}",
    "cinema:arte.tv": "https://www.arte.tv/en/search/?q={q}",
    "cinema:plus.nasa.gov": "https://plus.nasa.gov/?s={q}",
}


class Tab:
    """One tab of Chrome, over its debugging socket: enough of a WebSocket for commands and their answers."""

    def __init__(self, ws_url):
        u = urllib.parse.urlparse(ws_url)
        self.s = socket.create_connection((u.hostname, u.port))
        self.s.settimeout(20)
        key = base64.b64encode(os.urandom(16)).decode()
        self.s.sendall((f"GET {u.path} HTTP/1.1\r\nHost: {u.hostname}:{u.port}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                        f"Sec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n").encode())
        head = b""
        while b"\r\n\r\n" not in head:
            head += self.s.recv(1)
        self.n = 0

    def _read(self, n):
        out = b""
        while len(out) < n:
            piece = self.s.recv(n - len(out))
            if not piece:
                raise ConnectionError("the tab closed")
            out += piece
        return out

    def _frame(self):
        text = b""
        while True:
            a, b = self._read(2)
            size = b & 127
            if size == 126:
                size = struct.unpack(">H", self._read(2))[0]
            elif size == 127:
                size = struct.unpack(">Q", self._read(8))[0]
            text += self._read(size)
            if a & 0x80:
                return text.decode("utf-8", "replace") if a & 0x0F in (0, 1) else None

    def send(self, method, **params):
        self.n += 1
        data = json.dumps({"id": self.n, "method": method, "params": params}).encode()
        mask = os.urandom(4)
        head = bytes([0x81]) + (bytes([0x80 | len(data)]) if len(data) < 126 else bytes([0x80 | 126]) + struct.pack(">H", len(data))
                                if len(data) < 65536 else bytes([0x80 | 127]) + struct.pack(">Q", len(data)))
        self.s.sendall(head + mask + bytes(c ^ mask[i % 4] for i, c in enumerate(data)))
        while True:
            frame = self._frame()
            if frame is None:
                continue
            answer = json.loads(frame)
            if answer.get("id") == self.n:
                return answer.get("result", answer)

    def js(self, source):
        r = self.send("Runtime.evaluate", expression=source, returnByValue=True)
        return r.get("result", {}).get("value")


LOOK = r"""
(function (word) {
  function lean(el) {
    var c = el.cloneNode(true);
    c.querySelectorAll('svg, style, script, template').forEach(function (e) { e.remove(); });
    c.querySelectorAll('*').forEach(function (e) {
      ['style', 'srcset', 'sizes', 'tabindex', 'draggable'].forEach(function (a) { e.removeAttribute(a); });
      if (e.className && typeof e.className === 'string' && e.className.length > 50) e.className = e.className.slice(0, 50) + '…';
    });
    return c.outerHTML.replace(/\s+/g, ' ');
  }
  var out = [], seen = [];
  var links = Array.prototype.slice.call(document.querySelectorAll('a[href]')).filter(function (a) {
    return (a.textContent || a.getAttribute('title') || a.getAttribute('aria-label') || '').toLowerCase().indexOf(word) >= 0;
  });
  for (var i = 0; i < links.length && out.length < 2; i++) {
    var el = links[i], up = 0;
    while (el.parentElement && up < 9 && !(el.querySelector('img') && /\d:\d\d/.test(el.textContent))) { el = el.parentElement; up++; }
    if (!el.querySelector('img')) { el = links[i]; for (up = 0; el.parentElement && up < 6 && !el.querySelector('img'); up++) el = el.parentElement; }
    if (seen.indexOf(el) >= 0 || el === document.body) continue;
    seen.push(el);
    var chain = [], p = el;
    for (var k = 0; p && k < 5; k++, p = p.parentElement) chain.push(p.tagName.toLowerCase() + (p.id ? '#' + p.id : '') + (p.getAttribute('data-testid') ? '[data-testid=' + p.getAttribute('data-testid') + ']' : '') + (typeof p.className === 'string' && p.className ? '.' + p.className.split(' ')[0] : ''));
    out.push(links.length + ' links with the word; ' + up + ' up; ' + chain.join(' < ') + '\n' + lean(el).slice(0, 2600));
  }
  return out.join('\n\n') || ('no link with the word; ' + document.querySelectorAll('a').length + ' links, ' + document.querySelectorAll('img').length + ' images, body ' + (document.body ? document.body.innerText.slice(0, 300).replace(/\s+/g, ' ') : 'none'));
})
"""


def read(tab, reader, name, wait):
    started = time.time()
    first = None
    last, same, value = -1, 0, "none"
    while time.time() - started < wait:
        time.sleep(0.35)
        value = tab.js(reader + f"\n__door({json.dumps(name)}, 10)") or "none"
        n = len(value.split("\x1e")) - 1
        if n and first is None:
            first = time.time() - started
        same = same + 1 if n == last else 0
        last = n
        if n >= 10 or (n and same >= 3):
            break
    return value, first, time.time() - started


def show(value):
    records = value.split("\x1e")
    for r in records[1:]:
        title, by, length, art, href = (r.split("\x1f") + [""] * 5)[:5]
        print(f"    {title[:60]!r} · {by[:40]!r} · {length} · {urllib.parse.urlparse(art).netloc or '-'} · {href[:70]}")
    return records[0], len(records) - 1


reader = open(sys.argv[1], encoding="utf-8").read()
only = sys.argv[2:]
chrome = "google-chrome"
number = re.search(r"[\d.]+", subprocess.run([chrome, "--version"], capture_output=True, text=True).stdout).group()
UA = f"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{number} Safari/537.36"
proc = subprocess.Popen([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--remote-debugging-port=9333", "--window-size=1280,1800",
                         f"--user-agent={UA}", "--user-data-dir=/tmp/door-chrome", "about:blank"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
for _ in range(50):
    try:
        urllib.request.urlopen("http://127.0.0.1:9333/json/version", timeout=1)
        break
    except OSError:
        time.sleep(0.2)
print("Chrome", number)
bad = 0
for name, where in PAGES.items():
    if only and name not in only:
        continue
    try:
        info = json.load(urllib.request.urlopen(urllib.request.Request("http://127.0.0.1:9333/json/new?about:blank", method="PUT"), timeout=5))
        tab = Tab(info["webSocketDebuggerUrl"])
        print(f"\n=== {name}", flush=True)
        for turn, words in enumerate(WORDS):
            tab.send("Page.navigate", url=where.replace("{q}", urllib.parse.quote(words)))
            value, first, total = read(tab, reader, name, 20)
            print(f"  {words!r}: {'first rows after %.1f s, ' % first if first else ''}read for {total:.1f} s, at {tab.js('location.host + location.pathname')[:80]}")
            state, n = show(value)
            print(f"  -> {state}, {n} rows")
            if not n:
                if turn == 0:
                    bad += 1
                    print("  what a result looks like there:")
                    print("  " + (tab.js(LOOK + f"({json.dumps(words.split()[0])})") or "nothing").replace("\n", "\n  "))
                break
        if name == "spotify" and n:
            # The same page asked again without loading it anew: its own router takes the new address.
            words = "yesterday beatles"
            before = tab.js(reader + "\n__door('spotify', 10)")
            tab.js("history.pushState({}, '', '/search/' + encodeURIComponent(%s) + '/tracks'); window.dispatchEvent(new PopStateEvent('popstate', {state: {}}));" % json.dumps(words))
            started = time.time()
            value = before
            while time.time() - started < 10 and (value == before or len(value.split("\x1e")) < 2):
                time.sleep(0.1)
                value = tab.js(reader + "\n__door('spotify', 10)")
            print(f"  {words!r} by the page's own router: other rows after {time.time() - started:.1f} s, at {tab.js('location.pathname')}")
            show(value)
        urllib.request.urlopen(f"http://127.0.0.1:9333/json/close/{info['id']}", timeout=5).read()
    except Exception as e:  # one page that fails says so, and the others go on
        print(f"  !! {type(e).__name__}: {e}", flush=True)
proc.terminate()
print(f"\n{bad} of the pages gave the reader nothing")
