#!/usr/bin/env python3
"""Cada ajuste que la app guarda tiene que estar en la lista de la copia automática (CopiaDatos) o en la de los que quedan fuera (comprobaciones/copia-fuera.txt).
Así, quien agregue un dato decide si es personal. Revisa también que el tipo de la lista sea el que usa el código."""
import glob, pathlib, re, sys
root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else '.')
src = {pathlib.Path(f).name: open(f, encoding='utf-8').read() for f in glob.glob(str(root / 'app/src/main/java/com/stradaos/launcher/*.java'))}
data = src.pop('CopiaDatos.java')
kind = {'YES_NO': 'Boolean', 'WHOLE': 'Int', 'LONG': 'Long', 'DECIMAL': 'Float', 'WORD': 'String'}
yes = {k: kind[m[1]] for m in re.finditer(r'static final HashSet<String> (\w+) = set\((.*?)\);', data, re.S) for k in ' '.join(re.findall(r'"([^"]*)"', m[2])).split()}
yes.update(maint='String', cx5_radio_favs='String', aa_dock='String')
out = {l.split('#')[0].strip() for l in open(root / '.github/scripts/cx5/comprobaciones/copia-fuera.txt', encoding='utf-8')} - {''}
used = {}
for name, s in src.items():
    for m in re.finditer(r'\b(?:get|put)(String|Int|Long|Float|Boolean)\("([a-z][a-zA-Z0-9_]*)"\s*[,+]', s): used.setdefault(m[2], set()).add(m[1])
bad = []
for k, t in sorted(used.items()):
    if k in yes:
        if t != {yes[k]}: bad.append(f'{k}: la lista dice {yes[k]} y el código usa {", ".join(sorted(t))}')
    elif k not in out: bad.append(f'{k}: sin clasificar')
bad += [f'{k}: está en las dos listas' for k in sorted(out & set(yes))]
print('\n'.join('FALLA ' + b for b in bad) or f'BIEN {len(yes)} permitidos y {len(out)} fuera; {len(used)} usados, todos clasificados')
sys.exit(bool(bad))
