#!/usr/bin/env python3
"""music_server.py: a Music Assistant of its own on this machine, for .github/try_music.py. Only to try (ci/try-music…).

  music_server.py songs <folder>     a handful of songs made up here with ffmpeg, with their titles inside
  music_server.py start <folder>     Music Assistant 2.10.8, the official image, with those songs; the emulator sees it at 10.0.2.2
  music_server.py ready <folder>     its first user, the songs as a service, all of them read; how long it takes to search
  music_server.py slow <seconds>     a service more, that answers a search only after so many seconds, as one far away
  music_server.py pause | unpause    the server there and not answering, as one that the network no longer reaches

The user and the password are made up here, and go with the machine. Nothing of the person is in any of it."""
import asyncio
import http.server
import itertools
import json
import os
import subprocess
import sys
import threading
import time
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


async def searches(ma, words):
    """How long Music Assistant takes, seen from here, to search as Xonos does: everywhere, 25 of each kind; and in the
    library alone."""
    lines = []
    for word in words:
        for alone in (False, True):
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
    elif how == "pause":
        pause()
    elif how == "unpause":
        unpause()
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
