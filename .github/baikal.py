#!/usr/bin/env python3
"""Only to try (the groups apps-baikal… of preview-release.py): a Baïkal server of its own on the machine of the run, as a person
keeps one at home, with thousands of events made up here.

  baikal.py serve <folder>      starts it with docker, makes its user, its calendars and its events, and says so in <folder>
  baikal.py made <day>          only says what the generator makes, as if today were <day> (YYYY-MM-DD), with no server

It is the real one: the image of ckulka/baikal, known by its digest, with Baïkal 0.10.1 and sabre/dav in it. It is set up without
hands, as its install page would leave it: its baikal.yaml and its SQLite with a user, written here; then its calendars are made
and filled as a client does it, with MKCALENDAR and PUT, so that Baïkal itself works out what it keeps of each. Only on 127.0.0.1:
the emulator reaches it through adb reverse. The user and the password are made up on this machine, and go away with it: the
password is in <folder>/login.json, and is printed nowhere.

The events are always the same ones (a fixed seed), around the day on which they are made: eight years of them, six back and two
ahead, and in the year before and the year after more than three thousand times. Some are singles, some repeat (every week for
years, every working day, every year, with times moved and times taken away), of the whole day, of more days, past midnight, in
other time zones, cancelled, said no to, with no title, with long titles, accents and emoji, with places. Tomorrow has more
than twelve. What was made, and what of it should be seen on which day, is in <folder>/made.json: no word of it goes anywhere
but this machine, the server and the emulator.
"""
import calendar
import datetime as dt
import hashlib
import http.client
import json
import os
import random
import re
import secrets
import subprocess
import sys
import threading
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from zoneinfo import ZoneInfo

IMAGE = "ckulka/baikal:0.10.1-nginx@sha256:434bdd162247cc6aa6f878c9b4dce6216e39e79526b980453b13812d5f8ebf4b"
NAME = "baikal"
PORT = 8800
ROOT = "/dav.php"
REALM = "BaikalDAV"
USER, EMAIL, PERSON = "lucia", "lucia@example.org", "Lucia Prova"
HOME = ZoneInfo("Europe/Rome")
SEED = 2026
# The collections of the user: what each is called, its colour, and what it keeps.
COLLECTIONS = {
    "casa": ("Casa", "#2E7D32", "VEVENT"),
    "lavoro": ("Lavoro", "#1565C0", "VEVENT"),
    "compleanni": ("Compleanni", "#C2185B", "VEVENT"),
    "bici": ("Bici", "#EF6C00", "VEVENT"),
    "cose": ("Cose da fare", "#6A1B9A", "VTODO"),
    "note": ("Note", "#455A64", "VJOURNAL"),
}
CALENDARS = [key for key, (_, _, kind) in COLLECTIONS.items() if kind == "VEVENT"]
# How many come together: php-fpm in the image has five.
TOGETHER = 4

# The time zones that some events are written in, as a client writes them.
ZONES = {
    "Europe/Rome": """BEGIN:VTIMEZONE
TZID:Europe/Rome
BEGIN:DAYLIGHT
TZOFFSETFROM:+0100
TZOFFSETTO:+0200
TZNAME:CEST
DTSTART:19700329T020000
RRULE:FREQ=YEARLY;BYMONTH=3;BYDAY=-1SU
END:DAYLIGHT
BEGIN:STANDARD
TZOFFSETFROM:+0200
TZOFFSETTO:+0100
TZNAME:CET
DTSTART:19701025T030000
RRULE:FREQ=YEARLY;BYMONTH=10;BYDAY=-1SU
END:STANDARD
END:VTIMEZONE""",
    "America/New_York": """BEGIN:VTIMEZONE
TZID:America/New_York
BEGIN:DAYLIGHT
TZOFFSETFROM:-0500
TZOFFSETTO:-0400
TZNAME:EDT
DTSTART:20070311T020000
RRULE:FREQ=YEARLY;BYMONTH=3;BYDAY=2SU
END:DAYLIGHT
BEGIN:STANDARD
TZOFFSETFROM:-0400
TZOFFSETTO:-0500
TZNAME:EST
DTSTART:20071104T020000
RRULE:FREQ=YEARLY;BYMONTH=11;BYDAY=1SU
END:STANDARD
END:VTIMEZONE""",
    "Asia/Tokyo": """BEGIN:VTIMEZONE
TZID:Asia/Tokyo
BEGIN:STANDARD
TZOFFSETFROM:+0900
TZOFFSETTO:+0900
TZNAME:JST
DTSTART:19700101T000000
END:STANDARD
END:VTIMEZONE""",
}

# The words of the events: Italian, made up, some with accents and emoji.
HOME_TITLES = ["Spesa al mercato", "Cena con gli amici", "Cinema", "Pizza con i cugini", "Telefonata alla nonna", "Visita medica",
               "Parrucchiere", "Lavatrice nuova: consegna", "Idraulico", "Riunione di condominio", "Corso di cucina", "Biblioteca",
               "Teatro", "Mostra al museo", "Caffè con Sara", "Pranzo dai suoceri", "Aperitivo 🍹", "Yoga", "Piscina", "Mercatino",
               "Cena di compleanno 🎂", "Gita al lago", "Veterinario per Briciola", "Ritiro analisi", "Commercialista",
               "Banca: firma mutuo", "Farmacia", "Festa di quartiere 🎉", "Concerto", "Lezione di chitarra", "Città vecchia: visita guidata",
               "Perché no? Serata giochi", "Più tardi: cena da Niccolò", "Ottico", "Giardiniere", "Pulizia caldaia"]
WORK_TITLES = ["Riunione di progetto", "Revisione del codice", "Colloquio", "Presentazione al cliente", "Pranzo di lavoro",
               "Formazione sicurezza", "Call con il fornitore", "Consegna rapporto", "Inventario", "Riunione budget",
               "Workshop di design", "Analisi dei requisiti", "Verifica qualità", "Pianificazione trimestrale", "Demo del prodotto",
               "Uno a uno con Marco", "Retrospettiva", "Audit interno", "Visita in cantiere 🏗️", "Trasferta a Torino"]
BIKE_TITLES = ["Giro in bici 🚴", "Uscita con il gruppo", "Salita al San Luca", "Manutenzione bici", "Gran fondo", "Giro dei colli",
               "Pedalata al mare", "Cronometro sociale"]
TRAINING = ["Allenamento", "Allenamento in piscina", "Allenamento di corsa", "Allenamento con Paolo"]
PLACES = ["Via Indipendenza 21, Bologna", "Piazza Maggiore", "Trattoria Da Bruno", "Ospedale Maggiore", "Centro commerciale Lame",
          "Palazzo Re Enzo", "Bar Pasticceria Gallo", "Stazione Centrale", "Ufficio, sala riunioni 2", "Teatro Comunale",
          "Parco della Montagnola", "Piscina Sterlino", "Cinema Lumière", "Biblioteca Salaborsa", "Casa dei nonni, Imola",
          "Lungomare di Cesenatico", "Officina ciclistica Raggi", "Coworking Kilowatt"]
FRIENDS = ["Matteo", "Giulia", "Paolo", "Sara", "Francesca", "Davide", "Chiara", "Luca", "Elisa", "Marco", "Valentina", "Andrea",
           "Martina", "Simone", "Federica", "Lorenzo", "Alessia", "Riccardo", "Ilaria", "Tommaso", "Beatrice", "Gabriele", "Noemi",
           "Pietro", "Aurora", "Filippo", "Ginevra", "Edoardo", "Vittoria", "Emanuele", "Rebecca", "Nicolò", "Arianna", "Jacopo",
           "Camilla", "Leonardo", "Margherita", "Samuele", "Irene", "Zio Ugo"]
WEEKDAYS = ["lunedì", "martedì", "mercoledì", "giovedì", "venerdì", "sabato", "domenica"]


class Made:
    """What the generator makes: the files for the server, and what of each should be seen, on which days."""

    def __init__(self, today):
        self.today = today
        self.objects = []  # (collection, uid, text of the file)
        self.times = []  # one for each time of an event: (begin, end, whole days, title, place, shown, collection, uid)
        self.uids = {}  # uid: what it is, for the probes
        self.zones = set()

    def add(self, collection, uid, components, times=(), kind=None):
        zones = "".join(ZONES[zone] + "\n" for zone in sorted(self.zones_of(components)))
        text = "BEGIN:VCALENDAR\nVERSION:2.0\nPRODID:-//myGlass prove//Baikal//IT\nCALSCALE:GREGORIAN\n" + zones + components + "END:VCALENDAR\n"
        self.objects.append((collection, uid, fold(text)))
        self.times += [(*one, collection, uid) for one in times]
        if kind:
            self.uids[uid] = kind

    @staticmethod
    def zones_of(components):
        return set(re.findall(r";TZID=([\w/]+)", components))


def fold(text):
    """CRLF, and lines no longer than 75 octets, never cut inside a letter."""
    out = []
    for line in text.split("\n"):
        raw, first = line.encode(), True
        while raw:
            room = 75 if first else 74
            cut = len(raw) if len(raw) <= room else room
            while cut < len(raw) and (raw[cut] & 0xC0) == 0x80:
                cut -= 1
            out.append((b"" if first else b" ") + raw[:cut])
            raw, first = raw[cut:], False
    return b"\r\n".join(out).decode() + "\r\n"


def escape(text):
    return text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n")


def local(day, hour, minute=0, zone=HOME):
    return dt.datetime.combine(day, dt.time(hour, minute), zone)


def stamp(moment):
    return moment.strftime("%Y%m%dT%H%M%S")


def utc(moment):
    return moment.astimezone(dt.timezone.utc).strftime("%Y%m%dT%H%M%SZ")


def when(begin, end, whole=False):
    """DTSTART and DTEND: of whole days as dates, the last day not in them; else in the zone of [begin]."""
    if whole:
        return f"DTSTART;VALUE=DATE:{begin:%Y%m%d}\nDTEND;VALUE=DATE:{end:%Y%m%d}\n"
    if begin.tzinfo is dt.timezone.utc:
        return f"DTSTART:{utc(begin)}\nDTEND:{utc(end)}\n"
    if begin.tzinfo is None:
        return f"DTSTART:{stamp(begin)}\nDTEND:{stamp(end)}\n"
    return f"DTSTART;TZID={begin.tzinfo.key}:{stamp(begin)}\nDTEND;TZID={end.tzinfo.key}:{stamp(end)}\n"


def epoch(moment):
    """Seconds of UTC; whole days are midnights of UTC, as Android writes them; a floating time is on the clock of the phone."""
    if isinstance(moment, dt.datetime):
        return int((moment if moment.tzinfo else moment.replace(tzinfo=HOME)).timestamp())
    return calendar.timegm(moment.timetuple())


def vevent(uid, begin, end, title=None, place=None, whole=False, more="", recurrence=None):
    lines = f"BEGIN:VEVENT\nUID:{uid}\nDTSTAMP:20261201T080000Z\n"
    if recurrence is not None:
        lines += (f"RECURRENCE-ID;VALUE=DATE:{recurrence:%Y%m%d}\n" if whole else f"RECURRENCE-ID;TZID={recurrence.tzinfo.key}:{stamp(recurrence)}\n")
    lines += when(begin, end, whole)
    if title is not None:
        lines += f"SUMMARY:{escape(title)}\n"
    if place:
        lines += f"LOCATION:{escape(place)}\n"
    return lines + more + "END:VEVENT\n"


def expand(first, last, rule, lo, hi):
    """The days of a rule that this file knows, from the day [first] to [last] (included), between [lo] and [hi]: a list of dates."""
    kind, days, day = rule[0], [], max(first, lo)
    while day <= min(last, hi):
        if kind == "daily":
            hit = True
        elif kind == "weekly":
            weeks = ((day - first).days + first.weekday() - day.weekday()) // 7
            hit = day.weekday() in rule[1] and weeks % rule[2] == 0
        elif kind == "monthly":
            hit = day.day == rule[1]
        elif kind == "nth":
            hit = day.weekday() == rule[1] and (day.day - 1) // 7 == rule[2] - 1
        else:
            hit = (day.month, day.day) == (first.month, first.day)
        if hit:
            days.append(day)
        day += dt.timedelta(days=1)
    return days


RULES = {"daily": lambda rule: "FREQ=DAILY",
         "weekly": lambda rule: f"FREQ=WEEKLY;{'INTERVAL=%d;' % rule[2] if rule[2] > 1 else ''}BYDAY={','.join(['MO', 'TU', 'WE', 'TH', 'FR', 'SA', 'SU'][d] for d in sorted(rule[1]))}",
         "monthly": lambda rule: f"FREQ=MONTHLY;BYMONTHDAY={rule[1]}",
         "nth": lambda rule: f"FREQ=MONTHLY;BYDAY={rule[2]}{['MO', 'TU', 'WE', 'TH', 'FR', 'SA', 'SU'][rule[1]]}",
         "yearly": lambda rule: "FREQ=YEARLY"}


def series(made, collection, uid, title, first, rule, start=None, minutes=60, place=None, last=None, gone=(), moved=None, zone=HOME,
           whole=False, rdates=(), more="", kind=None):
    """One that repeats: from the day [first], at [start] (hours, minutes) in [zone], for [minutes]; or of whole days. Until [last]
    (a day), or for ever. The days of [gone] are taken away (EXDATE); [moved] is {a day: (new day, hours, minutes, title, status)}
    of times that were changed, each written as an event of its own (RECURRENCE-ID). [rdates] are days more (RDATE)."""
    lo, hi = made.today - dt.timedelta(days=365 * 8 + 30), made.today + dt.timedelta(days=365 * 3)
    end_day = last or hi
    days = expand(first, end_day, rule, lo, hi) if rule else [first]
    gone = set(gone)
    moved = moved or {}
    if rule:
        line = "RRULE:" + RULES[rule[0]](rule)
        if last:
            line += f";UNTIL={last:%Y%m%d}" if whole else f";UNTIL={utc(local(last, 23, 59, zone))}"
        more = line + "\n" + more
    if gone:
        more += "".join(f"EXDATE;VALUE=DATE:{day:%Y%m%d}\n" if whole else f"EXDATE;TZID={zone.key}:{stamp(local(day, *start, zone))}\n"
                        for day in sorted(gone))
    if rdates:
        more += "".join(f"RDATE;VALUE=DATE:{day:%Y%m%d}\n" if whole else f"RDATE;TZID={zone.key}:{stamp(local(day, *start, zone))}\n"
                        for day in rdates if day != first)
    if whole:
        main = vevent(uid, first, first + dt.timedelta(days=1), title, place, True, more)
    else:
        begin = local(first, *start, zone)
        main = vevent(uid, begin, begin + dt.timedelta(minutes=minutes), title, place, False, more)
    times, overrides = [], ""
    for day in sorted(set(days) | set(rdates)):
        if day in gone:
            continue
        if day in moved:
            new_day, hour, minute, new_title, status = moved[day]
            if whole:
                overrides += vevent(uid, new_day, new_day + dt.timedelta(days=1), new_title, place, True, f"STATUS:{status}\n" if status else "", day)
                times.append((epoch(new_day), epoch(new_day + dt.timedelta(days=1)), True, new_title, place, status != "CANCELLED"))
            else:
                begin = local(new_day, hour, minute, zone)
                overrides += vevent(uid, begin, begin + dt.timedelta(minutes=minutes), new_title, place, False,
                                    f"STATUS:{status}\n" if status else "", local(day, *start, zone))
                times.append((epoch(begin), epoch(begin + dt.timedelta(minutes=minutes)), False, new_title, place, status != "CANCELLED"))
            continue
        if whole:
            times.append((epoch(day), epoch(day + dt.timedelta(days=1)), True, title, place, True))
        else:
            begin = local(day, *start, zone)
            times.append((epoch(begin), epoch(begin + dt.timedelta(minutes=minutes)), False, title, place, True))
    made.add(collection, uid, main + overrides, times, kind)


def generate(today):
    """All of it, always the same around [today], a date of Rome."""
    rng = random.Random(SEED)
    made = Made(today)
    day = dt.timedelta(days=1)
    counter = iter(range(1, 10 ** 6))
    uid = lambda what: f"prova-{what}-{next(counter):05d}@baikal.example"

    def single(collection, title, begin, end, place=None, whole=False, more="", kind=None, shown=True):
        one = uid(collection)
        made.add(collection, one, vevent(one, begin, end, title, place, whole, more), [(epoch(begin), epoch(end), whole, title, place, shown)], kind)
        return one

    # Every day of six years back and two ahead: some events, more of them in the past and fewer the further ahead.
    first_day, last_day = today - dt.timedelta(days=365 * 6), today + dt.timedelta(days=365 * 2)
    on = first_day
    while on < last_day:
        ahead = (on - today).days
        weights = [6, 16, 30, 26, 13, 9] if ahead < 0 else ([16, 26, 28, 18, 8, 4] if ahead < 365 else [45, 30, 15, 7, 3, 0])
        weekend = on.weekday() >= 5
        for _ in range(rng.choices(range(6), weights)[0]):
            pick = rng.random()
            if not weekend and pick < 0.4:
                collection, title = "lavoro", rng.choice(WORK_TITLES)
            elif weekend and pick < 0.25:
                collection, title = "bici", rng.choice(BIKE_TITLES)
            else:
                collection, title = "casa", rng.choice(HOME_TITLES)
            if rng.random() < 0.05:
                collection, title = "casa", rng.choice(TRAINING)
            hour, minute = rng.randint(7, 20), rng.choice((0, 15, 30, 45))
            minutes = rng.choice((30, 45, 60, 60, 90, 120))
            place = rng.choice(PLACES) if rng.random() < 0.45 else None
            kind = rng.random()
            if kind < 0.06:
                single(collection, title, on, on + day, place, whole=True)
            elif kind < 0.075:
                single(collection, rng.choice(["Ferie", "Vacanza in Puglia ☀️", "Settimana bianca", "Fiera a Verona"]), on,
                       on + dt.timedelta(days=rng.randint(2, 6)), place, whole=True)
            elif kind < 0.085:
                begin = local(on, 9)
                single("lavoro", "Convegno a Milano", begin, local(on + dt.timedelta(days=rng.randint(1, 2)), 18), "Fiera Milano City")
            elif kind < 0.105:
                begin = local(on, rng.randint(21, 23), rng.choice((0, 30)))
                single(collection, rng.choice(["Festa", "Concerto", "Serata al circolo", "Cena lunga"]), begin,
                       begin + dt.timedelta(minutes=rng.choice((150, 180, 240))), place)
            elif kind < 0.125:
                zone = rng.choice([ZoneInfo("America/New_York"), ZoneInfo("Asia/Tokyo"), dt.timezone.utc])
                begin = dt.datetime.combine(on, dt.time(rng.randint(8, 17)), zone)
                single("lavoro", rng.choice(["Call con New York", "Call con Tokyo", "Riunione con l'estero"]), begin, begin + dt.timedelta(hours=1))
            elif kind < 0.135:
                begin = dt.datetime.combine(on, dt.time(hour, minute))
                single(collection, title, begin, begin + dt.timedelta(minutes=minutes), place)
            elif kind < 0.155:
                begin = local(on, hour, minute)
                single(collection, title, begin, begin + dt.timedelta(minutes=minutes), place, more="STATUS:CANCELLED\n", shown=False)
            elif kind < 0.175:
                begin = local(on, hour, minute)
                single("lavoro", rng.choice(["Webinar commerciale", "Riunione allargata", "Evento aziendale"]), begin, begin + dt.timedelta(minutes=minutes),
                       place, more=invited("DECLINED"), shown=False)
            elif kind < 0.195:
                begin = local(on, hour, minute)
                single("lavoro", rng.choice(["Riunione con la direzione", "Formazione"]), begin, begin + dt.timedelta(minutes=minutes), place, more=invited("ACCEPTED"))
            elif kind < 0.205:
                begin = local(on, hour, minute)
                single(collection, None, begin, begin + dt.timedelta(minutes=minutes))
            elif kind < 0.215:
                begin = local(on, hour, minute)
                single(collection, "Ricordarsi di " + " e poi ".join(rng.sample(["portare i documenti firmati", "chiamare l'amministratore",
                       "passare in lavanderia a ritirare il cappotto", "comprare il regalo per la maestra", "pagare la bolletta del gas",
                       "prenotare il tavolo per sabato sera", "sentire il medico per le analisi"], 4)), begin, begin + dt.timedelta(minutes=30), place)
            else:
                begin = local(on, hour, minute)
                single(collection, title, begin, begin + dt.timedelta(minutes=minutes), place)
        on += day

    holidays = lambda first, last: [d for d in (first + dt.timedelta(days=n) for n in range((last - first).days + 1))
                                    if (d.month == 12 and d.day >= 24) or (d.month == 1 and d.day <= 6) or (d.month == 8 and 8 <= d.day <= 23)]
    monday = lambda d: d - dt.timedelta(days=d.weekday())
    # Every working day for four years, but in the holidays; some moved to later, one called off.
    standup = monday(today - dt.timedelta(days=365 * 4))
    shifted = {d: (d, 10, 30, "Standup (spostato)", None) for d in expand(standup, today + dt.timedelta(days=400), ("weekly", {2}, 3), today - dt.timedelta(days=400), today + dt.timedelta(days=400))[::5]}
    series(made, "lavoro", uid("standup"), "Standup", standup, ("weekly", {0, 1, 2, 3, 4}, 1), (9, 30), 15, "Ufficio, sala riunioni 2",
           gone=[d for d in holidays(standup, today + dt.timedelta(days=800)) if d.weekday() < 5], moved=shifted, kind="standup")
    # Training, every Tuesday and Thursday for five years: not in August, some moved to Wednesday, one off.
    gym = monday(today - dt.timedelta(days=365 * 5)) + dt.timedelta(days=1)
    tuesdays = expand(gym, today + dt.timedelta(days=700), ("weekly", {1}, 1), today - dt.timedelta(days=700), today + dt.timedelta(days=700))
    moved = {d: (d + dt.timedelta(days=1), 19, 0, "Allenamento (spostato al mercoledì)", None) for d in tuesdays[::9]}
    moved.update({tuesdays[4]: (tuesdays[4], 18, 30, "Allenamento", "CANCELLED")})
    series(made, "casa", uid("gym"), "Allenamento", gym, ("weekly", {1, 3}, 1), (18, 30), 90, "Palestra Virtus, via Emilia 12",
           gone=[d for d in holidays(gym, today + dt.timedelta(days=800)) if d.month == 8], moved=moved, kind="gym")
    series(made, "bici", uid("bici"), "Uscita in bici 🚴", monday(today - dt.timedelta(days=365 * 3)) + dt.timedelta(days=5), ("weekly", {5}, 1), (8, 0), 240, "Colli Bolognesi",
           gone=[d for d in holidays(today - dt.timedelta(days=365 * 3), today + dt.timedelta(days=800)) if d.weekday() == 5])
    long_ride = (today - dt.timedelta(days=730)).replace(day=1)
    long_ride += dt.timedelta(days=(6 - long_ride.weekday()) % 7)
    series(made, "bici", uid("bici"), "Giro lungo", long_ride, ("nth", 6, 1), (7, 30), 390, "Appennino", last=today + dt.timedelta(days=365))
    series(made, "casa", uid("cane"), "Passeggiata col cane", today - dt.timedelta(days=730), ("daily",), (7, 15), 30, "Parco della Montagnola", kind="walk")
    old_meeting = monday(today - dt.timedelta(days=365 * 6))
    series(made, "lavoro", uid("riunione"), "Riunione di reparto", old_meeting, ("weekly", {0}, 1), (14, 30), 60, "Sala Rossa", last=today - dt.timedelta(days=200))
    series(made, "lavoro", uid("riunione"), "Riunione di reparto", monday(today - dt.timedelta(days=199)), ("weekly", {0}, 1), (15, 0), 60, "Sala Rossa")
    series(made, "casa", uid("affitto"), "Affitto", dt.date(today.year - 6, today.month, 5), ("monthly", 5), whole=True)
    series(made, "casa", uid("scale"), "Pulizie scale", monday(today - dt.timedelta(days=500)) + dt.timedelta(days=2), ("weekly", {2}, 2), (19, 0), 30)
    series(made, "casa", uid("inglese"), "Corso di inglese", monday(today - dt.timedelta(days=1500)) + dt.timedelta(days=2), ("weekly", {2}, 1), (20, 30), 90,
           "Scuola di lingue", last=monday(today - dt.timedelta(days=1500)) + dt.timedelta(days=2 + 7 * 29))
    series(made, "lavoro", uid("notte"), "Turno di notte", monday(today - dt.timedelta(days=365)) + dt.timedelta(days=4), ("weekly", {4}, 2), (22, 0), 480, "Reparto")
    series(made, "lavoro", uid("ny"), "Call settimanale con New York", monday(today - dt.timedelta(days=540)) + dt.timedelta(days=3), ("weekly", {3}, 1), (10, 0), 60,
           zone=ZoneInfo("America/New_York"))
    series(made, "casa", uid("medicina"), "Medicina", today - dt.timedelta(days=300), ("daily",), (8, 0), 5, last=today - dt.timedelta(days=287))
    series(made, "casa", uid("colloqui"), "Colloqui a scuola", today - dt.timedelta(days=60), None, (17, 0), 60, "Scuola Carducci",
           rdates=[today - dt.timedelta(days=60), today + dt.timedelta(days=45), today + dt.timedelta(days=150)])
    # Birthdays, every year since the year of each one; one of them tomorrow and one today.
    for n, name in enumerate(FRIENDS):
        born = dt.date(1950 + rng.randint(0, 60), 1, 1) + dt.timedelta(days=rng.randint(0, 364))
        if n == 0:
            born = (today + day).replace(year=1988)
        elif n == 1:
            born = today.replace(year=1992)
        series(made, "compleanni", uid("compleanno"), f"Compleanno di {name}", born, ("yearly",), whole=True,
               kind="birthday-tomorrow" if n == 0 else ("birthday-today" if n == 1 else None))

    # What the checks look for. Tomorrow, more than twelve, of every kind; and two that are not to be seen.
    tomorrow = today + day
    for title, hour, minute, minutes, place, collection in (
            ("Colazione con Marta", 8, 0, 45, "Bar Pasticceria Gallo", "casa"),
            ("Dentista", 9, 30, 45, "Studio dentistico Ferri", "casa"),
            ("Consegna progetto 📦", 11, 0, 30, None, "lavoro"),
            ("Pranzo con i colleghi", 12, 30, 60, "Trattoria Da Bruno", "lavoro"),
            ("Chiamata con l'assicurazione", 14, 0, 20, None, "casa"),
            ("Ritiro pacco in posta", 15, 30, 15, "Ufficio postale di via Mazzini", "casa"),
            ("Prova dell'abito 👔", 16, 0, 60, "Sartoria Bassi", "casa"),
            ("Aperitivo di fine anno 🥂", 19, 0, 90, "Enoteca Italiana", "casa"),
            ("Concerto al Teatro Comunale", 21, 0, 150, "Teatro Comunale", "casa")):
        single(collection, title, local(tomorrow, hour, minute), local(tomorrow, hour, minute) + dt.timedelta(minutes=minutes), place, kind="tomorrow")
    single("lavoro", "Riunione con il cliente di Tokyo", dt.datetime.combine(tomorrow, dt.time(17), ZoneInfo("Asia/Tokyo")),
           dt.datetime.combine(tomorrow, dt.time(18), ZoneInfo("Asia/Tokyo")), kind="tomorrow")
    single("casa", "Festa da Giulia 🎉", local(tomorrow, 22, 30), local(tomorrow + day, 2, 0), "Via del Pratello 40", kind="tomorrow")
    single("casa", "Giornata ecologica", tomorrow, tomorrow + day, whole=True, kind="tomorrow")
    single("lavoro", "Seminario a Bologna Fiere", local(tomorrow, 9), local(tomorrow + day, 18), "BolognaFiere, padiglione 30", kind="tomorrow")
    single("casa", None, local(tomorrow, 13, 45), local(tomorrow, 14, 0), kind="tomorrow")
    single("casa", "Ricordarsi di portare in banca i documenti firmati dal notaio, la copia del contratto, le ultime tre buste paga e il "
           "modulo per la richiesta del mutuo, che va consegnato entro le diciassette 📄", local(tomorrow, 17, 30), local(tomorrow, 17, 45), kind="tomorrow")
    single("lavoro", "Riunione annullata", local(tomorrow, 10), local(tomorrow, 11), more="STATUS:CANCELLED\n", kind="tomorrow-hidden", shown=False)
    single("lavoro", "Webinar sulle vendite", local(tomorrow, 15), local(tomorrow, 16), more=invited("DECLINED"), kind="tomorrow-hidden", shown=False)
    # Today, the day after tomorrow, and further.
    single("casa", "Spesa al mercato", local(today, 11), local(today, 11, 45), "Mercato delle Erbe", kind="today")
    single("casa", "Telefonata alla nonna", local(today, 18), local(today, 18, 30), kind="today")
    single("casa", "Cena con Paolo", local(today, 20, 30), local(today, 22, 30), "Osteria dell'Orsa", kind="place")
    after = today + 2 * day
    single("casa", "Revisione della caldaia", local(after, 9), local(after, 10), "Via Indipendenza 21, Bologna", kind="weekday")
    single("casa", "Cinema con Sara", local(after, 21), local(after, 23), "Cinema Lumière", kind="weekday")
    single("casa", "Rinnovo carta d'identità", local(today + 40 * day, 10), local(today + 40 * day, 10, 30), "Anagrafe di via Larga", kind="once")
    single("casa", "Visita all'Università di Padova", local(today + 10 * day, 10), local(today + 10 * day, 13), "Palazzo del Bo", kind="accent")
    single("casa", "Visita oculistica", local(today - 200 * day, 16), local(today - 200 * day, 16, 30), "Ospedale Maggiore", kind="months-ago")
    single("casa", "Tagliando della Panda", local(today - 730 * day, 8, 30), local(today - 730 * day, 9, 30), "Officina Bertoni", kind="two-years-ago")
    single("casa", "Tagliando della Panda", local(today - 1100 * day, 8, 30), local(today - 1100 * day, 9, 30), "Officina Bertoni", kind="three-years-ago")

    # Things to do, and notes: what a list of them and a diary keep.
    for n, title in enumerate(["Comprare le lampadine", "Pagare il bollo auto", "Prenotare la revisione", "Chiamare l'idraulico",
                               "Rinnovare l'abbonamento della bici", "Portare i vestiti in lavanderia", "Comprare il regalo per Giulia",
                               "Scrivere al condominio", "Cambiare le gomme", "Fare il backup del telefono"] * 4):
        one = uid("cosa")
        due = today + dt.timedelta(days=rng.randint(-60, 90))
        status = "COMPLETED" if n % 3 == 0 and due < today else "NEEDS-ACTION"
        made.add("cose", one, f"BEGIN:VTODO\nUID:{one}\nDTSTAMP:20261201T080000Z\nSUMMARY:{escape(title)}\nDUE;VALUE=DATE:{due:%Y%m%d}\nSTATUS:{status}\nEND:VTODO\n")
    for n, (title, words) in enumerate([("Idee per il giardino", "Lavanda vicino al muro, e un limone in vaso"),
                                        ("Libri da leggere", "Il nome della rosa; La storia"), ("Ricetta del ragù", "Due ore a fuoco basso"),
                                        ("Viaggio in Sicilia", "Partire a maggio, dormire a Noto"), ("Regali di Natale", "Sciarpa per Paolo")] * 5):
        one = uid("nota")
        start = f"DTSTART;VALUE=DATE:{today - dt.timedelta(days=n * 13):%Y%m%d}\n" if n % 2 else ""
        made.add("note", one, f"BEGIN:VJOURNAL\nUID:{one}\nDTSTAMP:20261201T080000Z\n{start}SUMMARY:{escape(title)}\nDESCRIPTION:{escape(words)}\nEND:VJOURNAL\n")
    return made


def invited(answer):
    return (f"ORGANIZER;CN=Ufficio commerciale:mailto:commerciale@example.org\n"
            f"ATTENDEE;CN=Ufficio commerciale;ROLE=CHAIR;PARTSTAT=ACCEPTED:mailto:commerciale@example.org\n"
            f"ATTENDEE;CN={PERSON};PARTSTAT={answer};RSVP=TRUE:mailto:{EMAIL}\n")


def summary(made):
    """What the checks need of what was made, with no file in it: counts, and the probes by what they are."""
    today = made.today
    midnight = lambda d: int(dt.datetime.combine(d, dt.time(), HOME).timestamp())
    year_back, year_on = midnight(today) - 365 * 86400, midnight(today) + 366 * 86400
    shown = [one for one in made.times if one[5]]

    def day_of(one):
        return dt.datetime.fromtimestamp(one[0], dt.timezone.utc).date() if one[2] else dt.datetime.fromtimestamp(one[0], HOME).date()

    days = {}
    for one in shown:
        days.setdefault(day_of(one).isoformat(), []).append(one)
    on_day = lambda d: sorted(days.get(d.isoformat(), []), key=lambda one: (not one[2], one[0]))
    kinds = {}
    for one_uid, kind in made.uids.items():
        kinds.setdefault(kind, []).append(one_uid)
    by_uid = {}
    for one in made.times:
        by_uid.setdefault(one[7], []).append(one)
    probe = lambda kind: [{"title": by_uid[u][0][3], "place": by_uid[u][0][4], "begin": by_uid[u][0][0], "end": by_uid[u][0][1], "shown": by_uid[u][0][5],
                           "collection": by_uid[u][0][6], "uid": u} for u in kinds.get(kind, [])]
    events = [one for one in made.objects if one[0] in CALENDARS]
    # What DAVx5 brings as it comes, which leaves out what ended more than 90 days ago.
    since = midnight(today) - 90 * 86400
    recent = {one[7] for one in made.times if one[1] > since}
    return {
        "today": today.isoformat(),
        "objects": len(made.objects),
        "events": len(events),
        "by_collection": {key: sum(1 for one in made.objects if one[0] == key) for key in COLLECTIONS},
        "times": len(made.times),
        "times_shown_in_the_year_before_and_after": sum(1 for one in shown if year_back <= one[0] < year_on),
        "times_in_the_year_before_and_after": sum(1 for one in made.times if year_back <= one[0] < year_on),
        "events_ending_in_the_last_90_days_or_later": len(recent),
        "first_day": min(day_of(one) for one in made.times).isoformat(),
        "last_day": max(day_of(one) for one in made.times if one[0] < midnight(today) + 3 * 365 * 86400).isoformat(),
        "tomorrow": [[one[3], one[0], one[1], one[2], one[4], one[6]] for one in on_day(today + dt.timedelta(days=1))],
        "today_shown": [[one[3], one[0], one[1], one[2], one[4], one[6]] for one in on_day(today)],
        "weekday": {"word": WEEKDAYS[(today + dt.timedelta(days=2)).weekday()],
                    "shown": [[one[3], one[0], one[1], one[2], one[4], one[6]] for one in on_day(today + dt.timedelta(days=2))]},
        "per_day": {d: len(v) for d, v in sorted(days.items())},
        # Every time of the year before and the year after, for the checks: [begin, end, whole days, title, place, to be seen, collection,
        # uid], where the file of the event is the uid with .ics.
        "every_time": [list(one) for one in sorted(made.times, key=lambda one: (one[0], one[1])) if year_back - 35 * 86400 <= one[0] < year_on + 35 * 86400],
        "probes": {kind: probe(kind) for kind in ("once", "place", "accent", "months-ago", "two-years-ago", "three-years-ago", "tomorrow", "tomorrow-hidden",
                                                  "birthday-tomorrow", "gym", "standup", "walk")},
        "training_events": sum(1 for one in made.objects if one[0] == "casa" and re.search(r"SUMMARY:Allenamento", one[2])),
        "training_times_in_the_year_before_and_after": sum(1 for one in shown if one[3] and one[3].startswith("Allenamento") and year_back <= one[0] < year_on),
    }


# The server.

def docker(*args, timeout=600, **more):
    return subprocess.run(["docker", *args], capture_output=True, text=True, timeout=timeout, **more)


class Dav:
    """A client of the server, as DAVx5 is one: HTTP Digest, one connection for each thread, kept open."""

    def __init__(self, user, password, host="127.0.0.1", port=PORT):
        self.user, self.password, self.host, self.port = user, password, host, port
        self.local = threading.local()
        self.challenge = None
        self.count = 0
        self.lock = threading.Lock()

    def connection(self):
        if getattr(self.local, "connection", None) is None:
            self.local.connection = http.client.HTTPConnection(self.host, self.port, timeout=60)
        return self.local.connection

    def authorization(self, method, path):
        if not self.challenge:
            return {}
        with self.lock:
            self.count += 1
            nc = f"{self.count:08x}"
        cnonce = secrets.token_hex(8)
        a1 = hashlib.md5(f"{self.user}:{self.challenge['realm']}:{self.password}".encode()).hexdigest()
        a2 = hashlib.md5(f"{method}:{path}".encode()).hexdigest()
        response = hashlib.md5(f"{a1}:{self.challenge['nonce']}:{nc}:{cnonce}:auth:{a2}".encode()).hexdigest()
        said = (f'Digest username="{self.user}", realm="{self.challenge["realm"]}", nonce="{self.challenge["nonce"]}", uri="{path}", '
                f'qop=auth, nc={nc}, cnonce="{cnonce}", response="{response}"')
        if self.challenge.get("opaque"):
            said += f', opaque="{self.challenge["opaque"]}"'
        return {"Authorization": said}

    def request(self, method, path, body=None, headers=None):
        data = body.encode() if isinstance(body, str) else body
        for attempt in range(4):
            try:
                connection = self.connection()
                connection.request(method, path, body=data, headers={**(headers or {}), **self.authorization(method, path)})
                answer = connection.getresponse()
                content = answer.read()
            except (OSError, http.client.HTTPException):
                self.local.connection = None
                time.sleep(1 + attempt)
                continue
            if answer.status == 401 and attempt < 3:
                said = answer.getheader("WWW-Authenticate") or ""
                self.challenge = dict(re.findall(r'(\w+)="([^"]*)"', said))
                continue
            return answer.status, content.decode("utf-8", "replace")
        return 0, "no answer"


def configured(password, admin):
    return f"""system:
    configured_version: '0.10.1'
    timezone: Europe/Rome
    card_enabled: true
    cal_enabled: true
    dav_auth_type: Digest
    admin_passwordhash: {hashlib.sha256(f'admin:{REALM}:{admin}'.encode()).hexdigest()}
    failed_access_message: 'user %u authentication failure for Baikal'
    auth_realm: {REALM}
    base_uri: ''
    invite_from: ''
database:
    sqlite_file: /var/www/baikal/Specific/db/db.sqlite
    backend: sqlite
    mysql_host: ''
    mysql_dbname: ''
    mysql_username: ''
    mysql_password: ''
    encryption_key: {secrets.token_hex(16)}
    pgsql_host: ''
    pgsql_dbname: ''
    pgsql_username: ''
    pgsql_password: ''
"""


def mkcalendar(key):
    name, colour, kind = COLLECTIONS[key]
    return f"""<?xml version="1.0" encoding="utf-8"?>
<C:mkcalendar xmlns:D="DAV:" xmlns:C="urn:ietf:params:xml:ns:caldav" xmlns:A="http://apple.com/ns/ical/">
  <D:set><D:prop>
    <D:displayname>{name}</D:displayname>
    <A:calendar-color>{colour}FF</A:calendar-color>
    <C:supported-calendar-component-set><C:comp name="{kind}"/></C:supported-calendar-component-set>
  </D:prop></D:set>
</C:mkcalendar>"""


def path_of(collection, uid=None):
    return f"{ROOT}/calendars/{USER}/{collection}/" + (f"{uid}.ics" if uid else "")


def serve(folder):
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    begun = time.monotonic()
    say = lambda line: print(f"[{time.monotonic() - begun:5.0f} s] {line}", flush=True)
    password, admin = secrets.token_urlsafe(12), secrets.token_urlsafe(12)
    (folder / "login.json").write_text(json.dumps({"user": USER, "password": password, "email": EMAIL, "url": f"http://localhost:{PORT}{ROOT}/"}))
    os.chmod(folder / "login.json", 0o600)
    docker("rm", "-f", NAME)
    pulled = docker("pull", "-q", IMAGE, timeout=900)
    say(f"docker pull: {(pulled.stdout + pulled.stderr).strip()[-200:]}")
    started = docker("run", "-d", "--name", NAME, "-p", f"127.0.0.1:{PORT}:80", IMAGE)
    if started.returncode:
        raise SystemExit(f"Baïkal did not start: {started.stderr.strip()[-300:]}")
    for _ in range(60):
        try:
            connection = http.client.HTTPConnection("127.0.0.1", PORT, timeout=5)
            connection.request("GET", f"{ROOT}/")
            if connection.getresponse().status:
                break
        except OSError:
            time.sleep(1)
    say("Baïkal answers; it is not set up yet")
    setup = (f"cat > /var/www/baikal/config/baikal.yaml && mkdir -p /var/www/baikal/Specific/db && "
             f"sqlite3 /var/www/baikal/Specific/db/db.sqlite < /var/www/baikal/Core/Resources/Db/SQLite/db.sql && "
             f"sqlite3 /var/www/baikal/Specific/db/db.sqlite \"INSERT INTO users (username, digesta1) VALUES ('{USER}', "
             f"'{hashlib.md5(f'{USER}:{REALM}:{password}'.encode()).hexdigest()}'); INSERT INTO principals (uri, email, displayname) VALUES "
             f"('principals/{USER}', '{EMAIL}', '{PERSON}'), ('principals/{USER}/calendar-proxy-read', NULL, NULL), "
             f"('principals/{USER}/calendar-proxy-write', NULL, NULL);\" && "
             f"touch /var/www/baikal/Specific/INSTALL_DISABLED && chown -R nginx:nginx /var/www/baikal/config /var/www/baikal/Specific")
    done = docker("exec", "-i", NAME, "sh", "-c", setup, input=configured(password, admin))
    if done.returncode:
        raise SystemExit(f"Baïkal was not set up: {done.stderr.strip()[-300:]}")
    dav = Dav(USER, password)
    status, said = dav.request("PROPFIND", f"{ROOT}/principals/{USER}/", '<?xml version="1.0"?><D:propfind xmlns:D="DAV:"><D:prop><D:displayname/></D:prop></D:propfind>',
                               {"Depth": "0", "Content-Type": "application/xml; charset=utf-8"})
    say(f"the user is there: PROPFIND of the principal {status}")
    for key in COLLECTIONS:
        status, said = dav.request("MKCALENDAR", path_of(key), mkcalendar(key), {"Content-Type": "application/xml; charset=utf-8"})
        say(f"MKCALENDAR {key}: {status}")
    today = dt.datetime.now(HOME).date()
    made = generate(today)
    said = summary(made)
    say(f"made for {today}: {said['objects']} files, {said['events']} of events, {said['times']} times; in the year before and after "
        f"{said['times_shown_in_the_year_before_and_after']} to be seen; tomorrow {len(said['tomorrow'])}")
    answers, wrong = {}, []

    def put(one):
        collection, uid, text = one
        status, back = dav.request("PUT", path_of(collection, uid), text, {"Content-Type": "text/calendar; charset=utf-8", "If-None-Match": "*"})
        answers[status] = answers.get(status, 0) + 1
        if status not in (201, 204):
            wrong.append(f"{uid}: {status} {back[:200]}")

    began = time.monotonic()
    with ThreadPoolExecutor(TOGETHER) as few:
        for n, _ in enumerate(few.map(put, made.objects), 1):
            if n % 1000 == 0:
                say(f"{n} files put")
    said["put"] = {"answers": answers, "seconds": round(time.monotonic() - began), "wrong": wrong[:20]}
    say(f"all put in {said['put']['seconds']} s: {answers}; wrong {len(wrong)}")
    counted = docker("exec", NAME, "sqlite3", "/var/www/baikal/Specific/db/db.sqlite",
                     "SELECT i.uri, count(o.id), c.synctoken FROM calendarinstances i JOIN calendars c ON c.id = i.calendarid "
                     "LEFT JOIN calendarobjects o ON o.calendarid = i.calendarid GROUP BY i.uri")
    said["server"] = counted.stdout.strip().splitlines()
    say(f"what the server keeps: {said['server']}")
    said["server_tomorrow"] = count_on(dav, today + dt.timedelta(days=1))
    say(f"what the server expands for tomorrow: {said['server_tomorrow']}")
    (folder / "made.json").write_text(json.dumps(said, ensure_ascii=False, indent=1))
    (folder / "ready").write_text(f"{time.monotonic() - begun:.0f}\n")
    say("ready")


def count_on(dav, day):
    """How many times of events the server itself has on that day, of each calendar, as it expands them: what it says of a REPORT."""
    begin, end = (dt.datetime.combine(day + dt.timedelta(days=n), dt.time(), HOME).astimezone(dt.timezone.utc).strftime("%Y%m%dT%H%M%SZ") for n in (0, 1))
    body = f"""<?xml version="1.0" encoding="utf-8"?>
<C:calendar-query xmlns:D="DAV:" xmlns:C="urn:ietf:params:xml:ns:caldav">
  <D:prop><C:calendar-data><C:expand start="{begin}" end="{end}"/></C:calendar-data></D:prop>
  <C:filter><C:comp-filter name="VCALENDAR"><C:comp-filter name="VEVENT"><C:time-range start="{begin}" end="{end}"/></C:comp-filter></C:comp-filter></C:filter>
</C:calendar-query>"""
    found = {}
    for key in CALENDARS:
        status, said = dav.request("REPORT", path_of(key), body, {"Depth": "1", "Content-Type": "application/xml; charset=utf-8"})
        found[key] = {"status": status, "times": said.count("BEGIN:VEVENT"), "cancelled": said.count("STATUS:CANCELLED"), "declined": said.count("PARTSTAT=DECLINED")}
    return found


def login(folder):
    return json.loads((Path(folder) / "login.json").read_text())


def client(folder):
    said = login(folder)
    return Dav(said["user"], said["password"])


def listed(dav, collection):
    """The files of a collection, as the server lists them: {name: etag}."""
    body = '<?xml version="1.0" encoding="utf-8"?><D:propfind xmlns:D="DAV:"><D:prop><D:getetag/></D:prop></D:propfind>'
    status, said = dav.request("PROPFIND", path_of(collection), body, {"Depth": "1", "Content-Type": "application/xml; charset=utf-8"})
    return dict(re.findall(r"<d:href>[^<]*/([^/<]+\.ics)</d:href>.*?<d:getetag>&quot;([^&]*)&quot;", said, re.S | re.I))


def fetched(dav, collection, name):
    return dav.request("GET", f"{path_of(collection)}{name}")


def main():
    if sys.argv[1:2] == ["serve"] and len(sys.argv) == 3:
        try:
            serve(sys.argv[2])
        except BaseException as error:
            (Path(sys.argv[2]) / "failed").write_text(f"{type(error).__name__}: {error}\n")
            raise
    elif sys.argv[1:2] == ["made"] and len(sys.argv) == 3:
        made = generate(dt.date.fromisoformat(sys.argv[2]))
        said = summary(made)
        said.pop("per_day")
        said.pop("every_time")
        print(json.dumps(said, ensure_ascii=False, indent=1))
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
