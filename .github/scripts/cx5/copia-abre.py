#!/usr/bin/env python3
"""Abre una copia completa fuera de la app, con piezas estándar: sirve de prueba y para que el dueño nunca dependa de StradaAuto. Uso: copia-abre.py ARCHIVO CONTRASEÑA"""
import base64, gzip, hashlib, json, sys, unicodedata
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
o = json.load(open(sys.argv[1], encoding='utf-8'))
b = lambda s: base64.urlsafe_b64decode(s + '=' * (-len(s) % 4))
key = hashlib.pbkdf2_hmac('sha256', unicodedata.normalize('NFC', sys.argv[2]).encode(), b(o['salt']), o['rounds'], 32)
head = ''.join(f'{k}={o[k]}\n' for k in ('app', 'format', 'kind', 'version', 'created', 'kdf', 'rounds', 'salt', 'cipher', 'iv')).encode()
print(gzip.decompress(AESGCM(key).decrypt(b(o['iv']), b(o['data']), head)).decode())
