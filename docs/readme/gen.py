"""Imágenes del README (dic. 2026): banner de arriba, banner de cierre y capturas con esquinas redondas.
Uso: python3 docs/readme/gen.py   (usa las fotos y capturas de docs/play/ficha-2026-12 y site/img)"""
import os, cv2, numpy as np
from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright
H=os.path.dirname(os.path.abspath(__file__)); R=os.path.abspath(H+"/../.."); C=R+"/docs/play/ficha-2026-12"; S=R+"/site/img"
FF="".join(f"@font-face{{font-family:R;font-weight:{w};src:url(file://{R}/site/fonts/roboto-latin-{w}-normal.woff2)}}" for w in (400,500,700,900))
CSS=FF+"""*{margin:0;padding:0;box-sizing:border-box}body{font-family:R;position:relative;overflow:hidden;background:#000;color:#fff}
.d{position:absolute;background:#050506;padding:9px;border-radius:19px;box-shadow:0 0 0 1px #2b2d31,0 30px 60px #000a,0 8px 20px #0008}
.d img{display:block;width:100%;border-radius:11px}
h1{font-weight:900;letter-spacing:-.028em;line-height:1.02}"""
T={"es":{"h":"Una nueva vida<br>para la pantalla<br>de tu carro","p":"Launcher para pantallas Android de carro","c":["Gratis","Sin anuncios","Código abierto"],
         "f":"Un launcher libre<br>para el camino","g":"stradaos.org · Google Play · GitHub"},
   "en":{"h":"A new life<br>for your car’s<br>screen","p":"Launcher for Android car head units","c":["Free","No ads","Open source"],
         "f":"A free launcher<br>for the road","g":"stradaos.org · Google Play · GitHub"}}
def fondo(w,h,tw,cx,cy):
    im=cv2.imread(C+"/bg/noche.jpg"); m=cv2.inRange(cv2.cvtColor(im,cv2.COLOR_BGR2HSV),(50,170,120),(70,255,255))
    n,_,st,_=cv2.connectedComponentsWithStats(m); x,y,a,b=st[1+int(np.argmax(st[1:,4]))][:4]
    im[cv2.dilate(m,np.ones((max(3,im.shape[1]//250),)*2))>0]=(8,8,8)
    q=max(tw/a,w/im.shape[1],h/im.shape[0]); ox=min(max((x+a/2)*q-cx,0),im.shape[1]*q-w); oy=min(max((y+b/2)*q-cy,0),im.shape[0]*q-h)
    cv2.imwrite(H+"/_bg.jpg",cv2.warpAffine(im,np.float32([[q,0,-ox],[0,q,-oy]]),(w,h),flags=cv2.INTER_CUBIC),[1,95])
    return (x+a/2)*q-ox,(y+b/2)*q-oy
def dev(f,x,y,w,extra=""): return f'<div class="d" style="left:{x}px;top:{y}px;width:{w}px;{extra}"><img src="file://{f}"></div>'
def tiro(b,html,w,h,out):
    pg=b.new_page(viewport={"width":w,"height":h},device_scale_factor=2)
    open(H+"/_p.html","w",encoding="utf8").write(f"<meta charset=utf8><style>{CSS}</style>{html}")
    pg.goto(f"file://{H}/_p.html"); pg.evaluate("document.fonts.ready"); pg.wait_for_timeout(300)
    pg.screenshot(path=H+"/_o.png"); pg.close(); cv2.imwrite(out,cv2.imread(H+"/_o.png"),[1,88])
def redonda(src,out,w=1000,r=26):
    im=Image.open(src).convert("RGB"); im=im.resize((w,round(im.height*w/im.width)),Image.LANCZOS)
    m=Image.new("L",(im.width*2,im.height*2),0); ImageDraw.Draw(m).rounded_rectangle((0,0,m.width-1,m.height-1),r*2,fill=255)
    im.putalpha(m.resize(im.size,Image.LANCZOS)); im.save(out,quality=84,method=6)
if __name__=="__main__":
    with sync_playwright() as p:
        b=p.chromium.launch()
        for L,t in T.items():
            os.makedirs(f"{H}/{L}",exist_ok=True)
            W0,H0=1280,560; dw=664
            cx,cy=fondo(W0*2,H0*2,dw*2*.86,2*372,2*282); cx/=2; cy/=2
            chips="".join(f'<span style="border:1.5px solid #ffffff55;border-radius:99px;padding:7px 16px;font-size:19px;font-weight:500">{c}</span>' for c in t["c"])
            tiro(b,f'<div style="position:absolute;inset:0;background:url(_bg.jpg) 0 0/100% 100%"></div><div style="position:absolute;inset:0;background:linear-gradient(90deg,#0000 46%,#000d 64%)"></div>'
              +dev(f"{C}/cap/{L}-h-arco-oscuro.webp",cx-dw/2,cy-dw*1200/2048/2,dw)
              +f'<div style="position:absolute;left:762px;top:0;bottom:0;width:490px;display:flex;flex-direction:column;justify-content:center"><div style="display:flex;align-items:center;gap:16px"><img src="file://{S}/logo-512.png" style="width:62px;border-radius:14px"><b style="font-weight:900;font-size:40px;letter-spacing:-1.2px">StradaOS</b></div>'
              f'<h1 style="font-size:62px;margin:26px 0 18px">{t["h"]}</h1><p style="font-size:23px;color:#e6e7ea;margin-bottom:24px">{t["p"]}</p><div style="display:flex;gap:10px">{chips}</div></div>',W0,H0,f"{H}/{L}/banner.jpg")
            tiro(b,'<div style="position:absolute;inset:0;background:#FE3211"></div><svg style="position:absolute;inset:0" width="1280" height="400" viewBox="0 0 1280 400"><path d="M560 400C700 300 820 330 960 210S1180 20 1280 0V400Z" fill="#0b0b0d"/><path d="M520 400C660 292 800 318 940 200S1160 14 1262 0h18C1180 26 1100 90 966 214S706 306 566 400Z" fill="#fff"/></svg>'
              +dev(f"{C}/cap/{L}-h-faro-oscuro.webp",700,92,520)
              +f'<div style="position:absolute;left:70px;top:0;bottom:0;display:flex;flex-direction:column;justify-content:center"><div style="display:flex;align-items:center;gap:14px"><img src="file://{S}/logo-512.png" style="width:52px;border-radius:12px;box-shadow:0 0 0 2px #fff3"><b style="font-weight:900;font-size:32px;letter-spacing:-1px">StradaOS</b></div>'
              f'<h1 style="font-size:60px;margin:22px 0 20px">{t["f"]}</h1><p style="font-size:22px;font-weight:500">{t["g"]}</p></div>',1280,400,f"{H}/{L}/cierre.jpg")
            a,z={"es":("DESCARGAR EL","APK de GitHub"),"en":("DOWNLOAD THE","GitHub APK")}[L]   # mismo tamaño que la insignia oficial de Google Play (239x70,9)
            pg=b.new_page(viewport={"width":239,"height":71},device_scale_factor=3)
            open(H+"/_p.html","w",encoding="utf8").write(f'<meta charset=utf8><style>{CSS}body{{background:transparent}}</style><div style="width:239px;height:71px;border-radius:9px;background:#FE3211;display:flex;align-items:center;gap:13px;padding-left:17px"><svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3v12M6.5 10 12 15.5 17.5 10M4 20.5h16"/></svg><div style="line-height:1.12"><div style="font-size:12.5px;font-weight:500;letter-spacing:.02em">{a}</div><div style="font-size:23px;font-weight:700;letter-spacing:-.5px;white-space:nowrap">{z}</div></div></div>')
            pg.goto(f"file://{H}/_p.html"); pg.wait_for_timeout(200); pg.screenshot(path=f"{H}/{L}/apk.png",omit_background=True); pg.close()
            nuevo={"arco":"arco-oscuro","faro":"faro-oscuro","mirage":"mirage-oscuro","cristal":"cristal-mant","halo":"halo-video"}
            for k in "clasico aurora cobalto arco faro carbono cards cockpit mirage cristal halo".split():
                redonda(f"{C}/cap/{L}-h-{nuevo[k]}.webp" if k in nuevo else f"{S}/tema-{k}-oscuro-{L}.webp",f"{H}/{L}/tema-{k}.webp")
            redonda(f"{C}/cap/{L}-h-nav-cristal.webp",f"{H}/{L}/navegacion.webp"); redonda(f"{C}/cap/{L}-h-obdp.webp",f"{H}/{L}/obd.webp")
            redonda(f"{C}/cap/{L}-h-arco-mapa-oscuro.webp",f"{H}/{L}/despues.webp")
        redonda(f"{S}/menu-fabrica.webp",f"{H}/antes.webp"); b.close()
    for f in ("_bg.jpg","_p.html","_o.png"): os.path.exists(f"{H}/{f}") and os.remove(f"{H}/{f}")
