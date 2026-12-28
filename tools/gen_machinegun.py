"""Флюкс-Пулемёт: модель, атлас и эскизный лист .

Единица — 1/32 блока, дуло в -x, верх в +y, игрок с правой руки видит бок +z.
Каждая грань рисуется отдельно: тёмный кант, светлая кромка, редкие следы
материала, заклёпки. Подвижное лежит отдельными деталями (Bone), место им
ставит RenderFluxMachinegun. Формат сетки — BakedMesh.

Запуск: python tools/gen_machinegun.py [лист.png]
"""
import math,os,random,sys
import numpy as np
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,os.path.join(HERE,"concepts"))
ARGS,sys.argv=sys.argv,[sys.argv[0]]
import render as R
sys.argv=ARGS
R.S=1
hexes=lambda s: [tuple(int(c[i:i+2],16) for i in(0,2,4)) for c in s.split()]
# от тени к блику
STEEL=hexes("17161D 24232C 34323E 474552 5F5C6B 807D8C A9A6B4")
DARK=hexes("0E0D12 16151B 201F27 2C2A34 3B3945 514E5D 6E6B7A")
BRASS=hexes("2E240C 4A3813 6E541C 96742A B48E3C D0AC52 EBD07E")
THAUM=hexes("1C1030 2B1845 3A2059 4C2C70 62408A 7E5AA6 A583C8")
WOOD=hexes("24170D 35230F 4A321B 5F4224 75542F 8C683C A5804E")
BLACK=hexes("050506 08080A 0B0B0E 0E0E12 121217 17171D 1C1C23")

def face(pal,w,h,rs,kind):
    """Одна грань: спокойный тон, пара следов материала, кант и светлая кромка."""
    t=np.empty((h,w,3)); base=3
    t[:]=pal[base]
    if w*h>=12:
        if kind=="wood":        # волокна вдоль длинной стороны, рвутся и не повторяются
            long_x=w>=h; n=h if long_x else w; m=w if long_x else h
            for i in range(n):
                k=rs.choice((2,3,3,4)); j=0
                while j<m:
                    run=rs.randint(3,9)
                    for q in range(j,min(m,j+run)): t[(i,q) if long_x else (q,i)]=pal[k]
                    j+=run; k=rs.choice((2,3,3,4)) if rs.random()<.5 else k
            if w*h>60:
                y,x=rs.randrange(1,h-1),rs.randrange(1,w-1); t[y,x]=pal[0]; t[y,x-1]=pal[1]
        else:                   # металл: царапины и потёртости пятнами по 2-3 текселя
            for _ in range(max(1,w*h//26)):
                y,x=rs.randrange(h),rs.randrange(w); k=rs.choice((2,2,4)); run=rs.randint(1,3)
                for q in range(run): t[y,min(w-1,x+q)]=pal[k]
            if kind=="cast":
                for _ in range(w*h//30):
                    y,x=rs.randrange(h),rs.randrange(w); t[y,x]=pal[1]
                    if y+1<h: t[y+1,x]=pal[4]
    if w>2 and h>2:
        t[-1]=pal[1]; t[:,-1]=pal[2]; t[:,0]=pal[4]; t[0]=pal[5]; t[0,0]=pal[6]; t[-1,-1]=pal[0]
    elif h>2: t[0]=pal[5]; t[-1]=pal[1]
    elif w>2 and h==2: t[0]=pal[4]; t[1]=pal[2]
    return t
KIND={id(WOOD):"wood",id(DARK):"cast"}

class Part(R.Scene):
    """Деталь: коробки задаются углами."""
    def b(s,x0,y0,z0,x1,y1,z1,pal,rot=(0,0,0),pivot=None,marks=None,glow=0.0,flat=None):
        n=len(s.f); s.box(((x0+x1)/2,(y0+y1)/2,(z0+z1)/2),(x1-x0,y1-y0,z1-z0),np.full((1,1,3),255.0),rot,pivot,bevel=False)
        for i,name in zip(range(n,len(s.f)),"fblrtu"):
            o,u,v,nn,t,g,a=s.f[i]; h,w=g.shape
            rs=random.Random(f"{x0}{y0}{z0}{x1}{name}{pal[3]}")
            t=face(pal,w,h,rs,KIND.get(id(pal),"plate")) if flat is None else np.full((h,w,3),float(flat))
            g=np.full((h,w),float(glow))
            for mx,my,col in (marks or {}).get(name,()):
                if -w<=mx<w and -h<=my<h: t[my,mx]=col
            s.f[i]=(o,u,v,nn,t,g,a)
    def octa(s,x0,x1,r,pal,**kw):
        """Восьмигранник вокруг оси ствола. Торцы чуть разведены, иначе мерцают."""
        q=r*math.tan(math.pi/8)
        for i in range(4):
            e=.012*i; s.b(x0+e,-q,-r,x1-e,q,r,pal,rot=(45*i,0,0),pivot=(0,0,0),**kw)

rivets=lambda w,h,pal,*at: [(x,y,pal[6]) for x,y in at]+[(x,y+1,pal[0]) for x,y in at]

def gun():
    P={}
    def part(name): P[name]=Part(); return P[name]
    b=part("body")
    # ---- ствол и кожух с рёбрами охлаждения
    b.octa(-37,-6,3.7,DARK)
    for i in range(7): b.octa(-33+i*3.7,-31.6+i*3.7,5.8,STEEL)
    for a in(0,90,270): b.b(-35,5.2,-1.2,-6,6.7,1.2,THAUM,rot=(a,0,0),pivot=(0,0,0))
    b.octa(-37.2,-34.6,6.6,BRASS); b.octa(-8.6,-5.6,6.6,BRASS)
    b.octa(-46,-37,2.3,DARK); b.octa(-49.5,-45,3.4,BRASS)
    for i in range(4): b.b(-48.6,-.45,-3.5,-46.2,.45,3.5,BLACK,rot=(45*i+22.5,0,0),pivot=(0,0,0))
    b.octa(-49.62,-49.4,1.7,BLACK)
    b.b(-36.4,6.4,-.6,-35.2,10,.6,BRASS)
    # ---- цевьё, сошки, ручка для переноски
    b.b(-31,-9,-2.6,-12,-5.2,2.6,WOOD); b.b(-31.4,-9.4,-3,-29.8,-5,3,BRASS); b.b(-13.4,-9.4,-3,-11.8,-5,3,BRASS)
    for z in(-1,1):
        z0,z1=sorted((z*4.6,z*5.8)); b.b(-35.5,-7.2,z0,-15,-6,z1,STEEL); z0,z1=sorted((z*4.2,z*6.2)); b.b(-15.4,-8,z0,-13.2,-5.4,z1,DARK)
    b.b(-24,6.5,-.7,-22.8,11,.7,STEEL); b.b(-14.2,6.5,-.7,-13,11,.7,STEEL); b.b(-25.4,10.6,-1.2,-11.6,13,1.2,WOOD)
    b.b(-25.8,10.4,-1.4,-24.6,13.2,1.4,BRASS); b.b(-12.4,10.4,-1.4,-11.2,13.2,1.4,BRASS)
    # ---- ствольная коробка
    side=rivets(20,9,STEEL,(1,1),(18,1),(1,7),(18,7))
    b.b(-6,-4,-4,14,5,4,STEEL,marks={"b":side,"f":side})
    b.b(-6.4,-5.4,-4.4,14.4,-3.6,4.4,BRASS); b.b(13,-4.2,-4.3,15,5.3,4.3,BRASS)
    rune=[(x,y,THAUM[6]) for x,y in((2,1),(3,1),(1,2),(4,2),(1,3),(4,3),(2,4),(3,4),(7,1),(7,2),(7,3),(7,4),(8,2),(6,3))]
    for z in(-1,1):
        z0,z1=sorted((z*3.9,z*4.7)); b.b(5.6,-3,z0,14.6-1.8,1.6,z1,THAUM,marks={"b":rune,"f":rune})
    # приёмник ленты слева, окно для гильз справа
    b.b(-3.6,-1,3.9,5.6,.2,7.6,DARK); b.b(-3.8,-1,3.9,-2.8,4.8,7.2,BRASS); b.b(4.8,-1,3.9,5.8,4.8,7.2,BRASS)
    b.b(-2.8,.2,3.9,4.8,4.4,4.1,BLACK); b.b(-2.6,.4,-4.12,4.6,3.8,-3.9,BLACK); b.b(4.4,0,-6,5.6,4.2,-3.9,BRASS)
    b.b(6.4,2.6,3.9,13,3.6,4.12,BLACK)
    # ---- рукоять, спуск, приклад
    b.b(7.6,-15,-2,12,-4.6,2,WOOD,rot=(0,0,14),pivot=(10,-4.6,0)); b.b(7.3,-16,-2.3,12.3,-14.6,2.3,BRASS,rot=(0,0,14),pivot=(10,-4.6,0))
    b.b(.4,-9.4,-.8,8.6,-8.4,.8,BRASS); b.b(.4,-9.4,-.8,1.4,-5,.8,BRASS); b.b(4.6,-8,-.45,5.6,-5,.45,STEEL)
    b.b(15,.2,-1.6,21,3.4,1.6,STEEL); b.b(15,-3.4,-1.2,21,-1.2,1.2,DARK)
    b.b(20,-3.6,-2.6,33,4.2,2.6,WOOD); b.b(24.5,-7.4,-2.2,33,-3.4,2.2,WOOD); b.b(33,-7.9,-2.9,34.4,4.8,2.9,BRASS)
    b.b(20.2,-4,-2.9,21.8,4.5,2.9,THAUM)
    # ---- крышка: петля спереди, прицел сзади
    l=part("lid"); top=rivets(15,7,THAUM,(1,1),(13,1),(1,4),(13,4))
    l.b(0,0,-3.6,15,2.4,3.6,THAUM,marks={"t":top}); l.b(.6,-.1,-4,2.2,1.8,4,BRASS); l.b(12.8,-.2,-3.9,14.2,1.9,3.9,BRASS)
    l.b(4,2.3,-1.9,11.4,3,1.9,DARK); l.b(13,2.3,-1.4,14,5,-.5,BRASS); l.b(13,2.3,.5,14,5,1.4,BRASS)
    w=part("window"); w.b(4.8,2.9,-1.1,10.6,3.25,1.1,STEEL,flat=255,glow=1)
    # ---- затвор, накал ствола
    k=part("bolt"); k.b(0,-.6,-.2,1.4,.7,2.2,STEEL); k.b(-.4,-1,2,1.8,1.1,3.8,BRASS)
    hot=part("heat"); hot.octa(-34.7,-8.5,3.76,STEEL,flat=255,glow=1); hot.octa(-46.1,-37,2.36,STEEL,flat=255,glow=1)
    ribs=part("ribs")
    for i in range(7): ribs.octa(-33.05+i*3.7,-31.55+i*3.7,5.86,STEEL,flat=255,glow=1)
    # ---- звено ленты: патрон лежит вдоль ствола, головка смотрит вперёд
    c=part("link"); c.b(-1.6,-.85,-.85,3.6,.85,.85,BRASS); c.b(3.5,-1.05,-1.05,4.2,1.05,1.05,BRASS)
    c.b(-.6,-1,-1.02,.8,1,1.02,DARK); c.b(1.6,-1,-1.02,2.8,1,1.02,DARK)
    h=part("head"); h.b(-4.1,-.6,-.6,-1.6,.6,.6,STEEL,flat=255,glow=1)
    # ---- вспышка у дула: горит один-два тика
    f=part("flash"); f.b(-56,-1.5,-1.5,-49.7,1.5,1.5,STEEL,flat=255,glow=1)
    for a in(0,60,120): f.b(-61,-.45,-3.4,-50,.45,3.4,STEEL,rot=(a,0,0),pivot=(0,0,0),flat=255,glow=1)
    return P
TINT={"incendiary":(255,140,46),"illuminating":(255,255,235),"vis":(196,120,240),"flux":(150,176,62),"ball":(176,176,190),"spark":(90,226,255)}

# ---- лента: первые звенья выходят из приёмника, дальше висит свободно
FEED=(1.0,2.2,5.2); STEP=2.05
def belt(n):
    """Места звеньев: (y,z,наклон в градусах)."""
    y,z,a=FEED[1],FEED[2],62.0; out=[]
    for i in range(n):
        out.append((y,z,a)); a=max(0.0,a-24.0) if i else a-10
        y-=STEP*math.cos(math.radians(a)); z+=STEP*math.sin(math.radians(a))
    return out
def moved(p,dx=0,dy=0,dz=0,rx=0,tint=None,glow=.7):
    s=Part(); c,q=math.cos(math.radians(-rx)),math.sin(math.radians(-rx)); M=np.array([[1,0,0],[0,c,-q],[0,q,c]]); d=np.array([dx,dy,dz],float)
    for o,u,v,n,t,g,a in p.f: s.f.append((M@o+d,M@u,M@v,M@n,t*(np.array(tint)/255) if tint else t,g*(glow if tint else 1),a))
    return s
def assembled(P,links,kind,heat=0.0):
    s=Part(); s.f+=P["body"].f; s.f+=moved(P["lid"],-5.4,5).f; s.f+=moved(P["window"],-5.4,5,tint=TINT[kind]).f; s.f+=moved(P["bolt"],7,3.1,4).f
    if heat:
        for o,u,v,n,t,g,a in P["heat"].f: s.f.append((o,u,v,n,t*np.array([1,.16+.34*heat,.05+.05*heat]),g*heat,.25+.7*heat))
    for y,z,a in belt(links): s.f+=moved(P["link"],FEED[0],y,z,a).f; s.f+=moved(P["head"],FEED[0],y,z,a,TINT[kind],.3).f
    return s
def sheet(P,out):
    cells=[(212,12,12,"incendiary",.0),(180,0,8,"vis",0.),(146,16,12,"spark",.9),(30,14,5,"flux",.0),(238,18,12,"illuminating",.5),(180,80,12,"ball",0.)]
    W,H=640,430; page=Image.new("RGB",(W*2,H*3))
    for i,(yaw,pitch,n,kind,heat) in enumerate(cells): page.paste(assembled(P,n,kind,heat).render(yaw,W,H,7.0,pitch,cy=-4),(i%2*W,i//2*H))
    page.save(out)

def bake(P):
    """Сетка и атласы для игры. Чужих текстур внутри нет, поэтому файлы лежат в репозитории."""
    import gen_quantum_armour as Q
    Q.OUT=os.path.join(R.G.ROOT,"textures","models"); Q.MESH=os.path.join(R.G.ROOT,"models","weapon")
    class Rig: bones=[(n,0,0,Q.ZERO,Q.ZERO,p) for n,p in P.items()]
    Q.save(Rig,"flux_machinegun",256)

if __name__=="__main__":
    P=gun(); bake(P)
    if len(sys.argv)>1: sheet(P,sys.argv[1])
    print({k:len(p.f) for k,p in P.items()})
