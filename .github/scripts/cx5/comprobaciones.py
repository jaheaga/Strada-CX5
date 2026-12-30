"""¿Salieron todas las comprobaciones del recorrido? comprobaciones.py RESUMEN: escribe una FALLA por cada una que falte o no esté anotada.
Los nombres están en comprobaciones/*.txt, una lista por parte del recorrido. Al agregar o cambiar una comprobación se anota ahí."""
import glob, os, sys
from collections import Counter
aqui = os.path.dirname(os.path.abspath(__file__))
debe, salio, fallo = Counter(), Counter(), set()
for f in glob.glob(os.path.join(aqui, 'comprobaciones', '*.txt')):
    debe.update(l.strip() for l in open(f, encoding='utf8') if l.strip() and not l.startswith('#'))
for l in open(sys.argv[1], encoding='utf8', errors='replace'):
    p = [x.strip() for x in l.split('|')]
    if len(p) < 2 or p[0] not in ('BIEN', 'FALLA'): continue
    salio[p[1]] += 1
    if p[0] == 'FALLA': fallo.add(p[1])
if not debe: print('FALLA | no hay lista de comprobaciones')
for n, k in sorted((debe - salio).items()): print('FALLA | no salió esta comprobación | %s%s' % (n, '' if k == 1 else ' (%d veces)' % k))
for n in sorted((salio - debe)):
    if n not in fallo: print('FALLA | sin anotar en la lista | %s' % n)          # las que solo salen al fallar no se anotan
