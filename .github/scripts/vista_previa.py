#!/usr/bin/env python3
"""Copia site/ a una carpeta de prueba que funciona en cualquier subcarpeta (rutas relativas), sin anuncios y con «noindex».
Uso: python3 .github/scripts/vista_previa.py <carpeta de salida>
Sirve para enseñar un cambio antes de publicarlo: se sube a la rama «vista-previa» y se abre con
https://raw.githack.com/lordnordic-debug/StradaOS/vista-previa/index.html"""
import os
import re
import shutil
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
out = sys.argv[1]
shutil.copytree(os.path.join(ROOT, 'site'), out, dirs_exist_ok=True)
for x in ('CNAME', 'ads.txt', 'robots.txt', 'sitemap.xml'):
    if os.path.exists(os.path.join(out, x)):
        os.remove(os.path.join(out, x))


def ruta(p, pre):
    """/en/guias/ → ../en/guias/index.html"""
    path, mark, rest = re.match(r'([^?#]*)([?#]?)(.*)$', p).groups()
    path = path.lstrip('/')
    if path == '' or path.endswith('/'):
        path += 'index.html'
    return pre + path + mark + rest


n = 0
for dp, _, fs in os.walk(out):
    for f in fs:
        fp = os.path.join(dp, f)
        if not f.endswith(('.html', '.js')):
            continue
        s = open(fp, encoding='utf-8').read()
        pre = '../' * os.path.relpath(dp, out).count('/') + ('../' if dp != out else './')
        if f == 'i18n.js' or f.endswith('.html'):
            s = re.sub(r'((?:href|src)=\\?")/(?!/)([^"\\]*)(\\?")', lambda m: m.group(1) + ruta('/' + m.group(2), pre) + m.group(3), s)
            s = re.sub(r'((?:href|src)=\\?")(guias/)(\\?")', r'\1guias/index.html\3', s)
        if f.endswith('.html'):
            s = re.sub(r'(var O=)(\{.*?\})', lambda m: m.group(1) + re.sub(r'"(/[^"]*)"', lambda k: '"%s"' % ruta(k.group(1), pre), m.group(2)), s)
            s = re.sub(r'<script[^>]*adsbygoogle[^>]*></script>\n?', '', s)
            s = re.sub(r'<link[^>]*rel="(?:canonical|alternate)"[^>]*/?>\n?', '', s)
            s = s.replace('<head>', '<head>\n<meta name="robots" content="noindex,nofollow"/>', 1)
            n += 1
        open(fp, 'w', encoding='utf-8').write(s)
print('vista previa:', n, 'páginas en', out)
