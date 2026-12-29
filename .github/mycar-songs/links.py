#!/usr/bin/env python3
"""Spotify's page of a search as the runner's Chrome gets it in Italian and in English, as myCar's door asks it: a computer's
user agent and no account, the search page without words, the words told to its own router, then the address with the words
in it. Of what it shows only the shape, never the words or a title: where the page is (the words only as how long they are),
its language, how many rows of songs it has, how the links in them begin, which of the signs that myCar's reader takes for a
question whether a person is there it has, and how many records that reader takes from it (app/src/main/assets/door/read.js
of the myCar that the run tries, only read). A language has a Chrome of its own, with nothing of the other's.

    python3 -I links.py <read.js> [<what it is, for the first line>]
"""
import base64
import json
import os
import shutil
import socket
import struct
import subprocess
import sys
import tempfile
import time
import urllib.parse
import urllib.request

SITE = "https://open.spotify.com"
# The same words as the tries of myCar in the emulators: never written here, but as what they are.
WORDS = (("the Italian words", "vasco rossi"), ("the English words", "queen bohemian rhapsody"))
# As Android's web engine says them for an app in that language: its language, then English (AwContentBrowserClient).
LANGUAGES = (
    ("Italian", "it-IT", "it-IT,it;q=0.9,en-US;q=0.8,en;q=0.7"),
    ("English", "en-US", "en-US,en;q=0.9"),
)
# What the page shows, by its shape only: the same as the browser of the test says (browser/src/browser/Look.java).
SHAPE = r"""(function () {
function part(p) { if (!p) return p;
 if (/^intl-[a-z]{2}(-[a-z0-9]+)?$/i.test(p) || /^(search|tracks|track|artist|artists|album|albums|playlist|playlists|episode|show|genre|section|collection|user)$/.test(p)) return p;
 return '(' + p.length + ')'; }
function kind(h) { var p; try { p = new URL(h, location.href).pathname; } catch (e) { return 'other'; }
 var m = /^\/(intl-[a-z]{2}(?:-[a-z0-9]+)?\/)?(track|artist|album|playlist|episode|show)\//i.exec(p);
 return m ? '/' + (m[1] || '') + m[2] + '/...' : 'other'; }
function count(list, into) { for (var i = 0; i < list.length; i++) { var k = kind(list[i].getAttribute('href')); into[k] = (into[k] || 0) + 1; } return into; }
var rows = document.querySelectorAll('[data-testid="tracklist-row"]'), links = {}, plain = 0;
for (var i = 0; i < rows.length; i++) { count(rows[i].querySelectorAll('a[href]'), links);
 var t = rows[i].querySelector('a[href^="/track/"]'); if (t && (t.textContent || '').trim()) plain++; }
var page = count(document.querySelectorAll('a[href]'), {}); delete page.other;
var human = ['iframe[src*="captcha" i]', 'iframe[title*="captcha" i]', '#challenge-form', '#captcha-form', '[class*="g-recaptcha"]']
 .filter(function (s) { try { return !!document.querySelector(s); } catch (e) { return false; } });
var frames = Array.prototype.slice.call(document.querySelectorAll('iframe[src*="captcha" i]'))
 .map(function (f) { try { var u = new URL(f.src); return u.host + u.pathname; } catch (e) { return '?'; } });
return JSON.stringify({at: location.pathname.split('/').map(part).join('/'), lang: document.documentElement.lang || '',
 navigator: navigator.language, rows: rows.length, links: links, plainTrackRows: plain, page: page, human: human, captchaFrames: frames});
})()"""


class Tab:
    """One tab of Chrome, over its debugging socket: enough of a WebSocket for commands and their answers (as pages.py)."""

    def __init__(self, ws_url):
        u = urllib.parse.urlparse(ws_url)
        self.s = socket.create_connection((u.hostname, u.port))
        self.s.settimeout(30)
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
                if "error" in answer:
                    raise RuntimeError(f"{method}: {answer['error'].get('message')}")
                return answer.get("result", {})

    def js(self, source):
        r = self.send("Runtime.evaluate", expression=source, returnByValue=True)
        return r.get("result", {}).get("value")


def shape(tab):
    try:
        return json.loads(tab.js(SHAPE) or "{}")
    except (ValueError, TypeError):
        return {}


def reads(tab, reader):
    """How many records myCar's reader takes from the page as it is, and its state (rows, wall, human, none)."""
    said = tab.js(reader + "\n__door('spotify', 10)") or "none"
    records = said.split("\x1e")
    return len(records) - 1, records[0]


def loaded(tab, most):
    """Waits for the document that a navigation brought, whole: how long it took, or None."""
    begun = time.time()
    while time.time() - begun < most:
        time.sleep(0.3)
        if tab.js("document.readyState + ' ' + location.host") == "complete " + urllib.parse.urlparse(SITE).netloc:
            return time.time() - begun
    return None


def reading(tab, reader, most=12):
    """What the page shows while it is read as myCar's door reads it, every 0.35 s, for as long as the door waits: when the
    first rows come, and what is there when the same is read three times with rows, or ten records are taken."""
    begun, first, taken, last, same = time.time(), None, (0, "none"), None, 0
    now = {}
    while time.time() - begun < most:
        time.sleep(0.35)
        now = shape(tab)
        taken = reads(tab, reader)
        if now.get("rows") and first is None:
            first = time.time() - begun
        same = same + 1 if now == last else 0
        last = now
        if taken[0] >= 10 or (now.get("rows") and same >= 3):
            break
    came = f"first rows after {first:.1f} s" if first is not None else "no rows"
    return f"{came}, read for {time.time() - begun:.1f} s: {json.dumps(now, ensure_ascii=False)}; myCar's reader takes {taken[0]} ({taken[1]})"


def route(tab, path):
    """Tells the page's own router an address of its site, as myCar's door does (DoorSearch.route)."""
    tab.js("history.pushState(null,''," + json.dumps(path) + ");window.dispatchEvent(new PopStateEvent('popstate',{state:null}));")


def address(words):
    # As myCar's door writes the words in an address (DoorCatalog.encode).
    return "/search/" + urllib.parse.quote(words, safe="-._~") + "/tracks"


def look(chrome, ua, reader, language, tag, header, port):
    folder = tempfile.mkdtemp(prefix="links-chrome-")
    proc = subprocess.Popen([chrome, "--headless=new", "--no-sandbox", "--disable-gpu", f"--remote-debugging-port={port}",
                             "--window-size=1280,1800", f"--user-agent={ua}", f"--lang={tag}", f"--accept-lang={header}",
                             f"--user-data-dir={folder}", "about:blank"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        for _ in range(50):
            try:
                urllib.request.urlopen(f"http://127.0.0.1:{port}/json/version", timeout=1)
                break
            except OSError:
                time.sleep(0.2)
        info = json.load(urllib.request.urlopen(urllib.request.Request(f"http://127.0.0.1:{port}/json/new?about:blank", method="PUT"), timeout=5))
        tab = Tab(info["webSocketDebuggerUrl"])
        tab.send("Emulation.setUserAgentOverride", userAgent=ua, acceptLanguage=header)
        try:
            tab.send("Emulation.setLocaleOverride", locale=tag)
        except RuntimeError as e:
            print(f"  (no locale of its own for the page: {e})")
        print(f"\nIn {language} ({tag}; Accept-Language: {header})", flush=True)
        tab.send("Page.navigate", url=SITE + "/search")
        took = loaded(tab, 20)
        time.sleep(0.3)
        print(f"  the search page without words, {'loaded in %.1f s' % took if took is not None else 'not loaded in 20 s'}: "
              f"{json.dumps(shape(tab), ensure_ascii=False)}", flush=True)
        for label, words in WORDS:
            # As the door does when its page stays: the rows of the words before are taken away first.
            route(tab, "/search")
            begun = time.time()
            while shape(tab).get("rows") and time.time() - begun < 6:
                time.sleep(0.3)
            route(tab, address(words))
            print(f"  {label}, told to its router: {reading(tab, reader)}", flush=True)
        label, words = WORDS[0]
        tab.send("Page.navigate", url=SITE + address(words))
        took = loaded(tab, 20)
        print(f"  {label}, the address with them, {'loaded in %.1f s' % took if took is not None else 'not loaded in 20 s'}: "
              f"{reading(tab, reader)}", flush=True)
    finally:
        proc.terminate()
        try:
            proc.wait(10)
        except subprocess.TimeoutExpired:
            proc.kill()
        shutil.rmtree(folder, ignore_errors=True)


def main():
    reader = open(sys.argv[1], encoding="utf-8").read()
    chrome = shutil.which("google-chrome") or "google-chrome"
    number = subprocess.run([chrome, "--version"], capture_output=True, text=True).stdout.split()[-1]
    ua = f"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{number} Safari/537.36"
    print(f"Spotify's page as the runner's Chrome {number} gets it, with a computer's user agent and no account; myCar's reader: "
          f"{' '.join(sys.argv[2:]) or sys.argv[1]} ({len(reader)} characters). Never the words: only the shape of the page.")
    for port, (language, tag, header) in enumerate(LANGUAGES, start=9341):
        try:
            look(chrome, ua, reader, language, tag, header, port)
        except Exception as e:  # one language that fails says so, and the other goes on
            print(f"  !! {type(e).__name__}: {e}", flush=True)


if __name__ == "__main__":
    main()
