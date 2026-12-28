#!/usr/bin/env python3
"""The invented house of the photo of the car on Plancia's page, in the Home Assistant that myCar's own
.github/home-assistant.sh starts for the run (http://localhost:8123, in Docker, its long-lived token in HA_TOKEN).

  house.py setup         the things (template lights, blinds and sensors over input_* helpers, in a package), a restart,
                         the units and the three rooms
  house.py speak en|it   the same house in that language: the names, the rooms, the dashboard (a "Home" view of sections,
                         one per room, with Home Assistant's own tiles) and the language of the user

Nothing of anybody's: the house is invented, and it lives and dies with the run.
"""
import json
import os
import subprocess
import sys
import time
import urllib.request

import websocket  # websocket-client: myCar's script installs it for its token

HA = "http://localhost:8123"
TOKEN = os.environ["HA_TOKEN"]

# Each room, and in it what it has: (unique id, kind, English, Italian). Two lights on, the rest off; no map, no weather,
# no people, no door, gate, lock or alarm.
ROOMS = [
    ("mdi:sofa", "Living room", "Soggiorno", [
        ("page_living_ceiling", "light", "Ceiling light", "Lampadario"),
        ("page_living_floor", "light", "Floor lamp", "Piantana"),
        ("page_living_blind", "cover", "Blind", "Tapparella"),
        ("page_living_temperature", "sensor", "Temperature", "Temperatura"),
    ]),
    ("mdi:countertop", "Kitchen", "Cucina", [
        ("page_kitchen_island", "light", "Island lamp", "Lampada isola"),
        ("page_kitchen_cabinet", "light", "Cabinet light", "Pensile"),
        ("page_kitchen_thermometer", "sensor", "Thermometer", "Termometro"),
    ]),
    ("mdi:bed", "Bedroom", "Camera", [
        ("page_bedroom_bedside", "light", "Bedside lamp", "Abat-jour"),
        ("page_bedroom_blind", "cover", "Blind", "Tapparella"),
        ("page_bedroom_humidity", "sensor", "Humidity", "Umidità"),
    ]),
]
TITLE = {"en": "Home", "it": "Casa"}
DASHBOARD = "dashboard-home"
# How each thing is when Home Assistant starts: lights on or off and how bright, blinds how open.
LIGHTS = {"page_living_ceiling": (True, 70), "page_living_floor": (False, 45), "page_kitchen_island": (True, 60),
          "page_kitchen_cabinet": (False, 80), "page_bedroom_bedside": (False, 30)}
BLINDS = {"page_living_blind": 40, "page_bedroom_blind": 0}
# Sensors: (value, unit, kind, decimals shown).
SENSORS = {"page_living_temperature": ("21.5", "°C", "temperature", 1),
           "page_kitchen_thermometer": ("22", "°C", "temperature", 0),
           "page_bedroom_humidity": ("48", "%", "humidity", 0)}


def package():
    """The YAML of the house: a package, with Home Assistant's modern template syntax."""
    english = {uid: en for _, _, _, things in ROOMS for uid, _, en, _ in things}
    room = {uid: name for _, name, _, things in ROOMS for uid, *_ in things}
    out = ["input_boolean:"]
    for uid, (on, _) in LIGHTS.items():
        out += [f"  {uid}:", f"    name: {uid}", f"    initial: {'true' if on else 'false'}"]
    out += ["input_number:"]
    for uid, value in [(u, level) for u, (_, level) in LIGHTS.items()] + list(BLINDS.items()):
        out += [f"  {uid}:", f"    name: {uid}", "    min: 0", "    max: 100", "    step: 1", f"    initial: {value}"]
    out += ["template:", "  - light:"]
    for uid in LIGHTS:
        out += [
            f"      - name: {room[uid]} {english[uid].lower()}",
            f"        unique_id: {uid}",
            f"        state: \"{{{{ is_state('input_boolean.{uid}', 'on') }}}}\"",
            f"        level: \"{{{{ (states('input_number.{uid}') | float(0) * 2.55) | round(0) | int }}}}\"",
            "        turn_on:",
            "          - action: input_boolean.turn_on",
            f"            target: {{entity_id: input_boolean.{uid}}}",
            "        turn_off:",
            "          - action: input_boolean.turn_off",
            f"            target: {{entity_id: input_boolean.{uid}}}",
            "        set_level:",
            "          - action: input_number.set_value",
            f"            target: {{entity_id: input_number.{uid}}}",
            "            data: {value: \"{{ (brightness / 2.55) | round(0) }}\"}",
            "          - action: input_boolean.turn_on",
            f"            target: {{entity_id: input_boolean.{uid}}}",
        ]
    out += ["    cover:"]
    for uid in BLINDS:
        out += [
            f"      - name: {room[uid]} {english[uid].lower()}",
            f"        unique_id: {uid}",
            "        device_class: blind",
            f"        position: \"{{{{ states('input_number.{uid}') | int(0) }}}}\"",
            "        open_cover:",
            "          - action: input_number.set_value",
            f"            target: {{entity_id: input_number.{uid}}}",
            "            data: {value: 100}",
            "        close_cover:",
            "          - action: input_number.set_value",
            f"            target: {{entity_id: input_number.{uid}}}",
            "            data: {value: 0}",
            "        set_cover_position:",
            "          - action: input_number.set_value",
            f"            target: {{entity_id: input_number.{uid}}}",
            "            data: {value: \"{{ position }}\"}",
        ]
    out += ["    sensor:"]
    for uid, (value, unit, kind, _) in SENSORS.items():
        out += [
            f"      - name: {room[uid]} {english[uid].lower()}",
            f"        unique_id: {uid}",
            f"        state: \"{value}\"",
            f"        unit_of_measurement: \"{unit}\"",
            f"        device_class: {kind}",
            "        state_class: measurement",
        ]
    return "\n".join(out) + "\n"


def docker(*args, stdin=None):
    return subprocess.run(["docker", "exec", "-i", "homeassistant", *args], input=stdin, text=True,
                          capture_output=True, check=True).stdout


def get(path):
    request = urllib.request.Request(HA + path, headers={"Authorization": f"Bearer {TOKEN}"})
    with urllib.request.urlopen(request, timeout=10) as reply:
        return json.load(reply)


class Socket:
    """Home Assistant's WebSocket API, one question at a time."""

    def __init__(self):
        self.ws = websocket.create_connection(HA.replace("http", "ws", 1) + "/api/websocket", timeout=60)
        self.ws.recv()
        self.ws.send(json.dumps({"type": "auth", "access_token": TOKEN}))
        reply = json.loads(self.ws.recv())
        if reply.get("type") != "auth_ok":
            raise SystemExit(f"Home Assistant refused the token: {reply.get('type')}")
        self.n = 0

    def __call__(self, kind, **data):
        self.n += 1
        self.ws.send(json.dumps({"id": self.n, "type": kind, **data}))
        while True:
            reply = json.loads(self.ws.recv())
            if reply.get("id") == self.n and reply.get("type") == "result":
                break
        if not reply.get("success"):
            raise SystemExit(f"{kind}: {reply.get('error')}")
        return reply.get("result")


def ours(ws):
    """unique id -> entity id, for the things of the house that Home Assistant has."""
    return {e["unique_id"]: e["entity_id"] for e in ws("config/entity_registry/list")
            if e.get("platform") == "template" and str(e.get("unique_id", "")).startswith("page_")}


def everything():
    return [uid for _, _, _, things in ROOMS for uid, *_ in things]


def area_of(areas, *names):
    wanted = {name.casefold() for name in names}
    return next((a for a in areas if a["name"].casefold() in wanted), None)


def setup():
    docker("sh", "-c", "cat > /config/page_house.yaml", stdin=package())
    configuration = docker("cat", "/config/configuration.yaml")
    if "page_house.yaml" not in configuration:
        if any(line.startswith("homeassistant:") for line in configuration.splitlines()):
            raise SystemExit("configuration.yaml has a homeassistant: key of its own: the package would not be read")
        docker("sh", "-c", "cat >> /config/configuration.yaml",
               stdin="\nhomeassistant:\n  packages:\n    page: !include page_house.yaml\n")
    print(docker("cat", "/config/configuration.yaml"))
    subprocess.run(["docker", "restart", "homeassistant"], check=True, capture_output=True)
    found, ws = {}, None
    for _ in range(150):
        time.sleep(2)
        try:
            get("/api/config")
            ws = ws or Socket()
            found = ours(ws)
        except Exception:  # Still starting: the API, then the template integration.
            ws = None
            continue
        if len(found) == len(everything()):
            break
    missing = [uid for uid in everything() if uid not in found]
    if missing:
        log = subprocess.run(["docker", "logs", "homeassistant"], text=True, capture_output=True).stdout
        print("\n".join(line for line in log.splitlines() if "ERROR" in line or "template" in line.lower())[-6000:])
        raise SystemExit(f"Home Assistant made no entity of {', '.join(missing)}")
    print(f"Home Assistant {get('/api/config')['version']}: the {len(found)} things of the house are there")
    # Metric, whatever the runner's address says: 21.5 °C stays 21.5 °C.
    ws("config/core/update", unit_system="metric", country="IT", currency="EUR", time_zone="Europe/Rome")
    areas = ws("config/area_registry/list")
    for icon, en, it, _ in ROOMS:
        area = area_of(areas, en, it)
        if area:
            ws("config/area_registry/update", area_id=area["area_id"], name=en, icon=icon)
        else:
            ws("config/area_registry/create", name=en, icon=icon)


def speak(language):
    ws = Socket()
    found = ours(ws)
    areas = ws("config/area_registry/list")
    sections = []
    for icon, en, it, things in ROOMS:
        name = en if language == "en" else it
        area = area_of(areas, en, it)
        if not area:
            raise SystemExit(f"no room {en}: house.py setup first")
        ws("config/area_registry/update", area_id=area["area_id"], name=name)
        cards = [{"type": "heading", "heading": name, "heading_style": "title", "icon": icon}]
        for uid, kind, thing_en, thing_it in things:
            ws("config/entity_registry/update", entity_id=found[uid], area_id=area["area_id"],
               name=thing_en if language == "en" else thing_it)
            if uid in SENSORS:  # 22 °C, not 22.0 °C
                ws("config/entity_registry/update", entity_id=found[uid], options_domain="sensor",
                   options={"display_precision": SENSORS[uid][3]})
            tile = {"type": "tile", "entity": found[uid]}
            if kind == "light":
                tile["features"] = [{"type": "light-brightness"}]
            elif kind == "cover":
                tile["features"] = [{"type": "cover-position"}]
            cards.append(tile)
        sections.append({"type": "grid", "cards": cards})
    # A dashboard of its own, which the user opens first: Home Assistant's new Overview is the default otherwise, and
    # myCar opens what Home Assistant opens by itself (core's default_panel, of the user, then of the system).
    boards = {b["url_path"]: b for b in ws("lovelace/dashboards/list")}
    looks = {"title": TITLE[language], "icon": "mdi:home-outline", "require_admin": False, "show_in_sidebar": True}
    if DASHBOARD in boards:
        ws("lovelace/dashboards/update", dashboard_id=boards[DASHBOARD]["id"], **looks)
    else:
        ws("lovelace/dashboards/create", url_path=DASHBOARD, mode="storage", **looks)
    ws("lovelace/config/save", url_path=DASHBOARD, config={"title": TITLE[language], "views": [
        {"title": TITLE[language], "path": "home", "type": "sections", "max_columns": 3, "sections": sections}]})
    ws("frontend/set_user_data", key="core", value={"default_panel": DASHBOARD})
    ws("frontend/set_user_data", key="language", value={
        "language": language, "number_format": "language", "time_format": "language", "date_format": "language",
        "first_weekday": "language", "time_zone": "local"})
    ws("config/core/update", language=language)
    for state in get("/api/states"):
        if state["entity_id"] in found.values():
            a = state["attributes"]
            extra = a.get("brightness", a.get("current_position", ""))
            print(f"{language}: {state['entity_id']} = {state['state']} {extra} {a.get('unit_of_measurement', '')}"
                  f" \"{a.get('friendly_name')}\"")


if __name__ == "__main__":
    if sys.argv[1:2] == ["setup"]:
        setup()
    elif sys.argv[1:2] == ["speak"] and sys.argv[2:3] in (["en"], ["it"]):
        speak(sys.argv[2])
    else:
        raise SystemExit(__doc__)
