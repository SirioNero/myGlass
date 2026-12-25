#!/usr/bin/env python3
"""sites.py [port]: what a real browser adds to the Home in the group browser of preview-release.py, and what gives it to
that browser. One is a site as any other: a title and an icon. One is a web app: it says what it is called, which icons it
has, and that it wants the screen for itself. A third page is only there to leave the browser on.

The emulator sees them as http://localhost, which a browser takes for as safe as https: no other page without that can be
installed. Each says to the server how it was opened, as soon as it is loaded. The pictures are made of numbers here, so
they are nobody's. By itself this gives them to whoever wants to look at them."""
import json
import math
import struct
import sys
import time
import zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qsl

PORT = 8765
# The title of the site; what the web app is called under an icon, and where there is room for more.
SITE, APP, APP_WHOLE = "Quaderno di casa", "Erbario", "Erbario del balcone"

TEAL, CREAM, CORAL = (15, 118, 110, 255), (255, 246, 222, 255), (238, 96, 70, 255)
RUST, YOLK, NOTHING = (184, 78, 24, 255), (246, 184, 28, 255), (0, 0, 0, 0)

PAGE = """<!doctype html>
<html lang="en" translate="no">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title>
{head}
<style>
  body {{ margin: 0; padding: 26vh 32px 32px; font: 18px/1.5 sans-serif; background: #FFF6DE; color: {ink}; text-align: center }}
  img {{ width: 112px; height: 112px }}
  h1 {{ font-size: 30px; margin: 24px 0 8px }}
</style>
{picture}
<h1>{title}</h1>
<p>Opened as: <b id="how"></b></p>
<script>
  const how = ["fullscreen", "standalone", "minimal-ui", "browser"].find(mode => matchMedia(`(display-mode: ${{mode}})`).matches);
  document.getElementById("how").textContent = how;
  fetch(`/said?page={name}&how=${{how}}&seen=${{document.visibilityState}}&high=${{innerHeight}}&screen=${{screen.height}}`);
  {more}
</script>
"""


# The pictures: a colour for each point of a square of side 1, from its top left corner.

def rounded(x, y, left, top, right, bottom, radius):
    """Whether a point is in a rectangle with round corners."""
    if not (left <= x <= right and top <= y <= bottom):
        return False
    return math.hypot(max(left + radius - x, x - right + radius, 0), max(top + radius - y, y - bottom + radius, 0)) <= radius


def notebook(x, y):
    """The icon of the site: a page with three lines and a ribbon, on a square with nothing at its corners."""
    if rounded(x, y, 0.26, 0.18, 0.74, 0.82, 0.05):
        if 0.60 <= x <= 0.67 and y <= 0.36:
            return CORAL
        return TEAL if 0.34 <= x <= 0.66 and any(line <= y <= line + 0.05 for line in (0.44, 0.56, 0.68)) else CREAM
    return TEAL if rounded(x, y, 0, 0, 1, 1, 0.22) else NOTHING


def flower(x, y, large=1.25):
    """The icon of the web app where Android cuts it to a shape: there is colour everywhere, and the flower is in the
    middle, where no shape reaches it."""
    x, y = (x - 0.5) / large, (y - 0.5) / large
    if math.hypot(x, y) <= 0.095:
        return YOLK
    petals = (math.hypot(x - 0.16 * math.sin(math.tau * n / 6), y - 0.16 * math.cos(math.tau * n / 6)) <= 0.092 for n in range(6))
    return CREAM if any(petals) else RUST


def seal(x, y):
    """The same where it is shown as it is: a little larger, on a disc."""
    return flower(x, y, 1.5) if math.hypot(x - 0.5, y - 0.5) <= 0.5 else NOTHING


def png(side, colour):
    """The picture as a file. Each of its points is what four around its middle are together."""
    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))

    rows = bytearray()
    for down in range(side):
        rows.append(0)
        for across in range(side):
            four = [colour((across + dx) / side, (down + dy) / side) for dx in (0.25, 0.75) for dy in (0.25, 0.75)]
            solid = sum(one[3] for one in four)
            rows += bytes(round(sum(one[i] * one[3] for one in four) / solid) if solid else 0 for i in range(3)) + bytes([round(solid / 4)])
    head = struct.pack(">IIBBBBB", side, side, 8, 6, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", head) + chunk(b"IDAT", zlib.compress(bytes(rows), 9)) + chunk(b"IEND", b"")


def points(data):
    """A picture read back: its width, its height, and its rows, with four numbers for each point. Of the kinds that are
    written here and that Android writes: eight bits for each number, and the rows in their order."""
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError("it is not a PNG")
    wide, high, bits, kind, _, _, laced = struct.unpack(">IIBBBBB", data[16:29])
    each = {0: 1, 2: 3, 4: 2, 6: 4}.get(kind)
    if bits != 8 or not each or laced:
        raise ValueError(f"a PNG of kind {kind} with {bits} bits is not read here")
    packed, at = b"", 8
    while at < len(data):
        size, name = struct.unpack(">I4s", data[at:at + 8])
        packed += data[at + 8:at + 8 + size] if name == b"IDAT" else b""
        at += 12 + size
    raw, long, over, rows = zlib.decompress(packed), wide * each, bytes(wide * each), []
    for y in range(high):
        way, row = raw[y * (long + 1)], bytearray(raw[y * (long + 1) + 1:(y + 1) * (long + 1)])
        for i in range(long) if way else ():
            left, up, aslant = row[i - each] if i >= each else 0, over[i], over[i - each] if i >= each else 0
            if way == 4:
                # Of the three, the one that is nearest to what they say together.
                said = left + up - aslant
                near = min((abs(said - left), 0, left), (abs(said - up), 1, up), (abs(said - aslant), 2, aslant))[2]
            else:
                near = (left, up, (left + up) // 2)[way - 1]
            row[i] = (row[i] + near) & 255
        over = row
        whole = bytearray(b"\xff" * 4 * wide)
        for i in range(3):
            whole[i::4] = row[i if each > 2 else 0::each]
        if each in (2, 4):
            whole[3::4] = row[each - 1::each]
        rows.append(bytes(whole))
    return wide, high, rows


# What there is to be asked for, and the server.

def files():
    """{the path: (its kind, what it is)}."""
    def page(name, title, icon="", head="", more="", ink="#12302D"):
        picture = icon and f'<img src="{icon}" alt="">'
        head = f'<link rel="icon" type="image/png" sizes="192x192" href="{icon}">\n{head}' if icon else '<link rel="icon" href="data:,">'
        return "text/html; charset=utf-8", PAGE.format(name=name, title=title, picture=picture, head=head, more=more, ink=ink).encode()

    icons = ("icon-192.png", 192, "any"), ("icon-512.png", 512, "any"), ("cut-512.png", 512, "maskable")
    manifest = {
        "id": "/app/", "name": APP_WHOLE, "short_name": APP, "start_url": "/app/", "scope": "/app/", "display": "standalone",
        "theme_color": "#B84E18", "background_color": "#FFF6DE",
        "icons": [{"src": name, "sizes": f"{side}x{side}", "type": "image/png", "purpose": purpose} for name, side, purpose in icons],
    }
    return {
        "/other/": page("other", "Altrove"),
        "/site/": page("site", SITE, "icon.png"),
        "/site/icon.png": ("image/png", png(192, notebook)),
        "/app/": page("app", APP_WHOLE, "icon-192.png", '<link rel="manifest" href="app.webmanifest">\n<meta name="theme-color" content="#B84E18">',
                      'navigator.serviceWorker.register("worker.js");', "#4A1F0A"),
        "/app/app.webmanifest": ("application/manifest+json", json.dumps(manifest).encode()),
        "/app/worker.js": ("text/javascript", b'self.addEventListener("fetch", event => event.respondWith(fetch(event.request)));\n'),
        "/said": ("text/plain", b""),
    } | {f"/app/{name}": ("image/png", png(side, flower if purpose == "maskable" else seal)) for name, side, purpose in icons}


class Sites(ThreadingHTTPServer):
    """Gives the pages, and remembers what it is asked for: when, the path, and the words that came with it."""
    daemon_threads = True

    def __init__(self, port=PORT):
        super().__init__(("127.0.0.1", port), Answer)
        self.files, self.asked = files(), []

    def said(self, page, since):
        """What a page said of itself the last time that it was loaded after [since], or None."""
        return next((words for at, path, words in reversed(self.asked) if at >= since and path == "/said" and words.get("page") == page), None)


class Answer(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def do_GET(self):
        path, _, words = self.path.partition("?")
        self.server.asked.append((time.monotonic(), path, dict(parse_qsl(words))))
        kind, data = self.server.files.get(path, ("text/plain", b""))
        self.send_response(200 if path in self.server.files else 404)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(data)))
        # So that it is asked for each time, and it is known when.
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, *_):
        pass


def main():
    sites = Sites(int(sys.argv[1]) if len(sys.argv) > 1 else PORT)
    print(f"http://localhost:{sites.server_port}/site/ and http://localhost:{sites.server_port}/app/", flush=True)
    sites.serve_forever()


if __name__ == "__main__":
    main()
