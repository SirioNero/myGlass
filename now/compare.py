#!/usr/bin/env python3
# compare.py <old checks.txt> <new checks.txt> [least change, in parts of a hundred]: what each check measured before and now.
# Each number is known by the words before it; only those with a measure (ms, MB, frames, %, dp, times…) are looked at.
import re, sys
def read(path):
    out = {}
    for line in open(path, encoding='utf-8', errors='replace'):
        m = re.match(r'(\S+(?: \S+)?)\s{2,}([\w.-]+): (.*)', line.rstrip('\n'))
        if m: out[m.group(2)] = (m.group(1), m.group(3))
    return out
MEASURE = r'(?:ms|MB|KB|kB|s|seconds|frames?|%|dp|px|times|shaders?|recompositions?|pictures?|textures?|jank\w*)\b'
def numbers(text):
    got = []
    for m in re.finditer(r'(\d+(?:\.\d+)?)\s*(' + MEASURE + r')', text):
        before = re.sub(r'[\d.]+', '#', text[max(0, m.start() - 48):m.start()])
        got.append((before[-40:], m.group(2), float(m.group(1))))
    return got
old, new = read(sys.argv[1]), read(sys.argv[2]); least = float(sys.argv[3]) / 100 if len(sys.argv) > 3 else 0.2
print(len(old), 'checks before,', len(new), 'now; not there any more:', ' '.join(sorted(set(old) - set(new))) or 'none')
bad = [k for k, (s, _) in new.items() if s != 'ok']
print('not ok now:', ' '.join(f'{k}({new[k][0]})' for k in bad) or 'none')
for name in new:
    if name not in old: continue
    a, b = numbers(old[name][1]), numbers(new[name][1])
    used = set(); lines = []
    for words, unit, value in b:
        at = next((i for i, (w, u, _) in enumerate(a) if i not in used and u == unit and w[-14:] == words[-14:]), None)
        if at is None: continue
        used.add(at); was = a[at][2]
        if abs(value - was) > max(least * max(was, value), 0.6 if unit != 'ms' else 4): lines.append(f'   {words.strip()[-34:]:>34} {was:g} -> {value:g} {unit}')
    if lines: print(name); print('\n'.join(lines))
