"""Аспектный Синтезатор (грани корпуса, корона, решётка) и три значка Клинка.

Решётка лежит отдельным белым листом: TESR красит её в цвет аспекта.
Запуск: python tools/gen_synthesizer_blade.py [лист.png]
"""
import math,os,random,sys
from PIL import Image
ROOT=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),"src","main","resources","assets","unboundtech","textures")
hexes=lambda s:[tuple(int(c[i:i+2],16) for i in(0,2,4)) for c in s.split()]
IR=hexes("23262F 414652 656C7B 8E95A5 B7BECB DCE1EA FAFCFF")
VO=hexes("07040E 100A1C 1B122D 2A1C46 3D2B64 5A4488")
BR=hexes("2E240C 5A4416 8A6A22 B8923C DDB95C F6E29A")
N=64
class Leaf:
    def __init__(s,col=IR[3]): s.i=Image.new("RGBA",(N,N),col+(255,)); s.p=s.i.load()
    def dot(s,x,y,c,a=255):
        if 0<=x<N and 0<=y<N: s.p[x,y]=tuple(c)+(a,)
    def box(s,x0,y0,x1,y1,c):
        for y in range(y0,y1):
            for x in range(x0,x1): s.dot(x,y,c)
    def plate(s,x0,y0,x1,y1,pal,seed,sunk=False):
        """Лист металла: фаска в два тона, несколько царапин и сколов."""
        r=random.Random(seed); s.box(x0,y0,x1,y1,pal[3]); hi,lo=(pal[1],pal[5]) if sunk else (pal[5],pal[1])
        for _ in range((x1-x0)*(y1-y0)//55):
            x,y=r.randrange(x0,x1),r.randrange(y0,y1); k=r.choice((2,2,4)); d=r.choice((-1,0,1))
            for q in range(r.randint(1,4)):
                if x0<=x+q<x1 and y0<=y+q*d<y1: s.dot(x+q,y+q*d,pal[k])
        for x in range(x0,x1): s.dot(x,y0,hi); s.dot(x,y1-1,lo)
        for y in range(y0,y1): s.dot(x0,y,hi if y<y1-1 else lo); s.dot(x1-1,y,lo)
        if not sunk: s.dot(x0,y0,pal[6 if len(pal)>6 else 5]); s.dot(x0+1,y0+1,pal[4])
    def rivet(s,x,y,pal=IR): s.box(x,y,x+2,y+2,pal[4]); s.dot(x,y,pal[-1]); s.dot(x+1,y+1,pal[1]); s.dot(x,y+2,pal[1]); s.dot(x+1,y+2,pal[1])
def lattice(x,y,x0,y0,w,h):
    """Косая решётка; в узлах утолщения."""
    a,b=(x-x0+y-y0)%12,(x-x0-(y-y0))%12
    if a in(0,1) and b in(0,1,11): return 255
    if a==0 or b==0: return 215
    if a in(1,11) or b in(1,11): return 70
    return 0
def side(front=False,on=False):
    t=Leaf(); t.plate(0,16,64,64,IR,3); g=Image.new("RGBA",(N,N),(255,255,255,0)); q=g.load()
    for x0,x1 in((0,8),(56,64)): t.plate(x0,16,x1,64,IR,x0+9)
    t.plate(8,16,56,22,VO,4); t.plate(8,56,56,64,VO,5)
    for x in(2,59):
        for y in(19,38,58): t.rivet(x,y)
    for x in range(12,53,8): t.rivet(x,18,BR)
    t.plate(11,24,53,54,BR,6); t.box(13,26,51,52,VO[0])
    for y in range(26,52):
        for x in range(13,51):
            a=lattice(x,y,13,26,38,26)
            if y<28 or x<15: t.dot(x,y,VO[0])
            elif a>=200: t.dot(x,y,VO[4] if (x+y)%5 else VO[5])
            elif a: t.dot(x,y,VO[2])
            else: t.dot(x,y,VO[1] if y>40 else VO[0])
            if a: q[x,y]=(255,255,255,a)
    if front:   # щиток с полоской и гнездо фиала
        t.plate(20,56,44,63,IR,8); c=[(0x2C,0x8C,0x3E),(0x7C,0xF0,0x8A)] if on else [(0x24,0x5E,0x86),(0x66,0xB8,0xE8)]
        t.box(23,58,41,61,VO[0]); t.box(24,59,40,60,c[1]); t.box(24,60,40,61,c[0])
        t.plate(25,20,39,27,BR,11); t.box(28,22,36,27,VO[0]); t.box(29,22,31,26,(0x9F,0xC6,0xD6)); t.box(31,22,35,26,(0x3E,0x5C,0x70)); t.box(29,21,35,22,BR[5])
    return t.i,g
def top():
    t=Leaf(); t.plate(0,0,64,64,IR,21); t.plate(5,5,59,59,VO,22); g=Image.new("RGBA",(N,N),(255,255,255,0)); q=g.load()
    for x in(6,46):
        for y in(6,46): t.plate(x,y,x+12,y+12,BR,x+y); t.box(x+2,y+2,x+10,y+10,VO[0])
    for y in range(64):
        for x in range(64):
            r=math.hypot(x-31.5,y-31.5)
            if r<20:
                if r>17.4: t.dot(x,y,BR[4] if x+y<62 else BR[2])
                elif r>16.4: t.dot(x,y,BR[0])
                else:
                    a=lattice(x,y,32,32,1,1) if r<15.6 else 0; t.dot(x,y,VO[4] if a>200 else VO[2] if a else VO[0])
                    if a: q[x,y]=(255,255,255,a)
    for x,y in((30,1),(30,60),(1,30),(60,30)): t.rivet(x,y)
    return t.i,g
def rod():
    """Стержень короны: 4 точки на единицу, пояс из латуни и светлый наконечник."""
    t=Leaf()
    for y in range(64):
        for x in range(64):
            u,v=x%8,y%16; k=(5,6,5,4,3,2,1,2)[u]
            if v in(0,1): k=min(6,k+1)
            c=IR[k]
            if 5<=v<=8: c=BR[(4,5,4,3,2,1,0,1)[u] if v in(5,8) else (5,5,4,4,3,2,1,1)[u]]
            if v==4 or v==9: c=IR[1]
            t.dot(x,y,c)
    return t.i
MODES=((255,201,58),(255,59,46),(180,92,255))
def blade(rgb):
    """Белый иридий поверх ихориевой сердцевины, кромка горит цветом режима."""
    S=32; im=Image.new("RGBA",(S,S),(0,0,0,0)); p=im.load(); r=random.Random(5)
    dark=tuple(int(c*.45) for c in rgb); light=tuple(int(c+(255-c)*.55) for c in rgb)
    for y in range(S):
        for x in range(S):
            t=x+(S-1-y); s=x-(S-1-y)           # вдоль клинка и поперёк
            c=None; w=6 if t<50 else 6-(t-50)*.6
            if 21<=t<=60 and abs(s)<=w+.01:
                e=w-abs(s)                     # сколько до края
                if s<0: c=rgb if e<1 else light if e<2.4 and (t//2)%4 else rgb if e<2.4 else IR[6] if s<-2 else IR[5]
                else:   c=IR[0] if e<1 else dark if e<2 else IR[3] if s>2 else IR[4]
                if abs(s)<=1 and 24<=t<=50: c=((0xFF,0xD8,0x62),(0xE2,0x9A,0x22),(0xB4,0x6C,0x12))[s+1] if (t//3)%4 else VO[1]
                if e>3 and r.random()<.06: c=IR[2]
                if t>=58: c=light
            if 17<=t<=20 and abs(s)<=11:       # гарда
                c=BR[5] if t==20 else BR[4] if t==19 else BR[2] if t==18 else BR[0]
                if abs(s)>=10: c=BR[0]
                if abs(s)<=2: c=light if s<0 else rgb
            if 7<=t<17 and abs(s)<=2: c=VO[5] if (t+s)%4==0 else VO[3] if abs(s)<2 else VO[1]
            if 2<=t<7 and abs(s)<=3: c=BR[5] if s<0 and t>4 else BR[3] if t>3 else BR[1]
            if c: p[x,y]=tuple(c)+(255,)
    return im
def main():
    b=os.path.join(ROOT,"blocks"); s,g=side(); f,fg=side(True); fa,_=side(True,True); t,tg=top(); r=rod()
    for n,i in(("side",s),("front",f),("front_active",fa),("top",t),("rod",r)): i.save(os.path.join(b,"aspect_synthesizer_"+n+".png"))
    lat=Image.new("RGBA",(128,64)); lat.paste(g,(0,0)); lat.paste(tg,(64,0)); lat.save(os.path.join(ROOT,"models","aspect_synthesizer_lattice.png"))
    ic=[blade(m) for m in MODES]
    for k,i in enumerate(ic): i.save(os.path.join(ROOT,"items","ichor_iridium_blade_%d.png"%k))
    if len(sys.argv)>1:
        pg=Image.new("RGBA",(1040,480),(40,40,48,255))
        for k,i in enumerate((s,f,fa,t)): pg.paste(i.resize((224,224),0),(8+k*256,8))
        for k,i in enumerate(ic): j=i.resize((224,224),0); pg.paste(j,(8+k*256,248),j)
        pg.save(sys.argv[1])
main()
