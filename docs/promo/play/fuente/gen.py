"""Imágenes del lanzamiento de StradaOS en Google Play (23 dic. 2026).
Uso: python3 docs/promo/play/fuente/gen.py [filtro]   (fotos y capturas de docs/play/ficha-2026-12 y site/img)
Formatos: land 1600x900 (Reddit, X), port 1080x1350 (Facebook), story 1080x1920 (TikTok)."""
import os, sys, cv2, numpy as np
from playwright.sync_api import sync_playwright
H=os.path.dirname(os.path.abspath(__file__)); R=os.path.abspath(H+"/../../../.."); O=os.path.dirname(H)
C=R+"/docs/play/ficha-2026-12/cap"; S=R+"/site/img"; FOTO=R+"/docs/play/ficha-2026-12/bg/noche.jpg"
SZ={"land":(1600,900,1.25),"port":(1080,1350,4/3),"story":(1080,1920,1)}
T={"es":dict(h1="StradaOS ya está en Google Play",p1="Tu pantalla Android de carro, como nueva. Gratis, sin anuncios y de código abierto.",r1="Android 6 o más nuevo",
  h2="Elige cómo se ve tu pantalla",p2="10 temas, en claro y oscuro: 4 gratis y 6 de pago, opcionales. Todo lo demás es gratis.",pago="de pago",gratis="gratis",
  h3="Dos formas de instalarlo",a3="Google Play",a3p="Pantallas con Android 6 o más nuevo y Play Store. Las actualizaciones llegan por la tienda.",b3="APK",b3p="Cualquier pantalla, desde Android 4.1. En stradaos.org y en GitHub.",w3="Cuidado: stradaos.com no es nuestra. StradaOS es gratis y no se vende.",
  h4="Regalamos el tema Carbono",p4="Para algunas personas que comenten con una foto de su pantalla usando StradaOS y el país desde donde publican.",
  t4="Escogemos las 20 fotos que más nos gusten de esta publicación. Comenta hasta el 27 de diciembre, 8 p. m. (hora de Colombia). ",
  c4="Un código por persona. Sirve la foto con cualquier versión de StradaOS, con el carro quieto. El código es para la versión de Google Play (Android 6 o más nuevo) y vence el 31 de enero de 2027.",
  g="Google Play y el logotipo de Google Play son marcas comerciales de Google LLC."),
 "en":dict(h1="StradaOS is now on Google Play",p1="Your Android car screen, like new. Free, no ads, open source.",r1="Android 6 or newer",
  h2="Choose how your screen looks",p2="10 themes, light and dark: 4 free and 6 paid, all optional. Everything else is free.",pago="paid",gratis="free",
  h3="Two ways to install it",a3="Google Play",a3p="Screens with Android 6 or newer and the Play Store. Updates come through the store.",b3="APK",b3p="Any screen, from Android 4.1. On stradaos.org and GitHub.",w3="Careful: stradaos.com isn't ours. StradaOS is free and not for sale.",
  h4="We're giving away the Carbono theme",p4="For some of the people who comment with a photo of their screen running StradaOS and the country they're posting from.",
  t4="We'll pick our 20 favorite photos from this post. Comment by December 27, 8 PM Colombia time (UTC-5). ",
  c4="One code per person. Any version of StradaOS counts for the photo. Take it while parked. The code is for the Google Play version (Android 6 or newer) and expires January 31, 2027.",
  g="Google Play and the Google Play logo are trademarks of Google LLC.")}
CSS="".join(f"@font-face{{font-family:R;font-weight:{w};src:url(file://{R}/site/fonts/roboto-latin-{w}-normal.woff2)}}" for w in (400,500,700,900))+"""
*{margin:0;padding:0;box-sizing:border-box}body{font-family:R;position:relative;overflow:hidden;background:#0a0b0e;color:#fff}
.d{position:absolute;background:#050506;padding:11px;border-radius:24px;box-shadow:0 0 0 1.5px #2b2d31,0 34px 70px #000b,0 8px 22px #0008}.d img{display:block;width:100%;border-radius:14px}
.t{position:absolute;display:flex;flex-direction:column;align-items:flex-start}h1{font-weight:900;letter-spacing:-.03em;line-height:1.03;text-wrap:balance}p{line-height:1.35;text-wrap:pretty}
.m{display:flex;align-items:center;font-weight:900;letter-spacing:-.03em}.m img{border-radius:23%}.lg{position:absolute;color:#ffffff9c;font-size:15px}
.k{background:#15171d;border:1.5px solid #ffffff1f;border-radius:30px;padding:34px 36px;display:flex;flex-direction:column;align-items:flex-start}"""
def fondo(w,h,tw,cx,cy,out):
    im=cv2.imread(FOTO); m=cv2.inRange(cv2.cvtColor(im,cv2.COLOR_BGR2HSV),(50,170,120),(70,255,255))
    n,_,st,_=cv2.connectedComponentsWithStats(m); x,y,a,b=st[1+int(np.argmax(st[1:,4]))][:4]
    im[cv2.dilate(m,np.ones((9,9)))>0]=(8,8,8); q=max(tw/a,w/im.shape[1],h/im.shape[0])
    ox=min(max((x+a/2)*q-cx,0),im.shape[1]*q-w); oy=min(max((y+b/2)*q-cy,0),im.shape[0]*q-h)
    cv2.imwrite(out,cv2.warpAffine(im,np.float32([[q,0,-ox],[0,q,-oy]]),(w,h),flags=cv2.INTER_CUBIC),[1,95]); return (x+a/2)*q-ox,(y+b/2)*q-oy
def dev(f,x,y,w): return f'<div class="d" style="left:{x:.0f}px;top:{y:.0f}px;width:{w:.0f}px"><img src="file://{f}"></div>'
def marca(s,c=""): return f'<div class="m" style="font-size:{s*.62:.0f}px;gap:{s*.24:.0f}px;{c}"><img src="file://{S}/logo-512.png" style="width:{s}px;box-shadow:0 0 0 2px #ffffff2e">StradaOS</div>'
def play(L,h): return f'<img src="file://{S}/google-play-{L}.svg" style="height:{h}px;display:block">'
CURVA=lambda w,h:f'<svg style="position:absolute;left:0;bottom:0" width="{w}" height="{h}" viewBox="0 0 1280 400" preserveAspectRatio="none"><path d="M560 400C700 300 820 330 960 210S1180 20 1280 0V400Z" fill="#0b0b0d"/><path d="M520 400C660 292 800 318 940 200S1160 14 1262 0h18C1180 26 1100 90 966 214S706 306 566 400Z" fill="#fff"/></svg>'
def p1(L,f,t,n):
    W,Hh,q=SZ[f]; cap=f"{C}/{L}-h-arco-oscuro.webp"
    if f=="land":
        dw=850; cx,cy=fondo(int(W*q),int(Hh*q),dw*q*.86,q*478,q*455,H+"/_bg.jpg")
        return (f'<div style="position:absolute;inset:0;background:url(_bg.jpg) 0 0/100% 100%"></div><div style="position:absolute;inset:0;background:linear-gradient(90deg,#0000 46%,#000d 64%)"></div>'+dev(cap,cx/q-dw/2,cy/q-dw*.293,dw)
          +f'<div class="t" style="left:968px;top:0;bottom:0;width:572px;justify-content:center">{marca(66)}<h1 style="font-size:78px;margin:30px 0 22px">{t["h1"]}</h1><p style="font-size:28px;color:#e6e7ea;margin-bottom:34px">{t["p1"]}</p>{play(L,88)}<p style="font-size:23px;color:#ffffffc4;margin-top:16px">{t["r1"]}</p></div>'
          +f'<div class="lg" style="left:968px;bottom:26px;font-size:14px">{t["g"]}</div>')
    s=f=="story"; dw=940 if s else 960; cx,cy=fondo(int(W*q),int(Hh*q),dw*q*.86,q*540,q*(1010 if s else 850),H+"/_bg.jpg")
    top=170 if s else 64; y=cy/q-dw*.293; yb=y+dw*.6+(54 if s else 40)
    return (f'<div style="position:absolute;inset:0;background:url(_bg.jpg) 0 0/100% 100%"></div><div style="position:absolute;inset:0;background:linear-gradient(180deg,#000c 0,#0009 32%,#0000 52%,#0000 66%,#000a 90%)"></div>'+dev(cap,540-dw/2,y,dw)
      +f'<div class="t" style="left:64px;right:64px;top:{top}px">{marca(70)}<h1 style="font-size:{108 if s else 98}px;margin:28px 0 20px">{t["h1"]}</h1><p style="font-size:35px;color:#eceef0">{t["p1"]}</p></div>'
      +f'<div class="t" style="left:64px;top:{yb:.0f}px;flex-direction:row;align-items:center;gap:28px">{play(L,104 if s else 92)}<p style="font-size:30px;font-weight:500">{t["r1"]}</p></div>'
      +f'<div class="lg" style="left:64px;bottom:{330 if s else 24}px">{t["g"]}</div>')
def p2(L,f,t,n):
    G=[("Cristal","cristal-mant",0),("Mirage Glass","mirage-oscuro",0),("Faro","faro-claro",0),("Arco","arco-oscuro",1)]
    def grid(x,y,w,gx,gy,fs,cols=2):
        o=""
        for i,(nm,c,fr) in enumerate(G):
            X=x+(i%cols)*(w+gx); Y=y+(i//cols)*(w*.592+gy)
            o+=dev(f"{C}/{L}-h-{c}.webp",X,Y,w)+f'<div style="position:absolute;left:{X+8:.0f}px;top:{Y+w*.592+10:.0f}px;font-size:{fs}px;font-weight:700">{nm} <span style="font-weight:400">· {t["gratis" if fr else "pago"]}</span></div>'
        return o
    red='<div style="position:absolute;inset:0;background:#E92B0C"></div>'
    if f=="land": return red+f'<div class="t" style="left:70px;top:0;bottom:0;width:480px;justify-content:center">{marca(58)}<h1 style="font-size:78px;margin:30px 0 24px">{t["h2"]}</h1><p style="font-size:28px;font-weight:500">{t["p2"]}</p></div>'+grid(606,92,452,26,84,23)
    s=f=="story"
    if s: return red+f'<div class="t" style="left:64px;right:64px;top:170px">{marca(70)}<h1 style="font-size:104px;margin:28px 0 20px">{t["h2"]}</h1><p style="font-size:35px;font-weight:500">{t["p2"]}</p></div>'+grid(64,850,464,24,92,27)
    return red+f'<div class="t" style="left:64px;right:64px;top:64px">{marca(66)}<h1 style="font-size:98px;margin:28px 0 20px">{t["h2"]}</h1><p style="font-size:33px;font-weight:500">{t["p2"]}</p></div>'+grid(64,596,464,24,82,26)
def p3(L,f,t,n):
    l=f=="land"; s=f=="story"; fs=30 if l else 40 if s else 36
    ck=lambda a,p,x:f'<div class="k" style="flex:1"><b style="font-size:{fs+12}px;font-weight:900;letter-spacing:-.02em">{a}</b><p style="font-size:{fs-2}px;color:#d5d8dd;margin:12px 0 24px">{p}</p><div style="margin-top:auto">{x}</div></div>'
    c=(ck(t["a3"],t["a3p"],play(L,76))+ck(t["b3"],t["b3p"],f'<div style="height:76px;border-radius:38px;background:#FE3211;display:flex;align-items:center;padding:0 34px;font-size:32px;font-weight:700">stradaos.org</div>'))
    av=f'<p style="font-size:{fs-3}px;font-weight:500;color:#FFB4A3">{t["w3"]}</p>'
    if l: return f'<div class="t" style="left:70px;right:70px;top:66px">{marca(58)}<h1 style="font-size:84px;margin:34px 0 40px">{t["h3"]}</h1><div style="display:flex;gap:28px;width:100%;height:380px;margin-bottom:34px">{c}</div>{av}</div><div class="lg" style="left:70px;bottom:30px;font-size:14px">{t["g"]}</div>'
    return f'<div class="t" style="left:64px;right:64px;top:{170 if s else 64}px">{marca(70)}<h1 style="font-size:{104 if s else 98}px;margin:28px 0 {44 if s else 36}px">{t["h3"]}</h1><div style="display:flex;flex-direction:column;gap:26px;width:100%;margin-bottom:34px">{c}</div>{av}</div><div class="lg" style="left:64px;bottom:{330 if s else 26}px">{t["g"]}</div>'
def p4(L,f,t,n):
    l=f=="land"; s=f=="story"; W,Hh,_=SZ[f]; cap=f"{S}/tema-carbono-oscuro-{L}.webp"
    b=f'<div style="position:absolute;inset:0;background:#FE3211"></div>'+(CURVA(W,Hh*.62) if l else CURVA(W,Hh*(.5 if s else .52)))
    if l: return b+dev(cap,770,120,770)+f'<div class="t" style="left:70px;top:0;bottom:0;width:640px;justify-content:center">{marca(58)}<h1 style="font-size:74px;margin:28px 0 22px">{t["h4"]}</h1><p style="font-size:32px;font-weight:700">{t["p4"]}</p></div><div style="position:absolute;left:770px;right:60px;bottom:52px;background:#0b0b0d;border-radius:20px;padding:22px 26px;font-size:23px;line-height:1.35">{t["t4"]+t["c4"]}</div>'
    top=170 if s else 64; y=880 if s else 592
    return b+f'<div class="t" style="left:64px;right:64px;top:{top}px">{marca(70)}<h1 style="font-size:{100 if s else 88}px;margin:{28 if s else 22}px 0 18px">{t["h4"]}</h1><p style="font-size:{40 if s else 36}px;font-weight:700">{t["p4"]}</p></div>'+dev(cap,90,y,900)+f'<div style="position:absolute;left:{64}px;right:64px;top:{y+900*.592+(50 if s else 38):.0f}px;background:#0b0b0d;border-radius:22px;padding:{24 if s else 18}px 28px;font-size:{27 if s else 24}px;line-height:1.32">{t["t4"]+t["c4"]}</div>'
J=[("facebook-es","es","port"),("reddit-es","es","land"),("reddit-en","en","land"),("x-en","en","land"),("tiktok-es","es","story")]
if __name__=="__main__":
    fl=sys.argv[1] if len(sys.argv)>1 else ""
    with sync_playwright() as p:
        b=p.chromium.launch(executable_path="/usr/bin/google-chrome")
        for k,L,f in J:
            for i,fn,n in ((1,p1,""),(2,p2,""),(3,p3,""),(4,p4,"")):
                nm=f"{k}-{i}"
                if fl not in nm: continue
                W,Hh,q=SZ[f]; pg=b.new_page(viewport={"width":W,"height":Hh},device_scale_factor=q)
                open(H+"/_p.html","w",encoding="utf8").write(f"<meta charset=utf8><style>{CSS}</style>"+fn(L,f,T[L],n)); pg.goto(f"file://{H}/_p.html"); pg.evaluate("document.fonts.ready"); pg.wait_for_timeout(250)
                bad=pg.evaluate("""()=>{const e=[...document.querySelectorAll('.d,.t>*,.lg,.k')],r=x=>x.getBoundingClientRect(),o=[];e.forEach(x=>{const a=r(x);if(a.left<24||a.right>innerWidth-24||a.top<20||a.bottom>innerHeight-16)o.push('fuera '+x.className+x.innerText)});const d=[...document.querySelectorAll('.d')],t=[...document.querySelectorAll('.t>*,.lg')];d.forEach(x=>t.forEach(y=>{const a=r(x),c=r(y);if(a.left<c.right&&c.left<a.right&&a.top<c.bottom&&c.top<a.bottom)o.push('choca '+y.innerText.slice(0,40))}));return o}""")
                pg.screenshot(path=H+"/_o.png"); pg.close(); cv2.imwrite(f"{O}/{nm}.jpg",cv2.imread(H+"/_o.png"),[1,93]); print(nm,bad)
        b.close()
    for x in ("_bg.jpg","_p.html","_o.png"): os.path.exists(f"{H}/{x}") and os.remove(f"{H}/{x}")
