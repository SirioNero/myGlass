"""Who holds a text in the memory of an app: the shortest ways from what is always there to it, in a heap dump of Android or Java.
paths.py <heap.hprof[.gz]> <out.txt> <text> ...    With CUT=Class,Class#field in the environment, what goes through those is left out."""
import bisect, gzip, os, struct, sys
from collections import deque

SIZES = {2: None, 4: 1, 5: 2, 6: 4, 7: 8, 8: 1, 9: 2, 10: 4, 11: 8}


class Heap:
    def __init__(self, data):
        self.d = data
        end = data.index(b"\0")
        self.n = struct.unpack_from(">I", data, end + 1)[0]
        self.strings, self.names, self.classes = {}, {}, {}
        self.instances, self.arrays, self.prims, self.roots = {}, {}, [], []
        at = end + 1 + 4 + 8
        while at < len(data):
            tag, _, length = struct.unpack_from(">BII", data, at)
            body = at + 9
            if tag == 1:
                self.strings[self.id(body)] = (body + self.n, body + length)
            elif tag == 2:
                self.names[self.id(body + 4)] = self.id(body + 8 + self.n)
            elif tag in (0x0C, 0x1C):
                self.segment(body, body + length)
            at = body + length

    def id(self, at):
        return int.from_bytes(self.d[at:at + self.n], "big")

    def string(self, id):
        a, b = self.strings.get(id, (0, 0))
        return self.d[a:b].decode("utf-8", "replace")

    def name(self, cls):
        return self.string(self.names.get(cls, 0)).replace("/", ".")

    def segment(self, at, end):
        d, n = self.d, self.n
        u4 = struct.Struct(">I").unpack_from
        simple = {0xFF: 0, 0x01: n, 0x02: 8, 0x03: 8, 0x04: 4, 0x05: 0, 0x06: 4, 0x07: 0, 0x08: 8, 0x89: 0, 0x8A: 0, 0x8B: 0, 0x8C: 0, 0x8D: 0, 0x8E: 8, 0x90: 0}
        kinds = {0xFF: "unknown", 0x01: "jni global", 0x02: "jni local", 0x03: "java frame", 0x04: "native stack", 0x05: "sticky class", 0x06: "thread block", 0x07: "monitor", 0x08: "thread", 0x89: "interned", 0x8A: "finalizing", 0x8B: "debugger", 0x8C: "reference cleanup", 0x8D: "vm internal", 0x8E: "jni monitor", 0x90: "unreachable"}
        while at < end:
            tag = d[at]; at += 1
            if tag == 0x21:
                id, cls, length = self.id(at), self.id(at + n + 4), u4(d, at + 2 * n + 4)[0]
                self.instances[id] = (cls, at + 2 * n + 8)
                at += 2 * n + 8 + length
            elif tag == 0x22:
                id, count = self.id(at), u4(d, at + n + 4)[0]
                self.arrays[id] = (count, self.id(at + n + 8), at + 2 * n + 8)
                at += 2 * n + 8 + count * n
            elif tag == 0x23:
                id, count, kind = self.id(at), u4(d, at + n + 4)[0], d[at + n + 8]
                size = SIZES[kind] * count
                self.prims.append((at + n + 9, at + n + 9 + size, id))
                at += n + 9 + size
            elif tag == 0xC3:
                at += n + 9
            elif tag == 0xFE:
                at += 4 + n
            elif tag == 0x20:
                at = self.cls(at)
            elif tag in simple:
                if tag != 0x90:
                    self.roots.append((self.id(at), kinds[tag]))
                at += n + simple[tag]
            else:
                raise ValueError(f"sub-record {tag:#x} at {at}")

    def cls(self, at):
        d, n = self.d, self.n
        size = lambda kind: n if kind == 2 else SIZES[kind]
        u2 = lambda where: int.from_bytes(d[where:where + 2], "big")
        id, over = self.id(at), self.id(at + n + 4)
        at += n + 4 + 6 * n + 4
        count = u2(at); at += 2
        for _ in range(count):
            at += 3 + size(d[at + 2])
        statics, fields = [], []
        count = u2(at); at += 2
        for _ in range(count):
            name, kind = self.id(at), d[at + n]
            if kind == 2:
                statics.append((name, self.id(at + n + 1)))
            at += n + 1 + size(kind)
        count = u2(at); at += 2
        for _ in range(count):
            fields.append((self.id(at), d[at + n]))
            at += n + 1
        self.classes[id] = (over, statics, fields)
        return at

    def layout(self, cls, _known={}):
        """The fields of an instance of a class that are objects: (offset, field name, class that has it)."""
        if cls in _known:
            return _known[cls]
        out, at, one = [], 0, cls
        while one:
            over, _, fields = self.classes.get(one, (0, (), ()))
            for name, kind in fields:
                if kind == 2:
                    out.append((at, self.string(name), one))
                    at += self.n
                else:
                    at += SIZES[kind]
            one = over
        if any(self.name(one) == "java.lang.ref.Reference" for one in self.up(cls)):
            out = [field for field in out if field[1] not in ("referent", "next", "pendingNext", "prev", "zombie", "queueNext", "discovered", "queue")]
        _known[cls] = out
        return out

    def up(self, cls):
        while cls:
            yield cls
            cls = self.classes.get(cls, (0,))[0]

    def refs(self, id):
        if id in self.instances:
            cls, at = self.instances[id]
            for off, name, _ in self.layout(cls):
                to = self.id(at + off)
                if to:
                    yield to, name
        elif id in self.arrays:
            count, _, at = self.arrays[id]
            for i in range(count):
                to = self.id(at + i * self.n)
                if to:
                    yield to, f"[{i}]"
        elif id in self.classes:
            for name, to in self.classes[id][1]:
                if to:
                    yield to, "static " + self.string(name)

    def kind(self, id):
        if id in self.instances:
            return self.name(self.instances[id][0])
        if id in self.arrays:
            return self.name(self.arrays[id][1])
        if id in self.classes:
            return "class " + self.name(id)
        return "primitive array"

    def having(self, text):
        """The arrays that hold this text, as the letters of a string are kept."""
        found = set()
        self.prims.sort()
        begins = [one[0] for one in self.prims]
        for raw in {text.encode("latin-1", "replace"), text.encode("utf-16-be"), text.encode("utf-16-le")}:
            at = self.d.find(raw)
            while at >= 0:
                i = bisect.bisect_right(begins, at) - 1
                if i >= 0 and self.prims[i][0] <= at < self.prims[i][1]:
                    found.add(self.prims[i][2])
                at = self.d.find(raw, at + 1)
        return found

    def ways(self, cut):
        """From where each thing is reached first, breadth first: {id: (from, by what)}."""
        came, line = {}, deque()
        for id, kind in self.roots:
            if id not in came and (id in self.instances or id in self.arrays or id in self.classes):
                came[id] = (None, kind); line.append(id)
        while line:
            id = line.popleft()
            mine = self.kind(id)
            for to, by in self.refs(id):
                if to not in came:
                    if cut and (f"{mine}#{by}" in cut or self.kind(to) in cut):
                        continue
                    came[to] = (id, by); line.append(to)
        return came

    def way(self, came, id):
        out = []
        while id is not None:
            over, by = came[id]
            out.append(f"{self.kind(id)}  <-{by}-")
            id = over
        return out[::-1]


def main(file, out, texts):
    raw = open(file, "rb").read()
    heap = Heap(gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw)
    say = open(out, "a")
    print(f"{len(heap.instances)} objects, {len(heap.classes)} classes, {len(heap.roots)} roots", file=say)
    targets = {text: heap.having(text) for text in texts}
    cut = set(filter(None, os.environ.get("CUT", "").split(",")))
    for turn in range(int(os.environ.get("TURNS", "6"))):
        came = heap.ways(cut)
        left = {text: [id for id in ids if id in came] for text, ids in targets.items()}
        print(f"\n=== without {sorted(cut) or 'nothing'}: " + "; ".join(f"{text}: {len(ids)} of {len(targets[text])}" for text, ids in left.items()), file=say)
        ways = [heap.way(came, ids[0]) for ids in left.values() if ids]
        if not ways:
            break
        for way in ways[:3]:
            print("\n  " + "\n  ".join(way), file=say)
        # The next turn goes without the state of a list, or what else stands between what is always there and the rows.
        way = min(ways, key=len)
        here = [line.split("  <-")[0] for line in way]
        by = [line.split("  <-")[1][:-1] for line in way]
        at = next((i for i, name in enumerate(here) if any(word in name for word in ("LazyListState", "LazyLayoutItemAnimator", "SemanticsNodeCopy", "SemanticsNodeWithAdjustedBounds", "search.Searching", "search.Go", "search.Shelf", "HitPathTracker", "NodeCoordinator", "LayoutNode", "TextLayout"))), None)
        if at is None:
            break
        cut.add(f"{here[at - 1]}#{by[at]}" if at else here[at])
    say.close()


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3:])
