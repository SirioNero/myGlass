#!/usr/bin/env python3
"""ha.py <url> <wav folder> [stt]: the Italian phrases to a Home Assistant just started in Docker, as myCar and Plancia ask it:
written (conversation/process, and assist_pipeline/run from the intent), and, with stt, said (assist_pipeline/run from the
speech, through Wyoming and faster-whisper). It says what Home Assistant answered, what it did by itself, and how long it took."""
import asyncio
import json
import sys
import time
import urllib.parse
import urllib.request
import wave
from pathlib import Path

import websockets

PHRASES = {
    "p1": "attiva un timer di dieci minuti",
    "p2": "dov'è Caterina",
    "p3": "accendi la luce in cucina",
    "p4": "dentista martedì alle quindici",
    "p5": "metti la sveglia alle sette",
    "p1b": "imposta un timer di dieci minuti",
    "p5b": "svegliami alle sette",
}
CLIENT = "http://localhost:8123/"


def post(url, data, token=None, form=False):
    body = urllib.parse.urlencode(data).encode() if form else json.dumps(data).encode()
    headers = {"Content-Type": "application/x-www-form-urlencoded" if form else "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    with urllib.request.urlopen(urllib.request.Request(url, body, headers), timeout=60) as answer:
        return json.loads(answer.read() or b"null")


def get(url, token):
    with urllib.request.urlopen(urllib.request.Request(url, headers={"Authorization": f"Bearer {token}"}), timeout=60) as answer:
        return json.loads(answer.read())


class Ws:
    def __init__(self, socket):
        self.socket, self.id = socket, 0

    async def command(self, kind, **fields):
        self.id += 1
        await self.socket.send(json.dumps({"id": self.id, "type": kind, **fields}))
        while True:
            message = json.loads(await self.socket.recv())
            if message.get("id") == self.id and message.get("type") == "result":
                if not message.get("success"):
                    raise RuntimeError(f"{kind}: {message.get('error')}")
                return message.get("result")


def said(result):
    response = (result or {}).get("response", {})
    speech = response.get("speech", {}).get("plain", {}).get("speech", "")
    code = response.get("data", {}).get("code", "")
    return f"{response.get('response_type')}{' ' + code if code else ''}: «{speech}»"


async def pipeline_run(ws, pipeline, start, audio=None, text=None):
    """assist_pipeline/run; the events as they come, with the seconds from the start (or from the end of the audio)."""
    ws.id += 1
    me = ws.id
    run = {"start_stage": start, "end_stage": "intent", "pipeline": pipeline, "timeout": 60}
    run["input"] = {"sample_rate": 16000} if audio is not None else {"text": text}
    await ws.socket.send(json.dumps({"id": me, "type": "assist_pipeline/run", **run}))
    began = time.monotonic()
    sent_at = None
    events = []
    while True:
        message = json.loads(await asyncio.wait_for(ws.socket.recv(), 90))
        if message.get("id") != me:
            continue
        if message.get("type") == "result":
            if not message.get("success"):
                return [f"refused: {message.get('error')}"]
            continue
        event = message.get("event", {})
        kind, data = event.get("type"), event.get("data") or {}
        stamp = time.monotonic() - (sent_at or began)
        if kind == "run-start" and audio is not None:
            handler = data["runner_data"]["stt_binary_handler_id"]
            for i in range(0, len(audio), 3200):
                await ws.socket.send(bytes([handler]) + audio[i:i + 3200])
                await asyncio.sleep(0.1)
            await ws.socket.send(bytes([handler]))
            sent_at = time.monotonic()
            events.append(f"audio sent ({len(audio) / 32000:.1f} s) in {sent_at - began:.1f} s")
        elif kind == "stt-end":
            events.append(f"heard after {stamp:.1f} s: «{data.get('stt_output', {}).get('text')}»")
        elif kind == "intent-end":
            events.append(f"answered after {stamp:.1f} s: {said(data.get('intent_output'))}")
        elif kind == "error":
            events.append(f"error after {stamp:.1f} s: {data.get('code')} {data.get('message')}")
        elif kind == "run-end":
            return events


async def main():
    url, wavs = sys.argv[1], Path(sys.argv[2])
    stt = len(sys.argv) > 3 and sys.argv[3] == "stt"
    code = post(f"{url}/api/onboarding/users", {"client_id": CLIENT, "name": "Prova", "username": "prova",
                                                "password": "prova-prova-prova", "language": "it"})["auth_code"]
    token = post(f"{url}/auth/token", {"grant_type": "authorization_code", "code": code, "client_id": CLIENT}, form=True)["access_token"]
    config = get(f"{url}/api/config", token)
    print(f"Home Assistant {config['version']}, language {config.get('language')}")
    post(f"{url}/api/states/person.caterina", {"state": "home", "attributes": {"friendly_name": "Caterina"}}, token)
    if stt:
        try:
            flow = post(f"{url}/api/config/config_entries/flow", {"handler": "wyoming", "show_advanced_options": False}, token)
            done = post(f"{url}/api/config/config_entries/flow/{flow['flow_id']}", {"host": "whisper", "port": 10300}, token)
            print(f"Wyoming: {done.get('type')} {done.get('title')} {done.get('errors') or ''}")
            time.sleep(5)
        except OSError as error:
            print(f"Wyoming not added: {error}")
    async with websockets.connect(url.replace("http", "ws") + "/api/websocket", max_size=None) as socket:
        await socket.recv()
        await socket.send(json.dumps({"type": "auth", "access_token": token}))
        assert json.loads(await socket.recv())["type"] == "auth_ok"
        ws = Ws(socket)
        # In Italian Home Assistant makes a kitchen by itself, with the other rooms of a house.
        areas = await ws.command("config/area_registry/list")
        print(f"Areas: {[a['name'] for a in areas]}")
        area = next((a for a in areas if a["name"].lower() == "cucina"), None) or await ws.command("config/area_registry/create", name="Cucina")
        await ws.command("config/entity_registry/update", entity_id="light.luce_cucina", area_id=area["area_id"])
        await ws.command("homeassistant/expose_entity", assistants=["conversation"],
                         entity_ids=["light.luce_cucina", "person.caterina"], should_expose=True)
        print("\nWritten, with conversation/process (language it), as Plancia would send what is in the field:")
        for name, phrase in PHRASES.items():
            before = get(f"{url}/api/states/light.luce_cucina", token)["state"]
            began = time.monotonic()
            result = await ws.command("conversation/process", text=phrase, language="it")
            took = time.monotonic() - began
            after = get(f"{url}/api/states/light.luce_cucina", token)["state"]
            did = f"; the kitchen light went from {before} to {after} by itself" if before != after else ""
            print(f"  {name} «{phrase}» → {said(result)} ({took:.2f} s){did}")
            if after == "on":
                await ws.command("call_service", domain="light", service="turn_off", target={"entity_id": "light.luce_cucina"})
        timers = [s["entity_id"] for s in get(f"{url}/api/states", token) if s["entity_id"].startswith("timer.")]
        print(f"  timers in Home Assistant after the phrases: {timers or 'none'}")
        pipelines = await ws.command("assist_pipeline/pipeline/list")
        preferred = pipelines.get("preferred_pipeline")
        print(f"\nVoice assistants: {[(p['name'], p.get('language'), p.get('stt_engine')) for p in pipelines['pipelines']]}")
        if preferred:
            events = await pipeline_run(ws, preferred, "intent", text=PHRASES["p2"])
            print(f"  assist_pipeline/run from the intent, «{PHRASES['p2']}»: {events}")
        if stt:
            engines = [s["entity_id"] for s in get(f"{url}/api/states", token) if s["entity_id"].startswith("stt.")]
            print(f"\nSpeech to text engines: {engines}")
            if engines:
                created = await ws.command("assist_pipeline/pipeline/create", name="Prova voce", language="it",
                                           conversation_engine="conversation.home_assistant", conversation_language="it",
                                           stt_engine=engines[0], stt_language="it", tts_engine=None, tts_language=None,
                                           tts_voice=None, wake_word_entity=None, wake_word_id=None)
                for name in ("p1", "p2", "p3", "p4", "p5"):
                    for who in ("piper", "espeak"):
                        with wave.open(str(wavs / f"{name}-{who}.wav")) as file:
                            audio = file.readframes(file.getnframes())
                        events = await pipeline_run(ws, created["id"], "stt", audio=audio)
                        print(f"  {name}-{who}: {events}")
                    state = get(f"{url}/api/states/light.luce_cucina", token)["state"]
                    if state == "on":
                        print("    (the kitchen light is on: Home Assistant turned it on by itself)")
                        await ws.command("call_service", domain="light", service="turn_off", target={"entity_id": "light.luce_cucina"})


if __name__ == "__main__":
    asyncio.run(main())
