"""Makes a Home Assistant just started ready without hands, through its own APIs, as its pages would.

ha.py <Home Assistant, as http://127.0.0.1:8123> <folder> <Baikal through the proxy> <Baikal straight> <user>

In <folder>: "password" (of the user of Baikal, written by the workflow), and here "token", a long-lived token of Home
Assistant for the door. The person of Home Assistant, its password, the tokens: made here, for this machine, and never printed.
Then the integrations: CalDAV with the user of Baikal, tried first with the addresses a person may write, and a Local To-do
list, "Elenco locale" (the shopping list comes with the end of the onboarding). What is printed: what each address gave, and
the lists and calendars that Home Assistant has at the end.
"""

import base64
import json
import os
import secrets
import socket
import struct
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

HA, FOLDER, THROUGH, STRAIGHT, USER = sys.argv[1:6]
CLIENT = HA + "/"
with open(os.path.join(FOLDER, "password"), encoding="utf-8") as f:
    DAV_PASSWORD = f.read().strip()


def mask(secret):
    if os.environ.get("GITHUB_ACTIONS") == "true":
        print(f"::add-mask::{secret}", flush=True)


def call(method, path, body=None, token=None, form=False):
    data = None
    headers = {}
    if body is not None:
        if form:
            data = urllib.parse.urlencode(body).encode()
            headers["Content-Type"] = "application/x-www-form-urlencoded"
        else:
            data = json.dumps(body).encode()
            headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    request = urllib.request.Request(HA + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=60) as answer:
            text = answer.read().decode()
            return answer.status, json.loads(text) if text else None
    except urllib.error.HTTPError as e:
        text = e.read().decode()
        try:
            return e.code, json.loads(text)
        except ValueError:
            return e.code, text


class Socket:
    """Just enough of a WebSocket for the API of Home Assistant."""

    def __init__(self, token):
        url = urllib.parse.urlparse(HA)
        self.sock = socket.create_connection((url.hostname, url.port), timeout=60)
        key = base64.b64encode(os.urandom(16)).decode()
        self.sock.sendall(
            f"GET /api/websocket HTTP/1.1\r\nHost: {url.netloc}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
            f"Sec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n\r\n".encode()
        )
        self.rest = b""
        while b"\r\n\r\n" not in self.rest:
            self.rest += self.sock.recv(4096)
        head, self.rest = self.rest.split(b"\r\n\r\n", 1)
        if b" 101 " not in head.split(b"\r\n")[0]:
            raise RuntimeError("no WebSocket")
        self.last = 0
        assert self.receive()["type"] == "auth_required"
        self.send({"type": "auth", "access_token": token})
        if self.receive()["type"] != "auth_ok":
            raise RuntimeError("the token was refused")

    def send(self, message):
        data = json.dumps(message).encode()
        head = bytearray([0x81])
        if len(data) < 126:
            head.append(0x80 | len(data))
        elif len(data) < 65536:
            head.append(0x80 | 126)
            head += struct.pack(">H", len(data))
        else:
            head.append(0x80 | 127)
            head += struct.pack(">Q", len(data))
        key = os.urandom(4)
        self.sock.sendall(bytes(head) + key + bytes(b ^ key[i % 4] for i, b in enumerate(data)))

    def take(self, n):
        while len(self.rest) < n:
            chunk = self.sock.recv(65536)
            if not chunk:
                raise EOFError
            self.rest += chunk
        out, self.rest = self.rest[:n], self.rest[n:]
        return out

    def receive(self):
        message = b""
        while True:
            first, second = self.take(2)
            n = second & 0x7F
            if n == 126:
                n = struct.unpack(">H", self.take(2))[0]
            elif n == 127:
                n = struct.unpack(">Q", self.take(8))[0]
            payload = self.take(n)
            if first & 0x0F == 8:
                raise EOFError
            if first & 0x0F in (9, 10):
                continue
            message += payload
            if first & 0x80:
                return json.loads(message)

    def ask(self, type, **fields):
        self.last += 1
        self.send({"id": self.last, "type": type, **fields})
        while True:
            answer = self.receive()
            if answer.get("id") == self.last and answer.get("type") == "result":
                if not answer.get("success"):
                    raise RuntimeError(f"{type}: {answer.get('error', {}).get('code')}")
                return answer.get("result")


# Home Assistant answers once its HTTP is up.
for _ in range(180):
    try:
        status, steps = call("GET", "/api/onboarding")
        if status == 200:
            break
    except (urllib.error.URLError, ConnectionError, OSError):
        pass
    time.sleep(1)
else:
    sys.exit("Home Assistant did not start")
print("Home Assistant: up, onboarding", [s["step"] for s in steps if not s["done"]], flush=True)

person = secrets.token_urlsafe(18)
mask(person)
status, made = call("POST", "/api/onboarding/users", {
    "client_id": CLIENT, "name": "Prova", "username": "prova", "password": person, "language": "it",
})
assert status == 200, (status, made)
status, tokens = call("POST", "/auth/token", {"grant_type": "authorization_code", "code": made["auth_code"], "client_id": CLIENT}, form=True)
assert status == 200, status
access = tokens["access_token"]
mask(access)
for step in ("core_config", "analytics"):
    status, _ = call("POST", f"/api/onboarding/{step}", {}, token=access)
    assert status == 200, (step, status)
status, _ = call("POST", "/api/onboarding/integration", {"client_id": CLIENT, "redirect_uri": CLIENT + "?auth_callback=1"}, token=access)
assert status == 200, ("integration", status)

ws = Socket(access)
door = ws.ask("auth/long_lived_access_token", client_name="Plancia (prova)", lifespan=1)
mask(door)
with open(os.path.join(FOLDER, "token"), "w", encoding="utf-8") as f:
    f.write(door)
os.chmod(os.path.join(FOLDER, "token"), 0o600)
print("Home Assistant: onboarded, Italian, a token for the door", flush=True)


def flow(handler, data):
    status, form = call("POST", "/api/config/config_entries/flow", {"handler": handler, "show_advanced_options": False}, token=access)
    assert status == 200, (handler, status, form)
    if form.get("type") != "form":
        return form
    status, done = call("POST", f"/api/config/config_entries/flow/{form['flow_id']}", data, token=access)
    assert status == 200, (handler, status, done)
    return done


def entities_of(entry):
    return sorted(e["entity_id"] for e in ws.ask("config/entity_registry/list") if e.get("config_entry_id") == entry)


# What a person may write as the address of Baikal, and what Home Assistant says to each.
straight = STRAIGHT.rstrip("/")
tried = [
    (straight + "/dav.php/", DAV_PASSWORD),
    (straight + "/dav.php", DAV_PASSWORD),
    (straight + "/", DAV_PASSWORD),
    (straight, DAV_PASSWORD),
    (straight + "/cal.php/", DAV_PASSWORD),
    (straight + "/.well-known/caldav", DAV_PASSWORD),
    (straight + f"/dav.php/calendars/{USER}/", DAV_PASSWORD),
    (straight + f"/dav.php/calendars/{USER}/note/", DAV_PASSWORD),
    (straight + "/dav.php/", "sbagliata"),
]
for url, password in tried:
    done = flow("caldav", {"url": url, "username": USER, "password": password, "verify_ssl": True})
    shown = url.replace(straight, "<Baikal>") + ("" if password == DAV_PASSWORD else " (wrong password)")
    if done.get("type") == "create_entry":
        entry = done["result"]["entry_id"]
        time.sleep(4)
        found = entities_of(entry)
        print(f"address {shown}: made, {len(found)} entities: {' '.join(found)}", flush=True)
        status, _ = call("DELETE", f"/api/config/config_entries/entry/{entry}", token=access)
        assert status == 200, status
    else:
        print(f"address {shown}: {done.get('type')} {done.get('errors') or done.get('reason')}", flush=True)
time.sleep(2)

done = flow("caldav", {"url": THROUGH, "username": USER, "password": DAV_PASSWORD, "verify_ssl": True})
assert done.get("type") == "create_entry", done
done = flow("local_todo", {"todo_list_name": "Elenco locale"})
assert done.get("type") == "create_entry", done

for _ in range(60):
    states = ws.ask("get_states")
    lists = [s for s in states if s["entity_id"].startswith("todo.")]
    if len(lists) >= 6 and all(s["state"] not in ("unknown", "unavailable") for s in lists):
        break
    time.sleep(1)
for s in states:
    if s["entity_id"].split(".")[0] in ("todo", "calendar"):
        print(f"{s['entity_id']}: \"{s['attributes'].get('friendly_name')}\", state {s['state']}, features {s['attributes'].get('supported_features')}", flush=True)
