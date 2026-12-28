#!/usr/bin/env python3
"""What an app keeps in its files, looked through here and not in the emulator: its grep falls over bytes above 127
(Android 15), and what has fallen has found nothing.

    kept.py <the app's files, as a tar> [--must <words>] <words>...

Each of the words is looked for with anything short between its parts (a space, %20, %2520, +), in small letters, as
UTF-8 (which is also how one-byte strings are kept) and as UTF-16-LE (how localStorage and IndexedDB keep the others),
and inside what is gzipped in a file. One line for each file and coding that has them; the words after --must have to
be found both ways, or nothing here has looked. Leaves 0 with nothing found, 1 with something, 2 without having seen.
"""
import io
import re
import sys
import tarfile
import zlib

GAP = 8  # "%252520" is seven


def patterns(words):
    parts = [part.lower().encode() for part in words.split()]
    wide = [b"".join(re.escape(bytes([c])) + b"\\x00" for c in part) for part in parts]
    return {
        "UTF-8": re.compile((b".{0,%d}" % GAP).join(re.escape(part) for part in parts), re.S),
        "UTF-16-LE": re.compile((b".{0,%d}" % (2 * GAP)).join(wide), re.S),
    }


def gzipped(raw):
    """What is gzipped inside these bytes, as far as it opens."""
    at = raw.find(b"\x1f\x8b\x08")
    found = 0
    while at >= 0 and found < 200:
        try:
            yield zlib.decompressobj(31).decompress(raw[at:at + (8 << 20)], 32 << 20)
            found += 1
        except zlib.error:
            pass
        at = raw.find(b"\x1f\x8b\x08", at + 1)


def around(raw, match):
    near = raw[max(0, match.start() - 60):match.end() + 60].replace(b"\x00", b"")
    return "".join(chr(c) if 32 <= c < 127 else "." for c in near)


def main():
    args = sys.argv[1:]
    packed = open(args.pop(0), "rb").read()
    must = []
    while "--must" in args:
        at = args.index("--must")
        must.append(args[at + 1])
        del args[at:at + 2]
    try:
        with tarfile.open(fileobj=io.BytesIO(packed)) as every:
            files = {one.name: every.extractfile(one).read() for one in every if one.isfile()}
    except (tarfile.TarError, EOFError) as e:
        print(f"UNSEEN the files can't be read, of which there are {len(packed)} bytes: {e}")
        return 2
    if not files:
        print(f"UNSEEN no file in {len(packed)} bytes")
        return 2
    seen = {words: set() for words in must}
    hits = 0
    for name in sorted(files):
        raw = files[name].lower()
        for inside, text in [("", raw)] + [(", gzipped", one.lower()) for one in gzipped(files[name])]:
            for words in must + args:
                for coding, pattern in patterns(words).items():
                    match = pattern.search(text)
                    if not match:
                        continue
                    if words in seen:
                        seen[words].add(coding)
                    else:
                        hits += 1
                        print(f"FOUND {name} ({coding}{inside}, at {match.start()} of {len(text)}): {around(text, match)}")
    print(f"looked through {len(files)} files, {sum(len(f) for f in files.values())} bytes")
    blind = [f"{words!r} as {coding}" for words in must for coding in ("UTF-8", "UTF-16-LE") if coding not in seen[words]]
    if blind:
        print("UNSEEN what was put there to be found was not: " + ", ".join(blind))
        return 2
    return 1 if hits else 0


if __name__ == "__main__":
    sys.exit(main())
