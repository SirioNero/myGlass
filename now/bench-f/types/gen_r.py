import os, re, sys
tree, out = sys.argv[1], sys.argv[2]
res = os.path.join(tree, 'app/src/main/res')
kinds = {}
for d in os.listdir(res):
    base = d.split('-')[0]
    for f in os.listdir(os.path.join(res, d)):
        p = os.path.join(res, d, f)
        if base == 'values':
            for kind, name in re.findall(r'<(string|plurals|color|dimen|style|string-array|bool|integer)\s+name="([^"]+)"', open(p, encoding='utf-8').read()):
                kinds.setdefault({'string-array': 'array'}.get(kind, kind), {}).setdefault(name.replace('.', '_'), set()).add(d)
        else:
            kinds.setdefault(base, {}).setdefault(f.split('.')[0], set()).add(d)
with open(out, 'w') as o:
    o.write('package io.github.sirionero.myglass\n\nobject R {\n')
    for kind, names in sorted(kinds.items()):
        o.write(f'    object {kind} {{\n' + ''.join(f'        const val {n} = {i}\n' for i, n in enumerate(sorted(names))) + '    }\n')
    o.write('}\n\nobject BuildConfig {\n    const val DEBUG = true\n    const val VERSION_NAME = "0"\n    const val VERSION_CODE = 1\n    const val APPLICATION_ID = "x"\n}\n')
for kind in ('string', 'plurals'):
    for name, where in kinds.get(kind, {}).items():
        if not {'values', 'values-it'} <= where: print('only in', where, kind, name)
