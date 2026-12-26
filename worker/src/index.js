/**
 * StradaOS · servicio de códigos para probar los temas de pago (2.51).
 *
 * Flujo: la pantalla del carro muestra un QR → el celular abre stradaos.org/probar/ → la persona ve un anuncio
 * con premio → la página llama POST /grant → este servicio guarda el límite (1 prueba por tema cada 20 h por
 * pantalla) y crea el código → la pantalla lo recibe sola con GET /poll o la persona lo escribe a mano.
 *
 * El código: 8 letras (base32 de Crockford) de HMAC-SHA256(TRIAL_KEY, "STRADAOS-TRY-1|id|tema|nonce").
 * La app hace la misma cuenta, así que también sirve sin internet en la pantalla. TRIAL_KEY (secreto) sale de
 * la llave de publicación en GitHub Actions y nunca está en el repositorio ni en la página.
 *
 * Variables: PRUEBAS (KV), TRIAL_KEY (secreto), THEMES (temas de pago), MINUTES, HOURS (espera entre pruebas).
 */

const ALPHA = '0123456789ABCDEFGHJKMNPQRSTVWXYZ';
const ID_RE = /^[0-9A-HJKMNP-TV-Z]{8}$/;
const NONCE_RE = /^[0-9A-HJKMNP-TV-Z]{6,10}$/;
const ORIGINS = ['https://stradaos.org', 'https://www.stradaos.org', 'https://lordnordic-debug.github.io'];

function cors(req) {
  const o = req.headers.get('Origin') || '';
  return {
    'Access-Control-Allow-Origin': ORIGINS.includes(o) ? o : 'https://stradaos.org',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type',
    'Access-Control-Max-Age': '86400',
    'Vary': 'Origin',
  };
}

function json(req, body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: Object.assign({'Content-Type': 'application/json; charset=utf-8', 'Cache-Control': 'no-store'}, cors(req)),
  });
}

function b32(bytes, n) {
  let out = '', buf = 0, bits = 0, i = 0;
  while (out.length < n) {
    if (bits < 5) { buf = ((buf << 8) | bytes[i++]) & 0xffff; bits += 8; }
    out += ALPHA[(buf >> (bits - 5)) & 31];
    bits -= 5;
  }
  return out;
}

async function code(env, id, theme, nonce) {
  const k = await crypto.subtle.importKey('raw', new TextEncoder().encode(env.TRIAL_KEY), {name: 'HMAC', hash: 'SHA-256'}, false, ['sign']);
  const sig = new Uint8Array(await crypto.subtle.sign('HMAC', k, new TextEncoder().encode('STRADAOS-TRY-1|' + id + '|' + theme + '|' + nonce)));
  return b32(sig, 8);
}

function themes(env) { return String(env.THEMES || 'faro,carbono,cards,cockpit,mirage,cristal,halo').split(',').map(s => s.trim()).filter(Boolean); }

export default {
  async fetch(req, env) {
    const url = new URL(req.url);
    if (req.method === 'OPTIONS') return new Response(null, {status: 204, headers: cors(req)});
    if (!env.TRIAL_KEY || !env.PRUEBAS) return json(req, {error: 'config'}, 503);

    if (url.pathname === '/' || url.pathname === '/estado') return json(req, {ok: true, servicio: 'StradaOS pruebas', min: Number(env.MINUTES || 30)});

    // La pantalla pregunta si ya está su código (cada pocos segundos mientras muestra el QR).
    if (url.pathname === '/poll' && req.method === 'GET') {
      const id = (url.searchParams.get('i') || '').toUpperCase(), n = (url.searchParams.get('n') || '').toUpperCase();
      if (!ID_RE.test(id) || !NONCE_RE.test(n)) return json(req, {error: 'bad'}, 400);
      const v = await env.PRUEBAS.get('n:' + id + ':' + n, 'json');
      return v ? json(req, v) : json(req, {pending: true}, 404);
    }

    // El celular avisa que ya se vio el anuncio.
    if (url.pathname === '/grant' && req.method === 'POST') {
      let b;
      try { b = await req.json(); } catch (e) { return json(req, {error: 'bad'}, 400); }
      const id = String(b.i || '').toUpperCase(), t = String(b.t || '').toLowerCase(), n = String(b.n || '').toUpperCase();
      if (!ID_RE.test(id) || !NONCE_RE.test(n) || !themes(env).includes(t)) return json(req, {error: 'bad'}, 400);
      const nk = 'n:' + id + ':' + n;
      const old = await env.PRUEBAS.get(nk, 'json');
      if (old) return json(req, old);   // la misma solicitud otra vez (recargó la página): el mismo código
      const dk = 'd:' + id + ':' + t;
      const last = await env.PRUEBAS.get(dk);
      const hours = Number(env.HOURS || 20);
      if (last) return json(req, {error: 'today', next: Number(last) + hours * 3600000}, 409);
      const now = Date.now();
      const c = await code(env, id, t, n);
      const v = {t, c, min: Number(env.MINUTES || 30)};
      await env.PRUEBAS.put(dk, String(now), {expirationTtl: hours * 3600});
      await env.PRUEBAS.put(nk, JSON.stringify(v), {expirationTtl: 1800});
      return json(req, v);
    }

    return json(req, {error: 'not found'}, 404);
  },
};
