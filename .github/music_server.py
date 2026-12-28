#!/usr/bin/env python3
"""music_server.py: a Music Assistant of its own on this machine, for .github/try_music.py. Only to try (ci/try-music…).

  music_server.py songs <folder>     a handful of songs made up here with ffmpeg, with their titles inside
  music_server.py start <folder>     Music Assistant 2.10.8, the official image, with those songs; the emulator sees it at 10.0.2.2
  music_server.py ready <folder>     its first user, the songs as a service, all of them read; how long it takes to search
  music_server.py slow <folder> <s>  a service more, that answers each search only after so many seconds: as one far away, or
                                     slow (Music Assistant waits for each service up to 8 s); it has nothing, it only takes time
  music_server.py others <folder> <s> as slow, but with songs of its own: two for each word asked, which the library has not
  music_server.py pause | unpause    the server there and not answering, as one that the network no longer reaches
  music_server.py stop | start-again the server stopped, and started again (it takes its time to answer), as Xonos does with
                                     its server on the phone

The user and the password are made up here, and go with the machine. Nothing of the person is in any of it."""
import asyncio
import http.server
import itertools
import json
import subprocess
import sys
import threading
import time
import urllib.parse
import urllib.request
from pathlib import Path

IMAGE = "ghcr.io/music-assistant/server:2.10.8"
NAME = "ma"
URL = "http://127.0.0.1:8095"
USER, PASSWORD = "prova", "prova-xonos"
# Who made them, the record, its place on it, the title: two records, eight songs, names that nothing else has. Each word that
# try_music.py looks for begins at least one title: corallo two, and the second record has it as its name.
SONGS = [
    ("Banda del Faro", "Isole di vetro", 1, "Corallo lento"),
    ("Banda del Faro", "Isole di vetro", 2, "Faro di sale"),
    ("Banda del Faro", "Isole di vetro", 3, "Lanterna blu"),
    ("Banda del Faro", "Isole di vetro", 4, "Sabbia d'ottone"),
    ("Coro Marea", "Corallo", 1, "Maree di carta"),
    ("Coro Marea", "Corallo", 2, "Vento di zinco"),
    ("Coro Marea", "Corallo", 3, "Corallo rosso"),
    ("Coro Marea", "Corallo", 4, "Isola nuova"),
]
# Words that only this script looks for, to say how long the server takes: MA keeps what it found, and the words of the
# emulator are to be new to it.
OWN_WORDS = ("isola", "zinco")
OWN_WORDS_SLOW = ("nuova", "carta")
# The slow service: the search of podcasts of Music Assistant (itunes_podcasts), sent here instead of to Apple, as the tests of
# Xonos do (tools/ma-test/podcasts.py there). Nothing comes from Apple, and nothing goes there.
SLOW_PORT = 8770
# The slow service with songs of its own (others): an OpenSubsonic server made up here, which Music Assistant asks with its
# provider opensubsonic. Each search with words gets, after so many seconds, two songs whose titles begin with the word, from
# "Servizio lontano"; one with no words, as when Music Assistant reads what the service has for the library, gets nothing at
# once. OWN_WORDS_OTHERS: those that this script looks for.
OTHERS_PORT = 8771
OWN_WORDS_OTHERS = ("vetro", "isole")
# How long the service with songs may be held while Music Assistant loads it (/try/hold, then /try/release from
# try_music.py), at the most: so that it is loaded as late after Xonos has connected as the script says, and never not at all.
HOLD_MAX = 25.0


def run(*args, check=True, **more):
    print("+", " ".join(args), flush=True)
    return subprocess.run(args, check=check, text=True, **more)


def songs(folder):
    music = Path(folder) / "music"
    music.mkdir(parents=True, exist_ok=True)
    lines = []
    for n, (artist, album, track, title) in enumerate(SONGS):
        place = music / artist / album
        place.mkdir(parents=True, exist_ok=True)
        name = f"{track:02d} {title}.flac"
        # 40 seconds of a tone of its own, quiet: enough to be played, and to be told apart.
        lines.append(
            f"ffmpeg -nostdin -loglevel error -y -f lavfi -i 'sine=frequency={220 + 55 * n}:duration=40' -af volume=0.2 "
            f"-metadata title=\"{title}\" -metadata artist=\"{artist}\" -metadata album_artist=\"{artist}\" "
            f"-metadata album=\"{album}\" -metadata track={track} -metadata date=2026 -c:a flac \"/music/{artist}/{album}/{name}\""
        )
    run("docker", "run", "--rm", "-v", f"{music}:/music", "--entrypoint", "sh", IMAGE, "-c", " && ".join(lines))
    made = sorted(str(p.relative_to(music)) for p in music.rglob("*.flac"))
    print(f"{len(made)} songs:", *made, sep="\n  ")
    if len(made) != len(SONGS):
        sys.exit("not all the songs were made")


def up(within=180):
    end = time.monotonic() + within
    while time.monotonic() < end:
        try:
            with urllib.request.urlopen(f"{URL}/info", timeout=3) as answer:
                return json.load(answer)
        except Exception:
            time.sleep(2)
    raise SystemExit(f"Music Assistant did not answer in {within} s")


def start(folder):
    data = Path(folder) / "data"
    data.mkdir(parents=True, exist_ok=True)
    run("docker", "pull", "-q", IMAGE)
    begun = time.monotonic()
    run("docker", "run", "-d", "--name", NAME, "--network", "host", "-v", f"{data}:/data",
        "-v", f"{Path(folder) / 'music'}:/music:ro", IMAGE)
    info = up()
    print(f"Music Assistant {info.get('server_version')} answers, {time.monotonic() - begun:.0f} s after it was started", flush=True)


class MA:
    """The websocket of Music Assistant, as in tools/ma-test/ma_api.py of Xonos."""

    def __init__(self, url=URL.replace("http", "ws", 1) + "/ws"):
        self.url, self.ids, self.pending, self.parts = url, itertools.count(1), {}, {}

    async def connect(self, token):
        import websockets
        self.ws = await websockets.connect(self.url, max_size=None)
        self.info = json.loads(await self.ws.recv())
        self.reader = asyncio.create_task(self.read())
        return await self.cmd("auth", token=token)

    async def read(self):
        async for raw in self.ws:
            said = json.loads(raw)
            if "event" in said:
                continue
            key = said.get("message_id")
            if said.get("partial"):
                self.parts.setdefault(key, []).extend(said.get("result") or [])
                continue
            waiting = self.pending.pop(key, None)
            if waiting is None:
                continue
            if "error_code" in said:
                waiting.set_exception(RuntimeError(f"{said['error_code']}: {said.get('details')}"))
            else:
                result = said.get("result")
                if key in self.parts:
                    result = self.parts.pop(key) + (result or [])
                waiting.set_result(result)

    async def cmd(self, command, timeout=60, **args):
        key = str(next(self.ids))
        waiting = asyncio.get_running_loop().create_future()
        self.pending[key] = waiting
        await self.ws.send(json.dumps({"message_id": key, "command": command, "args": args}))
        return await asyncio.wait_for(waiting, timeout)


def first_token():
    body = json.dumps({"username": USER, "password": PASSWORD, "device_name": "prova"}).encode()
    request = urllib.request.Request(f"{URL}/setup", body, {"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=30) as answer:
        return json.load(answer)["token"]


async def add(ma, domain, values):
    step = await ma.cmd("config/providers/setup", provider_domain=domain)
    if step.get("type") == "form":
        await ma.cmd("config/flows/submit", flow_id=step["flow_id"], values=values)
    print("service added:", domain, flush=True)


async def searches(ma, words, twice=False):
    """How long Music Assistant takes, seen from here, to search as Xonos does: everywhere, 25 of each kind; and in the
    library alone. [twice]: everywhere a second time, which says whether Music Assistant kept what it found."""
    lines = []
    for word in words:
        for alone in (False, False, True) if twice else (False, True):
            extra = {"library_only": True, "providers": ["library"]} if alone else {}
            begun = time.monotonic()
            found = await ma.cmd("music/search", search_query=word, limit=25, **extra)
            took = time.monotonic() - begun
            counts = {kind: len(found.get(kind) or []) for kind in ("tracks", "albums", "artists") if found.get(kind)}
            lines.append(f"music/search {'library alone' if alone else 'everywhere   '} for a word of its own: {took * 1000:6.0f} ms, {counts}")
    return lines


async def ready_async(folder):
    token = first_token()
    ma = MA()
    await ma.connect(token)
    token = await ma.cmd("auth/token/create", name="try-music")
    try:
        await ma.cmd("config/onboard_complete")
    except Exception as error:
        print("onboard_complete:", error, flush=True)
    await add(ma, "filesystem_local", {"content_type": "music", "path": "/music"})
    await ma.cmd("music/sync")
    begun, count = time.monotonic(), 0
    while time.monotonic() - begun < 300:
        count = await ma.cmd("music/tracks/count")
        if count >= len(SONGS):
            break
        await asyncio.sleep(3)
    print(f"library: {count} songs, {time.monotonic() - begun:.0f} s after the sync was asked", flush=True)
    if count < len(SONGS):
        raise SystemExit("not all the songs are in the library")
    providers = [p.get("domain") for p in await ma.cmd("config/providers")]
    print("services:", ", ".join(sorted(set(providers))), flush=True)
    lines = await searches(ma, OWN_WORDS)
    print(*lines, sep="\n", flush=True)
    (Path(folder) / "token").write_text(token)
    (Path(folder) / "server.txt").write_text(f"Music Assistant {ma.info.get('server_version')}\nservices: {', '.join(sorted(set(providers)))}\n"
                                             + "\n".join(lines) + "\n")


class Slow(http.server.BaseHTTPRequestHandler):
    """What the slow service answers: nothing, after [delay] seconds for a search."""
    delay = 0.0

    def do_GET(self):
        if self.path.startswith("/search"):
            time.sleep(self.delay)
        body = json.dumps({"resultCount": 0, "results": [], "feed": {"results": []}}).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


class Others(http.server.BaseHTTPRequestHandler):
    """What the slow service with songs answers, as an OpenSubsonic server: only what Music Assistant asks of it. While it is
    held (/try/hold, from try_music.py) the loading of the service waits: Music Assistant asks for the extensions only when it
    loads it (handle_async_init of opensubsonic in 2.10.8), and that answer waits for /try/release, [HOLD_MAX] at the most."""
    delay = 0.0
    free = threading.Event()

    def do_GET(self):
        url = urllib.parse.urlparse(self.path)
        if url.path in ("/try/hold", "/try/release"):
            if url.path == "/try/hold":
                Others.free.clear()
            else:
                Others.free.set()
            print(url.path, flush=True)
            data = b"ok"
            self.send_response(200)
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)
            return
        method = url.path.rstrip("/").rpartition("/")[2].removesuffix(".view")
        asked = urllib.parse.parse_qs(url.query)
        body = {"status": "ok", "version": "1.16.1", "type": "try-music", "serverVersion": "1", "openSubsonic": True}
        if method == "getOpenSubsonicExtensions":
            body["openSubsonicExtensions"] = []
            if not Others.free.is_set():
                begun = time.monotonic()
                released = Others.free.wait(HOLD_MAX)
                print(f"loading held {time.monotonic() - begun:.1f} s, {'released' if released else 'not released: let go'}", flush=True)
        elif method == "search3":
            query = (asked.get("query") or [""])[0].strip().strip('"').strip()
            offset = int((asked.get("songOffset") or ["0"])[0] or 0)
            count = int((asked.get("songCount") or ["20"])[0] or 0)
            songs = []
            if query and count > 0 and offset == 0:
                time.sleep(self.delay)
                word = query.split()[0].capitalize()
                songs = [{"id": f"far-{n}-{abs(hash(query)) % 100000}", "isDir": False, "title": f"{word} {where}", "album": "Lontano",
                          "albumId": "far-album", "artist": "Servizio lontano", "artistId": "far-artist", "duration": 180, "track": n,
                          "contentType": "audio/mpeg", "suffix": "mp3", "type": "music", "mediaType": "song"}
                         for n, where in enumerate(("lontano", "d'altrove"), 1)]
            body["searchResult3"] = {"song": songs} if songs else {}
        elif method == "getArtists":
            body["artists"] = {"ignoredArticles": "", "index": []}
        elif method == "getAlbumList2":
            body["albumList2"] = {"album": []}
        elif method == "getPlaylists":
            body["playlists"] = {"playlist": []}
        elif method == "getInternetRadioStations":
            body["internetRadioStations"] = {"internetRadioStation": []}
        elif method == "getPodcasts":
            body["podcasts"] = {"channel": []}
        elif method == "getNewestPodcasts":
            body["newestPodcasts"] = {"episode": []}
        elif method == "getStarred2":
            body["starred2"] = {}
        elif method == "getBookmarks":
            body["bookmarks"] = {"bookmark": []}
        print("asked:", method, flush=True)
        data = json.dumps({"subsonic-response": body}).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, *args):
        pass


def serve_others(seconds):
    Others.delay = float(seconds)
    Others.free.set()
    http.server.ThreadingHTTPServer(("127.0.0.1", OTHERS_PORT), Others).serve_forever()


async def others_async(folder, seconds):
    token = (Path(folder) / "token").read_text().strip()
    ma = MA()
    await ma.connect(token)
    await add(ma, "opensubsonic", {"baseURL": "http://127.0.0.1", "username": USER, "password": PASSWORD, "port": OTHERS_PORT, "path": ""})
    await asyncio.sleep(5)
    providers = [p.get("domain") for p in await ma.cmd("config/providers")]
    print("services:", ", ".join(sorted(set(providers))), flush=True)
    if "opensubsonic" not in providers:
        raise SystemExit("the slow service with songs is not among the services")
    lines = await searches(ma, OWN_WORDS_OTHERS, twice=True)
    print(*lines, sep="\n", flush=True)
    with (Path(folder) / "server.txt").open("a") as file:
        file.write(f"with a service that answers a search after {seconds} s, with two songs of its own:\n" + "\n".join(lines) + "\n")


def others(folder, seconds):
    here = Path(__file__).resolve()
    run("docker", "run", "-d", "--name", "others", "--network", "host", "-v", f"{here}:/m.py:ro", "--entrypoint", "python3",
        IMAGE, "/m.py", "serve-others", str(seconds))
    time.sleep(2)
    asyncio.run(others_async(folder, seconds))


def serve_slow(seconds):
    Slow.delay = float(seconds)
    http.server.ThreadingHTTPServer(("127.0.0.1", SLOW_PORT), Slow).serve_forever()


async def slow_async(folder, seconds):
    token = (Path(folder) / "token").read_text().strip()
    ma = MA()
    await ma.connect(token)
    await add(ma, "itunes_podcasts", {"locale": "it"})
    await asyncio.sleep(5)
    lines = await searches(ma, OWN_WORDS_SLOW, twice=True)
    print(*lines, sep="\n", flush=True)
    with (Path(folder) / "server.txt").open("a") as file:
        file.write(f"with a service that answers a search after {seconds} s:\n" + "\n".join(lines) + "\n")


def slow(folder, seconds):
    here = Path(__file__).resolve()
    run("docker", "run", "-d", "--name", "slow", "--network", "host", "-v", f"{here}:/m.py:ro", "--entrypoint", "python3",
        IMAGE, "/m.py", "serve-slow", str(seconds))
    # The search of podcasts asks Apple: here it asks the slow service.
    patch = ("d=$(dirname $(python3 -c 'import music_assistant.providers.itunes_podcasts as m; print(m.__file__)')); "
             f"grep -rl -e itunes.apple.com -e rss.marketingtools.apple.com $d | xargs sed -i "
             f"'s#https://itunes.apple.com#http://127.0.0.1:{SLOW_PORT}#g; s#https://rss.marketingtools.apple.com#http://127.0.0.1:{SLOW_PORT}#g'; "
             f"grep -rn 127.0.0.1:{SLOW_PORT} $d | head -n 3")
    run("docker", "exec", NAME, "sh", "-c", patch)
    run("docker", "restart", NAME)
    up()
    asyncio.run(slow_async(folder, seconds))


def pause():
    run("docker", "pause", NAME)


def unpause():
    run("docker", "unpause", NAME)


def main():
    how, rest = sys.argv[1], sys.argv[2:]
    if how == "songs":
        songs(rest[0])
    elif how == "start":
        start(rest[0])
    elif how == "ready":
        asyncio.run(ready_async(rest[0]))
    elif how == "slow":
        slow(rest[0], rest[1])
    elif how == "serve-slow":
        serve_slow(rest[0])
    elif how == "others":
        others(rest[0], rest[1])
    elif how == "serve-others":
        serve_others(rest[0])
    elif how == "stop":
        run("docker", "stop", NAME)
    elif how == "start-again":
        begun = time.monotonic()
        run("docker", "start", NAME)
        up()
        print(f"Music Assistant answers again {time.monotonic() - begun:.0f} s after it was started", flush=True)
    elif how == "pause":
        pause()
    elif how == "unpause":
        unpause()
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
