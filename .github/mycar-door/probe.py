"""What the search pages of the services give to a browser with no account: for the door of myCar.

For each page, the runner's Chrome (headless, a computer's user agent, as myCar's pages) loads the search for the words
and writes the DOM; this prints how long the page is and the part of it around the first results, without scripts, styles
and drawings, to choose what the door reads. Nothing here is of a person: the words are the test's.
"""
import re, subprocess, sys, time, urllib.parse

WORDS = "bohemian rhapsody"
Q = urllib.parse.quote(WORDS)
QP = urllib.parse.quote_plus(WORDS)
PAGES = {
    "spotify": f"https://open.spotify.com/search/{Q}/tracks",
    "youtube-music": f"https://music.youtube.com/search?q={QP}",
    "apple-music": f"https://music.apple.com/us/search?term={QP}",
    "amazon-music": f"https://music.amazon.com/search/{Q}",
    "deezer": f"https://www.deezer.com/search/{Q}/track",
    "tidal": f"https://listen.tidal.com/search/tracks?q={QP}",
    "soundcloud": f"https://soundcloud.com/search/sounds?q={QP}",
    "qobuz": f"https://play.qobuz.com/search?q={QP}",
    "youtube": f"https://www.youtube.com/results?search_query={QP}",
    "raiplay": f"https://www.raiplay.it/ricerca.html?q={QP}",
    "twitch": f"https://www.twitch.tv/search?term={QP}",
    "dailymotion": f"https://www.dailymotion.com/search/{Q}/videos",
    "vimeo": f"https://vimeo.com/search?q={QP}",
    "la7": f"https://www.la7.it/ricerca?query={QP}",
    "ted": f"https://www.ted.com/search?q={QP}",
    "arte": f"https://www.arte.tv/en/search/?q={QP}",
    "nasa": f"https://plus.nasa.gov/?s={QP}",
    "archive": f"https://archive.org/search?query={QP}&and[]=mediatype%3A%22movies%22",
}
only = sys.argv[1:]
chrome = "google-chrome"
version = subprocess.run([chrome, "--version"], capture_output=True, text=True).stdout.strip()
number = re.search(r"[\d.]+", version).group()
UA = f"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{number} Safari/537.36"
print(version, "|", UA)


def lean(html):
    html = re.sub(r"<script\b.*?</script>", "", html, flags=re.S | re.I)
    html = re.sub(r"<style\b.*?</style>", "", html, flags=re.S | re.I)
    html = re.sub(r"<svg\b.*?</svg>", "<svg/>", html, flags=re.S | re.I)
    html = re.sub(r"<!--.*?-->", "", html, flags=re.S)
    html = re.sub(r'\s(style|d|srcset|sizes|tabindex|draggable|dir|loading|decoding)="[^"]*"', "", html)
    html = re.sub(r'class="([^"]{60})[^"]*"', r'class="\1…"', html)
    return re.sub(r"\s+", " ", html)


for name, url in PAGES.items():
    if only and name not in only:
        continue
    started = time.time()
    try:
        out = subprocess.run(
            [chrome, "--headless=new", "--no-sandbox", "--disable-gpu", "--window-size=1280,900", f"--user-agent={UA}",
             "--virtual-time-budget=25000", "--dump-dom", url],
            capture_output=True, text=True, timeout=120).stdout
    except subprocess.TimeoutExpired:
        print(f"\n=== {name}: no page in two minutes")
        continue
    body = lean(out)
    title = re.search(r"<title[^>]*>(.*?)</title>", out, re.S | re.I)
    found = [m.start() for m in re.finditer("bohemian rhapsody", body, re.I)]
    print(f"\n=== {name}: {time.time() - started:.1f} s, {len(out)} characters, {len(body)} lean, title {title.group(1)[:80] if title else None!r}, "
          f"the words {len(found)} times, imgs {len(re.findall('<img', body))}, links {len(re.findall('<a ', body))}")
    for word in ("captcha", "robot", "unusual traffic", "sign in", "log in", "consent"):
        n = len(re.findall(word, body, re.I))
        if n:
            print(f"    '{word}': {n}")
    inside = [p for p in found if body.rfind("<body", 0, p) >= 0 and body.rfind("<title", 0, p) < body.rfind("</title", 0, p) + 1]
    shown = 0
    last = -10000
    for p in inside:
        if p - last < 5000:
            continue
        last = p
        print(f"--- {name} at {p}:")
        print(body[max(0, p - 2600):p + 2200])
        shown += 1
        if shown == 2:
            break
    if not inside:
        print(body[:1500])
