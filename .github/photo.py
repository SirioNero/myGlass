#!/usr/bin/env python3
"""photo.py > photo.png: a picture to try as the wallpaper, as a person's own would be. Hills one behind the other, a low
sun and its light on the water: made of numbers here, so it is nobody's. Wider than it is high, as most photos are, with
things in it to see whether they are sharp and where they are, and light and dark enough for names to be lost on it.

photo.py lamp > lamp.png: a night with one lamp in it, half as large as the screen of the emulator. The lamp takes 3.5% of
it, and is right behind the way into search: what is written there has to be read, though all the rest is dark."""
import math
import random
import struct
import sys
import zlib

WIDE, HIGH = 1600, 1200
SHORE = 860
SUN = 1130, 470
random.seed(7)


def ridge(base, tall, rough):
    """The line of a ridge: a few waves, one twice as fast and half as high as the one before."""
    waves = [(tall / 2 ** n, 2 ** n * 2.1 / WIDE, random.uniform(0, math.tau)) for n in range(rough)]
    return [base - sum(high * math.sin(math.tau * fast * x + at) for high, fast, at in waves) for x in range(WIDE)]


def mix(one, other, part):
    return [a + (b - a) * part for a, b in zip(one, other)]


# From the farthest: where its line is, and its colour, which the haze takes to that of the sky.
HILLS = [
    (ridge(600, 70, 5), (196, 142, 140)),
    (ridge(680, 60, 6), (138, 102, 124)),
    (ridge(760, 50, 7), (78, 68, 98)),
    (ridge(SHORE - 30, 26, 8), (34, 38, 62)),
]


def land(x, y):
    """What is seen at a point that is not water."""
    for line, colour in reversed(HILLS):
        if y >= line[x]:
            return colour
    far = math.hypot(x - SUN[0], y - SUN[1])
    if far < 58:
        return 255, 244, 214
    sky = mix((58, 92, 150), (250, 178, 122), min(1, (y / 640) ** 1.4))
    return mix(sky, (255, 226, 170), 0.75 * math.exp(-far / 170))


def lamp():
    """The night with a lamp in it, and how wide and high it is."""
    wide, high, middle, large, lines = 540, 1200, (270, 1017), 85, []
    for y in range(high):
        line = bytearray(b"\0")
        for x in range(wide):
            far = math.hypot(x - middle[0], y - middle[1]) - large
            shine = 1 if far < 0 else 0.35 * math.exp(-far / 40)
            line += bytes(int(c) for c in mix(mix((12, 18, 34), (34, 38, 54), y / high), (255, 226, 170), shine))
        lines.append(bytes(line))
    return lines, wide, high


rows = []
for y in range(HIGH if sys.argv[1:] != ["lamp"] else 0):
    row = bytearray(b"\0")
    ripple = (y - SHORE) * 0.05
    for x in range(WIDE):
        if y < SHORE:
            colour = land(x, y)
        else:
            # The water gives back what is above it, pulled about by its waves, and darker toward whoever looks.
            shift = int(ripple * math.sin(y * 0.55 + x * 0.013 + 2.2 * math.sin(x * 0.021 + y * 0.09)))
            colour = mix(land((x + shift) % WIDE, max(0, int(2 * SHORE - y * 1.0 - 60 + shift))), (20, 40, 72), 0.25 + 0.4 * (y - SHORE) / (HIGH - SHORE))
        grain = random.gauss(0, 3)
        row += bytes(max(0, min(255, int(c + grain))) for c in colour)
    rows.append(bytes(row))


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))


if sys.argv[1:] == ["lamp"]:
    rows, WIDE, HIGH = lamp()
sys.stdout.buffer.write(
    b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", WIDE, HIGH, 8, 2, 0, 0, 0))
    + chunk(b"IDAT", zlib.compress(b"".join(rows), 6)) + chunk(b"IEND", b"")
)
