# -*- coding: utf-8 -*-
"""Блоки Разлома Механистов: текстуры 32x32 и модели.

Камень тёмный и тёплый, чтобы не спутать с таумиевой сталью машин; металл
Механистов латунный и медный. Каждая грань рисуется отдельно: тёмный кант,
светлая кромка сверху и слева, следы времени пятнами по два-три пикселя.

Запуск: python tools/gen_rift_blocks.py [лист.png]
"""
import json,math,os,random,sys
from PIL import Image
ROOT=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),"src/main/resources/assets/unboundtech")
N=32
hexes=lambda s:[tuple(int(c[i:i+2],16) for i in(0,2,4)) for c in s.split()]
STONE=hexes("15120F 221E1B 2F2A27 3C3632 49423D 5A524B 70675D 8C8274")
SLATE=hexes("14131A 1F1E27 2B2A35 383643 464453 575466 6F6C80 8D8A9E")
BRASS=hexes("2A1D0A 47320F 6B4C18 8F6A24 B08836 CBA64C E6C873 F8E6A6")
COPPER=hexes("2A120A 4A2110 6E3418 934A22 B5642F D08244 E8A768 F8CFA0")
IRON=hexes("0F0F13 1A1A20 28282F 383840 4C4C56 66666F 86868F AEAEB6")
CYAN=hexes("06202A 0A3A4C 10607A 1C8FAE 3FC0DC 86E4F2 D4FBFF FFFFFF")
FLUX=hexes("160822 28103C 3E1A5C 5A2A82 7C42AA A066CC C896EA F0D8FF")
VERD=hexes("1E3A34 2C5548 3F7362")

class Tex:
    def __init__(s,base=None,seed=0):
        s.im=Image.new("RGBA",(N,N),(0,0,0,0) if base is None else base+(255,)); s.p=s.im.load(); s.r=random.Random(seed)
    def put(s,x,y,c):
        if 0<=x<N and 0<=y<N: s.p[x,y]=c+(255,)
    def rect(s,x0,y0,x1,y1,c):
        for y in range(y0,y1+1):
            for x in range(x0,x1+1): s.put(x,y,c)
    def plate(s,x0,y0,x1,y1,pal,k=3,wear=1.0,edge=True):
        """Кусок материала: тон, пятна, кант и фаска."""
        w,h=x1-x0+1,y1-y0+1
        s.rect(x0,y0,x1,y1,pal[k])
        for _ in range(int(w*h/22*wear)):          # пятна по 2-3 пикселя вдоль, не шум
            x,y=s.r.randint(x0,x1),s.r.randint(y0,y1); c=pal[max(0,min(7,k+s.r.choice((-1,-1,1))))]
            for i in range(s.r.randint(2,4)):
                if x+i<=x1: s.put(x+i,y,c)
            if s.r.random()<.5 and y+1<=y1: s.put(x,y+1,c)
        if edge and w>2 and h>2:
            for x in range(x0,x1+1): s.put(x,y0,pal[k+2]); s.put(x,y1,pal[k-2] if k>1 else pal[0])
            for y in range(y0+1,y1): s.put(x0,y,pal[k+1]); s.put(x1,y,pal[k-1])
            s.put(x0,y0,pal[min(7,k+3)]); s.put(x1,y1,pal[max(0,k-3)])
    def rivet(s,x,y,pal=BRASS): s.put(x,y,pal[6]); s.put(x+1,y,pal[4]); s.put(x,y+1,pal[4]); s.put(x+1,y+1,pal[1])
    def crack(s,x,y,n,c,c2=None):
        for _ in range(n):
            s.put(x,y,c)
            if c2: s.put(x+1,y,c2)
            x+=s.r.choice((-1,0,1)); y+=s.r.choice((0,1,1))
    def ring(s,cx,cy,r0,r1,pal,k=4):
        for y in range(N):
            for x in range(N):
                dx,dy=x-cx,y-cy; d=math.hypot(dx,dy)
                if r0<=d<=r1:
                    lit=(-dx-dy)/max(d,.1)
                    t=k+(1 if lit>.6 else -1 if lit<-.6 else 0)
                    if d>r1-1: t-=1
                    if d<r0+1: t+=1 if lit<0 else -2
                    s.put(x,y,pal[max(0,min(7,t))])
    def disc(s,cx,cy,r,f):
        for y in range(N):
            for x in range(N):
                d=math.hypot(x-cx,y-cy)
                if d<=r: s.put(x,y,f(d,x-cx,y-cy))
    def save(s,name):
        s.im.save(os.path.join(ROOT,"textures/blocks",name+".png")); SHEET.append((name,s.im))
SHEET=[]

def brick(seed,worn=0):
    t=Tex(STONE[0],seed)
    for row in range(4):
        y=row*8; off=0 if row%2 else -8
        for i in range(3):
            x=off+i*16; k=t.r.choice((2,3,3,3))
            x0,x1=max(0,x),min(N-1,x+14)
            if x1<=x0: continue
            t.plate(x0,y,x1,y+6,STONE,k)
            if x<0: 
                for yy in range(y+1,y+6): t.put(0,yy,STONE[k])
            if t.r.random()<.5:                      # сколотый угол
                cx,cy=(x1,y) if t.r.random()<.5 else (x1,y+6)
                for a,b in((0,0),(-1,0),(0,1 if cy==y else -1)): t.put(cx+a,cy+b,STONE[0] if (a,b)==(0,0) else STONE[1])
    if worn==1:
        t.crack(10,3,17,STONE[0],STONE[5]); t.crack(23,14,9,STONE[0],STONE[5])
    if worn==2:                                      # потёк меди: зелень из шва вниз
        for x,y0,n in((6,7,9),(7,7,13),(8,7,6),(21,15,8),(22,15,11)):
            for y in range(y0,y0+n):
                if t.r.random()<.8: t.put(x,y,VERD[t.r.choice((0,1,1,2)) if y<y0+n-3 else 0])
    return t

def tile(seed,inlay=True):
    t=Tex(SLATE[0],seed); t.plate(0,0,31,31,SLATE,3,.8)
    for a in(4,27):                                  # врезанная рамка
        for i in range(4,28): t.put(i,a,SLATE[1] if a==4 else SLATE[5]); t.put(a,i,SLATE[1] if a==4 else SLATE[5])
    if inlay:
        for cx,cy,sx,sy in((4,4,1,1),(27,4,-1,1),(4,27,1,-1),(27,27,-1,-1)):
            for i in range(5): t.put(cx+sx*i,cy,BRASS[4 if i%2 else 5]); t.put(cx,cy+sy*i,BRASS[4])
            t.put(cx+sx,cy+sy,BRASS[2])
    t.crack(t.r.randint(9,20),t.r.randint(7,14),t.r.randint(6,11),SLATE[1],SLATE[4])
    return t

def pillar_side():
    t=Tex(STONE[0],5); t.plate(0,0,31,31,STONE,3,.6)
    for x in(3,9,15,21,27):                          # каннелюры
        for y in range(5,27):
            t.put(x,y,STONE[1]); t.put(x+1,y,STONE[0]); t.put(x+2,y,STONE[5] if (y*7+x)%5 else STONE[4])
    for y in(0,27):
        t.plate(0,y,31,y+4,BRASS,3,1.2)
        for x in(3,11,19,27): t.rivet(x,y+1)
    return t
def pillar_top():
    t=Tex(STONE[0],6); t.plate(0,0,31,31,STONE,3); t.ring(15.5,15.5,10,13,BRASS); t.ring(15.5,15.5,3,6,STONE,4); return t

def lamp():
    t=Tex(BRASS[0],8); t.plate(0,0,31,31,BRASS,3)
    t.rect(4,4,27,27,IRON[0])
    def glow(d,dx,dy): return CYAN[7] if d<4 else CYAN[6] if d<6.5 else CYAN[5] if d<9 else CYAN[4] if d<11 else CYAN[3]
    for y in range(5,27):
        for x in range(5,27): t.put(x,y,glow(max(abs(x-15.5),abs(y-15.5))*.55+math.hypot(x-15.5,y-15.5)*.45,0,0))
    for a in(11,20):                                 # решётка
        for i in range(4,28): t.put(a,i,BRASS[1] if i%6 else BRASS[4]); t.put(i,a,BRASS[1] if i%6 else BRASS[4])
        for i in range(5,27): t.put(a-1,i,BRASS[5]) if i%10 not in(1,0) else None
    for x,y in((1,1),(29,1),(1,29),(29,29)): t.rivet(x,y)
    return t

def vein():
    t=tile(31,False)
    for a in range(N):                               # две шины накрест и узел посередине
        for b,c in((11,BRASS[1]),(12,COPPER[5]),(13,COPPER[4]),(14,COPPER[2]),(15,FLUX[5]),(16,FLUX[6]),(17,COPPER[2]),(18,COPPER[4]),(19,COPPER[3]),(20,BRASS[0])):
            t.put(b,a,c)
    for a in range(N):
        if 10<a<21: continue
        for b,c in((11,BRASS[1]),(12,COPPER[5]),(13,COPPER[4]),(14,COPPER[2]),(15,FLUX[5]),(16,FLUX[6]),(17,COPPER[2]),(18,COPPER[4]),(19,COPPER[3]),(20,BRASS[0])):
            t.put(a,b,c)
    t.plate(10,10,21,21,BRASS,4,.4); t.rect(13,13,18,18,FLUX[1]); t.rect(14,14,17,17,FLUX[5]); t.rect(15,15,16,16,FLUX[7])
    for x,y in((11,11),(19,11),(11,19),(19,19)): t.rivet(x,y,COPPER)
    return t

def gear(t,cx,cy,r,pal,teeth=8):
    for y in range(N):
        for x in range(N):
            dx,dy=x-cx,y-cy; d=math.hypot(dx,dy); a=math.atan2(dy,dx)
            rr=r+(1.8 if math.cos(a*teeth)>.1 else 0)
            if r*.35<d<=rr:
                lit=(-dx-dy)/max(d,.1); t.put(x,y,pal[5 if lit>.7 and d>rr-1.4 else 1 if lit<-.5 and d>rr-1.4 else 3 if d>r*.6 else 4])
            elif d<=r*.35: t.put(x,y,pal[0])
            elif d<=rr+1 and lit_ok(t,x,y): pass
def lit_ok(t,x,y): return True
def pipe(t,x0,y0,x1,y1,pal):
    """Труба вдоль одной оси, толщиной 5."""
    tone=(1,4,6,3,1)
    if y0==y1:
        for x in range(x0,x1+1):
            for i,k in enumerate(tone): t.put(x,y0+i,pal[k])
        for x in(x0,x1-2):
            for xx in range(x,x+3):
                for i,k in enumerate((0,2,5,6,4,1,0)): t.put(xx,y0-1+i,pal[k])
    else:
        for y in range(y0,y1+1):
            for i,k in enumerate(tone): t.put(x0+i,y,pal[k])
        for y in(y0,y1-2):
            for yy in range(y,y+3):
                for i,k in enumerate((0,2,5,6,4,1,0)): t.put(x0-1+i,yy,pal[k])
def scrap(v):
    t=Tex(IRON[0],40+v)
    for _ in range(9):                               # глубина кучи: тёмные плиты
        x,y=t.r.randint(-4,26),t.r.randint(-4,26); t.plate(max(0,x),max(0,y),min(31,x+t.r.randint(8,15)),min(31,y+t.r.randint(5,10)),t.r.choice((IRON,SLATE,STONE)),2,.8)
    if v==0:
        gear(t,9,10,7,BRASS); pipe(t,2,22,20,22,COPPER); t.plate(19,2,30,13,SLATE,4); [t.rivet(x,y,IRON) for x,y in((20,3),(28,3),(20,11),(28,11))]
        t.rect(23,6,26,9,FLUX[1]); t.rect(24,7,25,8,FLUX[4]); t.plate(22,18,31,29,IRON,4)
    elif v==1:
        pipe(t,4,0,4,18,BRASS); t.plate(12,3,29,15,COPPER,3,1.6); [t.put(x,y,COPPER[0]) for x in range(14,28) for y in(6,9,12)]; gear(t,23,23,6,IRON,7); t.plate(0,21,13,31,SLATE,3); t.crack(4,22,8,SLATE[0],SLATE[5]); t.rivet(10,23)
    else:
        t.plate(1,1,15,17,SLATE,4); t.ring(8,9,3,6,BRASS); t.disc(8,9,2.4,lambda d,x,y:FLUX[4 if d<1.2 else 2]); pipe(t,17,5,31,5,IRON); pipe(t,20,14,20,31,COPPER); t.plate(2,20,16,29,STONE,4); gear(t,28,24,4,BRASS,6)
    return t

def gate():
    t=Tex(IRON[0],50); t.plate(0,0,31,31,SLATE,3,1.0)
    for y in(3,24): t.plate(0,y,31,y+4,BRASS,3,1.0); [t.rivet(x,y+1) for x in(3,14,26)]
    for i in range(-32,32,16):                       # косые рёбра между поясами
        for y in range(9,23):
            for k,c in enumerate((IRON[1],IRON[5],IRON[4],IRON[2])):
                x=i+y+k
                if 0<=x<N: t.put(x,y,c)
    return t

def archive(front):
    t=Tex(IRON[0],55); t.plate(0,0,31,31,SLATE,2,.8)
    for a in((0,0,31,3),(0,28,31,31),(0,4,3,27),(28,4,31,27)): t.plate(*a,BRASS,3,1.0)
    for x,y in((1,1),(29,1),(1,29),(29,29)): t.rivet(x,y,COPPER)
    if front:
        t.plate(5,5,26,26,SLATE,4,.8); t.ring(15.5,15.5,6,9.5,BRASS,4); t.disc(15.5,15.5,5.4,lambda d,x,y:IRON[1 if d<4.6 else 0])
        t.rect(14,12,17,15,FLUX[5]); t.rect(15,16,16,19,FLUX[4]); t.put(14,12,FLUX[7]); t.put(15,13,FLUX[7])
        for a in range(8):
            x,y=15.5+math.cos(a*math.pi/4+.39)*7.8,15.5+math.sin(a*math.pi/4+.39)*7.8; t.put(int(round(x)),int(round(y)),BRASS[7])
    else:
        for y in(8,14,20): t.rect(6,y,25,y+2,IRON[1]); t.rect(6,y+3,25,y+3,SLATE[5])
    return t

def emblem(kind):
    """Знак цеха: латунная рама и тёмный щит с выпуклым символом."""
    t=Tex(IRON[0],90+kind); t.plate(0,0,31,31,BRASS,3,1.1); [t.rivet(x,y,COPPER) for x,y in((1,1),(29,1),(1,29),(29,29))]
    t.rect(4,4,27,27,IRON[0]); t.plate(5,5,26,26,SLATE,2,.6)
    for x,y in((15,1),(15,29),(1,15),(29,15)): t.rivet(x,y,COPPER)
    GREEN=hexes("06210F 0C3D1C 14642E 239246 45BF68 86E39C C9F7D2 FFFFFF"); HOT=hexes("2E0C04 5E1A08 9A340C D8601A FF9438 FFC268 FFE8A8 FFFFFF"); RED=hexes("2A0606 540E0C 8A1C16 BE3224 E45A40 F58C6E FCC8B2 FFFFFF")
    if kind==0:                                      # микросхема
        for a in(9,13,17,21):
            for b in(6,7,8,23,24,25): t.put(a,b,BRASS[6 if b in(6,23) else 4]); t.put(a+1,b,BRASS[2]); t.put(b,a,BRASS[6 if b in(6,23) else 4]); t.put(b,a+1,BRASS[2])
        t.plate(9,9,22,22,IRON,3,.3); t.rect(12,12,19,19,GREEN[1]); t.rect(13,13,18,18,GREEN[4]); t.rect(14,14,16,15,GREEN[6]); t.put(14,14,GREEN[7])
        for x,y in((10,10),(20,10),(10,20),(20,20)): t.put(x,y,GREEN[5]); t.put(x+1,y,GREEN[3])
    elif kind==1:                                    # друза из трёх кристаллов
        for cx,top,bot,w in((9,14,24,2),(22,12,24,2),(15,7,25,4)):
            for y in range(top,bot+1):
                half=min(w,(y-top)*w//4+0 if y<top+4 else w)
                for x in range(cx-half,cx+half+2):
                    d=x-cx; k=6 if d<-w//2 else 5 if d<0 else 3 if d<=w//2 else 2
                    t.put(x,y,FLUX[k])
                t.put(cx-half-1,y,FLUX[0]); t.put(cx+half+2,y,FLUX[0])
            t.put(cx,top-1,FLUX[7]); t.put(cx+1,top-1,FLUX[5]); t.put(cx-1,top+5,FLUX[7]); t.put(cx-1,top+6,FLUX[7])
        t.plate(6,24,25,26,STONE,4,.3)
    elif kind==2:                                    # палочка с набалдашниками и искрой
        for i in range(15):
            x,y=8+i,23-i
            for a,b,c in((0,0,COPPER[6]),(1,0,COPPER[4]),(1,1,COPPER[3]),(2,1,COPPER[1]),(0,-1,COPPER[0]),(2,2,IRON[0])): t.put(x+a,y+b,c)
        t.plate(6,21,11,26,BRASS,4,.2); t.plate(20,7,25,12,BRASS,4,.2); t.rect(22,9,23,10,CYAN[6]); t.put(22,9,CYAN[7])
        for x,y in((11,9),(24,19)): 
            for a,b,k in((0,0,7),(1,0,5),(-1,0,5),(0,1,5),(0,-1,5),(2,0,3),(-2,0,3),(0,2,3),(0,-2,3)): t.put(x+a,y+b,CYAN[k])
    elif kind==3:                                    # ковш льёт металл в форму
        t.plate(7,7,20,14,IRON,4,.4); t.rect(9,8,18,10,HOT[4]); t.rect(10,8,16,8,HOT[6]); t.plate(5,9,7,11,BRASS,4,.1); t.put(21,9,IRON[4]); t.put(21,10,HOT[5]); t.put(22,10,HOT[5])
        for y in range(11,22): t.put(21,y,HOT[6]); t.put(22,y,HOT[4]); t.put(23,y,HOT[2]) if y>17 else None
        t.plate(9,20,26,25,STONE,4,.4); t.rect(11,20,24,22,HOT[3]); t.rect(12,20,23,21,HOT[5]); t.rect(18,20,22,20,HOT[7])
    else:                                            # два скрещённых патрона
        for flip in(0,1):
            for i in range(16):
                x,y=8+i,23-i
                pal,part=(BRASS,0) if i<10 else (RED,1)
                for a,b,k in((0,0,6),(1,0,5),(1,1,3),(2,1,3),(2,2,1),(0,-1,1)):
                    k=k if i<15 or a<2 else 1
                    X=x+a; t.put(31-X if flip else X,y+b,pal[k])
            for a,b in((6,22),(7,23),(8,24),(9,25),(7,22),(8,23),(9,24)): t.put(31-a if flip else a,b,COPPER[5 if a+b<31 else 2])
    return t
KINDS="circuits crystals wands foundry armory".split()

def pylon(top):
    """Бок пилона: силовой шкаф с обмоткой в окне и шкалой."""
    t=Tex(IRON[0],60+top); t.plate(0,0,31,31,IRON,4,1.0)
    a,b=(0,26) if top else (26,0)
    t.plate(0,b,31,b+5,BRASS,3,1.0); [t.rivet(x,b+2) for x in(3,14,26)]
    y0=8 if top else 7
    t.plate(4,y0-1,27,y0+16,SLATE,1,.4); t.rect(5,y0,26,y0+15,IRON[0])
    for i in range(7):                               # витки
        x=6+i*3
        for y in range(y0+1,y0+15): t.put(x,y,COPPER[6 if y<y0+4 else 4 if y<y0+11 else 2]); t.put(x+1,y,COPPER[3 if y<y0+11 else 1])
    t.plate(5,y0+6,26,y0+9,BRASS,4,.6)
    for i in range(6): t.rect(7+i*3,y0+7,8+i*3,y0+8,CYAN[5] if i<5 else CYAN[1])
    return t
def pylon_end():
    t=Tex(IRON[0],63); t.plate(0,0,31,31,IRON,4,1.0); [t.rivet(x,y) for x,y in((2,2),(28,2),(2,28),(28,28))]
    t.ring(15.5,15.5,8,12.5,BRASS,4); t.disc(15.5,15.5,7.6,lambda d,x,y:CYAN[6] if d<2 else CYAN[4] if d<3.6 else IRON[0] if d<5 else COPPER[3 if (int(math.degrees(math.atan2(y,x)))//20)%2 else 1]); return t

def pedestal_side():
    t=Tex(IRON[0],70); t.plate(0,0,31,31,SLATE,3,.9); t.plate(0,0,31,4,BRASS,4,.8); t.plate(0,26,31,31,BRASS,3,1.0)
    for x in(4,25): 
        for y in range(5,26): t.put(x,y,COPPER[5]); t.put(x+1,y,COPPER[3]); t.put(x+2,y,COPPER[1])
    t.plate(10,8,21,22,IRON,3,.5); t.rect(12,10,19,20,FLUX[0])
    for i,(w,c) in enumerate(((1,6),(2,5),(3,4),(2,5),(1,6))): t.rect(15-w+1,11+i*2,15+w,11+i*2,FLUX[c])
    return t
def pedestal_top():
    t=Tex(IRON[0],71); t.plate(0,0,31,31,BRASS,3,1.0); t.ring(15.5,15.5,11.5,14.4,SLATE,4)
    for i in range(3):
        a=math.radians(-90+i*120); cx,cy=15.5+math.cos(a)*6.6,15.5+math.sin(a)*6.6
        t.ring(cx,cy,2.6,4.4,COPPER,4); t.disc(cx,cy,2.5,lambda d,x,y:IRON[0] if d>1.4 else FLUX[3])
    return t
def core_glow():
    t=Tex(CYAN[3],80)
    for y in range(N):
        for x in range(N):
            d=abs((x+y)%16-8)+abs((x-y)%16-8); t.put(x,y,CYAN[7 if d<4 else 6 if d<7 else 5 if d<11 else 4])
    return t
def brass(): t=Tex(BRASS[0],81); t.plate(0,0,31,31,BRASS,3,1.3); [t.rivet(x,y,COPPER) for x,y in((2,2),(28,2),(2,28),(28,28))]; return t

def dump(path,data):
    path=os.path.join(ROOT,path); os.makedirs(os.path.dirname(path),exist_ok=True)
    with open(path,"w",encoding="utf-8",newline="\n") as f: json.dump(data,f,indent=2); f.write("\n")
T=lambda n:"unboundtech:blocks/"+n
def cube(name,tex,parent="block/cube_all"): dump("models/block/%s.json"%name,{"parent":parent,"textures":{k:T(v) for k,v in tex.items()}})
def state(name,models):
    dump("blockstates/%s.json"%name,{"variants":{"normal":[{"model":"unboundtech:"+m,**({"y":r} if r else {})} for m,r in models] if len(models)>1 else {"model":"unboundtech:"+models[0][0]}}})
    dump("models/item/%s.json"%name,{"parent":"unboundtech:block/"+models[0][0]})
def box(a,b,faces,rot=None):
    e={"from":a,"to":b,"faces":{f:{"texture":"#"+t,**({"uv":uv} if uv else {})} for f,(t,uv) in faces.items()}}
    if rot: e["rotation"]=rot
    return e
ALLF="north south east west up down".split()

def main():
    for i in range(3): brick(11+i,i).save("rift_brick"+("" if i==0 else "_%d"%i)); cube("rift_brick"+("" if i==0 else "_%d"%i),{"all":"rift_brick"+("" if i==0 else "_%d"%i)})
    state("rift_brick",[("rift_brick",0)]*3+[("rift_brick_1",0),("rift_brick_2",0)])
    for i in range(2): n="rift_tile"+("" if i==0 else "_1"); tile(21+i).save(n); cube(n,{"all":n})
    state("rift_tile",[("rift_tile",r) for r in(0,90,180,270)]+[("rift_tile_1",r) for r in(0,90)])
    dump("models/block/rift_step.json",{"parent":"block/half_slab","textures":{k:T("rift_tile") for k in("bottom","top","side")}}); state("rift_step",[("rift_step",0)])
    pillar_side().save("rift_pillar_side"); pillar_top().save("rift_pillar_top"); cube("rift_pillar",{"end":"rift_pillar_top","side":"rift_pillar_side"},"block/cube_column"); state("rift_pillar",[("rift_pillar",0)])
    lamp().save("rift_lamp"); cube("rift_lamp",{"all":"rift_lamp"}); state("rift_lamp",[("rift_lamp",0)])
    vein().save("rift_vein"); cube("rift_vein",{"all":"rift_vein"}); state("rift_vein",[("rift_vein",0)])
    for i in range(3): scrap(i).save("rift_scrap_%d"%i); cube("rift_scrap_%d"%i,{"all":"rift_scrap_%d"%i})
    state("rift_scrap",[("rift_scrap_%d"%i,r) for i in range(3) for r in(0,90)])
    for i,k in enumerate(KINDS): n="rift_emblem_"+k; emblem(i).save(n); cube(n,{"all":n}); dump("models/item/%s.json"%n,{"parent":"unboundtech:block/"+n})
    dump("blockstates/rift_emblem.json",{"variants":{"kind="+k:{"model":"unboundtech:rift_emblem_"+k} for k in KINDS}})
    gate().save("rift_gate"); cube("rift_gate",{"all":"rift_gate"}); state("rift_gate",[("rift_gate",0)])
    archive(True).save("rift_archive_front"); archive(False).save("rift_archive_side")
    cube("rift_archive",{"front":"rift_archive_front","side":"rift_archive_side","top":"rift_archive_side"},"block/orientable"); dump("blockstates/rift_archive.json",{"variants":{"normal":{"model":"unboundtech:rift_archive","y":180}}}); dump("models/item/rift_archive.json",{"parent":"unboundtech:block/rift_archive"})
    pylon(0).save("rift_pylon_base"); pylon(1).save("rift_pylon_cap"); pylon_end().save("rift_pylon_end")
    cube("rift_pylon_base",{"side":"rift_pylon_base","top":"rift_pylon_end","bottom":"rift_pylon_end"},"block/cube_bottom_top"); state("rift_pylon_base",[("rift_pylon_base",0)])
    cube("rift_pylon_cap",{"side":"rift_pylon_cap","top":"rift_pylon_end","bottom":"rift_pylon_end"},"block/cube_bottom_top"); state("rift_pylon_cap",[("rift_pylon_cap",0)])
    pedestal_side().save("awakening_pedestal_side"); pedestal_top().save("awakening_pedestal_top"); brass().save("rift_brass"); core_glow().save("rift_glow")
    side=lambda t,uv=None:{f:(t,uv) for f in ALLF[:4]}
    dump("models/block/awakening_pedestal.json",{"parent":"block/block","textures":{"particle":T("rift_brass"),"side":T("awakening_pedestal_side"),"top":T("awakening_pedestal_top"),"brass":T("rift_brass")},"elements":[
        box([1,0,1],[15,3,15],{**side("brass",[1,13,15,16]),"up":("brass",None),"down":("brass",None)}),
        box([3,3,3],[13,12,13],side("side",[3,2,13,14])),
        box([1,12,1],[15,15,15],{**side("brass",[1,0,15,3]),"up":("top",[0,0,16,16]),"down":("brass",None)})]}); state("awakening_pedestal",[("awakening_pedestal",0)])
    post=[]
    for x in(3,11.5):
        for z in(3,11.5): post.append(box([x,2,z],[x+1.5,11,z+1.5],side("brass",[2,2,4,11])))
    dump("models/block/mechanist_core.json",{"parent":"block/block","textures":{"particle":T("rift_brass"),"brass":T("rift_brass"),"glow":T("rift_glow"),"end":T("rift_pylon_end")},"elements":[
        box([2.5,0,2.5],[13.5,2,13.5],{**side("brass",[2,12,14,14]),"up":("end",None),"down":("brass",None)}),*post,
        box([2.5,11,2.5],[13.5,13,13.5],{**side("brass",[2,2,14,4]),"up":("end",None),"down":("end",None)}),
        box([5.5,4,5.5],[10.5,9,10.5],{f:("glow",[0,0,10,10]) for f in ALLF},{"origin":[8,6.5,8],"axis":"y","angle":45}),
        box([4,6,4],[12,7,12],{f:("brass",[2,6,14,7]) if f not in("up","down") else ("brass",None) for f in ALLF},{"origin":[8,6.5,8],"axis":"x","angle":22.5})]}); state("mechanist_core",[("mechanist_core",0)])
    if len(sys.argv)>1:
        W=8; z=160; im=Image.new("RGB",(W*(z+8),((len(SHEET)+W-1)//W)*(z+8)),(70,70,78))
        for i,(n,t) in enumerate(SHEET): im.paste(t.resize((z,z),0),(i%W*(z+8)+4,i//W*(z+8)+4))
        im.save(sys.argv[1])
if __name__=="__main__": main()
