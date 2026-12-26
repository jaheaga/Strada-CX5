"""Ficha de Google Play de StradaOS Link (dic. 2026): 5 capturas de 1080x1920 (1-2 y 3-4 con la escena continua) + gráfico de 1024x500.
Uso: python3 gen.py es en   → out/   (bg/mano.jpg = foto con IA; bg/dia de la ficha de StradaOS; cap/, app/ = capturas reales; tel/ = phone.py --png)"""
import cv2,sys,os,numpy as np
from playwright.sync_api import sync_playwright
H=os.path.dirname(os.path.abspath(__file__)); os.chdir(H); os.makedirs("out",exist_ok=True); W=1080
def verdes(im):
    m=cv2.inRange(cv2.cvtColor(im,cv2.COLOR_BGR2HSV),(50,170,120),(70,255,255)); _,_,st,_=cv2.connectedComponentsWithStats(m)
    return m,sorted([[int(v) for v in x] for x in st[1:] if x[4]>9000],key=lambda x:-x[4])
def rrect(shape,x,y,w,h,r):
    k=4; a=np.zeros((int((h+8)*k),int((w+8)*k)),np.uint8); X0,Y0=4*k,4*k; X1,Y1=int(X0+w*k),int(Y0+h*k); R=int(r*k)
    cv2.rectangle(a,(X0+R,Y0),(X1-R,Y1),255,-1); cv2.rectangle(a,(X0,Y0+R),(X1,Y1-R),255,-1)
    for c in ((X0+R,Y0+R),(X1-R,Y0+R),(X0+R,Y1-R),(X1-R,Y1-R)): cv2.circle(a,c,R,255,-1)
    return cv2.warpAffine(a,np.float32([[1/k,0,x-4],[0,1/k,y-4]]),(shape[1],shape[0]),flags=cv2.INTER_AREA)
def mano(L,s):
    """Foto a escala s. Devuelve la caja de la pantalla del carro; deja _mano.jpg (sin verde) y _tel-L.png (el celular, con su pantalla puesta)."""
    im=cv2.imread("bg/mano.jpg"); m,(car,tel,*_)=verdes(im)
    b=cv2.resize(im,None,fx=s,fy=s,interpolation=cv2.INTER_CUBIC); b=cv2.addWeighted(b,1.35,cv2.GaussianBlur(b,(0,0),1.6),-.35,0)
    f=b.astype(np.int16); rb=np.maximum(f[...,0],f[...,2]); sp=f[...,1]-rb                       # cuánto verde sobra
    key=np.clip((sp-20)/150.,0,1).astype(np.float32); des=f.copy(); des[...,1]=np.minimum(f[...,1],rb); des=des.astype(np.uint8)
    K=key[...,None]; limpia=(des*(1-K)+8*K).astype(np.uint8); cv2.imwrite("_mano.jpg",limpia,[1,96])
    x,y,w,h=[v*s for v in tel[:4]]; p=cv2.imread(f"tel/{L}-v.webp"); pw,ph=int(w+8),int(h+8)
    p=cv2.resize(p,(pw,ph),interpolation=cv2.INTER_AREA); capa=limpia.copy(); X,Y=int(x-4),int(y-4)
    zona=np.zeros_like(limpia); zona[Y:Y+ph,X:X+pw]=p; M=np.zeros(key.shape,np.float32); M[Y:Y+ph,X:X+pw]=key[Y:Y+ph,X:X+pw]; M=(M*(rrect(b.shape,x-3,y-3,w+6,h+6,21*s)/255.))[...,None]
    capa=(des*(1-M)+zona*M).astype(np.uint8)
    e=8.2*s; al=rrect(b.shape,x-e,y-e,w+2*e,h+2*e,31*s); q=60
    c=np.dstack([capa,al]); x0,y0,x1,y1=int(x-q),int(y-q),int(x+w+q),int(y+h+q); cv2.imwrite(f"_tel-{L}.png",c[y0:y1,x0:x1])
    return [v*s for v in car[:4]],(x0,y0,x1-x0,y1-y0),(b.shape[1],b.shape[0]),(x-e,y-e,w+2*e,h+2*e)
def dia(cx,cy,tw):
    im=cv2.imread("../ficha-2026-12/bg/dia.jpg"); m,(c,*_)=verdes(im); x,y,w,h=c[:4]; s=max(tw/w,1920/im.shape[0],2*W/im.shape[1])
    im[cv2.dilate(m,np.ones((9,9)))>0]=(8,8,8); ox=min(max((x+w/2)*s-cx,0),im.shape[1]*s-2*W); oy=min(max((y+h/2)*s-cy,0),im.shape[0]*s-1920)
    cv2.imwrite("_dia.jpg",cv2.warpAffine(im,np.float32([[s,0,-ox],[0,s,-oy]]),(2*W,1920),flags=cv2.INTER_CUBIC),[1,95]); return x*s-ox,y*s-oy,w*s,h*s
FF="".join(f"@font-face{{font-family:R;font-weight:{w};src:url(../../../site/fonts/roboto-latin-{w}-normal.woff2)}}" for w in (400,500,700,900))
CSS=FF+"""*{margin:0;padding:0;box-sizing:border-box}body{font-family:R;position:relative;overflow:hidden;background:#000;color:#fff}.a{position:absolute}img{display:block}
h1{position:absolute;font-weight:900;font-size:104px;line-height:1.02;letter-spacing:-2.6px;width:950px;text-wrap:balance}.s{position:absolute;font-size:42px;font-weight:500;line-height:1.25}
.car{position:absolute;background:#050506;padding:13px;border-radius:26px;box-shadow:0 0 0 2px #2b2d33,0 26px 50px #0009}.car img{width:100%;height:100%;border-radius:14px}
.f{position:absolute;background:linear-gradient(100deg,#6a6d75,#1b1c20 10%,#0c0d0f 50%,#1b1c20 90%,#7a7d85);padding:3px;box-shadow:0 34px 70px #0009,0 10px 24px #0006}.f>div{width:100%;height:100%;background:#040405;overflow:hidden}.f>div>div{width:100%;height:100%;overflow:hidden;position:relative}.f img{width:100%;height:100%}
.t{position:absolute;width:0;height:0}.t:before,.t:after{content:"";position:absolute;border-radius:50%;transform:translate(-50%,-50%)}.t:before{width:var(--d);height:var(--d);background:#FE32112e;border:var(--b) solid #FE3211}.t:after{width:calc(var(--d)*.42);height:calc(var(--d)*.42);background:#FE3211;box-shadow:0 0 0 var(--b) #fff}
.n{position:absolute;display:flex;gap:30px;align-items:center;font-size:47px;font-weight:700;letter-spacing:-.6px;line-height:1.12}.n b{flex:none;width:78px;height:78px;border-radius:50%;background:#fff;color:#FE3211;display:grid;place-items:center;font-weight:900;font-size:46px}"""
HR=2048/1200
def car(img,x,b,w,extra=""):
    h=(w-26)/HR+26; return f'<div class="car" style="left:{x:.1f}px;top:{b-h:.1f}px;width:{w:.1f}px;height:{h:.1f}px"><img src="{img}">{extra}</div>'
def fono(img,x,y,w,r,extra="",land=False,cam=True):
    """r = alto/ancho de la captura."""
    B=8 if w<520 or land else 10; iw=w-2*(B+3); h=iw*r+2*(B+3); R=w*.135 if not land else h*.135
    c='' if not cam else (f'<i class="a" style="left:50%;top:{iw*.028:.1f}px;width:{iw*.036:.1f}px;height:{iw*.036:.1f}px;margin-left:-{iw*.018:.1f}px;border-radius:50%;background:#050506"></i>' if not land else f'<i class="a" style="top:50%;left:{h*.03:.1f}px;width:{h*.036:.1f}px;height:{h*.036:.1f}px;margin-top:-{h*.018:.1f}px;border-radius:50%;background:#050506"></i>')
    return f'<div class="f" style="left:{x}px;top:{y}px;width:{w}px;height:{h:.1f}px;border-radius:{R:.1f}px"><div style="border-radius:{R-3:.1f}px;padding:{B}px"><div style="border-radius:{R-3-B:.1f}px"><img src="{img}">{c}{extra}</div></div></div>'
def toque(x,y,d): return f'<i class="t" style="left:{x*100:.2f}%;top:{y*100:.2f}%;--d:{d}px;--b:{max(3,d*.055):.1f}px"></i>'
T={"es":dict(t=["Tu celular, en la pantalla del carro","Por Wi-Fi, sin cables","Gíralo y míralo en grande","Manéjalo desde el carro","Listo en tres pasos"],mg="Tema Mirage Glass: se compra aparte en StradaOS",tc="Con el control táctil activado",
  p=["Conecta el celular y la pantalla a la misma red Wi-Fi","Desliza «Comenzar» en StradaOS Link","Elige tu pantalla y transmite"],f="La pantalla de tu celular en la de tu carro"),
 "en":dict(t=["Your phone, on your car screen","Over Wi-Fi, no cables","Rotate it for a bigger view","Use it from the car screen","Ready in three steps"],mg="Mirage Glass theme: sold separately in StradaOS",tc="With touch control turned on",
  p=["Connect phone and car screen to the same Wi-Fi","Slide “Get started” in StradaOS Link","Pick your screen and cast"],f="Your phone screen on your car screen")}
def h1(t,c,color="#fff",top=120): return f'<h1 style="left:{75+c*W}px;top:{top}px;color:{color}">{t}</h1>'
def escena(L,ox):
    (x,y,w,h),(tx,ty,tw,th),(bw,bh),(fx,fy,fw,fh)=mano(L,1920.5/1136)
    b=y+h+27; cx=x-32
    return (f'<div class="a" style="left:{-ox}px;top:0;width:{bw}px;height:{bh}px;background:url(_mano.jpg)">'+car(f"cap/{L}-mirage-oscuro-v.webp",cx,b,w+64)
      +f'<div class="a" style="left:{cx+13}px;top:{fy-90}px;width:{w+38}px;height:{b-13-fy+90}px;overflow:hidden"><div class="a" style="left:{fx-cx-13}px;top:90px;width:{fw}px;height:{fh}px;border-radius:46px;box-shadow:0 0 34px 6px #000b"></div></div>'
      +f'<img class="a" src="_tel-{L}.png" style="left:{tx}px;top:{ty}px;width:{tw}px;height:{th}px"></div>'),(cx+w/2+32)
def pares(L):
    t=T[L]; o=[]; _,c=escena(L,0); e,_=escena(L,round(c-540))
    o.append((2,e+'<div class="a" style="inset:0;background:linear-gradient(#0008 0,#0004 420px,#0000 700px)"></div>'+h1(t["t"][0],0)+h1(t["t"][1],1)
      +f'<p class="s" style="left:79px;top:342px;font-size:33px;color:#fffc">{t["mg"]}</p>'
      +fono(f"app/{L}-transmitiendo.webp",W+277,480,526,2340/1080)))
    x,y,w,h=dia(540,1000,870); cw=930; b=y+h/2+((cw-26)/HR+26)/2
    k="#0b0b0d"; tx,ty=.77,.50       # el mismo punto en las dos pantallas
    # el celular dentro de la captura del panel: x 52-470, y 152-1062 (de 2048x1200)
    cap=toque((52+418*tx)/2048,(152+910*ty)/1200,58)
    o.append((2,'<div class="a" style="inset:0;background:url(_dia.jpg)"></div><div class="a" style="inset:0;background:linear-gradient(#fffd 0,#fff9 420px,#fff0 760px)"></div>'
      +h1(t["t"][2],0,k)+h1(t["t"][3],1,k)+f'<p class="s" style="left:{79+W}px;top:345px;color:{k}">{t["tc"]}</p>'
      +car(f"cap/{L}-arco-claro-grande-h.webp",540-cw/2,b,cw)+fono(f"tel/{L}-h.webp",540-350,b+90,700,704/1536,land=True)
      +car(f"cap/{L}-arco-claro-panel-v.webp",W+540-cw/2,b,cw,f'<div class="a" style="inset:13px">{cap}</div>')
      +fono(f"tel/{L}-v.webp",W+570,b-330,410,1446/704,toque(tx,ty,92))))
    road='<svg class="a" style="inset:0" width="1080" height="1920" fill="none"><path d="M-200 2000C60 1700 120 1480 420 1330S900 1130 1300 820" stroke="#0a0a0b" stroke-width="520"/><path d="M-200 2000C60 1700 120 1480 420 1330S900 1130 1300 820" stroke="#fff" stroke-width="16" stroke-dasharray="150 110"/></svg>'
    o.append((1,'<div class="a" style="inset:0;background:#FE3211"></div>'+road+h1(t["t"][4],0,top=110)
      +"".join(f'<div class="n" style="left:77px;top:{345+i*118}px;width:930px;height:96px"><b>{i+1}</b><span>{s}</span></div>' for i,s in enumerate(t["p"]))
      +fono(f"app/{L}-inicio.webp",75,780,450,2340/1080)+fono(f"app/{L}-encontrada.webp",555,780,450,2340/1080)))
    return o
if __name__=="__main__":
    with sync_playwright() as p:
        br=p.chromium.launch()
        def foto(html,w,h,out,dsf=1):
            pg=br.new_page(viewport=dict(width=w,height=h),device_scale_factor=dsf); open("_p.html","w",encoding="utf8").write(f"<meta charset=utf8><style>{CSS}</style>{html}")
            pg.goto(f"file://{H}/_p.html"); pg.evaluate("document.fonts.ready"); pg.wait_for_timeout(400); pg.screenshot(path=out)
            print(out,pg.evaluate("[...document.images].filter(i=>!i.naturalWidth).map(i=>i.src)")); pg.close()
        for L in sys.argv[1:]:
            n=1
            for k,html in pares(L):
                foto(html,k*W,1920,"_p.png"); im=cv2.imread("_p.png")
                for c in range(k): cv2.imwrite(f"out/{L}-{n}.jpg",im[:,c*W:(c+1)*W],[1,94]); n+=1
            e,_=escena(L,16); k=.56
            foto(f'<div class="a" style="transform-origin:0 0;transform:scale({k}) translate(0,-530px)">{e}</div><div class="a" style="inset:0;background:linear-gradient(90deg,#0000 52%,#000b 68%)"></div><img class="a" src="../link/icon-512.png" style="left:622px;top:104px;width:92px;border-radius:21px"><b class="a" style="left:619px;top:212px;font-weight:900;font-size:60px;letter-spacing:-2px;line-height:1;white-space:nowrap">StradaOS Link</b><p class="a" style="left:622px;top:290px;width:350px;font-size:29px;line-height:1.24;font-weight:500;text-wrap:balance">{T[L]["f"]}</p>',1024,500,"_f.png",2)
            cv2.imwrite(f"out/feature-{L}.png",cv2.resize(cv2.imread("_f.png"),(1024,500),interpolation=cv2.INTER_AREA))
        br.close()
