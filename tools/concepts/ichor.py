"""Эскизы Квант-Ихорной брони: 1 — Офаним, 2 — Золотой шов, 3 — Сосуд, 4 — Улей, 5 — Змей, 6 — Древо,
7 — механический Змей (доработка по словам владельца).

Запуск: python tools/concepts/ichor.py 1..7, картинки ложатся в tools/concepts/out.
Третий вид — полёт: заряд у этой брони бесконечен, «без заряда» у неё не бывает.
"""
from render import *
TC="thaumcraft/textures/"; IC="ic2/textures/"
plate=tile(IC+"blocks/iridium_storage_box.png",mul=(1.0,.97,.90),add=-18,size=16)
grey=tile(IC+"blocks/iridium_storage_box.png",mul=(.50,.50,.54),add=-4)
suit=tile(IC+"armor/quantum_1.png",(16,20,32,32),mul=(.42,.40,.42),size=12,sat=0)
ink=tile(IC+"blocks/iridium_storage_box.png",mul=(.20,.17,.19),add=-6)
gold=tile(TC+"blocks/goldbase.png",mul=(1.10,1.0,.95))
goldD=tile(TC+"blocks/goldbase.png",mul=(.70,.52,.40))
lava=tile(TC+"blocks/amberblock.png",(3,3,13,13),mul=(1.10,.88,.46),size=10)
cloth=tile(TC+"models/ichor1.png",(8,8,16,14),mul=(1.05,1.0,1.0),size=6)
def weave(a,seed,amp=10):
    rs=np.random.RandomState(seed); b=np.zeros((16,16,3))+a.reshape(-1,3).mean(0)
    for y in range(16):
        for x in range(16): b[y,x]+=(amp if (x+2*y)%5<2 else -amp*.7)+rs.randint(-6,7)
    return np.clip(b,0,255)
def folds(a,depths):
    """Складки: у ткани каждый столбец своей глубины, свет ложится на гребни."""
    b=a.copy()
    for x,d in enumerate(depths): b[:,x]*=d
    return np.clip(b,0,255)
FOLD=(.62,.86,1.16,1.30,1.02,.74,.55,.80,1.10,1.24,.92,.66,.84,1.20,1.05,.70)
cloth=folds(weave(cloth,3,9)*np.array((1.08,.92,.8)),FOLD); clothD=np.clip(cloth*.60,0,255)
def flat(c): return np.zeros((16,16,3))+np.array(c,float)
HOT=(255,226,128); ICH=(255,160,36); DEEP=(206,88,14); RED=(224,40,30)
def seam(w,h,seed,n=2,branch=.16):
    """Трещины, залитые ихором: ломаная сверху вниз с отростками."""
    rs=random.Random(seed); W,H=round(w*S),round(h*S); m={}
    for _ in range(n):
        x=rs.randrange(1,max(2,W-1)); y=0
        while y<H:
            m[(x,y)]=(HOT if rs.random()<.45 else ICH,.95)
            if rs.random()<branch:
                bx,by,d=x,y,rs.choice((-1,1))
                for _ in range(rs.randrange(2,5)): bx+=d; by+=rs.choice((0,0,1)); m[(bx,by)]=(DEEP,.7)
            step=rs.choice((-1,0,0,0,1)); x=min(W-1,max(0,x+step)); y+=1
    return [(x,y,c,g) for (x,y),(c,g) in m.items()]
def stream(w,h,x0,seed=0):
    """Русло: ихор бежит по прямому желобу, светлые сгустки через равный шаг."""
    H=round(h*S); return [(x0,y,HOT if (y+seed)%5<2 else ICH,.95) for y in range(1,H-1)]
def figure(s,mat,arm=5,leg=0,fly=False,head=True):
    s.box((0,18,0),(8.2,12.2,4.2),mat,bevel=False)
    for k in(-1,1):
        s.box((6*k,18,0),(3.8,12,4.1),mat,rot=(0,0,arm*k),pivot=(5*k,23,0),bevel=False,seed=k)
        s.box((2.05*k,6,0),(4,12,4.1),mat,rot=(-9*k-6 if fly else 0,0,leg*k),pivot=(2*k,12,0),bevel=False,seed=k+5)
    if head: s.box((0,28,0),(8.3,8.3,8.3),mat,bevel=False)
def on_arm(k,arm,x,y,z):
    """Точка на руке, отведённой на arm градусов."""
    a=math.radians(arm*k); dx,dy=x*k-5*k,y-23; return (5*k+dx*math.cos(a)-dy*math.sin(a),23+dx*math.sin(a)+dy*math.cos(a),z)
def on_leg(k,x,y,z,fly):
    a=math.radians(-9*k-6 if fly else 0); dy=y-12; return (x*k,12+dy*math.cos(a)-z*math.sin(a),dy*math.sin(a)+z*math.cos(a)),math.degrees(a)
def quant_limbs(s,arm,fly,mat,trim,seed=0,crack=False):
    for k in(-1,1):
        for y,h,x in((19.6,3.4,6.1),(14.6,4.8,6.2)):
            m=seam(4.8,h,seed+k*7+y,1) if crack else stream(4.8,h,4)
            s.box(on_arm(k,arm,x,y,0),(4.7,h,5),mat,rot=(0,0,arm*k),marks={"f":m,"b":m,"l":m,"r":m},seed=k)
        s.box(on_arm(k,arm,6.2,12.0,0),(5.1,.9,5.4),trim,rot=(0,0,arm*k))
        for y,h,d in((8.8,4.8,4.9),(3.4,3.2,5.1)):
            p,a=on_leg(k,2.15,y,-.1,fly); m=seam(4.4,h,seed+k*5+y,1) if crack else stream(4.4,h,2 if k<0 else 6)
            s.box(p,(4.3,h,d),mat,rot=(a,0,0),marks={"f":m,"b":m,"l":m,"r":m},seed=k+3)
        p,a=on_leg(k,2.15,6.0,-2.6,fly); s.box(p,(3.2,2.2,1),trim,rot=(a,0,0))
        p,a=on_leg(k,2.15,1.0,-.7,fly); s.box(p,(4.7,2.1,6.2),mat,rot=(a,0,0)); p,a=on_leg(k,2.15,1.9,-.7,fly); s.box(p,(4.9,.6,6.4),trim,rot=(a,0,0),bevel=False)

def ophanim(fly=False):
    s=Scene(); A=22 if fly else 7; figure(s,suit,A,0,fly); quant_limbs(s,A,fly,plate,gold)
    m=stream(8.8,6,4)+stream(8.8,6,12,2); s.box((0,20.4,0),(8.9,6.6,5.2),plate,marks={"b":m}); s.box((0,14.4,0),(8.7,3.8,4.9),grey,marks={"f":stream(8,3.6,8)}); s.box((0,12.2,0),(9.1,1.4,5.4),gold)
    # солнце вместо лица
    s.box((0,28,.2),(8.9,8.9,8.4),plate); s.box((0,28,-4.5),(7.4,7.8,1),gold); s.box((0,28,-5.1),(4.6,4.6,.7),lava,glow=.55,bevel=False,rot=(0,0,45)); s.box((0,28,-5.5),(2.0,2.0,.6),flat((255,250,225)),glow=1,bevel=False)
    for i in range(8):
        a=math.pi*i/4; r=5.0 if i%2==0 else 4.6; s.box((r*math.cos(a),28+r*math.sin(a),-4.7),(2.6 if i%2==0 else 1.8,.9,.7),gold,rot=(0,0,math.degrees(a)))
    # кольца с глазами
    def ring(R,tilt,n,w,off,eye):
        tx,tz=[math.radians(q) for q in tilt]
        for i in range(n):
            a=2*math.pi*i/n+off; p=np.array([R*math.cos(a),0,R*math.sin(a)])
            X=np.array([[1,0,0],[0,math.cos(tx),-math.sin(tx)],[0,math.sin(tx),math.cos(tx)]]); Z=np.array([[math.cos(tz),-math.sin(tz),0],[math.sin(tz),math.cos(tz),0],[0,0,1]])
            q=Z@X@p; ry=90-math.degrees(a)
            e=[(x,y,c,g) for x,y,c,g in [(round(w*S/2)-1,1,HOT,1),(round(w*S/2),1,HOT,1),(round(w*S/2)-1,2,RED,.9),(round(w*S/2),2,RED,.9)]] if i%eye==0 else [(j,1+(j//2)%2,ICH,.8) for j in range(1,round(w*S)-1)]
            # поворот сегмента: сперва вдоль кольца, затем наклон кольца
            Y=np.array([[math.cos(math.radians(ry)),0,math.sin(math.radians(ry))],[0,1,0],[-math.sin(math.radians(ry)),0,math.cos(math.radians(ry))]]); R3=Z@X@Y
            by=math.asin(-R3[2,0]); bx=math.atan2(R3[2,1],R3[2,2]); bz=math.atan2(R3[1,0],R3[0,0])
            s.box((q[0],18.6+q[1],q[2]),(w,2.0,.9),gold if i%2 else goldD,rot=(math.degrees(bx),math.degrees(by),math.degrees(bz)),marks={"f":e,"b":e})
    ring(11.0 if fly else 10.2,(24,16),16,3.7,0,2); ring(12.6 if fly else 11.8,(-30 if not fly else -52,-24),18,3.9,.2,3)
    # русла на груди сходятся к самоцвету
    s.box((0,20.6,-2.9),(3.0,3.0,.9),gold,rot=(0,0,45)); s.box((0,20.6,-3.4),(1.7,1.7,.6),flat(RED),glow=.75,rot=(0,0,45),bevel=False)
    for k in(-1,1):
        for y,r in((22.4,24),(20.6,0),(18.8,-24)): s.box((k*2.9,y,-2.75),(2.6,.55,.5),lava,rot=(0,0,r*k),glow=.7,bevel=False)
        s.box((k*5.6,24.4,0),(4.4,1.4,5.8),plate,rot=(0,0,-12*k)); s.box((k*5.6,25.3,0),(3.0,.8,4.4),gold,rot=(0,0,-12*k))
    # шесть крыльев: кость и маховые перья, каждое перо с руслом
    def wing(k,root,bone,drop,n,L0,L1,z):
        """bone - угол кости, drop - угол перьев; корень у лопатки."""
        a=math.radians(bone); ux,uy=math.cos(a),math.sin(a); B=n*1.55
        s.box((k*(root[0]+ux*B/2),root[1]+uy*B/2,z),(B+1,1.5,1.2),gold,rot=(0,0,k*bone))
        for j in range(n):
            t=(j+.6)*1.55; f=j/(n-1); L=L0+(L1-L0)*math.sin(f*math.pi*.62+.25); d=math.radians(drop[0]+(drop[1]-drop[0])*f)
            x=root[0]+ux*t+math.cos(d)*L/2; y=root[1]+uy*t+math.sin(d)*L/2
            m=[(1,q,HOT if (q+j)%5<2 else ICH,.9) for q in range(1,round(L*S*.62))]
            s.box((k*x,y,z+.25+.13*j),(1.75,L,.5),plate if j%3 else gold,rot=(0,0,k*(math.degrees(d)+90)),marks={"f":m,"b":m},seed=j)
    for k in(-1,1):
        if fly:
            wing(k,(2.2,22.5),62,(-58,48),8,5.0,11.5,4.0); wing(k,(2.0,19.5),14,(-80,-14),6,4.0,8.4,4.9); wing(k,(1.8,16.0),-38,(-104,-58),5,3.6,7.4,5.8)
        else:
            wing(k,(1.6,22.5),58,(-92,-74),5,8.0,14.5,4.0); wing(k,(1.2,19.4),14,(-96,-80),3,7.0,10.5,5.2)
    return s

def kintsugi(fly=False):
    s=Scene(); A=16 if fly else 6; figure(s,ink,A,0,fly); quant_limbs(s,A,fly,ink,ink,11,True)
    s.box((0,20.2,0),(9.4,7.0,5.8),ink,marks={"f":seam(9.4,7,21,3),"b":seam(9.4,7,22,3),"l":seam(5.8,7,23,1),"r":seam(5.8,7,24,1)}); s.box((0,14.4,0),(8.8,4,5.2),ink,marks={"f":seam(8.8,4,25,2),"b":seam(8.8,4,26,2)})
    # пробоина в груди: внутри один ихор
    s.box((1.1,20.0,-2.9),(3.4,3.8,.7),lava,glow=.8,bevel=False,rot=(0,0,18)); s.box((1.1,20.0,-3.2),(1.7,2.0,.6),flat((255,246,205)),glow=1,bevel=False,rot=(0,0,18))
    for x,y,r in((-1.6,22.0,30),(3.6,21.9,-24),(3.4,17.8,40),(-1.2,17.8,-32)): s.box((x,y,-3.6),(2.4,1.7,.9),ink,rot=(0,0,r),seed=x,marks={"f":[(1,1,ICH,.8),(2,2,HOT,.9)]})
    # шлем: расколот, половина лица залита
    s.box((0,28,0),(9.0,9.0,9.0),ink,marks={"f":seam(9,9,31,2),"b":seam(9,9,37,3),"l":seam(9,9,33,2),"r":seam(9,9,34,2),"t":seam(9,9,35,3)})
    s.box((2.4,27.6,-4.7),(3.6,8.0,.8),lava,glow=.6,bevel=False); s.box((-2.1,28.6,-4.75),(2.6,1.1,.7),flat((255,246,205)),glow=1,bevel=False); s.box((2.4,28.6,-5.2),(2.2,1.1,.5),flat((70,24,8)),bevel=False)
    # корона застывшего всплеска
    for i in range(11):
        a=2*math.pi*i/11; h=[3.6,5.6,2.6,4.6,6.6,3.0,5.2,2.4,6.2,3.4,4.4][i]; c=(4.7*math.cos(a),32.2+h/2,4.7*math.sin(a))
        s.box(c,(1.5,h,1.5),lava if i%2 else gold,rot=(14*math.sin(a),0,-14*math.cos(a)),glow=.35 if i%2 else 0); s.box((5.5*math.cos(a),32.6+h+.4,5.5*math.sin(a)),(1.0,1.0,1.0),flat(HOT),glow=.9,bevel=False,rot=(30,40,0))
    # плечи: глыбы на золотом шве
    for k in(-1,1):
        L=((8.2,24.6,0,6.2,3.6,7.0,-10),(9.6,21.6,.2,4.2,2.6,6.4,-22),(6.2,26.9,.4,3.6,1.8,5.0,-4))
        for i,(x,y,z,w,h,d,r) in enumerate(L): s.box((k*x,y+(.8*i if fly else 0),z),(w,h,d),ink,rot=(0,0,r*k),marks={q:seam(w if q in "fbt" else d,h if q!="t" else d,40+i*3+k+ord(q),1) for q in "fblrt"},seed=i+k)
        s.box((k*8.7,23.0,0),(4.6,.8,6.2),lava,rot=(0,0,-14*k),glow=.6,bevel=False); s.box((k*7,26.1,.2),(3.4,.6,5),lava,rot=(0,0,-8*k),glow=.6,bevel=False)
    # правая кисть целиком из ихора, капли летят вверх
    c=on_arm(1,A,6.2,10.2,0); s.box(c,(4.0,3.4,4.2),lava,glow=.55,rot=(0,0,A)); rs=random.Random(4)
    for i in range(9): s.box((c[0]+rs.uniform(-2.6,3.4),c[1]+1.5+i*1.9,rs.uniform(-3.6,2)),((1.3-.1*i),)*3,flat(HOT if i%2 else ICH),glow=.9,bevel=False,rot=(25*i,31*i,0))
    # ихор со спины: стоя плащ, в полёте две струи
    if fly:
        for k in(-1,1):
            for i in range(9): t=i/8; s.box((k*(3.0+4.6*t),22-17*t,4.0+6.0*t-3.5*t*t),(3.2-1.5*t,3.4,1.9-1.0*t),lava if i%2 else gold,rot=(24,0,14*k),glow=.6-.35*t,bevel=False)
            for i in range(5): s.box((k*(7.4+i*.7),4-i*1.6,6+i*.3),(1.0-.12*i,)*3,flat(HOT),glow=.9,bevel=False,rot=(20*i,30*i,10))
    else:
        for x in range(-3,4):
            h=[8.5,12.5,10,15,11.5,13.5,9][x+3]
            s.box((x*1.55,23-h/2,3.7+.35*abs(x%2)),(1.6,h,1.0),lava if x%2 else gold,rot=(5,0,-2.2*x*-1),glow=.45 if x%2 else .12,bevel=False,seed=x); s.box((x*1.75,22.2-h-.4,4.4),(1.0,1.3,1.0),flat(HOT),glow=.9,bevel=False)
    return s

def vessel(fly=False):
    s=Scene(); A=20 if fly else 8; figure(s,suit,A,0,fly,False)
    # грудь-сосуд: рёбра кванта, стекло, внутри ихор
    s.box((0,18.6,-.3),(6.8,7.6,4.8),lava,glow=.62,bevel=False); s.box((.8,20.6,-2.9),(1.2,1.2,.3),flat((255,250,225)),glow=1,bevel=False); s.box((-1.7,17.0,-2.9),(.8,.8,.3),flat((255,250,225)),glow=1,bevel=False); s.box((1.9,16.2,-2.9),(.6,.6,.3),flat((255,250,225)),glow=1,bevel=False)
    s.box((0,18.6,-.4),(8.0,8.4,5.8),flat((255,232,190)),alpha=.14,bevel=False)
    s.box((0,23.3,0),(10,1.8,6.6),plate,marks={"f":[(x,1,ICH if x%4 else HOT,.9) for x in range(2,18)]}); s.box((0,13.9,0),(9.8,1.8,6.4),plate); s.box((0,18.6,3.0),(9.2,9,1.2),plate,marks={"b":stream(9,8.6,5)+stream(9,8.6,12,2)})
    for k in(-1,1): s.box((k*4.5,18.6,-2.9),(1.3,8.4,1.1),plate); s.box((k*1.55,18.6,-3.35),(.6,8.0,.5),gold)
    s.box((0,12.3,0),(9.6,1.7,6.0),gold); s.box((0,12.2,-3.4),(2.6,2.4,.8),plate); s.box((0,12.2,-3.9),(1.4,1.4,.4),flat(RED),glow=.7,bevel=False)
    # распахнутая роба и шаровары
    for k in(-1,1):
        o=10 if fly else 0
        s.box((k*4.3,7.0,-2.4),(3.4,10.4,1.0),cloth,rot=(4-o,0,(7+o)*k),pivot=(k*4,12,-2.4),marks={"f":[(0 if k>0 else 6,y,(255,214,96),.25) for y in range(21)]}); s.box((k*5.4,7.0,.4),(1.0,10.4,5.6),cloth,rot=(0,0,(8+1.4*o)*k),pivot=(k*4.8,12,0),seed=k)
        s.box((k*2.6,6.6,3.0),(4.8,11,1.0),cloth,rot=(-8-2.2*o,0,(3+.5*o)*k),pivot=(k*2.6,12,3),marks={"b":[(1 if k<0 else 8,y,(255,214,96),.25) for y in range(22)]})
        p,a=on_leg(k,2.4,6.2,0,fly); s.box(p,(4.8,6.4,5.4),clothD,rot=(a,0,0),seed=k+9); p,a=on_leg(k,2.4,3.2,0,fly); s.box(p,(5.2,1.0,5.8),gold,rot=(a,0,0))
        p,a=on_leg(k,2.2,1.3,-.6,fly); s.box(p,(4.6,2.6,6.4),plate,rot=(a,0,0),marks={"f":[(x,2,ICH,.9) for x in range(1,8)],"l":[(x,2,ICH,.9) for x in range(1,12)],"r":[(x,2,ICH,.9) for x in range(1,12)]})
        # рукава-колокола, стеклянные плечи
        s.box(on_arm(k,A,6.3,16.8,0),(4.9,6.4,5.2),cloth,rot=(0,0,A*k),seed=k+2); s.box(on_arm(k,A,6.7,13.0,0),(6.0,2.2,6.2),cloth,rot=(0,0,A*k),seed=k+4); s.box(on_arm(k,A,6.7,11.9,0),(6.3,.8,6.5),gold,rot=(0,0,A*k),bevel=False)
        c=on_arm(k,A,7.0,23.2,0); s.box(c,(4.9,3.9,5.0),lava,glow=.5,bevel=False,rot=(0,0,A*k)); s.box(c,(6.0,4.8,6.0),flat((255,232,190)),alpha=.15,bevel=False,rot=(0,0,A*k)); q=on_arm(k,A,7.0,20.8,0); s.box(q,(6.0,1.0,6.0),plate,rot=(0,0,A*k)); q=on_arm(k,A,7.0,25.8,0); s.box(q,(3.4,1.0,3.4),gold,rot=(0,0,A*k)); q=on_arm(k,A,7.0,26.9,0); s.box(q,(1.2,1.6,1.2),plate,rot=(0,0,A*k))
        # трубки плечо -> затылок
        for i in range(8): t=i/7; s.box((k*(6.6-3.4*t),26.4+3.0*math.sin(t*2.6),2.6+2.4*math.sin(t*2.2)),(1.1,1.1,1.1),flat(ICH if i%3 else HOT),glow=.7,bevel=False,rot=(15*i,20*i,0))
    # шлем-колпак: стекло, два глаза в ихоре, шапка с короной-антенной
    s.box((0,27.6,-.1),(7.2,6.8,7.2),lava,glow=.5,bevel=False)
    for k in(-1,1): s.box((k*1.9,28.4,-3.9),(2.6,1.1,.5),flat((44,14,4)),rot=(0,0,14*k),bevel=False); s.box((k*1.8,28.35,-4.15),(1.5,.5,.3),flat((255,246,215)),rot=(0,0,14*k),glow=1,bevel=False); s.box((k*4.5,27.8,0),(1.0,7.4,2.4),plate); s.box((k*5.1,28,0),(.8,2.6,2.6),gold)
    s.box((0,27.8,-.1),(8.6,7.6,8.6),flat((255,232,190)),alpha=.14,bevel=False); s.box((0,27.8,4.3),(8.4,7.6,1.0),plate,marks={"b":stream(8.4,7,8)})
    s.box((0,24.3,0),(9.2,1.3,9.2),gold); s.box((0,32.0,0),(9.6,1.6,9.6),plate,marks={q:[(x,1,ICH if x%4 else HOT,.9) for x in range(2,17)] for q in "fblr"}); s.box((0,33.6,0),(7.4,2.0,7.4),cloth); s.box((0,35.2,0),(5.0,1.4,5.0),cloth,seed=3); s.box((0,36.2,0),(3,.8,3),gold)
    for i in range(6):
        a=math.pi*i/3+math.pi/6; s.box((4.6*math.cos(a),34.0,4.6*math.sin(a)),(1.2,3.0,1.2),gold,rot=(8*math.sin(a),0,-8*math.cos(a)))
    s.box((0,38.2,0),(.7,3.8,.7),gold,bevel=False); s.box((0,40.4,0),(1.8,1.8,1.8),flat(HOT),rot=(35,45,0),glow=1,bevel=False)
    for i in(0,1): s.box((0,37.6+1.3*i,0),(3.2-1.1*i,.4,3.2-1.1*i),gold,rot=(0,45,0),bevel=False)
    if fly:
        for k in(-1,1):
            for i in range(5): p,a=on_leg(k,2.2,-1.0-1.5*i,.6,True); s.box(p,(3.0-.5*i,1.5,3.0-.5*i),flat(HOT if i<2 else ICH),rot=(a,45,0),glow=.95-.14*i,alpha=.9-.13*i,bevel=False)
    return s

def beam(s,p,q,th,mat,**kw):
    """Брус от точки до точки."""
    p,q=np.array(p,float),np.array(q,float); v=q-p; L=np.linalg.norm(v)
    s.box((p+q)/2,(L+th*.35,th,th),mat,rot=(0,math.degrees(-math.asin(v[2]/L)),math.degrees(math.atan2(v[1],v[0]))),**kw)
def hexa(s,c,r,mat,side=False,th=.8,**kw):
    """Шестигранник из трёх повёрнутых брусков."""
    for i in range(3): s.box(c,(th,r,r*1.732) if side else (r,r*1.732,th),mat,rot=(60*i,0,0) if side else (0,0,60*i),bevel=False,**kw)
def cell(s,c,r,out,full,side=False):
    """Сота: золотая рамка, внутри ихор либо белая крышка."""
    n=np.array((out,0,0) if side else (0,0,out),float); c=np.array(c,float)
    hexa(s,c,r,gold,side); hexa(s,c+n*.35,r*.74,lava if full else plate,side,glow=.65 if full else 0)
    if full: s.box(c+n*.85+np.array((0,.35*r,0)),(.6,.6,.6),flat((255,250,225)),glow=1,bevel=False)

def hive(fly=False):
    s=Scene(); A=20 if fly else 8; figure(s,suit,A,0,fly); quant_limbs(s,A,fly,plate,goldD)
    s.box((0,18.8,0),(8.8,9.6,5.0),ink)
    for i,(x,y) in enumerate(((0,21.6),(-3.0,19.9),(3.0,19.9),(0,18.1),(-3.0,16.4),(3.0,16.4),(0,14.6))):
        cell(s,(x,y,-2.9),1.72,-1,i in(0,3,4,5)); cell(s,(x,y,2.9),1.72,1,i in(1,2,3,6))
    s.box((0,12.3,0),(9.4,1.6,5.8),gold); s.box((0,24.0,0),(7.2,1.4,6.2),clothD); s.box((0,24.5,-.2),(8.6,1.0,7.0),cloth)
    # голова: соты-глаза и усики
    s.box((0,28,0),(8.8,8.8,8.8),plate); s.box((0,25.0,-4.6),(3.4,2.2,.9),ink); s.box((0,31.2,-4.6),(2.0,2.6,.8),gold)
    for k in(-1,1):
        for x,y in((2.4,29.6),(3.6,27.6),(2.0,27.0)): cell(s,(k*x,y,-4.7),1.2,-1,True)
        cell(s,(k*4.6,28.6,-1.4),1.5,k,True,True)
        beam(s,(k*1.6,32.2,-3),(k*3.2,36.4,-4.6),.7,goldD,bevel=False); beam(s,(k*3.2,36.4,-4.6),(k*5.6,37.4,-7.4),.6,gold,bevel=False); s.box((k*5.9,37.5,-7.8),(1.3,1.3,1.3),flat(HOT),rot=(30,40,0),glow=1,bevel=False)
        # наплечники из сот лесенкой
        for i,(x,y) in enumerate(((7.4,24.8),(8.6,22.2),(9.1,19.4))): cell(s,(k*x,y,0),2.5-.35*i,k,i!=1,True)
        s.box((k*6.6,25.2,0),(4.2,1.4,5.6),plate,rot=(0,0,-14*k))
        for y in(9.4,4.4): p,a=on_leg(k,2.1,y,-2.9,fly); cell(s,p,1.35,-1,y>6)
    # полосатое брюшко за спиной
    for i in range(6):
        t=i/5; w=5.0-2.6*abs(t-.32)*1.3; s.box((0,14.4-2.0*i*(.95 if not fly else .75),4.6+1.0*math.sin(t*2.4)+(1.3*i if fly else .35*i)),(w,2.1,w*.82),ink if i%2 else lava,glow=0 if i%2 else .3,rot=(-12 if not fly else -38,0,0),seed=i)
    s.box((0,2.6 if not fly else 5.6,7.0 if not fly else 13.0),(.7,2.4,.7),gold,rot=(-16 if not fly else -50,0,0))
    # крылья насекомого: сложены вдоль спины или раскрыты
    for k in(-1,1):
        for w,(a0,L,h) in enumerate((((26,17,5.2),(-14,13,4.4)) if fly else ((-68,15,4.4),(-80,12,3.6)))):
            a=math.radians(a0); c=np.array((k*(1.6+math.cos(a)*L/2),21.4-1.6*w+math.sin(a)*L/2,4.4+.7*w+(0 if fly else 2.2)))
            s.box(c,(L,h,.3),flat((255,214,120)),rot=(0,0,k*a0),alpha=.34,glow=.25,bevel=False)
            u=np.array((k*math.cos(a),math.sin(a),0)); v=np.array((-k*math.sin(a),math.cos(a),0))
            for q in(-.5,.5): beam(s,c-u*L/2+v*h*q,c+u*L/2+v*h*q,.4,gold,bevel=False)
            for t in(-.25,.1,.4): beam(s,c+u*L*t-v*h/2,c+u*L*(t+.12)+v*h/2,.3,goldD,bevel=False)
    # рой
    for i in range(8):
        a=2*math.pi*i/8+.3; r=12.4 if fly else 11.4; c=np.array((r*math.cos(a),19+6.5*math.sin(a*2+1),r*.8*math.sin(a)))
        s.box(c,(1.2,1.2,2.0),lava,rot=(0,math.degrees(-a),0),glow=.45,bevel=False); s.box(c,(1.3,1.3,.6),ink,rot=(0,math.degrees(-a),0),bevel=False); s.box(c+np.array((0,1.0,0)),(2.8,.2,1.0),flat((255,240,200)),rot=(0,math.degrees(-a),18),alpha=.45,bevel=False)
    return s

def serpent(fly=False):
    s=Scene(); A=14 if fly else 7; figure(s,suit,A,0,fly); quant_limbs(s,A,fly,plate,goldD)
    s.box((0,20.4,0),(8.9,6.4,5.2),plate,marks={"b":stream(8.8,6,8)}); s.box((0,14.6,0),(8.6,4.2,4.8),grey); s.box((0,12.2,0),(9.2,1.4,5.6),gold)
    # чешуя на груди и плечах
    for r in range(4):
        for i in range(4-r%2): s.box(((i-(3-r%2)/2)*2.0,22.4-1.45*r,-2.9-.12*r),(1.8,1.9,.6),gold if (i+r)%2 else goldD,rot=(-10,0,0),seed=i+r)
    for k in(-1,1):
        for r in range(3): s.box((k*(6.8+.75*r),24.9-1.9*r,0),(4.4-.5*r,1.2,6.2-.4*r),gold if r%2 else plate,rot=(0,0,-(16+9*r)*k),seed=r)
    # шлем со щелью и гребнем
    s.box((0,28,0),(8.9,8.9,8.9),plate,marks={"b":stream(8.8,8,5)+stream(8.8,8,12,2)}); s.box((0,27.6,-4.7),(1.4,6.4,.7),ink); s.box((0,29.2,-4.9),(5.8,1.3,.6),ink); s.box((0,29.2,-5.1),(5.0,.6,.4),flat(HOT),glow=1,bevel=False)
    for i in range(4): s.box((0,33.2-.3*i,-3+2.4*i),(1.0,2.2-.3*i,1.8),gold,rot=(-18,0,0))
    # змей
    P=[]
    if fly:
        n=58
        for i in range(n): a=math.radians(100+346*i/(n-1)); P.append((12.4*math.cos(a),20+12.4*math.sin(a),6.6+.9*math.sin(2*a)))
    else:
        for i in range(34): t=i/33; a=math.radians(210+800*t); r=5.4+1.0*t; P.append((r*math.cos(a),1.4+9.6*t,r*.92*math.sin(a)))
        ctrl=[P[-1],(5.8,12.6,4.4),(1.0,15.5,6.0),(-4.6,20.0,6.4),(-6.6,26.4,5.6),(-6.6,32.4,3.2),(-5.6,36.4,-.6),(-4.2,37.0,-4.0)]
        for a,b in zip(ctrl,ctrl[1:]):
            m=max(2,round(math.dist(a,b)/1.35)); P+= [tuple(np.array(a)+(np.array(b)-np.array(a))*j/m) for j in range(1,m+1)]
    N=len(P)
    for i,(p,q) in enumerate(zip(P,P[1:])):
        t=i/N; th=1.0+1.9*min(1,t*2.2)*(1 if t<.9 else .9)
        beam(s,p,q,th,(gold,goldD,gold)[i%3],seed=i)
        m=(np.array(p)+np.array(q))/2
        if i%2==0: v=np.array(q)-np.array(p); v/=np.linalg.norm(v); s.box(m+np.array((m[0],0,m[2]-(6.6 if fly else 0)))*.0+np.array((0,th*.55,0)),(.8,.9,.8),flat(HOT),rot=(45,45,0),glow=.95,bevel=False)
    # голова змея смотрит вперёд
    h=np.array(P[-1]); d=np.array((.25,-.12,-1.)) if not fly else np.array((-.95,.28,-.1)); d/=np.linalg.norm(d)
    ry,rx=(8,10) if not fly else (0,0); rz=0 if not fly else -16
    H=lambda x,y,z: h+(np.array((x,y,z)) if not fly else np.array((z,y,-x))); D=lambda w,hh,dd: (w,hh,dd) if not fly else (dd,hh,w)
    s.box(H(0,.4,-2.2),D(4.8,2.4,5.4),gold,rot=(rx,ry,rz)); s.box(H(0,-1.5,-1.8),D(4.0,1.0,4.4),goldD,rot=(rx+10,ry,rz+(14 if fly else 0))); s.box(H(0,-.6,-2.2),D(3.8,.7,4.4),lava,rot=(rx,ry,rz),glow=.8,bevel=False)
    for k in(-1,1):
        s.box(H(k*1.9,1.2,-3.6),D(1.3,.9,1.3),flat(RED),rot=(rx,ry,rz),glow=.95,bevel=False); s.box(H(k*1.8,2.6,.2),D(.9,1.0,3.6),plate,rot=(rx+22,ry+14*k,rz)); s.box(H(k*1.3,-1.3,-4.6),D(.5,1.5,.5),plate,bevel=False)
        if not fly: s.box(H(k*3.4,-1.2,1.4),(3.0,5.6,.8),goldD,rot=(10,-24*k,-10*k),marks={"f":[(x,y,ICH if y%3 else HOT,.7) for x in(2,3) for y in range(2,9)]})
    return s

def tree(fly=False):
    s=Scene(); A=18 if fly else 6; figure(s,suit,A,0,fly); quant_limbs(s,A,fly,plate,plate)
    rs=random.Random(12)
    # грудная клетка открыта, внутри бьётся сердце
    s.box((0,19.4,.9),(8.6,8.6,3.4),ink); s.box((0,23.6,0),(9.6,1.8,6.0),plate); s.box((0,13.6,0),(9.0,2.6,5.4),plate); s.box((0,12.2,0),(9.4,1.2,5.8),gold)
    s.box((.4,19.6,-2.1),(3.4,3.6,2.4),lava,rot=(0,0,40),glow=.75,bevel=False); s.box((.4,19.8,-3.0),(1.9,2.0,1.2),flat((255,90,40)),rot=(0,0,40),glow=.9,bevel=False)
    s.box((0,18.9,-3.7),(.9,8.0,.7),gold)
    for k in(-1,1):
        for y in(22.0,20.0,18.0,16.0): beam(s,(k*.4,y-.5,-3.7),(k*3.4,y+.3,-3.3),.75,gold,bevel=False); beam(s,(k*3.4,y+.3,-3.3),(k*4.7,y+.7,-.6),.75,gold,bevel=False)
    # белая маска плачет золотом
    s.box((0,28,0),(8.8,8.8,8.8),plate); s.box((0,27.7,-4.7),(7.0,8.0,.9),plate,seed=4)
    for k in(-1,1):
        s.box((k*1.8,28.8,-5.2),(1.9,.9,.4),flat((40,22,10)),rot=(0,0,-8*k),bevel=False)
        s.box((k*1.9,26.4,-5.3),(.6,4.0,.35),lava,glow=.9,bevel=False); s.box((k*1.9,24.2,-5.4),(.9,.9,.5),flat(HOT),glow=1,bevel=False)
    # рост: ветви, листья - капли света
    def grow(p,d,L,th,depth,spread,leaf=True):
        d=np.array(d,float); d/=np.linalg.norm(d); q=np.array(p,float)+d*L; beam(s,p,q,th,gold if depth%2 else goldD,bevel=False,seed=depth)
        if depth==0:
            if leaf:
                for _ in range(3): s.box(q+np.array([rs.uniform(-1.0,1.0) for _ in range(3)]),(1.15,)*3,flat(HOT if rs.random()<.5 else ICH),rot=(rs.randrange(90),rs.randrange(90),0),glow=.95,bevel=False)
            return
        for j in range(2):
            e=d+np.array((rs.uniform(-1,1)*spread[0],rs.uniform(-.35,1)*spread[1],rs.uniform(-1,1)*spread[2])); grow(q,e,L*rs.uniform(.70,.86),th*.74,depth-1,spread,leaf)
    # ствол вдоль хребта
    for a,b in(((0,12,3.4),(.5,16,4.2)),((.5,16,4.2),(-.3,20.5,4.4)),((-.3,20.5,4.4),(0,25,5.0)),((0,25,5.0),(0,30,5.3))): beam(s,a,b,2.4,goldD,seed=int(a[1])); 
    for y in(14,17.5,21,24): s.box((.2,y,5.5),(.8,1.6,.5),lava,glow=.8,bevel=False)
    if fly:
        for k in(-1,1):
            for (y0,ang,L) in((23,58,15.5),(21.5,30,15.0),(19.5,3,12.5),(17.5,-26,9.5)):       # крыло: четыре ветви веером, на каждой побеги с листьями
                p=np.array((k*1.0,y0,5.2)); a=math.radians(ang)
                for j in range(4):
                    a2=a+math.radians((-9,7,-6,8)[j]); q=p+np.array((k*math.cos(a2),math.sin(a2),.12))*L/4; beam(s,p,q,1.5-.28*j,gold if j%2 else goldD,bevel=False,seed=j)
                    if j: b=a2+math.radians(48 if j%2 else -44); e=q+np.array((k*math.cos(b),math.sin(b),.1))*(3.4-.5*j); beam(s,q,e,.55,gold,bevel=False); s.box(e,(1.35,)*3,flat(HOT if j%2 else ICH),rot=(35,20*j,45),glow=.9,bevel=False)
                    p=q
                for _ in range(3): s.box(p+np.array([rs.uniform(-.9,.9) for _ in range(3)]),(1.3,)*3,flat(HOT if rs.random()<.5 else ICH),rot=(rs.randrange(90),rs.randrange(90),0),glow=.95,bevel=False)
            grow((k*1.0,32,2),(k*.45,1,.1),3.2,1.2,2,(.5,.4,.4))
        for _ in range(16): s.box((rs.uniform(-13,13),rs.uniform(-1,13),rs.uniform(2,9)),(.8,)*3,flat(HOT if rs.random()<.5 else ICH),rot=(rs.randrange(90),rs.randrange(90),0),glow=.9,bevel=False)
    else:
        grow((0,30,5.2),(0,1,-.15),3.6,1.8,3,(.75,.35,.6))
        for k in(-1,1): grow((k*2.6,32,2),(k*.55,1,-.1),3.2,1.3,3,(.55,.35,.55)); grow((k*6.8,24.6,1),(k*.8,.7,.1),2.8,1.2,2,(.6,.4,.5))
    # корни по рукам и ногам
    for k in(-1,1):
        pts=[on_arm(k,A,6+rs.uniform(-1.6,1.6),y,-2.9) for y in(24,21.4,18.8,16.2,13.6,11.2)]
        for a,b in zip(pts,pts[1:]): beam(s,a,b,.8,gold,bevel=False)
        c=on_arm(k,A,7.2,22.8,0); s.box(c,(3.4,3.4,5.8),plate,rot=(0,0,(A-10)*k))
        for z in(-2.8,2.8):
            pts=[on_leg(k,2.1+rs.uniform(-1.5,1.7),y,z,fly)[0] for y in(12,9.6,7.2,4.8,2.6)]
            for a,b in zip(pts,pts[1:]): beam(s,a,b,.85,gold if z<0 else goldD,bevel=False)
        for x,z in((.6,-4.2),(2.2,-4.8),(3.9,-4.2),(4.8,-1),(4.6,2.6)): beam(s,on_leg(k,2.2,2.6,-1.6,fly)[0],on_leg(k,x,.5,z,fly)[0],.8,gold,bevel=False)
    return s

# ---- 7: механический змей; синее и зелёное взяты с квантовой брони IC2
Q=np.asarray(source(IC+"armor/quantum_1.png")).astype(float)
QG=(60,255,70); QB=(60,120,255); QBD=(24,44,150)
def skin(x,y,w,h,mirror=False):
    """Лицо квантовой брони один к одному; лампы и визор светятся."""
    m=[]
    for j in range(h*S):
        for i in range(w*S):
            r,g,b=Q[y+j//S,x+((w-1-i//S) if mirror else i//S)]
            if g>r+60 and g>b+60: m.append((i,j,QG,.85))
            elif b>r+60: m.append((i,j,QB if (i+j)%5 else (150,200,255),.7))
            else: m.append((i,j,(min(255,r*1.02),g*.99,b*.95),0))
    return m
def vein(h,x,col,seed=0): return [(x,y,col if (y+seed)%6 else (225,240,255),.95) for y in range(1,round(h*S)-1)]
def body_path(fly):
    P=[]
    if fly:
        n=70
        for i in range(n): a=math.radians(112+330*i/(n-1)); P.append((12.6*math.cos(a),20+12.6*math.sin(a),6.8))
        return P
    for i in range(40): t=i/39; a=math.radians(200+810*t); r=5.7+1.0*t; P.append((r*math.cos(a),1.8+9.6*t,r*.94*math.sin(a)))
    c=[P[-1],(5.4,13.4,5.0),(1.2,16.4,6.4),(-3.8,20.6,6.8),(-6.6,26.2,6.2),(-7.2,32.0,3.8),(-6.4,36.4,.2),(-5.2,37.4,-3.2)]
    for p,q in zip(c,c[1:]):
        m=max(2,round(math.dist(p,q)/1.2)); P+=[tuple(np.array(p)+(np.array(q)-np.array(p))*j/m) for j in range(1,m+1)]
    return P
def even(P,step):
    """Та же линия, но с равными шагами."""
    P=[np.array(p,float) for p in P]; out=[P[0]]; left=step
    for p,q in zip(P,P[1:]):
        L=np.linalg.norm(q-p); at=0
        while L-at>=left: at+=left; out.append(p+(q-p)*at/L); left=step
        left-=L-at
    return out
def mech_snake(s,fly):
    P=even(body_path(fly),.82); N=len(P)
    for i,(p,q) in enumerate(zip(P,P[1:])):
        t=i/N; th=1.3+1.7*min(1,t*2.6); v=(q-p)/np.linalg.norm(q-p); k=i%4; n=i//4
        beam(s,p,q,th*.6,lava,glow=.7,bevel=False)                                     # ихор внутри
        if k in(0,1): beam(s,p,q,th,plate if n%2==0 else grey,seed=n)                  # позвонок из плиты кванта
        elif k==2: beam(s,p,p+v*.45,th*1.14,gold if n%2==0 else goldD,bevel=False,seed=n)
        if k==1:
            m=p; r=np.array((m[0],0,m[2])) if not fly else np.array((m[0],m[1]-20,0)); r=r/max(.01,np.linalg.norm(r))
            if not fly and t>.60: r=np.array((0,.25,.97))
            w=np.cross(v,r); w/=np.linalg.norm(w)
            beam(s,m-v*.62+r*th*.5,m+v*.62+r*th*.5,.42,flat(QB),glow=.95,bevel=False)     # синяя жилка по хребту
            for e in(-1,1): beam(s,m-v*.55+w*e*th*.5,m+v*.55+w*e*th*.5,.36,flat(QG if n%2 else QB),glow=.9,bevel=False)
            if n%2==0: s.box(m+r*(th*.5+.35),(.8,.8,.8),flat(QG),rot=(45,45,0),glow=1,bevel=False)
    # хвост - штекер
    t0,t1=np.array(P[0]),np.array(P[1]); d=(t0-t1)/np.linalg.norm(t0-t1); beam(s,t0,t0+d*1.4,1.9,plate); beam(s,t0+d*1.4,t0+d*1.9,1.5,ink)
    u=np.cross(d,(0,1,0) if abs(d[1])<.9 else (1,0,0)); u/=np.linalg.norm(u)
    for k in(-.42,.42): beam(s,t0+d*1.9+u*k,t0+d*3.5+u*k,.42,gold,bevel=False)
    # голова: клин из плит кванта, визор, челюсть на поршнях
    h=np.array(P[-1]); v=np.array(P[-1])-np.array(P[-2]); v/=np.linalg.norm(v)
    if fly: F=np.array((v[0],v[1],0)); F/=np.linalg.norm(F); U=np.array((-F[1],F[0],0))*(1 if True else -1); ang=math.degrees(math.atan2(F[1],F[0]))
    def B(x,y,z,w,hh,dd,mat,tilt=0,**kw):
        """x вбок, y вверх, z вперёд."""
        if fly: s.box(h+F*z-U*y+np.array((0,0,1.))*x,(dd,hh,w),mat,rot=(0,0,ang-tilt),**kw)
        else: s.box(h+np.array((x,y-.12*z,-z)),(w,hh,dd),mat,rot=(-7+tilt,0,0),**kw)
    side=("f","b") if fly else ("l","r")
    B(0,.2,1.0,4.4,3.6,3.2,grey); B(0,1.3,3.0,5.2,2.2,6.2,plate); B(0,2.6,2.2,3.2,.9,4.4,gold); B(0,1.4,6.4,3.6,1.6,1.6,plate,tilt=8)
    B(0,.0,3.4,3.8,1.0,5.0,lava,glow=.85,bevel=False); B(0,-1.6,2.8,4.4,1.1,5.4,grey,tilt=13); B(0,-2.3,2.6,3.0,.6,4.2,gold,tilt=13)
    for k in(-1,1):
        B(k*2.65,1.5,3.6,.5,1.0,3.6,flat(QB),glow=.9,bevel=False); B(k*2.7,2.2,3.6,.6,.5,4.2,ink,bevel=False); B(k*1.1,1.6,7.25,1.0,.6,.3,flat(QG),glow=1,bevel=False)
        B(k*2.5,-.5,.9,.7,2.6,.7,gold,tilt=-20,bevel=False); B(k*1.35,-.4,6.0,.55,1.5,.55,gold,bevel=False); B(k*1.35,-1.2,6.0,.35,.8,.35,flat(HOT),glow=.9,bevel=False)
        for i in range(3):                                                             # капюшон: рёбра-радиаторы с жилками
            w=3.4-.5*i; f=[(x,y,QB if y%4<2 else QG,.8) for x in(1,round(w*S)-2) for y in range(2,7)]
            if fly: B(k*(2.4+w/2),.6-.2*i,-.6-1.5*i,w,4.2-.8*i,.6,plate if i%2==0 else grey)
            else: s.box(h+np.array((k*(2.2+w/2),-.4-1.1*i,.9+.9*i)),(w,4.6-.7*i,.6),plate if i%2==0 else grey,rot=(12,-20*k,-12*k),marks={"f":f,"b":f})
        B(k*1.5,3.7,.2,.5,1.0,3.6,plate,tilt=24)
def mech(fly=False):
    s=Scene(); A=15 if fly else 7; figure(s,suit,A,0,fly)
    # корпус: настоящая квантовая броня, поверх плиты
    s.box((0,18,0),(9.0,12.4,5.0),plate,marks={"f":[(x+1,y,c,g) for x,y,c,g in skin(20,20,8,12)],"b":[(x+1,y,c,g) for x,y,c,g in skin(32,20,8,12)]},bevel=False)
    s.box((0,20.6,-2.9),(3.2,3.2,.8),gold,rot=(0,0,45)); s.box((0,20.6,-3.3),(2.0,2.0,.7),flat(QG),glow=.9,rot=(0,0,45),bevel=False)
    for k in(-1,1):
        s.box((k*2.9,21.4,-2.8),(2.9,3.4,.8),plate,rot=(0,0,-7*k),marks={"f":vein(3.4,1 if k<0 else 4,QB)}); s.box((k*2.6,17.0,-2.75),(2.7,3.2,.7),grey,rot=(0,0,6*k),marks={"f":vein(3.2,2,ICH,k)})
        s.box((k*4.0,14.4,-2.4),(1.0,3.6,1.0),gold,bevel=False)
        # плечи: три плиты, между ними синяя щель
        for i,(x,y,w,m) in enumerate(((6.6,25.1,4.8,plate),(7.6,23.1,4.4,grey),(8.2,21.2,3.8,plate))): s.box((k*x,y,0),(w,1.5,6.3-.3*i),m,rot=(0,0,-(12+7*i)*k),marks={"f":[(q,1,QG,.95) for q in(3,4)] if i==0 else [],"b":[(q,1,QG,.95) for q in(3,4)] if i==0 else []},seed=i)
        s.box((k*7.2,24.1,0),(4.0,.55,5.6),flat(QB),rot=(0,0,-15*k),glow=.85,bevel=False)
        # руки и ноги: русло ихора и синяя жилка рядом
        for y,h in((18.6,3.0),(14.6,4.8)):
            m=vein(h,3,ICH,k)+vein(h,6,QB,2); s.box(on_arm(k,A,6.2,y,0),(4.8,h,5.0),plate if y<16 else grey,rot=(0,0,A*k),marks={q:m for q in "fblr"},seed=k)
        s.box(on_arm(k,A,6.2,12.0,0),(5.2,1.0,5.5),gold,rot=(0,0,A*k)); s.box(on_arm(k,A,6.2,16.6,-2.7),(2.0,1.2,.5),flat(QG),rot=(0,0,A*k),glow=.9,bevel=False)
        for y,h in((9.0,4.6),(3.6,3.6)):
            p,a=on_leg(k,2.15,y,-.1,fly); m=vein(h,2 if k<0 else 6,ICH,k)+vein(h,5 if k<0 else 3,QB,1); s.box(p,(4.4,h,5.0),plate,rot=(a,0,0),marks={q:m for q in "fblr"},seed=k+3)
        p,a=on_leg(k,2.15,6.3,-2.7,fly); s.box(p,(3.4,2.4,1.0),grey,rot=(a,0,0)); p,a=on_leg(k,2.15,6.3,-3.2,fly); s.box(p,(1.4,1.0,.5),flat(QG),rot=(a,0,0),glow=.9,bevel=False)
        p,a=on_leg(k,2.15,1.0,-.7,fly); s.box(p,(4.8,2.1,6.4),plate,rot=(a,0,0),marks={q:[(x,2,QB if x%5 else (225,240,255),.9) for x in range(1,12)] for q in "lr"}); p,a=on_leg(k,2.15,2.0,-.7,fly); s.box(p,(5.0,.6,6.6),gold,rot=(a,0,0),bevel=False)
    s.box((0,12.3,0),(9.6,1.5,5.8),gold); s.box((0,12.3,-3.0),(2.4,2.0,.8),plate); s.box((0,12.3,-3.45),(1.2,1.0,.4),flat(QB),glow=.95,bevel=False)
    # разъём на пояснице, откуда растёт змей
    if not fly: s.box((3.4,13.6,3.4),(4.6,3.8,2.2),grey); s.box((3.4,13.6,4.5),(3.2,2.6,.8),gold)
    for y in(22.5,20.3,18.1): s.box((0,y,3.0),(3.0,1.4,1.2),grey,marks={"b":[(2,1,QG,.95),(3,1,QG,.95)]})
    # шлем: лицо квантовой брони с синим визором
    s.box((0,28,0),(8.8,8.8,8.8),plate,marks={"f":[(x+1,y+1,c,g) for x,y,c,g in skin(8,8,8,8)],"l":[(x+1,y+1,c,g) for x,y,c,g in skin(0,8,8,8)],"r":[(x+1,y+1,c,g) for x,y,c,g in skin(16,8,8,8)],"b":[(x+1,y+1,c,g) for x,y,c,g in skin(24,8,8,8)]},bevel=False)
    s.box((0,28.3,-4.7),(7.0,1.9,.9),flat(QBD),bevel=False); s.box((0,28.3,-5.05),(6.2,1.0,.5),flat(QB),glow=.95,bevel=False)
    s.box((0,30.6,-4.7),(8.0,1.8,1.0),plate); s.box((0,25.4,-4.7),(3.6,2.6,1.1),grey); s.box((0,32.8,-.6),(2.0,1.4,7.6),gold); s.box((0,31.4,-5.0),(1.3,1.3,.7),flat(QG),rot=(0,0,45),glow=.95,bevel=False)
    for k in(-1,1): s.box((k*4.8,28.2,.4),(1.0,4.4,4.0),grey); s.box((k*5.4,28.2,.4),(.6,2.0,2.0),flat(ICH),glow=.8,bevel=False)
    mech_snake(s,fly)
    if fly:                                                                            # ток бежит по кольцу
        rs=random.Random(3)
        for i in range(10): a=2*math.pi*i/10+.2; s.box((14.9*math.cos(a),20+14.9*math.sin(a),6.8),(1.0,1.0,1.0),flat((HOT,QG,QB)[i%3]),rot=(45,0,45),glow=1,bevel=False)
    return s
def sheet4(out,title,sub):
    W,H=430,640; im=Image.new("RGB",(W*4,H+92),(22,21,27)); d=ImageDraw.Draw(im); f=lambda n,b=0: ImageFont.truetype("C:/Windows/Fonts/"+("arialbd.ttf" if b else "arial.ttf"),n)
    a,b=mech(),mech(True)
    for i,(s,yaw,t,sc,cy) in enumerate(((a,28,"стоя",10.8,20),(a,208,"со спины",10.8,20),(b,-24,"в полёте: цепь замкнута",10.8,20),(a,28,"голова вблизи",24,33))):
        k=s.render(yaw,W if i<3 else W*2,H,sc,9,cy); im.paste(k if i<3 else k.crop((W//2-150,0,W//2-150+W,H)),(W*i,92)); d.text((W*i+16,H+92-34),t,font=f(18),fill=(215,205,190))
    d.text((16,12),title,font=f(30,1),fill=(255,238,205)); d.text((16,54),sub,font=f(18),fill=(186,174,156)); im.save(out)

def sheet(make,title,sub,out,cy=18.5,scale=11.6):
    W,H=430,640; im=Image.new("RGB",(W*3,H+92),(22,21,27)); d=ImageDraw.Draw(im); f=lambda n,b=0: ImageFont.truetype("C:/Windows/Fonts/"+("arialbd.ttf" if b else "arial.ttf"),n)
    stand,fly=make(),make(True)
    for i,(s,yaw,t) in enumerate(((stand,28,"стоя"),(stand,208,"со спины"),(fly,-24,"в полёте"))):
        im.paste(s.render(yaw,W,H,scale,9,cy),(W*i,92)); d.text((W*i+16,H+92-34),t,font=f(18),fill=(215,205,190))
    d.text((16,12),title,font=f(30,1),fill=(255,238,205)); d.text((16,54),sub,font=f(18),fill=(186,174,156)); im.save(out)
if __name__=="__main__":
    w=sys.argv[1]; O=HERE+"/out/ichor"
    if w=="1": sheet(ophanim,"1. Офаним","Вокруг кванта вращаются золотые кольца с глазами. В полёте раскрываются шесть крыльев",O+"1.png",cy=20.5,scale=9.6)
    if w=="2": sheet(kintsugi,"2. Золотой шов","Квант разбит вдребезги и склеен ихором. Ихор стекает плащом, а в полёте бьёт двумя струями",O+"2.png",scale=11.8)
    if w=="3": sheet(vessel,"3. Сосуд","Живой ихор плещется за стеклом. Роба, шаровары и шапка с короной-антенной",O+"3.png",cy=20.0,scale=11.8)
    if w=="4": sheet(hive,"4. Улей","Ихор как мёд: соты, рой дронов вокруг, крылья и полосатое брюшко",O+"4.png",scale=11.2)
    if w=="5": sheet(serpent,"5. Змей","Золотой змей обвивает броню и смотрит через плечо. В полёте кусает хвост и становится кольцом",O+"5.png",cy=19.5,scale=10.8)
    if w=="6": sheet(tree,"6. Древо","Сквозь квант проросло золотое древо, в груди бьётся сердце. В полёте ветви раскрываются крыльями",O+"6.png",cy=20.5,scale=10.0)
    if w=="7": sheet4(O+"7.png","5б. Механический змей","Позвонки из плит кванта, внутри бежит ихор, по бокам синие и зелёные жилки. Хвост - штекер: в полёте змей замыкает сам себя")
