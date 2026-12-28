"""Fills the calendars of Baikal with invented events and to-dos, over CalDAV, as a phone would.

seed.py <Baikal base, as http://127.0.0.1:18080> <user> <password file>

"Default calendar" gets 3,000 events (some all day, some every week), "Impegni" 300, and "Cose da fare" 1,500 to-dos, half
of them done. Nothing of what is written is printed: only how many, and how long it took.
"""

import hashlib
import http.client
import os
import random
import sys
import time
import urllib.parse
import uuid
from datetime import datetime, timedelta, timezone

BASE, USER = sys.argv[1], sys.argv[2]
with open(sys.argv[3], encoding="utf-8") as f:
    PASSWORD = f.read().strip()

THINGS = [
    "Dentista", "Riunione di condominio", "Cena con Giulia", "Palestra", "Calcetto", "Compleanno di Marco", "Visita dal medico",
    "Colloquio con la maestra", "Revisione dell'auto", "Pranzo dalla nonna", "Corso di inglese", "Aperitivo con i colleghi",
    "Partita della Roma", "Taglio di capelli", "Consegna del progetto", "Telefonata con la banca", "Cinema", "Yoga",
    "Riunione di lavoro", "Festa di Sara", "Volo per Milano", "Treno per Napoli", "Assemblea", "Lezione di chitarra",
]
TODOS = [
    "Comprare il latte", "Chiamare l'idraulico", "Pagare la bolletta della luce", "Portare la giacca in lavanderia",
    "Prenotare il dentista", "Rinnovare la carta d'identità", "Innaffiare le piante", "Scrivere a Luca", "Comprare le lampadine",
    "Cambiare il filtro dell'acqua", "Restituire il libro alla biblioteca", "Fare il cambio degli armadi", "Comprare il pane",
    "Ricordarsi del regalo per la mamma", "Controllare le gomme", "Pulire il frigorifero", "Comprare le batterie",
]


class Dav:
    """One connection, kept open, with the Digest of Baikal."""

    def __init__(self, base):
        url = urllib.parse.urlparse(base)
        self.host, self.port = url.hostname, url.port or 80
        self.connection = http.client.HTTPConnection(self.host, self.port, timeout=60)
        self.challenge = None
        self.count = 0

    def authorization(self, method, path):
        if self.challenge is None:
            return {}
        self.count += 1
        nc = f"{self.count:08x}"
        cnonce = os.urandom(8).hex()
        realm, nonce = self.challenge["realm"], self.challenge["nonce"]
        ha1 = hashlib.md5(f"{USER}:{realm}:{PASSWORD}".encode()).hexdigest()
        ha2 = hashlib.md5(f"{method}:{path}".encode()).hexdigest()
        response = hashlib.md5(f"{ha1}:{nonce}:{nc}:{cnonce}:auth:{ha2}".encode()).hexdigest()
        fields = f'username="{USER}", realm="{realm}", nonce="{nonce}", uri="{path}", qop=auth, nc={nc}, cnonce="{cnonce}", response="{response}"'
        if "opaque" in self.challenge:
            fields += f', opaque="{self.challenge["opaque"]}"'
        return {"Authorization": "Digest " + fields}

    def request(self, method, path, body=None, headers=None):
        for _ in range(3):
            all_headers = dict(headers or {})
            all_headers.update(self.authorization(method, path))
            try:
                self.connection.request(method, path, body=body, headers=all_headers)
                answer = self.connection.getresponse()
                data = answer.read()
            except (http.client.HTTPException, OSError):
                self.connection.close()
                self.connection = http.client.HTTPConnection(self.host, self.port, timeout=60)
                continue
            if answer.status == 401:
                header = answer.getheader("WWW-Authenticate") or ""
                self.challenge = dict(
                    (k.strip(), v.strip().strip('"')) for k, v in (part.split("=", 1) for part in header[len("Digest "):].split(",") if "=" in part)
                )
                continue
            return answer.status, data
        raise RuntimeError(f"{method}: no answer")


def stamp(at):
    return at.astimezone(timezone.utc).strftime("%Y%m%dT%H%M%SZ")


def calendar(component):
    return "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//myGlass//prova Baikal//IT\r\n" + component + "END:VCALENDAR\r\n"


def event(at, rng):
    uid = str(uuid.UUID(int=rng.getrandbits(128)))
    title = rng.choice(THINGS)
    lines = [f"UID:{uid}", f"DTSTAMP:{stamp(datetime(2026, 12, 1, tzinfo=timezone.utc))}", f"SUMMARY:{title}"]
    kind = rng.random()
    if kind < 0.12:
        day = at.date()
        lines += [f"DTSTART;VALUE=DATE:{day:%Y%m%d}", f"DTEND;VALUE=DATE:{day + timedelta(days=1):%Y%m%d}"]
    else:
        lines += [f"DTSTART:{stamp(at)}", f"DTEND:{stamp(at + timedelta(minutes=rng.choice([30, 60, 90, 120])))}"]
        if kind > 0.99:
            lines.append("RRULE:FREQ=WEEKLY;COUNT=20")
    return uid, calendar("BEGIN:VEVENT\r\n" + "".join(line + "\r\n" for line in lines) + "END:VEVENT\r\n")


def todo(n, rng):
    uid = str(uuid.UUID(int=rng.getrandbits(128)))
    lines = [f"UID:{uid}", "DTSTAMP:20261201T080000Z", f"SUMMARY:{rng.choice(TODOS)} ({n})"]
    if n % 2:
        lines += ["STATUS:COMPLETED", f"COMPLETED:{stamp(datetime(2026, 11, 1, tzinfo=timezone.utc) + timedelta(hours=n))}"]
    else:
        lines.append("STATUS:NEEDS-ACTION")
    if n % 7 == 0:
        lines.append(f"DUE;VALUE=DATE:{(datetime(2027, 1, 1) + timedelta(days=n % 90)):%Y%m%d}")
    if n % 11 == 0:
        lines.append("DESCRIPTION:Da fare prima di sabato\\, se si riesce")
    return uid, calendar("BEGIN:VTODO\r\n" + "".join(line + "\r\n" for line in lines) + "END:VTODO\r\n")


def put(dav, collection, items):
    started = time.monotonic()
    for uid, body in items:
        status, _ = dav.request(
            "PUT", f"/dav.php/calendars/{USER}/{collection}/{uid}.ics", body.encode(),
            {"Content-Type": "text/calendar; charset=utf-8", "If-None-Match": "*"},
        )
        if status not in (201, 204):
            raise RuntimeError(f"PUT in {collection}: {status}")
    print(f"seed: {len(items)} in {collection}, {time.monotonic() - started:.1f} s", flush=True)


rng = random.Random(28122026)
dav = Dav(BASE)
start = datetime(2026, 6, 1, 7, tzinfo=timezone.utc)
put(dav, "default", [event(start + timedelta(minutes=rng.randrange(0, 60 * 24 * 570, 30)), rng) for _ in range(3000)])
put(dav, "impegni", [event(start + timedelta(minutes=rng.randrange(0, 60 * 24 * 570, 30)), rng) for _ in range(300)])
put(dav, "cose-da-fare", [todo(n, rng) for n in range(1500)])
