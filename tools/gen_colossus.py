# -*- coding: utf-8 -*-
"""Флюкс-Колосс, Сервитор, катушка пилона и Сердце: модели и атласы.

Облик Колосса взят с утверждённого эскиза «Экзо-голем» (tools/concepts/scenes.py):
роба в силовом каркасе, монокль, катушки на плечах, каменная перчатка с рунами.
Один тексель здесь равен 1/16 блока при полном росте, поэтому фактура та же,
что у блоков вокруг, а не растянутая. Чужих текстур внутри нет.

Детали лежат в координатах своей точки вращения (dock), y вверх, перёд в -z.
Запуск: python tools/gen_colossus.py [лист.png]
"""
import math,os,random,sys
import numpy as np
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,os.path.join(HERE,"concepts")); sys.path.insert(0,HERE)
ARGS,sys.argv=sys.argv,[sys.argv[0]]
import render as R
import gen_quantum_armour as Q
sys.argv=ARGS
R.S=1
hexes=lambda s:[tuple(int(c[i:i+2],16) for i in(0,2,4)) for c in s.split()]
PAL=dict(
 robe=hexes("140D20 1F1530 2B1F42 382A55 46366A 574581 6D5A9A 8B79B6"),
 steel=hexes("121217 202027 2F2F38 41414C 555561 6D6D7A 8F8F9D BDBDC9"),
 brass=hexes("2A1D0A 47320F 6B4C18 8F6A24 B08836 CBA64C E6C873 F8E6A6"),
 copper=hexes("2A120A 4A2110 6E3418 934A22 B5642F D08244 E8A768 F8CFA0"),
 stone=hexes("181714 272521 38352F 4A463E 5C574D 716B5E 8B8474 ABA38F"),
 leather=hexes("1C100A 2E1B10 432919 5A3823 71492E 8A5D3C A8794F C99C70"),
 black=hexes("060507 0A090C 100E13 16141A 1E1B23 28242E 35303D 453F4F"),
 rust=hexes("23120C 3C2015 58301D 743F24 8E4F2C A86439 C18352 DAA57A"))
AMBER=hexes("5A1E08 9A3A0C D8641A FF9034 FFB85A FFE09A FFF6D8 FFFFFF")
FLUX=hexes("2A1040 4A1F70 7434A8 A052DC C07CF2 DBAAFC F0D6FF FFFFFF")
CYAN=hexes("08303E 0E5468 1888A6 2FBCDC 6ADCF0 A6F0FA DCFCFF FFFFFF")

def paint(kind,w,h,rs):
    """Одна грань: тон, следы материала, тёмный кант и светлая кромка."""
    p=PAL[kind if kind in PAL else "steel"]; t=np.empty((h,w,3)); t[:]=p[3]; put=lambda x,y,k: t.__setitem__((y,x),p[max(0,min(7,k))]) if 0<=x<w and 0<=y<h else None
    area=w*h
    if kind=="robe":                                  # складки: полосы разной ширины со светлым гребнем
        x=0
        while x<w:
            fold=rs.randint(3,6); k=rs.choice((2,3,3))
            for i in range(fold):
                for y in range(h): put(x+i,y,k+(1 if i==1 else -1 if i==fold-1 else 0))
            if h>8 and rs.random()<.6:                # складка обрывается не доходя до края
                y0=rs.randint(h//3,h-2)
                for y in range(y0,h): put(x+1,y,k)
            x+=fold
        for _ in range(area//90):                     # заплаты и протёртости
            x,y=rs.randrange(w),rs.randrange(h)
            for i in range(rs.randint(2,4)): put(x+i,y,5); put(x+i,y+1,2)
    elif kind=="stone":
        for _ in range(area//7):
            x,y=rs.randrange(w),rs.randrange(h); k=rs.choice((2,2,4,4,5)); put(x,y,k); put(x+1,y,k)
        for _ in range(max(1,area//140)):
            x,y=rs.randrange(w),rs.randrange(h)
            for _ in range(rs.randint(4,9)): put(x,y,0); put(x+1,y,5); x+=rs.choice((-1,0,1)); y+=1
    elif kind=="copper":                              # витки поперёк
        for y in range(h):
            for x in range(w): put(x,y,(5,4,2)[y%3])
            if y%3==0: put(rs.randrange(w),y,7)
    elif kind=="leather":
        for _ in range(area//12): put(rs.randrange(w),rs.randrange(h),rs.choice((2,4)))
        if w>5 and h>3:
            for x in range(1,w-1,3): put(x,1,6); put(x,h-2,6)
        elif h>5:
            for y in range(1,h-1,3): put(w//2,y,6)
    else:                                             # металл: потёртости вдоль и редкие вмятины
        for _ in range(max(1,area//24)):
            x,y=rs.randrange(w),rs.randrange(h); k=rs.choice((2,2,4))
            for i in range(rs.randint(2,4)): put(x+i,y,k)
        if kind=="steel" and area>90:
            for _ in range(area//110):                # ржавчина: пятно с подтёком
                x,y=rs.randrange(1,max(2,w-1)),rs.randrange(1,max(2,h-3)); c=PAL["rust"]
                for a,b,k in((0,0,4),(1,0,3),(0,1,3),(0,2,2)):
                    if x+a<w and y+b<h: t[y+b,x+a]=c[k]
    if w>2 and h>2 and kind!="copper":
        b=1 if kind=="robe" else 0
        for x in range(w): put(x,0,5-b); put(x,h-1,1)
        for y in range(1,h-1): put(0,y,4); put(w-1,y,2)
        if kind not in("robe","leather"): put(0,0,7); put(w-1,h-1,0)
    if kind in("steel","brass") and w>=9 and h>=9:
        for x,y in((2,2),(w-4,2),(2,h-4),(w-4,h-4)): put(x,y,7); put(x+1,y,5); put(x,y+1,5); put(x+1,y+1,0)
    return t

class Part(R.Scene):
    def __init__(s,pivot): super().__init__(); s.pivot=np.array(pivot,float)
    def b(s,c,size,kind,rot=(0,0,0),pivot=None,glow=None,marks=None,alpha=1.0,seed=0):
        """Коробка: центр в координатах модели. glow — палитра света, тогда грань горит целиком."""
        n=len(s.f); s.box(np.array(c,float)-s.pivot,size,np.full((1,1,3),255.0),rot,None if pivot is None else np.array(pivot,float)-s.pivot,bevel=False,alpha=alpha)
        for i,name in zip(range(n,len(s.f)),"fblrtu"):
            o,u,v,nn,t,g,a=s.f[i]; h,w=g.shape; rs=random.Random(f"{c}{size}{name}{kind}{seed}")
            if glow is not None:
                yy,xx=np.mgrid[0:h,0:w]; d=np.maximum(abs(xx-(w-1)/2)/max(w/2,1),abs(yy-(h-1)/2)/max(h/2,1)); t=np.array([[glow[6 if q<.35 else 5 if q<.62 else 4 if q<.86 else 3] for q in row] for row in d],float); g=np.full((h,w),.95)
            else:
                t=paint(kind,w,h,rs); g=np.zeros((h,w))
                for mx,my,col,gl in (marks or {}).get(name,()):
                    if -w<=mx<w and -h<=my<h: t[my,mx]=col; g[my,mx]=gl
            s.f[i]=(o,u,v,nn,t,g,a)
        return s

RUNES=["#.#|###|#.#|.#.|###","##.|#.#|##.|#..|#.#","###|..#|.#.|#..|###","#.#|.#.|###|.#.|#.#",".#.|###|#.#|###|#..","##.|.#.|.##|.#.|##."]
def rune(x,y,i,pal,sc=2):
    out=[]
    for r,row in enumerate(RUNES[i%len(RUNES)].split("|")):
        for c,ch in enumerate(row):
            if ch=="#":
                for a in range(sc):
                    for b in range(sc): out.append((x+c*sc+a,y+r*sc+b,pal[5 if a+b==0 else 4],.95))
    return out
def lines(at,w,k=0): return [(x,y,PAL["black"][k],0) for y in at for x in range(2,w-2)]
def vents(x0,y0,n,w,step=3): return [(x,y0+i*step,PAL["black"][1],0) for i in range(n) for x in range(x0,x0+w)]+[(x,y0+i*step+1,PAL["steel"][6],0) for i in range(n) for x in range(x0,x0+w)]
def gear(p,c,r,th,axis="z",kind="brass",seed=0):
    """Шестерня из повёрнутых плит: зубья получаются из углов."""
    for i in range(3):
        rot=(0,0,30*i) if axis=="z" else (30*i,0,0); e=.05*i
        size=(2*r,2*r*.42,th+e) if axis=="z" else (th+e,2*r*.42,2*r)
        p.b(c,size,kind,rot=rot,seed=seed+i); size=(2*r*.42,2*r,th-e+.1) if axis=="z" else (th-e+.1,2*r,2*r*.42); p.b(c,size,kind,rot=rot,seed=seed+i+9)
    h=(r*.7,r*.7,th+.9) if axis=="z" else (th+.9,r*.7,r*.7); p.b(c,h,"steel",rot=(0,0,45) if axis=="z" else (45,0,0),seed=seed)

def colossus():
    P={}
    def bone(name,*pivot): P[name]=Part(pivot); return P[name]
    # ---- таз и ремень
    p=bone("pelvis",0,31,0); p.b((0,31,0),(24,5,15),"steel",marks={"f":[(11,1,AMBER[4],.9),(12,1,AMBER[4],.9),(11,2,AMBER[3],.9),(12,2,AMBER[3],.9)]}); p.b((0,30.5,-7.8),(8,7,2),"brass"); p.b((0,30,7.6),(10,6,2),"brass")
    for k in(-1,1): p.b((k*10.5,29,-3),(5,7,6),"leather",seed=k); p.b((k*10.5,31.5,-3),(5.6,2,6.6),"brass",seed=k); p.b((k*5,25,-7.4),(8,11,1.2),"robe",rot=(5,0,2*k),pivot=(k*5,31,-7),seed=k); p.b((k*5,24,7.0),(9,14,1.2),"robe",rot=(-7,0,-2*k),pivot=(k*5,31,7),seed=k+5)
    # ---- ноги
    for s,k in(("r",-1),("l",1)):
        p=bone("thigh_"+s,k*6,29,0); x=k*6
        p.b((x,22,0),(11,15,12),"robe",seed=k); p.b((x,16.5,-.2),(12,3,13),"leather",seed=k)
        p.b((x+k*6.6,22.5,.5),(3,14,5),"steel",rot=(0,0,3*k)); p.b((x+k*7.4,16,0),(5,7,8),"brass"); p.b((x+k*10,16,0),(1.4,4,4),"steel",rot=(45,0,0)); p.b((x+k*8.6,22,4),(2,12,2),"copper"); p.b((x+k*2,26,-6.6),(7,5,1.4),"leather")
        p=bone("shin_"+s,x,16,0)
        p.b((x,10,0),(10,12,11),"robe",seed=k+3); p.b((x+k*6.6,9,.5),(3,13,5),"steel"); p.b((x+k*8.6,9.5,4),(1.6,12,1.6),"steel",seed=4)
        p=bone("foot_"+s,x,5,0)
        p.b((x,2.2,-2),(13,4.4,18),"steel",marks={"f":lines((2,),13)}); p.b((x,5.2,-7.6),(11,2.6,5),"brass"); p.b((x,5,5.4),(9,5,3),"steel"); p.b((x,1.2,-11.4),(9,2.4,2),"brass",seed=k)
        for i in(-1,1): p.b((x+i*4,6.6,-6),(1.6,1.6,3),"copper",seed=i)
        p=bone("greave_"+s,x,16,0); p.b((x,10.5,-6.4),(9,9,1.8),"brass",marks={"f":vents(2,3,2,5)}); p.b((x,15.5,-6.6),(7,4,2.4),"steel"); p.b((x,18.6,-6.4),(4,3,2),"brass",rot=(0,0,45))
    # ---- корпус
    p=bone("torso",0,33,0)
    p.b((0,46.5,0),(24,27,14),"robe"); p.b((0,58.5,1),(28,5,14),"robe",seed=2)
    p.b((0,48.5,-7.4),(17,17,2.4),"stone",marks={"f":[(x,y,PAL["stone"][0],0) for x in(1,15) for y in range(2,15)]+[(x,y,PAL["stone"][0],0) for y in(1,15) for x in range(2,15)]})
    p.b((0,48.5,-9),(12,12,1.6),"brass",rot=(0,0,45)); p.b((0,48.5,-9.7),(9,9,1.6),"black",rot=(0,0,45)); p.b((0,48.5,-10.3),(6.4,6.4,2),"brass",rot=(0,0,45),glow=AMBER)
    for x,y in((-6.5,55),(6.5,55),(-6.5,42),(6.5,42)): p.b((x,y,-9),(3.4,3.4,1.8),"brass",seed=x)
    for k in(-1,1):
        p.b((k*9.4,53,-7.2),(3.6,17,1.8),"leather",rot=(0,0,15*k),seed=k); p.b((k*8.6,38,-7.2),(3.6,11,1.8),"leather",rot=(0,0,-17*k),seed=k+2)
        for i in range(3): p.b((k*12.2,38+i*6,-.5),(1.6,2.4,13-i),"steel",seed=i*k); 
        p.b((k*11,47,-6.4),(2,2,3),"copper",seed=k); p.b((k*10,44.6,-7.6),(1.6,7,1.6),"copper",seed=k)
    # хребет: рама, рёбра, трубы и шестерни мёртвых станков
    p.b((0,46.5,8.4),(9,30,4),"steel",marks={"b":vents(2,4,3,5)+vents(2,18,3,5)})
    for i,y in enumerate((35,42,49,56)): p.b((0,y,10.6),(12-i%2,3,2.6),"brass",seed=i)
    for k in(-1,1):
        p.b((k*8,46,9),(4,24,4),"copper",seed=k); p.b((k*8,58,8.6),(5,3,5),"steel",seed=k); p.b((k*8,34.6,8.6),(5,3,5),"steel",seed=k+3)
        p.b((k*12.6,58,2),(9,6,12),"steel",seed=k,marks={"t":vents(2,3,3,5)})
    gear(p,(-6,40.5,11.4),5.2,2,seed=1); gear(p,(5.4,53,11.8),4.2,1.8,kind="copper",seed=2); p.b((5.8,41,10.6),(9,10,4),"steel",marks={"b":[(x,y,FLUX[4],.9) for x in(3,4,5) for y in(3,4)]+vents(2,7,1,5)},seed=11)
    p.b((0,61.8,3.4),(34,3.4,6),"steel",seed=6)
    # ---- голова
    p=bone("head",0,61,0)
    p.b((0,70.5,-.6),(18,18,18),"black",seed=1); p.b((0,80.8,1),(24,3.4,23),"robe"); p.b((0,70.5,11.2),(24,22,3.4),"robe",seed=4); p.b((0,82.6,3),(15,2,15),"robe",seed=7)
    for k in(-1,1): p.b((k*11,70.5,1),(3,22,23),"robe",seed=k); p.b((k*9.8,61.4,-1),(7,3.4,18),"robe",rot=(0,0,-9*k),seed=k+7); p.b((k*12.8,72,2),(1.2,5,7),"brass",seed=k); p.b((k*13.4,72,2),(1.2,2,2),"steel",rot=(45,0,0),seed=k)
    p.b((0,78.6,-10.4),(22,2.6,2),"robe",seed=9)
    p.b((-4.6,71.5,-10.6),(10,10,3.4),"brass"); p.b((-4.6,71.5,-12.4),(8,8,1.6),"steel",rot=(0,0,45)); p.b((-4.6,71.5,-13.2),(6.4,6.4,1.8),"brass",glow=AMBER)
    p.b((4.4,71.5,-9.8),(10,2.4,1.4),"leather"); p.b((5.4,70.8,-10),(3.6,2,1.2),"brass",glow=AMBER,seed=2)
    p.b((-3.4,63.6,-9.8),(8,5,2.4),"steel",marks={"f":vents(1,1,2,6,2)}); p.b((3.6,63.4,-9.4),(2.4,2.4,5),"copper"); p.b((6.4,62.6,-6),(2.4,2.4,8),"copper",seed=3)
    p=bone("crown",0,61,0); p.b((0,80.4,-11),(26,5,2),"steel",marks={"f":rune(3,-1,0,AMBER,1)+rune(11,-1,2,AMBER,1)+rune(19,-1,4,AMBER,1)}); p.b((0,84.6,0),(6,2,24),"brass"); p.b((0,84,-11.4),(8,8,2),"brass",rot=(0,0,45)); p.b((0,84,-12.6),(3.6,3.6,1.4),"brass",rot=(0,0,45),glow=FLUX)
    # ---- катушки
    for s,k in(("r",-1),("l",1)):
        x=k*16; p=bone("coil_"+s,x,61,5)
        p.b((x,63,5),(11,4,11),"steel",seed=k); p.b((x,65.6,5),(8.4,1.6,8.4),"brass",seed=k)
        for i in range(5): p.b((x,68.2+i*3.7,5),(8.4-.6*i,2.4,8.4-.6*i),"copper",seed=i*k); p.b((x,66.6+i*3.7,5),(4.6,1.4,4.6),"black",seed=i)
        p.b((x,86.6,5),(7,2,7),"steel",seed=k); p.b((x,90,5),(6,6,6),"brass",rot=(0,45,0),glow=FLUX)
        for i in range(4): a=math.radians(45+90*i); p.b((x+5*math.cos(a),75,5+5*math.sin(a)),(1.2,20,1.2),"steel",seed=i)
    # ---- правая рука: перчатка голема (со стороны +x, как на эскизе)
    p=bone("arm_l",19,56,0)
    p.b((20.5,56,0),(14,12,16),"stone",marks={"f":rune(4,1,3,AMBER)}); p.b((21,62.4,0),(16,2.6,18),"brass"); p.b((22,46,0),(7,10,8),"steel"); p.b((22,46,-5),(4,8,3),"copper"); p.b((18,46,5),(2.4,10,2.4),"copper",seed=2)
    p=bone("fist",22,42,0)
    p.b((24,31.5,-1),(19,21,20),"stone",marks={"f":rune(3,6,1,AMBER)+rune(10,6,4,AMBER),"r":rune(3,6,2,AMBER)+rune(11,6,5,AMBER),"b":rune(6,6,0,AMBER)})
    p.b((24,41.8,-1),(21,3.4,22),"brass"); p.b((24,22.4,-1),(20,3.2,21.4),"steel"); p.b((24,43.8,-1),(15,2,16),"steel",seed=3)
    for x in(16,32): p.b((x,32,-11.4),(3,16,2),"brass",seed=x); p.b((x,32,9.4),(3,16,2),"brass",seed=x+1)
    for k in(-1,1): p.b((24+k*6,48,7),(2.2,14,2.2),"copper",seed=k); p.b((24+k*6,41,7.4),(4,4,4),"steel",seed=k)
    for i in range(3): p.b((17.6+i*6.2,17,-7),(5.4,10,6.4),"stone",rot=(12,0,0),seed=i); p.b((17.6+i*6.2,12.4,-6),(5,3,6),"brass",rot=(12,0,0),seed=i)
    p.b((14.4,20.5,3),(5,9.4,6),"stone",rot=(0,0,-18)); p.b((25,17.4,4.6),(14,9,6),"stone",rot=(-8,0,0),seed=4)
    # ---- левая рука: силовая стойка с кожаной рукой и магнитом
    p=bone("arm_r",-17,56,0)
    p.b((-17.5,56.5,0),(9,9,11),"robe",seed=3); p.b((-21.4,56,0),(3.4,8,8),"brass"); gear(p,(-23.6,56,0),4.6,1.8,axis="x",seed=5); p.b((-18,47,0),(8,12,9),"robe",seed=5); p.b((-22.4,48,0),(3,14,5),"steel",seed=1); p.b((-17,49,-5.4),(2,12,2),"copper",seed=6)
    p=bone("magnet",-19,42,0)
    p.b((-19,36,0),(8,12,9),"robe",seed=6); p.b((-23,35,0),(3,14,5),"steel",seed=2); p.b((-22.6,42,0),(6,6,8),"brass",seed=3); p.b((-19,29,0),(12,7,12),"leather",seed=7); p.b((-19,32.6,0),(13,2,13),"brass",seed=7)
    p.b((-19,24,0),(9,4,9),"steel",seed=9)
    for k in(-1,1): p.b((-19+k*5.2,19.6,0),(4,8,7),"rust",seed=k); p.b((-19+k*5.2,14.6,0),(4.2,2.6,7.2),"steel",glow=CYAN,seed=k)
    # ---- навесная броня: осыпается по фазам
    p=bone("plate_chest",0,33,0)
    for k in(-1,1): p.b((k*7.6,49,-10.8),(7,18,2),"steel",rot=(0,8*k,3*k),marks={"f":vents(1,10,2,4)},seed=k); p.b((k*7.6,57.6,-10.4),(7.6,3,2.6),"brass",rot=(0,8*k,3*k),seed=k)
    p=bone("plate_belly",0,33,0); p.b((0,37.6,-8.4),(15,8,2.4),"steel",marks={"f":vents(3,2,2,9)}); p.b((0,41.6,-8.6),(16,2,2.8),"brass")
    p=bone("plate_shoulder",-17,56,0); p.b((-18.4,62.6,0),(13,3,15),"steel",rot=(0,0,12)); p.b((-23.6,58.6,0),(3,9,14),"steel",rot=(0,0,8),marks={"l":rune(4,1,5,AMBER,1)}); p.b((-18.4,64.4,0),(8,1.6,16),"brass",rot=(0,0,12))
    return P

def servitor():
    P={}
    def bone(name,*pivot): P[name]=Part(pivot); return P[name]
    p=bone("body",0,8,0)
    p.b((0,8,0),(13,3,14),"brass",marks={f:[(x,1,PAL["black"][1],0) for x in range(2,11,2)] for f in"fblr"}); p.b((0,10.4,0),(11,2.4,12),"copper"); p.b((0,12,0),(8,1.6,9),"brass",seed=1); p.b((0,13.2,.5),(4,1.4,5),"steel")
    p.b((0,6,0),(9,2,10),"steel"); p.b((0,4.8,0),(5,1.4,6),"black"); p.b((0,9.4,-6.6),(6,6,1.8),"steel",rot=(0,0,45)); 
    for k in(-1,1): p.b((k*4,12.6,4),(1.4,3.6,1.4),"steel",seed=k); p.b((k*4,14.6,4),(2,1.4,2),"copper",seed=k); p.b((k*5.4,10.6,-4.6),(1.6,2,3),"steel",seed=k+2)
    p=bone("lens",0,9.4,-7); p.b((0,9.4,-7.8),(4.4,4.4,1.8),"steel",glow=CYAN)
    p=bone("lens_red",0,9.4,-7); p.b((0,9.4,-7.8),(4.4,4.4,1.8),"steel",glow=hexes("300404 5E0A08 9C1810 D83020 FF5A40 FF9A80 FFD8CC FFFFFF"))
    # нога одна на все шесть: бедро вверх и наружу, голень вниз
    p=bone("femur",0,0,0); p.b((4,2.4,0),(9,1.8,1.8),"brass",rot=(0,0,30),pivot=(0,0,0)); p.b((0,0,0),(3,3,3),"steel"); p.b((7.6,4.4,0),(2.6,2.6,2.4),"copper",rot=(0,0,45))
    p=bone("tibia",0,0,0); p.b((1,-6,0),(1.6,12,1.6),"steel",rot=(0,0,9),pivot=(0,0,0)); p.b((.6,-3.4,0),(2.2,4,2.2),"brass",rot=(0,0,9),pivot=(0,0,0)); p.b((2.2,-11.8,0),(1,2.6,1),"black",rot=(0,0,9),pivot=(2.2,-11.8,0))
    p=bone("welder",0,6,-6); p.b((0,5.6,-8),(1.4,1.4,6),"steel"); p.b((0,5.6,-11.4),(2.2,2.2,1.4),"copper")
    return P

def overseer():
    """Сервитор-Надзиратель: тот же паук вдвое крупнее, в броне, с гребнем и прессом. Тексели прежнего размера."""
    P={}; bk=PAL["black"]; ye=hexes("4A3208 6E4C0E 966A16 BC8A20 D8A92E EBC54A F6DE7C FFF2B8")
    def bone(name,*pivot): P[name]=Part(pivot); return P[name]
    def hazard(w,h,y0,y1): return [(x,y,ye[4] if (x+y)//3%2 else bk[1],0) for y in range(y0,y1) for x in range(1,w-1)]
    p=bone("body",0,16,0)
    p.b((0,12,0),(18,4,20),"steel",seed=1); p.b((0,9.4,0),(10,2.6,12),"black"); p.b((0,16,0),(26,6,28),"brass",marks={f:[(x,2,bk[1],0) for x in range(3,24,3)]+[(x,3,bk[1],0) for x in range(3,24,3)] for f in"fblr"})
    p.b((0,20.6,.6),(23,4,25),"steel",seed=2,marks={"l":hazard(25,4,1,3),"r":hazard(25,4,1,3)}); p.b((0,23.6,1),(17,3,19),"copper",seed=2); p.b((0,26,1.4),(12,3,14),"steel",seed=3); p.b((0,18.8,-13.6),(12,12,3),"steel",rot=(0,0,45))
    for k in(-1,1):
        p.b((k*10.6,24,-4),(3,3,14),"brass",seed=k); p.b((k*11.6,18.4,8.6),(5,7,9),"steel",seed=k,marks={"l":vents(2,1,2,5),"r":vents(2,1,2,5)})
        p.b((k*8,27.6,8),(3,8,3),"steel",seed=k); p.b((k*8,32,8),(4.4,2.4,4.4),"copper",seed=k); p.b((k*8,33.8,8),(3,1.4,3),"black",seed=k)
        for z in(-8,0,8): p.b((k*13.4,15.6,z),(3,5,5),"steel",seed=z*k); p.b((k*14.6,15.6,z),(1.4,3,3),"brass",rot=(45,0,0),seed=z*k)
    for i,(z,h) in enumerate(((-6,7),(-1,10),(4,8),(9,5))): p.b((0,27+h/2,z),(2.4,h,4.4),"brass",rot=(-16,0,0),seed=i); p.b((0,27+h*.45,z+.6),(3.6,h*.5,2),"steel",rot=(-16,0,0),seed=i)
    p.b((0,20,15),(12,9,3),"steel",marks={"b":vents(2,1,3,8)},seed=8); p.b((0,26,13.6),(8,3,3),"brass",seed=8)
    p=bone("lens",0,18.8,-14); p.b((0,18.8,-15.8),(8.4,8.4,3),"steel",glow=AMBER); p.b((0,18.8,-15.2),(10.6,2,3),"brass",rot=(0,0,45)); p.b((0,18.8,-15.1),(10.6,2,3),"brass",rot=(0,0,-45))
    p=bone("lens_red",0,18.8,-14); p.b((0,18.8,-15.8),(8.4,8.4,3),"steel",glow=hexes("300404 5E0A08 9C1810 D83020 FF5A40 FF9A80 FFD8CC FFFFFF")); p.b((0,18.8,-15.2),(10.6,2,3),"brass",rot=(0,0,45)); p.b((0,18.8,-15.1),(10.6,2,3),"brass",rot=(0,0,-45))
    p=bone("lens_off",0,18.8,-14); p.b((0,18.8,-15.8),(8.4,8.4,3),"black"); p.b((0,18.8,-15.2),(10.6,2,3),"brass",rot=(0,0,45)); p.b((0,18.8,-15.1),(10.6,2,3),"brass",rot=(0,0,-45))
    p=bone("press",0,12,-12)                          # таран на двух поршнях
    for k in(-1,1): p.b((k*6,11.4,-14),(3,3,10),"steel",seed=k); p.b((k*6,11.4,-17),(4.4,4.4,3),"copper",seed=k)
    p.b((0,10.6,-21),(20,8,5),"steel",seed=4,marks={"f":hazard(20,8,2,6)}); p.b((0,10.6,-18),(16,5,2),"brass",seed=4)
    for k in(-1,1): p.b((k*8.6,10.6,-24),(2.6,6,2.4),"brass",seed=k)
    p=bone("femur",0,0,0); p.b((8,4.6,0),(18,4,4),"steel",rot=(0,0,30),pivot=(0,0,0)); p.b((8.6,6.8,0),(12,1.8,5.2),"brass",rot=(0,0,30),pivot=(0,0,0)); p.b((0,0,0),(6,6,6),"steel",seed=1); p.b((15.2,8.8,0),(5.2,5.2,5.4),"copper",rot=(0,0,45))
    p=bone("tibia",0,0,0); p.b((2,-12,0),(3.4,24,3.4),"steel",rot=(0,0,9),pivot=(0,0,0)); p.b((1.4,-7,0),(5,9,5),"brass",rot=(0,0,9),pivot=(0,0,0)); p.b((4.4,-23.4,0),(2.4,5,2.4),"black",rot=(0,0,9),pivot=(4.4,-23.4,0)); p.b((2.9,-16.6,0),(4.2,2,4.2),"copper",rot=(0,0,9),pivot=(0,0,0))
    return P

def pylon():
    P={}
    def bone(name): P[name]=Part((0,0,0)); return P[name]
    p=bone("core"); p.b((0,0,0),(5,9,5),"brass",rot=(0,45,0),glow=CYAN); p.b((0,0,0),(3,12,3),"brass",glow=CYAN)
    p=bone("dead_core"); p.b((0,0,0),(5,9,5),"black",rot=(0,45,0)); p.b((0,0,0),(3,12,3),"black")
    p=bone("coil")
    for i in range(4):
        a=math.radians(45+90*i); p.b((5.4*math.cos(a),0,5.4*math.sin(a)),(1.4,12,1.4),"steel",seed=i)
    for y in(-6,6): p.b((0,y,0),(11,1.8,11),"brass",seed=y); p.b((0,y*1.16,0),(7,1.4,7),"steel",seed=y)
    p=bone("ring")
    for i in range(8):
        a=math.radians(45*i); p.b((7*math.cos(a),0,7*math.sin(a)),(2.2,2.6,5.6),"copper",rot=(0,-45*i,0),seed=i)
    p=bone("shunt")
    for k in(-1,1): p.b((0,k*3.4,-6.6),(13,2,2.4),"rust",seed=k); p.b((k*6.8,0,0),(2,3,14),"steel",seed=k)
    p.b((0,0,-8),(5,8,3),"brass"); p.b((0,1.4,-9.6),(2.4,2.4,1),"steel",glow=hexes("06300C 0C5A18 188C28 2EC844 6AF07C A8FAB2 DCFFE0 FFFFFF")); p.b((0,-6,-8),(1.6,6,1.6),"leather")
    return P

def heart():
    P={}
    def bone(name): P[name]=Part((0,0,0)); return P[name]
    p=bone("shell")
    for i,(rx,ry,rz) in enumerate(((0,45,0),(45,0,0),(0,0,45),(35,45,0))): p.b((0,0,0),(5.6-.05*i,5.6-.05*i,5.6-.05*i),"steel" if i%2 else "black",rot=(rx,ry,rz),seed=i)
    for ax in range(3):
        for k in(-1,1): c=[0,0,0]; c[ax]=k*3.5; s=[2.2]*3; s[ax]=1.6; p.b(tuple(c),tuple(s),"brass",seed=ax*k)
    p=bone("glow")
    for ax in range(3):
        for k in(-1,1): c=[0,0,0]; c[ax]=k*4.1; s=[1.5]*3; s[ax]=1; p.b(tuple(c),tuple(s),"brass",glow=CYAN,seed=ax*k)
    for i in range(3):                                # кольца не замкнуты: у каждого свой разрыв
        r=6.2+i*1.7; p=bone("ring%d"%i); kind=("brass","copper","steel")[i]; n=14+i*2; gap=(2,3,4)[i]
        for j in range(n-gap):
            a=math.radians(360*j/n+40*i); p.b((r*math.cos(a),r*math.sin(a),0),(1.5,2*math.pi*r/n+.25,1.5-.1*i),kind,rot=(0,0,math.degrees(a)),seed=j%3)
        for j in(0,n-gap-1): a=math.radians(360*j/n+40*i); p.b((r*math.cos(a),r*math.sin(a),0),(1.9,1.6,1.9),"brass",rot=(0,0,math.degrees(a)),glow=CYAN,seed=j)
    return P

def key():
    """Ключ Архива: латунный стержень, шестерня-головка и бородка с руной."""
    P={"key":Part((0,0,0))}; p=P["key"]; gear(p,(0,8,0),5,2.4,seed=3); p.b((0,8,0),(4,4,3.2),"brass",glow=FLUX); p.b((0,-2,0),(2.6,15,2.2),"brass"); p.b((0,3.4,0),(4.6,2,3.4),"copper"); p.b((0,-9,0),(3.4,1.6,3),"copper",seed=2)
    p.b((3.2,-6,0),(4.4,2,2),"steel"); p.b((2.8,-2.8,0),(3.4,1.8,2),"steel",seed=1); p.b((5,-5.2,0),(1.4,3.4,2),"steel",seed=2)
    return P
def icon(scene,name,yaw,pitch,roll,fit):
    """Значок 32x32: рендер без фона, сжатый без полутонов по краю, с тёмным контуром."""
    a=math.radians(roll); M=np.array([[math.cos(a),-math.sin(a),0],[math.sin(a),math.cos(a),0],[0,0,1]]); s=R.Scene(); s.f=[(M@o,M@u,M@v,M@n,t,g,al) for o,u,v,n,t,g,al in scene.f]
    im=s.render(yaw,128,128,fit*4,pitch,cy=0,cut=True); im=np.asarray(im.resize((32,32),Image.BOX)).astype(float); on=im[...,3]>110
    out=np.zeros((32,32,4),"uint8"); out[...,:3]=np.clip((im[...,:3]/np.maximum(im[...,3:]/255,.05)-128)*1.12+136,0,255); out[...,3]=on*255
    p=np.pad(on,1); rim=(p[:-2,1:-1]|p[2:,1:-1]|p[1:-1,:-2]|p[1:-1,2:])&~on; out[rim]=(20,15,12,255)
    Image.fromarray(out,"RGBA").save(os.path.join(R.G.ROOT,"textures","items",name+".png")); return Image.fromarray(out,"RGBA")

def lights():
    """Мягкое пятно, кольцо волны и лужа флюкса."""
    d=os.path.join(R.G.ROOT,"textures","models","rift"); white=lambda a: Image.fromarray(np.dstack([np.full(a.shape+(3,),255.0),np.clip(a,0,1)*255]).astype("uint8"),"RGBA")
    y,x=np.mgrid[0:64,0:64]; q=np.clip(1-np.hypot(x-31.5,y-31.5)/31.5,0,1); white(q**2.2).save(os.path.join(d,"light.png"))
    y,x=np.mgrid[0:128,0:128]; r=np.hypot(x-63.5,y-63.5)/63.5; a=np.arctan2(y-63.5,x-63.5); rs=np.random.RandomState(4); w=rs.rand(48)[((a+math.pi)/(2*math.pi)*48).astype(int)%48]
    ring=np.exp(-((r-.93)/.022)**2)+np.where(r<.93,np.clip((r-.55)/.38,0,1)**3*(.25+.35*w),0); white(np.where(r<1,ring,0)).save(os.path.join(d,"wave.png"))
    rnd=random.Random(12); im=np.zeros((48,48,4),"uint8"); blobs=[(23.5,23.5,15)]+[(23.5+13*math.cos(t),23.5+13*math.sin(t),rnd.uniform(4,8.5)) for t in np.arange(0,6.28,.62)]
    inside=lambda X,Y:max(k-math.hypot(X-p,Y-o) for p,o,k in blobs)
    for Y in range(48):
        for X in range(48):
            v=inside(X,Y)
            if v>0: k=0 if v<1.2 else 1 if v<2.6 else 2; im[Y,X]=(*FLUX[k],235)
    for _ in range(26):                               # пузыри: тёмное кольцо, светлая середина, блик
        X,Y,k=rnd.randrange(8,40),rnd.randrange(8,40),rnd.choice((1,1,2))
        if inside(X,Y)<4: continue
        for b in range(-k,k+1):
            for c in range(-k,k+1):
                if abs(b)+abs(c)<=k+(k>1): im[Y+c,X+b]=(*FLUX[4 if abs(b)+abs(c)<k else 3],240)
        im[Y-k+1,X-k+1]=(*FLUX[6],255)
    Image.fromarray(im,"RGBA").save(os.path.join(d,"puddle.png"))

def bake(P,name,size,folder):
    Q.OUT=os.path.join(R.G.ROOT,"textures","models","rift"); Q.MESH=os.path.join(R.G.ROOT,"models",folder); os.makedirs(Q.OUT,exist_ok=True)
    class Rig: bones=[(n,0,0,(tuple(p.pivot),(0,0,0)),Q.ZERO,p) for n,p in P.items()]
    Q.save(Rig,name,size)
def whole(P,skip=(),shift={}):
    s=R.Scene()
    for n,p in P.items():
        if n in skip: continue
        for o,u,v,nn,t,g,a in p.f: s.f.append((o+p.pivot+np.array(shift.get(n,(0,0,0)),float),u,v,nn,t,g,a))
    return s
def spider(P,k0=1):
    s=whole(P,("femur","tibia","lens_red","lens_off","welder"))
    for k in(1,-1):
        for i,yaw in enumerate((32,0,-32)):
            a=math.radians(yaw if k>0 else 180-yaw); M=np.array([[math.cos(a),0,math.sin(a)],[0,1,0],[-math.sin(a),0,math.cos(a)]]); at=np.array([k*5.5,8,(i-1)*4.6])*k0
            for n,off in(("femur",(0,0,0)),("tibia",(7.6*k0,4.4*k0,0))):
                for o,u,v,nn,t,g,al in P[n].f: s.f.append((M@(o+np.array(off))+at,M@u,M@v,M@nn,t,g,al))
    return s
if __name__=="__main__":
    O=overseer(); bake(O,"mechanist_overseer",512,"rift")
    if "overseer" in sys.argv:
        page=Image.new("RGB",(1500,620)); [page.paste(spider(O,2).render(yaw,500,620,9,16,cy=14),(i*500,0)) for i,yaw in enumerate((32,90,205))]; page.save(sys.argv[-1]); sys.exit()
    C,V,Y,H=colossus(),servitor(),pylon(),heart()
    bake(C,"flux_colossus",1024,"rift"); bake(V,"mechanist_servitor",256,"rift"); bake(Y,"pylon_core",256,"rift"); bake(H,"colossus_heart",256,"rift")
    lights(); sh=R.Scene(); sh.f=Y["shunt"].f; icons=[icon(sh,"mechanist_shunt",28,16,0,1.55),icon(whole(key()),"archive_key",18,8,-45,1.45)]
    if len(sys.argv)>1:
        page=Image.new("RGB",(1640,1500))
        for i,yaw in enumerate((24,205)): page.paste(whole(C).render(yaw,560,780,7.6,9,cy=46),(i*560,0))
        page.paste(whole(C,("plate_chest","plate_belly","plate_shoulder","crown","greave_r","greave_l")).render(-40,520,780,7.6,9,cy=46),(1120,0))
        page.paste(spider(V).render(30,560,720,16,18,cy=6),(0,780)); page.paste(whole(Y,("dead_core","shunt")).render(20,280,360,14,14,cy=0),(560,780)); page.paste(whole(Y,("core",)).render(20,280,360,14,14,cy=0),(840,780)); page.paste(spider(V).render(200,560,360,14,14,cy=6),(560,1140)); page.paste(whole(H).render(24,520,720,20,14,cy=0),(1120,780))
        for i,im in enumerate(icons): page.paste(im.resize((160,160),0),(1130+i*170,1330),im.resize((160,160),0))
        for i,n in enumerate(("puddle","wave")): im=Image.open(os.path.join(R.G.ROOT,"textures","models","rift",n+".png")).resize((160,160),0); page.paste(im,(1470,1010+i*165),im)
        page.save(sys.argv[1])
