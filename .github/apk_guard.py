#!/usr/bin/env python3
"""apk_guard.py app.apk: compares what an APK asks of Android, what the other apps can reach in it, and which of them it
sees, with the list in apk_guard.txt. Says in one line that it is as the list says; or what it has more, less or in another
way, by name, and then it ends with 1. First it tries itself on manifests of its own: if it misses something there, it ends
with 1 before it looks at the APK.

release.sh asks it before an APK goes out, and preview-release.py before it installs one."""
import struct
import sys
from pathlib import Path
from xml.etree import ElementTree
from zipfile import ZipFile

LIST = Path(__file__).with_suffix(".txt")
# Nothing that myGlass knows can leave the phone: this one is refused also if the list has it.
NEVER = "android.permission.INTERNET"

# The attributes that count, by the numbers that Android reads them by.
ATTRIBUTES = {
    0x01010003: "name", 0x01010006: "permission", 0x01010007: "readPermission", 0x01010008: "writePermission",
    0x01010009: "protectionLevel", 0x0101000B: "sharedUserId", 0x0101000F: "debuggable", 0x01010010: "exported",
    0x01010018: "authorities", 0x01010026: "mimeType", 0x01010027: "scheme", 0x01010028: "host",
    0x01010271: "maxSdkVersion", 0x010104EC: "usesCleartextTraffic",
}
LEVELS = {"0": "normal", "1": "dangerous", "2": "signature"}
COMPONENTS = "activity", "activity-alias", "service", "receiver", "provider"


# The manifest as it is in an APK: pieces one after the other, first the strings, then the numbers of the attributes, then
# the tags as they open and close. It is not taken from the text that aapt2 makes of it: there a string with a line break
# in it can pass for a tag, and hide the one that it is in. And only one made as aapt2 makes them is read: Android takes
# others too, where the strings come again after a tag or an attribute is there twice, but it has rules of its own for
# them, and what it finds there may not be what is found here.

class Strange(Exception):
    """A manifest that aapt2 doesn't write, with what is strange in it."""


def strings_of(piece):
    """The strings, in UTF-16. Before each one there is its length, in one unit, or in two if the first has its highest bit."""
    head, count, flags, start = struct.unpack_from("<2xH4xI4xII", piece)
    if flags & 0x100:
        raise Strange("its strings are in UTF-8")
    found = []
    for at in struct.unpack_from(f"<{count}I", piece, head):
        one, two = struct.unpack_from("<HH", piece, start + at)
        long, at = ((one & 0x7FFF) << 16 | two, start + at + 4) if one & 0x8000 else (one, start + at + 2)
        found.append(piece[at:at + 2 * long].decode("utf-16-le", "replace"))
    return found


def value_of(kind, value, strings):
    """What an attribute says: a string, yes or no, something among the resources, or a number."""
    if kind == 0x03:
        # In the list a space divides two words. For Android one in here makes another name: it has to be seen.
        return "".join("␣" if letter.isspace() else letter for letter in strings[value])
    if kind == 0x12:
        return "true" if value else "false"
    return f"@{value:#x}" if kind == 0x01 else str(value)


def manifest(data):
    """The tags, each inside the one that has it, with the attributes that count."""
    pieces, at = [], 8
    while at < len(data):
        kind, head, size = struct.unpack_from("<HHI", data, at)
        pieces.append((kind, head, data[at:at + size]))
        at += max(size, 8)
    kinds = [kind for kind, _, _ in pieces]
    whole = struct.unpack_from("<HHI", data) == (0x0003, 8, len(data))
    if not whole or kinds[:2] != [0x0001, 0x0180] or any(not 0x0100 <= kind <= 0x0104 for kind in kinds[2:]):
        raise Strange("its pieces are not the strings, the numbers and then the tags")
    (_, _, words), (_, head, numbers), *pieces = pieces
    strings, numbers = strings_of(words), struct.unpack_from(f"<{(len(numbers) - head) // 4}I", numbers, head)
    # Those of Android and of the app are as they are written. The others Android changes, as the resources of the app say.
    if any(number >> 24 not in (0x01, 0x7F) for number in numbers):
        raise Strange("it has attributes that are neither of Android nor of the app")
    tags = ElementTree.TreeBuilder()
    for kind, head, piece in pieces:
        if kind == 0x0102:
            tag, first, each, count = struct.unpack_from("<4xIHHH", piece, head)
            said = [struct.unpack_from("<4xI7xBI", piece, head + first + each * n) for n in range(count)]
            said = [(numbers[name], kind, value) for name, kind, value in said if name < len(numbers)]
            if [number for number, _, _ in said] != sorted({number for number, _, _ in said}):
                raise Strange("a tag has an attribute twice, or not in the order of the numbers")
            tags.start(strings[tag], {ATTRIBUTES[number]: value_of(kind, value, strings) for number, kind, value in said if number in ATTRIBUTES})
        elif kind == 0x0103:
            tag, = struct.unpack_from("<4xI", piece, head)
            tags.end(strings[tag])
    return tags.close()


# The comparison, which wants no APK: a list and a manifest.

def is_exported(component):
    """Whether the other apps can reach it. When it doesn't say, Android goes by its filters, and a provider is not."""
    said = component.get("exported")
    if said is None:
        return component.tag != "provider" and component.find("intent-filter") is not None
    return said != "false"


def permission_of(component, app):
    """The permission that who comes in must have: its own or, if it doesn't say, that of the whole app. An alias has only
    its own."""
    return component.get("permission", "" if component.tag == "activity-alias" else app.get("permission", ""))


def things_in(root):
    """What an APK with this manifest has, each thing in the words of the list."""
    found, app = set(), root.find("application")
    for thing in root.iter():
        tag, has = thing.tag, dict(thing.attrib)
        if tag in ("manifest", "application"):
            # Two apps with the same key and the same sharedUserId have each the permissions of both.
            flags = "sharedUserId", "debuggable", "usesCleartextTraffic"
            found |= {f"{tag} {flag}={has[flag]}" for flag in flags if has.get(flag, "false") != "false"}
        elif tag == "queries":
            # The other apps that it sees, each time by what it asks for: an intent, a package or a provider.
            for asked in thing:
                words = (f"{part.tag if key in ('name', 'authorities') else key}={value}" for part in asked.iter() for key, value in part.items())
                found.add(f"{tag} {' '.join(words) or '?'}")
        # A component with a permission counts also if it is closed: Android comes in all the same, and with a service that
        # wants a permission of Android's an app gets the notifications, what is on the screen or all that goes through
        # the network. It asks for none of them with a uses-permission.
        elif tag.startswith(("uses-permission", "permission")) or tag in COMPONENTS and (is_exported(thing) or permission_of(thing, app)):
            if tag in COMPONENTS:
                has |= {"exported": "" if is_exported(thing) else "false", "permission": permission_of(thing, app)}
            if "protectionLevel" in has:
                has["protectionLevel"] = LEVELS.get(has["protectionLevel"], has["protectionLevel"])
            beside = ("maxSdkVersion", "protectionLevel", "exported", "permission", "readPermission", "writePermission")
            found.add(" ".join([tag, has.get("name") or "?", *(f"{key}={has[key]}" for key in beside if has.get(key))]))
    return found


def differences(text, root):
    """What this list and an APK with this manifest don't both have: one line, with the names. Nothing if they do."""
    listed = {}
    for line in text.splitlines():
        thing, _, why = line.partition("#")
        if thing.strip():
            listed[" ".join(thing.split())] = why.strip()
    found = things_in(root)
    never = {thing for thing in found | set(listed) if NEVER in thing.split()[1:2]}
    more, less, changed = sorted(found - set(listed) - never), sorted(set(listed) - found - never), []
    for now in more[:]:
        # The same thing with something else beside its name: a component without the permission that protected it, say.
        kind, name, *beside = now.split()
        was = next((thing.split()[2:] for thing in less if thing.split()[:2] == [kind, name]), None)
        if was is not None:
            more.remove(now)
            less.remove(" ".join([kind, name, *was]))
            changed.append(f"{kind} {name} ({' '.join(was) or 'nothing'} in the list, {' '.join(beside) or 'nothing'} in the APK)")
    return ". ".join(f"{what}: {', '.join(things)}" for what, things in (
        ("Never allowed, whatever the list says", sorted(never)),
        ("Only in the APK", more),
        ("Only in the list", less),
        ("Changed", changed),
        ("In the list without a reason", [thing for thing, why in listed.items() if not why]),
    ) if things)


# The proof, which makes the manifests that it wants.

def compiled(root):
    """The strings, the numbers and the tags of a manifest, as aapt2 writes them. Here every value is a string."""
    numbers = sorted(ATTRIBUTES)
    words = [ATTRIBUTES[number] for number in numbers]

    def place(word):
        if word not in words:
            words.append(word)
        return words.index(word)

    def piece(kind, head, inside):
        return struct.pack("<HHI", kind, 8 + len(head), 8 + len(head) + len(inside)) + head + inside

    def tag(node):
        has = sorted((place(key), place(value)) for key, value in node.items())
        opens = struct.pack("<4xIHHH6x", place(node.tag), 20, 20, len(has)) + b"".join(struct.pack("<4xI4xHxBI", key, 8, 0x03, value) for key, value in has)
        return piece(0x0102, bytes(8), opens) + b"".join(map(tag, node)) + piece(0x0103, bytes(8), struct.pack("<4xI", place(node.tag)))

    tags = tag(root)
    each = [struct.pack("<H", len(word)) + word.encode("utf-16-le") + bytes(2) for word in words]
    starts = [sum(map(len, each[:n])) for n in range(len(each))]
    strings = piece(0x0001, struct.pack("<5I", len(each), 0, 0, 28 + 4 * len(each), 0), struct.pack(f"<{len(each)}I", *starts) + b"".join(each))
    return strings, piece(0x0180, b"", struct.pack(f"<{len(numbers)}I", *numbers)), tags


def joined(*pieces, start=8):
    return struct.pack("<HHI", 0x0003, start, 8 + sum(map(len, pieces))) + b"".join(pieces)


def prove():
    """That the comparison sees what changes, and nothing where nothing does. The list and the manifest are made up here,
    and each time something in them is put in place of something else. Ends the script if it says another thing."""
    text = """
        # Not as the APK has them: in another order, with other spaces, an empty line, and this.

        uses-permission a.CONTACTS # to find them
        uses-permission   a.FILES  maxSdkVersion=32# to find those too
        permission a.OWN protectionLevel=signature # for itself
        provider a.Notes permission=a.ANY readPermission=a.READ writePermission=a.WRITE # each to who may
        receiver a.Tools permission=a.DUMP # who measures it
        service a.Wallpaper permission=a.BIND # only Android opens it
        service a.Ears exported=false permission=a.NOTES # it hears the notifications
        activity a.Home # everybody opens it
        queries action=a.MAIN category=a.ICON # the apps with an icon
    """
    app = """<manifest>
        <application debuggable="false">
            <activity name="a.Home" exported="true"/>
            <activity name="a.Inside" exported="false"><intent-filter/></activity>
            <service name="a.Wallpaper" permission="a.BIND" exported="true"/>
            <service name="a.Ears" permission="a.NOTES" exported="false"/>
            <receiver name="a.Tools" permission="a.DUMP" exported="true"/>
            <provider name="a.Notes" permission="a.ANY" readPermission="a.READ" writePermission="a.WRITE" exported="true"/>
            <provider name="a.Inside"><intent-filter/></provider>
        </application>
        <permission name="a.OWN" protectionLevel="2"/>
        <uses-permission name="a.FILES" maxSdkVersion="32"/>
        <uses-permission name="a.CONTACTS"/>
        <queries><intent><action name="a.MAIN"/><category name="a.ICON"/></intent></queries>
    </manifest>"""
    for was, now, wanted in (
        ("", "", ""),
        ("</manifest>", '<uses-permission name="a.VIBRATE"/></manifest>', "Only in the APK: uses-permission a.VIBRATE"),
        ("</manifest>", '<uses-permission-sdk-23 name="a.SMS"/></manifest>', "Only in the APK: uses-permission-sdk-23 a.SMS"),
        ('<uses-permission name="a.CONTACTS"/>', "", "Only in the list: uses-permission a.CONTACTS"),
        # In both of them.
        ("a.CONTACTS", NEVER, f"Never allowed, whatever the list says: uses-permission {NEVER}"),
        (' maxSdkVersion="32"', "", "Changed: uses-permission a.FILES (maxSdkVersion=32 in the list, nothing in the APK)"),
        ('Level="2"', 'Level="0"', "Changed: permission a.OWN (protectionLevel=signature in the list, protectionLevel=normal in the APK)"),
        ('permission="a.BIND" ', "", "Changed: service a.Wallpaper (permission=a.BIND in the list, nothing in the APK)"),
        # A permission that nobody has made, and that any app can make for itself.
        ('permission="a.BIND" ', 'permission="a.BIND " ', "Changed: service a.Wallpaper (permission=a.BIND in the list, permission=a.BIND␣ in the APK)"),
        ("</manifest>", '<uses-permission name=""/></manifest>', "Only in the APK: uses-permission ?"),
        # One that was closed: opened, or saying nothing, and then Android opens it for its filter.
        ('exported="false"><', 'exported="true"><', "Only in the APK: activity a.Inside"),
        ('exported="false"><', "><", "Only in the APK: activity a.Inside"),
        # Closed, with a permission: one more, and one that is opened.
        ("</application>", '<service name="a.Eyes" permission="a.SCREEN" exported="false"/></application>',
         "Only in the APK: service a.Eyes exported=false permission=a.SCREEN"),
        ('exported="false"/>', 'exported="true"/>',
         "Changed: service a.Ears (exported=false permission=a.NOTES in the list, permission=a.NOTES in the APK)"),
        # The permission of the whole app, which every component without one of its own has, but not an alias.
        ('debuggable="false">', 'permission="a.ALL"><activity-alias name="a.Door" exported="true"/>',
         "Only in the APK: activity a.Inside exported=false permission=a.ALL, activity-alias a.Door, "
         "provider a.Inside exported=false permission=a.ALL. Changed: activity a.Home (nothing in the list, permission=a.ALL in the APK)"),
        ('debuggable="false"', 'debuggable="true" usesCleartextTraffic="true"',
         "Only in the APK: application debuggable=true, application usesCleartextTraffic=true"),
        ("<manifest>", '<manifest sharedUserId="a.family">', "Only in the APK: manifest sharedUserId=a.family"),
        # The apps that it sees: all of them, and then some more in the other ways that there are.
        ('<action name="a.MAIN"/>', '<action name="*"/>',
         "Only in the APK: queries action=* category=a.ICON. Only in the list: queries action=a.MAIN category=a.ICON"),
        ("</queries>", '<intent><data mimeType="a/b" scheme="a" host="a.b"/></intent><package name="a.Friend"/><provider authorities="a.notes"/></queries>',
         "Only in the APK: queries mimeType=a/b scheme=a host=a.b, queries package=a.Friend, queries provider=a.notes"),
        ("# to find them", "", "In the list without a reason: uses-permission a.CONTACTS"),
    ):
        said = differences(text.replace(was, now), manifest(joined(*compiled(ElementTree.fromstring(app.replace(was, now))))))
        if said != wanted or was not in text + app:
            sys.exit(f"::error title=apk_guard.py::With {now or 'nothing'} for {was or 'nothing'} it says “{said}”, and it should “{wanted}”")

    # And that what aapt2 doesn't write is not read.
    strings, numbers, tags = compiled(ElementTree.fromstring('<manifest><uses-permission name="a.ONE" permission="a.TWO"/></manifest>'))
    first, = struct.unpack_from("<4xI", tags)
    for what, strange in (
        ("strings again after a tag", joined(strings, numbers, tags[:first], strings, tags[first:])),
        ("numbers again after a tag", joined(strings, numbers, tags[:first], numbers, tags[first:])),
        ("a beginning further on", joined(strings, numbers, tags, start=8 + len(strings))),
        ("tags after its end", joined(strings, numbers) + tags),
        ("strings in UTF-8", joined(strings[:16] + struct.pack("<I", 0x100) + strings[20:], numbers, tags)),
        # The first two numbers are those of name and permission.
        ("a permission that is of another package", joined(strings, numbers[:15] + b"\2" + numbers[16:], tags)),
        ("an attribute twice", joined(strings, numbers[:8] + numbers[8:12] * 2 + numbers[16:], tags)),
        ("attributes in another order", joined(strings, numbers[:8] + numbers[12:16] + numbers[8:12] + numbers[16:], tags)),
    ):
        try:
            manifest(strange)
        except Strange:
            continue
        sys.exit(f"::error title=apk_guard.py::It reads a manifest with {what}, and aapt2 writes none like that")


def refused(apk):
    """Why this APK can't go out, in one line. Nothing if it is as the list says."""
    try:
        wrong = differences(LIST.read_text(encoding="utf-8"), manifest(ZipFile(apk).read("AndroidManifest.xml")))
    except Strange as why:
        return (f"The manifest in the APK is not as aapt2 writes one: {why}. Android may find in it something else than this script does. "
                "Look at what made it: if it is a newer aapt2, .github/apk_guard.py has to learn how it writes.")
    return wrong and (f"The APK is not as .github/{LIST.name} says. {wrong}. The list changes only in a commit that says why, "
                      "and a permission more wants the yes of the owner of myGlass first.")


def main():
    if len(sys.argv) != 2:
        sys.exit("Usage: apk_guard.py app.apk")
    # First of itself: a comparison that finds nothing any more would be a yes to every APK.
    prove()
    wrong = refused(sys.argv[1])
    print(wrong or f"The APK is as .github/{LIST.name} says, no more and no less.")
    sys.exit(1 if wrong else 0)


if __name__ == "__main__":
    main()
