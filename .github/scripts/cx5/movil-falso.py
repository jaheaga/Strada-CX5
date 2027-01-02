"""Un celular de mentira con StradaMobile (protocolo v1), para el emulador: movil-falso.py QR NOMBRE.
Escribe lo que oye en la salida y manda lo que le llega por la entrada, un mensaje por renglón: tipo {json}. --callado: dice «vivo» y no lo manda; --viejo: ni lo dice."""
import base64, hashlib, hmac, json, os, socket, struct, sys, tempfile, threading, time
from urllib.parse import urlparse, parse_qs
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.hazmat.primitives.ciphers.aead import AESGCM
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat, load_der_public_key
q = parse_qs(urlparse(sys.argv[1]).query); ID = q['id'][0]; K = base64.urlsafe_b64decode(q['k'][0] + '=')
now = {}; GUARDADA = os.path.join(tempfile.gettempdir(), 'movil-' + ID)
if os.path.exists(GUARDADA): now['k'] = open(GUARDADA, 'rb').read()   # como la app: la clave del QR no vuelve a servir
def dice(*a): print(time.strftime('%H:%M:%S'), *a, flush=True)
def lee(s, n):
    b = b''
    while len(b) < n:
        x = s.recv(n - len(b))
        if not x: raise EOFError
        b += x
    return b
def trama(s): return lee(s, struct.unpack('>I', lee(s, 4))[0])
def manda(s, b): s.sendall(struct.pack('>I', len(b)) + b)
def b64(b): return base64.urlsafe_b64encode(b).decode().rstrip('=')
def sin64(s): return base64.urlsafe_b64decode(s + '=' * (-len(s) % 4))
def hkdf(info, salt, k): return hmac.new(hmac.new(salt, k, hashlib.sha256).digest(), info + b'\1', hashlib.sha256).digest()
def dame(t, d):
    with now['lock']:
        now['n'] += 1
        manda(now['s'], AESGCM(now['out']).encrypt(struct.pack('>IQ', 0, now['n'] - 1), json.dumps({'t': t, 'n': now['n'], 'd': d}).encode(), None))
def sirve(s):
    h = json.loads(trama(s))
    if h['id'] != ID: dice('no soy', h['id']); return
    c = os.urandom(32); salt = sin64(h['azar']) + c   # primero el de la pantalla, que es quien llama
    r = {'v': 1, 'id': ID, 'azar': b64(c)}
    if 'ec' in h:                                     # emparejando: la clave del QR más una de un solo uso
        mia = ec.generate_private_key(ec.SECP256R1()); r['ec'] = b64(mia.public_key().public_bytes(Encoding.DER, PublicFormat.SubjectPublicKeyInfo))
        k = K + mia.exchange(ec.ECDH(), load_der_public_key(sin64(h['ec'])))
    elif 'k' in now: k = now['k']
    else: dice('no hay clave guardada'); return
    if '--sin-ec' in sys.argv: r.pop('ec', None)      # como el de antes del punto 20
    manda(s, json.dumps(r).encode())
    now.update(s=s, n=0, out=hkdf(b'stradamobile v1 c>a', salt, k), lock=threading.Lock()); inn = hkdf(b'stradamobile v1 a>c', salt, k); got = 0
    dame('hola', {'app': 'StradaMobile', 'version': '0.0', 'nombre': sys.argv[2], 'funciones': [] if '--viejo' in sys.argv else ['vivo']})
    while True:
        m = json.loads(AESGCM(inn).decrypt(struct.pack('>IQ', 0, got), trama(s), None)); got += 1
        if got == 1 and 'ec' in h: now['k'] = hkdf(b'stradamobile v1 guardada', salt, k); open(GUARDADA, 'wb').write(now['k']); dame('vivo', {})   # aquí ya quedó guardada
        if m['t'] != 'vivo': dice('oye', m['t'], json.dumps(m['d'], ensure_ascii=False, sort_keys=True))
        if m['t'] in ('viaje', 'resumenPrestado') and '--sordo' not in sys.argv: dame('listo', {'n': m['n']})
def teclas():
    for r in sys.stdin:
        t, _, d = r.strip().partition(' ')
        try: dame(t, json.loads(d or '{}')); dice('manda', r.strip())
        except Exception as e: dice('no pudo mandar', repr(e))
def late():
    while True:
        time.sleep(20)
        if '--callado' in sys.argv or '--viejo' in sys.argv: continue
        try: dame('vivo', {})
        except Exception: pass
threading.Thread(target=teclas, daemon=True).start(); threading.Thread(target=late, daemon=True).start()
srv = socket.socket(); srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1); srv.bind(('0.0.0.0', int(os.environ.get('MOVIL_PUERTO', 47630)))); srv.listen(5); dice('espera')
while True:
    s, _ = srv.accept()
    try: sirve(s)
    except Exception as e: dice('se cortó', repr(e))
    finally: s.close()
