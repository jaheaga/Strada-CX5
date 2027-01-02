#!/usr/bin/env python3
"""Arma las listas de fabricantes de celulares que usa CelularTipo.java, a partir de la lista pública «manuf» de Wireshark:
https://www.wireshark.org/download/automated/data/manuf (cambia una vez por semana: no bajarla más seguido).
Uso: python3 fabricantes.py manuf app/src/main/assets/celular
Cada archivo son comienzos de dirección de 3 bytes, en orden. Solo marcas que hacen celulares: quedan por fuera los fabricantes de
chips y módulos (Murata, Samsung Electro-Mechanics...), porque el mismo chip va en cualquier aparato."""
import os, re, sys

MARCAS = {
    'iphone': r'^Apple, Inc',
    'android': r'^(Samsung Electronics Co|SAMSUNG ELECTRONICS|Huawei Device Co|HUAWEI TECHNOLOGIES CO|Honor Device|Xiaomi Communications|'
               r'Beijing Xiaomi Mobile Software|Motorola Mobility LLC|Motorola \(Wuhan\) Mobility|OnePlus |GUANGDONG OPPO MOBILE|'
               r'vivo Mobile Communication|Realme Chongqing|Google, Inc|LG Electronics \(Mobile Communications\)|HMD Global|TECNO MOBILE|'
               r'Infinix mobility|Nothing Technology|Lenovo Mobile Communication|zte corporation|TCT mobile|Sony Mobile Communications)',
}

def main(origen, destino):
    listas = {k: set() for k in MARCAS}
    for renglon in open(origen, encoding='utf8'):
        p = [x.strip() for x in renglon.rstrip('\n').split('\t')]
        if len(p) < 3 or not re.fullmatch(r'([0-9A-F]{2}:){2}[0-9A-F]{2}', p[0]): continue
        for k, marca in MARCAS.items():
            if re.match(marca, p[2], re.I): listas[k].add(bytes.fromhex(p[0].replace(':', '')))
    assert len(listas['iphone']) > 1000 and len(listas['android']) > 2000, 'la lista cambió de forma'
    assert not listas['iphone'] & listas['android']
    os.makedirs(destino, exist_ok=True)
    for k, l in listas.items():
        with open(os.path.join(destino, k + '.bin'), 'wb') as f: f.write(b''.join(sorted(l)))
        print(k, len(l))

if __name__ == '__main__': main(*sys.argv[1:])
