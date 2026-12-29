"""Pantalla del celular para la ficha de Link: navegación neutra (ciudad inventada, sin marcas). Hace PNG y H.264."""
import random,sys
TEL="--png" in sys.argv   # --png: versión para el celular dibujado (2x, hora e íconos lejos de las esquinas)
from playwright.sync_api import sync_playwright
T={"es":dict(d="300 m",t="Gira a la derecha",s="Avenida del Parque",eta="12 min",k="4,8 km",a="Llegada 6:53",sp="km/h",r=["Avenida del Parque","Calle Mayor","Paseo del Río","Calle 12"],p="Parque Central",f="Tú"),
   "en":dict(d="300 m",t="Turn right",s="Park Avenue North",eta="12 min",k="4.8 km",a="Arrive 6:53",sp="km/h",r=["Park Avenue North","Main Street","Riverside Drive","12th Street"],p="Central Park",f="You")}
def city():
    random.seed(11); o=[]; b=[]
    xs=[-1500]; 
    while xs[-1]<1500: xs.append(xs[-1]+random.choice([118,132,150,172]))
    ys=[-1500]
    while ys[-1]<1500: ys.append(ys[-1]+random.choice([104,122,140,160]))
    # avenidas en posiciones fijas
    xs=[x for x in xs if abs(x)>70 and abs(x-430)>70 and abs(x+470)>70]+[0,430,-470]; ys=[y for y in ys if abs(y)>70 and abs(y+420)>70 and abs(y-520)>70]+[0,-420,520]
    xs.sort();ys.sort()
    for i in range(len(xs)-1):
        for j in range(len(ys)-1):
            x0,x1,y0,y1=xs[i]+11,xs[i+1]-11,ys[j]+11,ys[j+1]-11
            if 0<=xs[i]<430 and -1000<ys[j]<-420: continue   # parque
            if random.random()<.07: o.append(f'<rect x="{x0}" y="{y0}" width="{x1-x0}" height="{y1-y0}" rx="8" fill="#CFE6C4"/>'); continue
            n=random.choice([1,1,2,2]) if x1-x0<120 else 2; w=(x1-x0)/n
            for k in range(n):
                for (yy,hh) in ((y0+6,(y1-y0)/2-10),(y0+(y1-y0)/2+4,(y1-y0)/2-10)):
                    if random.random()<.16: continue
                    ins=random.choice([4,6,9])
                    b.append(f'<rect x="{x0+k*w+ins:.0f}" y="{yy:.0f}" width="{w-2*ins:.0f}" height="{hh*random.choice([1,.85,.7]):.0f}" rx="3"/>')
    minor="".join(f"M{x} -1500V1500" for x in xs)+"".join(f"M-1500 {y}H1500" for y in ys)
    major="M0 -1500V1500M430 -1500V1500M-470 -1500V1500M-1500 -420H1500M-1500 520H1500M-1500 -160L-470 -420M430 200L1500 640"
    park='<rect x="14" y="-1000" width="402" height="566" rx="22" fill="#BFE0B2"/><path d="M40 -960C200 -900 120 -700 390 -640M60 -470C160 -640 260 -560 380 -900" fill="none" stroke="#EAF5E4" stroke-width="7"/><ellipse cx="235" cy="-770" rx="82" ry="52" fill="#9CCBEA"/>'
    river='<path d="M-1500 760C-900 640 -500 1010 0 860S900 700 1500 960" fill="none" stroke="#A9D3EE" stroke-width="150"/>'
    return river+"".join(o)+f'<g fill="#DEE0E4">{"".join(b)}</g>'+"",minor,major,park
def page(L,w,h):
    t=T[L]; base,minor,major,park=city(); land=w>h
    ax,ay=(w*.63,h*.70) if land else (w*.47,h*.66); sc=1.0 if land else 1.12; rot=0
    route="M0 1500V-420H1500"
    lbl=lambda x,y,s,r=0:f'<text x="{x}" y="{y}" transform="rotate({r} {x} {y})">{s}</text>'
    svg=f'''<svg width="{w}" height="{h}" style="position:absolute;inset:0;background:#EDEFF2"><g transform="translate({ax} {ay}) scale({sc}) rotate({rot})">{base}
<path d="{minor}" stroke="#fff" stroke-width="17" fill="none"/>{park}<path d="{major}" stroke="#D3D7DE" stroke-width="42" fill="none"/><path d="{major}" stroke="#fff" stroke-width="35" fill="none"/>
<path d="M0 0V-420H1500" stroke="#B71F06" stroke-width="27" fill="none" stroke-linejoin="round"/><path d="M0 0V-420H1500" stroke="#FE3211" stroke-width="19" fill="none" stroke-linejoin="round"/>
<path d="M0 -300V-420H96" stroke="#fff" stroke-width="7" fill="none" stroke-linejoin="round" stroke-linecap="round"/><path d="M84 -436L104 -420L84 -404" stroke="#fff" stroke-width="7" fill="none" stroke-linejoin="round" stroke-linecap="round"/>
<g font-family="Roboto" font-weight="600" font-size="21" fill="#5B6270" stroke="#fff" stroke-width="5" paint-order="stroke" text-anchor="middle">{lbl(-235 if land else (215 if False else 250),-413 if land else -450,t["r"][0] if land else "")}{lbl(437,-120,t["r"][1],90)}{lbl(-463,-60,t["r"][3],90)}{lbl(-210,527,t["r"][0] if 0 else t["r"][2])}<g fill="#3F7A35">{lbl(215,-590,t["p"])}</g></g>
<circle r="58" fill="#FE3211" opacity=".16"/><circle r="34" fill="#fff"/><path d="M0 -22L17 16L0 7L-17 16Z" fill="#FE3211" stroke="#FE3211" stroke-width="3" stroke-linejoin="round"/></g></svg>'''
    status=f'<div class="st" style="{"padding:0 44px" if land else ""}"><b>6:41</b><span><svg width="92" height="26" viewBox="0 0 92 26" fill="currentColor"><path d="M2 22h4v-6H2zM9 22h4V12H9zM16 22h4V8h-4zM23 22h4V3h-4z"/><path d="M34 9a17 17 0 0 1 24 0l-12 13z"/><rect x="66" y="6" width="20" height="14" rx="4"/><rect x="87" y="10" width="3" height="6" rx="1.5"/></svg></span></div>'
    turn='<svg width="{0}" height="{0}" viewBox="0 0 64 64" fill="none" stroke="#fff" stroke-width="8" stroke-linecap="round" stroke-linejoin="round"><path d="M16 56V32a10 10 0 0 1 10-10h24M38 8l14 14-14 14"/></svg>'
    if land:
        nav=f'<div class="n" style="left:40px;top:58px;width:470px;padding:26px 28px">{turn.format(84)}<div><i>{t["d"]}</i><p>{t["t"]}</p><small>{t["s"]}</small></div></div>'
        bot=f'<div class="b" style="left:40px;bottom:44px;width:470px"><div><i>{t["eta"]}</i><p>{t["k"]} · {t["a"]}</p></div><u>×</u></div>'
        spd=f'<div class="s" style="right:44px;bottom:44px"><i>0</i>{t["sp"]}</div>'
    else:
        nav=f'<div class="n" style="left:24px;right:24px;top:62px;padding:28px 28px">{turn.format(100)}<div><i>{t["d"]}</i><p>{t["t"]}</p><small>{t["s"]}</small></div></div>'
        bot=f'<div class="b" style="left:24px;right:24px;bottom:44px"><div><i>{t["eta"]}</i><p>{t["k"]} · {t["a"]}</p></div><u>×</u></div>'
        spd=f'<div class="s" style="left:28px;bottom:248px"><i>0</i>{t["sp"]}</div>'
    return f'''<meta charset=utf8><style>*{{margin:0;box-sizing:border-box}}body{{width:{w}px;height:{h}px;overflow:hidden;position:relative;font-family:Roboto;color:#15171B}}
.st{{position:absolute;left:0;right:0;top:{8 if TEL else 0}px;height:54px;padding:0 {66 if TEL else 34}px;display:flex;justify-content:space-between;align-items:center;font-size:27px;color:#15171B}}.st b{{font-weight:600}}.st span{{display:flex}}
.n{{position:absolute;display:flex;gap:24px;align-items:center;background:#17191E;color:#fff;border-radius:34px;box-shadow:0 10px 28px #0004}}
i{{font-style:normal;font-weight:800;font-size:60px;letter-spacing:-1.5px;line-height:1.05;display:block}}.n p{{font-size:36px;font-weight:600;line-height:1.2}}.n small{{font-size:29px;color:#B9BEC8}}
.b{{position:absolute;display:flex;justify-content:space-between;align-items:center;background:#fff;border-radius:34px;padding:26px 30px;box-shadow:0 10px 28px #0003}}.b p{{font-size:30px;color:#5B6270;font-weight:500;margin-top:4px}}.b i{{color:#D6260A}}
u{{text-decoration:none;width:78px;height:78px;border-radius:50%;background:#EDEFF2;display:grid;place-items:center;font-size:54px;line-height:1;font-weight:400;color:#15171B}}
.s{{position:absolute;width:128px;height:128px;border-radius:50%;background:#fff;box-shadow:0 8px 22px #0003;display:flex;flex-direction:column;align-items:center;justify-content:center;font-size:21px;font-weight:500;color:#5B6270}}.s i{{font-size:50px;color:#15171B}}</style>{svg}{status}{nav}{spd}{bot}'''
with sync_playwright() as p:
    b=p.chromium.launch()
    for L in T:
        for k,(w,h) in (dict(v=(704,1446),h=(1536,704)) if TEL else dict(v=(704,1536),h=(1536,704))).items():
            pg=b.new_page(viewport=dict(width=w,height=h),device_scale_factor=2 if "--png" in sys.argv else 1)
            pg.set_content(page(L,w,h)); pg.wait_for_timeout(300); pg.screenshot(path=f"tel-{L}-{k}.png"); pg.close()
    b.close()
