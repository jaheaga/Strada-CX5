"""Dibujos de las dos apps inventadas (navegación y música) para las capturas de promoción. Uso: python3 gen.py"""
import os
from playwright.sync_api import sync_playwright
H=os.path.dirname(os.path.abspath(__file__)); R=os.path.abspath(H+"/../../..")
F="".join(f"@font-face{{font-family:R;font-weight:{w};src:url(file://{R}/site/fonts/roboto-latin-{w}-normal.woff2)}}" for w in (400,500,700))
B=f"<meta charset=utf8><style>{F}*{{margin:0;box-sizing:border-box}}body{{font-family:R;width:964px;height:596px;overflow:hidden;position:relative;color:#fff}}</style>"
T={"es":dict(m="350 m",c="Gira a la derecha",v="Avenida del Río",e="14 min",l="6,2 km · llegas 9:34",alb="Luces de ciudad",a="Sigue"),"en":dict(m="0.2 mi",c="Turn right",v="River Avenue",e="14 min",l="3.9 mi · arrive 9:34",alb="City Lights",a="Up next")}
def nav(t,claro):
    f,b,c,ag,vd,tx,ct,sb=("#E9EDF1","#fff","#fff","#BFDDF2","#CFE7CC","#14202E","#fff","#5A6878") if claro else ("#17202B","#222E3C","#2D3B4B","#12344A","#1C3A33","#fff","#0E1621","#A9B7C6")
    cal="".join(f'<path d="M{x} -40 L{x+150} 660" stroke="{c}" stroke-width="{16 if i%3 else 26}"/>' for i,x in enumerate(range(-160,1100,118)))+"".join(f'<path d="M-40 {y+60} L1010 {y-60}" stroke="{c}" stroke-width="{16 if i%2 else 28}"/>' for i,y in enumerate(range(-20,720,104)))
    ruta="M575 640 L531 434 L520 384 L846 346 L800 130 L783 50 L1000 25"
    return B+f'''<body style="background:{f}"><svg width="964" height="596" style="position:absolute">{'<rect width="964" height="596" fill="'+f+'"/>'}<path d="M600 -20C640 160 760 210 1000 230V-20Z" fill="{ag}"/><path d="M60 330L250 308L290 480L95 505Z" fill="{vd}"/><g fill="none">{cal}<path d="{ruta}" stroke="#0B57D0" stroke-width="30" stroke-linejoin="round" stroke-linecap="round"/><path d="{ruta}" stroke="#4C9BFF" stroke-width="19" stroke-linejoin="round" stroke-linecap="round"/></g>
<g transform="translate(531 434) rotate(-12)"><circle r="40" fill="#4C9BFF" opacity=".28"/><circle r="27" fill="#fff"/><path d="M0 -17L13 13L0 6L-13 13Z" fill="#1669E0"/></g></svg>
<div style="position:absolute;left:24px;top:24px;width:400px;background:#1669E0;border-radius:26px;padding:22px 24px;display:flex;gap:20px;align-items:center;color:#fff"><svg width="74" height="74" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M6 21V11.500a3.500 3.500 0 0 1 3.500-3.500H19M14.500 3.500L19 8l-4.500 4.500"/></svg><div><div style="font-size:46px;font-weight:700;line-height:1">{t["m"]}</div><div style="font-size:25px;margin-top:8px">{t["c"]}</div><div style="font-size:22px;opacity:.86">{t["v"]}</div></div></div>
<div style="position:absolute;left:24px;bottom:24px;width:330px;background:{ct};color:{tx};border-radius:26px;padding:20px 26px"><div style="font-size:42px;font-weight:700;color:{'#1669E0' if claro else '#7FB8FF'};line-height:1.05">{t["e"]}</div><div style="font-size:23px;color:{sb};margin-top:6px">{t["l"]}</div></div></body>'''
def mus(t,claro):
    f,tx,sb,ln=("#F4F1FA","#1D1630","#6A6080","#00000018") if claro else ("#15101F","#fff","#B7ABCB","#ffffff24")
    ic=lambda d,s,x="":f'<svg width="{s}" height="{s}" viewBox="0 0 24 24" fill="{tx}" {x}>{d}</svg>'
    return B+f'''<body style="background:{f};color:{tx}"><div style="position:absolute;left:44px;top:60px;width:404px;height:404px;border-radius:30px;overflow:hidden;background:linear-gradient(160deg,#FF8A5C,#D9468F 46%,#4A2AA8)"><svg width="404" height="404" viewBox="0 0 404 404"><circle cx="202" cy="196" r="84" fill="#FFD9A0"/><g fill="#231447"><path d="M0 250h34v-70h42v54h30v-96h48v120h28v-46h44v72h26v-104h50v60h30v-34h38v52h34V404H0Z"/></g><path d="M202 300L120 404H284Z" fill="#0E0822"/><path d="M202 318V404" stroke="#FFD9A0" stroke-width="5" stroke-dasharray="16 12"/></svg></div>
<div style="position:absolute;left:490px;right:44px;top:84px"><div style="font-size:52px;font-weight:700;letter-spacing:-.02em">Night Drive</div><div style="font-size:28px;color:{sb};margin-top:8px">StradaOS · {t["alb"]}</div>
<div style="margin-top:58px;height:8px;border-radius:4px;background:{ln}"><div style="width:38%;height:8px;border-radius:4px;background:#D9468F"></div></div><div style="display:flex;justify-content:space-between;font-size:21px;color:{sb};margin-top:12px"><span>1:21</span><span>3:35</span></div>
<div style="display:flex;align-items:center;justify-content:space-between;margin-top:40px;padding:0 26px">{ic('<path d="M6 6h2v12H6zm3.500 6l8.500 6V6z"/>',68)}<div style="width:112px;height:112px;border-radius:56px;background:#D9468F;display:flex;align-items:center;justify-content:center"><svg width="62" height="62" viewBox="0 0 24 24" fill="#fff"><path d="M6 5h4v14H6zM14 5h4v14h-4z"/></svg></div>{ic('<path d="M6 18l8.500-6L6 6zM16 6v12h2V6z"/>',68)}</div></div>
<div style="position:absolute;left:44px;right:44px;bottom:34px;font-size:23px;color:{sb}">{t["a"]}: <b style="color:{tx};font-weight:500">Open Road</b></div></body>'''
ico=lambda bg,d:f'<body style="margin:0;background:none"><div style="width:192px;height:192px;border-radius:96px;background:{bg};display:flex;align-items:center;justify-content:center"><svg width="112" height="112" viewBox="0 0 24 24" fill="#fff">{d}</svg></div>'
with sync_playwright() as p:
    b=p.chromium.launch(executable_path="/usr/bin/google-chrome")
    def foto(n,h,w,hh,**k):
        open(H+"/_p.html","w",encoding="utf8").write(h); g=b.new_page(viewport={"width":w,"height":hh}); g.goto(f"file://{H}/_p.html"); g.evaluate("document.fonts.ready"); g.wait_for_timeout(150); g.screenshot(path=f"{H}/{n}.png",**k); g.close()
    for L,t in T.items():
        for m in (0,1):
            s="claro" if m else "oscuro"; foto(f"nav-{L}-{s}",nav(t,m),964,596); foto(f"mus-{L}-{s}",mus(t,m),964,596)
    foto("ico-nav",ico("#1669E0",'<path d="M12 2L4.500 20.300l.7.7L12 18l6.800 3 .7-.7z"/>'),192,192,omit_background=True); foto("ico-mus",ico("#D9468F",'<path d="M12 3v10.550A4 4 0 1 0 14 17V7h4V3z"/>'),192,192,omit_background=True)
    b.close()
os.remove(H+"/_p.html")
