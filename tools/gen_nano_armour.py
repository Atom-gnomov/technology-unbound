"""Нано-Таум: самурайский доспех из таумия поверх нано-костюма IC2.

Облик выбран владельцем: пластины Боевого таумиевого доспеха, под ними виден
нано-костюм, многоглазый ПНВ, зелёные руны, ножны для нано-сабли, флаг и ранец.
Свет только зелёный. Движение — в ModelNanoThaumArmor, здесь форма.

Запуск: python tools/gen_nano_armour.py — сетка, атласы, иконки и эскизный лист.
Атласы сделаны из текстур модов, в репозиторий не идут (.gitignore).
"""
import math,os,sys
import numpy as np
ARGS,sys.argv=sys.argv,[sys.argv[0]]
import gen_quantum_armour as Q
sys.argv=ARGS
R,V=Q.R,Q.V; HEAD,CHEST,LEGS,FEET=range(4); P_HEAD,P_BODY=0,1; arm,leg=Q.arm,Q.leg
flat=V.flat; TB="thaumcraft/textures/blocks/"; IB="ic2/textures/"
GR=(66,240,84); GH=(208,255,196)
def crisp(t,k): return np.clip(t.mean((0,1))+(t-t.mean((0,1)))*k,0,255)
T=crisp(R.tile(TB+"thaumiumblock.png",mul=(1.08,.98,1.20)),1.25)      # плита
TL=crisp(R.tile(TB+"thaumiumblock.png",mul=(1.55,1.45,1.62),add=6),1.3)  # кант и гребни
TD=crisp(R.tile(TB+"thaumiumblock.png",mul=(.62,.56,.70)),1.3)         # нижний слой
ST=crisp(R.tile(TB+"metalbase.png",mul=(.80,.82,.92)),1.4)            # сталь креплений
K=crisp(R.tile(IB+"blocks/iridium_storage_box.png",mul=(.19,.19,.22),add=4),1.5)   # карбон
BR=R.tile(IB+"blocks/bronze_tank_cap.png",mul=(.95,1.05,1.0),sat=.8)
N=flat((27,28,34)); G=flat(GR); BL=flat((9,10,12))
N1,N2=[np.asarray(R.source(IB+"armor/nano_%d.png"%i)).astype(float) for i in(1,2)]

def skin(src,x,y,w,h,lamp=.6):
    """Родные пиксели нано-костюма; жилы тлеют, чтобы не спорить с лампами."""
    m=[]
    for v in range(h*2):
        for u in range(w*2):
            c=src[y+v//2,x+u//2]
            if c[1]>c[0]+40 and c[1]>c[2]+30: m.append((u,v,(44,176,58),lamp))
            else: l=min(c.mean(),58); m.append((u,v,(l*1.05+20,l*1.05+21,l*1.15+26),0))
    return m
def rune(x,y,i,g=.95): return V.rune(x,y,i,GR,g)
def bar(x,y,n,step=3,w=2,h=2,c=GR,g=.95): return [(x+i*step+a,y+b,GH if (a+b)==0 else c,g) for i in range(n) for a in range(w) for b in range(h)]
def edge(w,h,c=(142,116,190)): return [(x,h-1,c,0) for x in range(w)]
def rivets(w,h,c=(206,190,232)): return [(x,y,c,0) for x in(1,w-2) for y in(1,h-2)]
def suit(r):
    b=r.bone("suit",HEAD,P_HEAD); b.box((0,28,0),(9,9,9),N,bevel=False,marks={f:skin(N1,x,8,8,8) for f,x in zip("lrb",(0,16,24))})
    b=r.bone("suit",CHEST,P_BODY); b.box((0,18,0),(8.7,12.3,4.7),N,bevel=False,marks={f:skin(N1,x,20,w,12) for f,x,w in(("f",20,8),("b",32,8),("l",16,4),("r",28,4))})
    for k in(-1,1):
        b=r.bone("suit",CHEST,arm(k)); b.box((6*k,18,0),(4.6,12.3,4.6),N,bevel=False,marks={f:skin(N1,x,20,4,12) for f,x in zip("lfrb",(40,44,48,52))})
        b=r.bone("suit",LEGS,leg(k)); b.box((2*k,7.6,0),(4.45,9.4,4.5),N,bevel=False,marks={f:skin(N2,x,20,4,9) for f,x in zip("lfrb",(0,4,8,12))})
        b=r.bone("suit",FEET,leg(k)); b.box((2.05*k,2.9,0),(4.7,5.9,4.8),N,bevel=False,marks={f:skin(N1,x,26,4,6) for f,x in zip("lfrb",(0,4,8,12))})
        b.box((2.05*k,.9,-.6),(4.9,1.8,6.2),K,marks={"l":bar(2,2,3,3,2,1,g=.8),"r":bar(2,2,3,3,2,1,g=.8)}); b.box((2.05*k,.25,-.6),(5.1,.5,6.4),ST,bevel=False)
def lens(b,x,y,z,w,h,rot=(0,0,0)):
    b.box((x,y,z),(w+.9,h+.9,.9),ST,rot=rot); b.box((x,y,z-.35),(w,h,.5),G,glow=.95,bevel=False,rot=rot,marks={"f":[(1,1,GH,1),(2,1,GH,1)]})
def coil(b,x,y,z,k):
    """Катушка Ботинок Путешественника на пятке."""
    b.box((x,y,z),(1.6,3.4,1.6),BR,bevel=False)
    for i in(-1,0,1): b.box((x,y+i*1.1,z),(2.2,.55,2.2),ST if i else TL,bevel=False)


def lace(w,h,step=3):
    """Шнуровка пластин: световоды вместо шёлка."""
    return [(x,y,(36,112,52),.32) for x in range(1,w-1,step) for y in(0,1)]
def tube(b,x,y,w,l,yaw=0,z=0):
    """Труба ПНВ: корпус, обод, линза."""
    a=math.radians(yaw); fx,fz=-math.sin(a),-math.cos(a); at=lambda d: (x+fx*d,y,z+fz*d); r=(0,yaw,0)
    b.box(at(l/2),(w,w,l),K,rot=r); b.box(at(l),(w+.6,w+.6,.7),ST,rot=r); b.box(at(l+.25),(w-.2,w-.2,.5),G,rot=r,glow=.95,bevel=False,marks={"f":[(1,1,GH,1)]+([(2,1,GH,1)] if w>1.4 else [])})

REST_Y,REST_Z,LIFT=22.9,7.1,18.6     # где лежит свёрнутый флаг и на сколько поднимается
FW,FH,ROWS=7.0,1.5,9     # полотнище: ширина, высота полосы, число полос
def emblem():
    """Герб на флаге: молния в разорванном кольце, под ней три руны."""
    W,H=round(FW*2),round(FH*2)*ROWS; m={}
    for y in range(H):
        for x in range(W):
            if x in(0,W-1) or y>=H-1: m[(x,y)]=((150,122,206),0)
    for y in range(15):
        for x in range(W):
            d=math.hypot(x-6.5,y-8); a=math.degrees(math.atan2(y-8,x-6.5))%90
            if 4.6<=d<5.7 and 12<a<78: m[(x,y)]=(GR,.95)
    for y,x0,x1 in((4,7,8),(5,6,8),(6,6,7),(7,5,7),(8,5,9),(9,7,8),(10,6,8),(11,6,7),(12,6,6)):
        for x in range(x0,x1+1): m[(x,y)]=(GH if x==x0 else GR,.95)
    for i in range(3):
        for x,y,c,g in rune(1+4*i+(i>0)*0,18+(i==1),i+1,.9): m[(x,y)]=(c,g)
    return m

def nano():
    r=Q.Rig(); suit(r); s=r.bone; CL=V.weave((58,38,88),7,7)
    # ---- шлем: купол с рёбрами, козырёк, трёхслойный назатыльник, рога
    b=s("kabuto",HEAD,P_HEAD); b.box((0,31.5,.2),(10,2.8,10),T,marks={q:edge(20,6) for q in "flrb"}); b.box((0,33.1,.3),(8.0,1.2,8.2),T); b.box((0,33.9,.3),(5.2,.8,5.4),TD)
    for x in(-2.9,0,2.9): b.box((x,33.4 if x else 34.1,.3),(.6,1.6 if x else .9,8.6),TL,bevel=False)
    b.box((0,30.6,-5.7),(9.4,.7,2.0),TL,rot=(-14,0,0))
    for i in range(3):
        w,mat=(10.0+.9*i),(T,TD,T)[i]; b.box((0,29.2-1.7*i,5.2+.55*i),(w,2.1,.8),mat,rot=(-(12+7*i),0,0),marks={"b":lace(round(w*2),4)+edge(round(w*2),4)},seed=i)
        for k in(-1,1): b.box((k*(5.25+.5*i),29.2-1.7*i,1.6),(.8,2.1,7.4),mat,rot=(0,0,k*(12+7*i)),marks={q:lace(15,4)+edge(15,4) for q in "lr"},seed=i+3)
    for k in(-1,1):
        b.box((k*5.7,30.2,-3.2),(.8,2.6,2.2),TL,rot=(0,k*28,k*14))        # отвороты
        b.box((k*4.8,27.6,-2.4),(.8,2.0,2.2),ST); b.box((k*5.15,27.6,-2.4),(.4,.9,.9),G,glow=.9,bevel=False)
        b.box((k*2.1,33.0,-5.6),(3.0,1.5,.9),TL,rot=(0,0,k*24)); b.box((k*4.0,34.7,-5.6),(2.6,1.2,.8),TL,rot=(0,0,k*52)); b.box((k*4.9,36.8,-5.6),(2.4,.9,.7),TL,rot=(0,0,k*80))
    b.box((0,32.6,-5.8),(1.9,1.9,.9),ST,rot=(0,0,45)); b.box((0,32.6,-6.2),(1.1,1.1,.6),G,rot=(0,0,45),glow=.95,bevel=False)
    # ---- маска мэмпо: прорезь глаз видна, когда ПНВ поднят
    f=s("menpo",HEAD,P_HEAD); f.box((0,28.6,-4.6),(8.6,3.4,.7),BL,bevel=False,marks={"f":[(x,3,(70,72,82),0) for x in range(2,15) if x not in(8,)]})
    f.box((0,25.4,-4.9),(8.4,3.2,1.3),T); f.box((0,26.9,-5.5),(2.0,1.6,1.0),TL); f.box((0,24.9,-5.6),(3.6,1.7,.6),BL,bevel=False,marks={"f":[(x,y,(150,152,166),0) for x in(0,2,4,6) for y in(1,2)]}); f.box((0,23.6,-5.0),(5.0,.9,1.4),TD)
    for k in(-1,1): f.box((k*2.9,26.1,-5.6),(2.2,.8,.7),TL,rot=(0,0,-k*22)); f.box((k*3.1,24.4,-5.5),(1.5,1.5,1.2),ST,rot=(0,0,45)); f.box((k*3.1,24.4,-6.0),(.7,.7,.4),BL,bevel=False)
    # ---- ПНВ на петле: шесть линз; без заряда откинут на лоб
    v=s("nvg",HEAD,P_HEAD,((0,30.4,-5.5),(104,0,0)),((0,30.4,-5.5),(0,0,0))); v.box((0,-.3,-.4),(3.0,1.0,1.4),ST); v.box((0,-1.9,-.3),(6.8,2.2,1.1),K,marks={"f":[(x,0,(92,94,104),0) for x in range(1,13)]})
    for k in(-1,1): tube(v,k*1.35,-1.7,2.0,1.7,0,-.7); tube(v,k*3.5,-1.8,1.5,1.3,-k*34,-.4); tube(v,k*1.2,-3.5,1.1,.8,-k*8,-.5)
    # ---- кираса до: пластины рядами, между ними виден костюм
    b=s("do",CHEST,P_BODY); b.box((0,21.7,-2.8),(7.8,4.0,1.2),T,marks={"f":rivets(16,8)+rune(3,1,0)+rune(10,1,3)}); b.box((0,21.9,-3.5),(1.8,4.4,.8),TL); b.box((0,22.5,-3.95),(1.7,1.7,.6),ST,rot=(0,0,45)); b.box((0,22.5,-4.25),(1.0,1.0,.5),G,rot=(0,0,45),glow=.95,bevel=False)
    b.box((0,18.8,-2.95),(6.6,1.4,.9),K,marks={"f":bar(1,1,4)})
    for i in range(2): b.box((0,17.0-1.8*i,-2.7+.1*i),(7.0-.4*i,1.6,.9),(TD,T)[i],marks={"f":lace(14-i,3)+edge(14-i,3)},seed=i)
    b.box((0,24.3,-2.2),(5.6,1.2,1.3),TD); b.box((0,24.6,2.5),(6.6,1.8,.9),T)
    for k in(-1,1): b.box((k*3.2,24.6,.1),(1.6,1.1,5.6),T); b.box((k*3.2,24.0,-2.9),(1.3,1.6,.8),ST); b.box((k*4.5,20.6,0),(.6,3.2,3.6),TD,marks={q:edge(7,6) for q in "lr"}); b.box((k*4.5,16.4,0),(.6,2.2,3.6),T,marks={q:lace(7,4)+edge(7,4) for q in "lr"})
    # ---- ранец
    b=s("pack",CHEST,P_BODY); b.box((0,19.4,3.3),(3.0,8.6,1.9),K,marks={"b":[(x,y,GH if (x,y%3)==(2,1) else GR,.95) for y in range(4,15) if y%3 for x in(2,3)]}); b.box((0,24.0,3.7),(4.2,1.0,2.6),ST); b.box((0,21.6,5.6),(1.7,1.6,3.2),ST); b.box((0,15.0,5.6),(1.5,1.2,3.2),ST); b.box((0,15.4,3.6),(2.4,1.0,2.4),ST)
    for k in(-1,1):
        x=k*3.2; b.box((x,20.2,4.1),(2.9,6.2,3.0),T,marks={"b":rune(1,1,1+k)+rune(1,7,3+k),"l":edge(6,12),"r":edge(6,12)}); b.box((x,23.6,4.1),(2.1,1.0,2.2),TL); b.box((x,24.3,4.1),(1.1,.6,1.2),ST,bevel=False); b.box((x,18.0,4.1),(3.2,.8,3.3),ST); b.box((x,16.7,4.1),(2.0,1.4,2.2),K)
        n=s("jet_"+("r" if k<0 else "l"),CHEST,P_BODY,((x,16.0,4.1),(0,0,0))); n.box((0,-.5,0),(2.4,1.0,2.6),ST); n.box((0,-1.4,0),(3.0,1.0,3.2),TD); n.box((0,-1.9,0),(2.2,.3,2.4),G,glow=.95,bevel=False)
        # ---- наплечники содэ: четыре ряда на шнурах, повторяют руку наполовину
        a=s("sode_"+("r" if k<0 else "l"),CHEST,arm(k),((k*6.0,24.6,0),(0,0,0))); a.box((k*1.4,0,0),(5.2,1.3,6.4),T,rot=(0,0,-k*14),marks={"t":rivets(10,13)+rune(4,4,2+k)}); a.box((k*3.9,-.7,0),(.9,1.2,6.8),TL,rot=(0,0,-k*6))
        for i in range(4): sd="l" if k<0 else "r"; a.box((k*(3.95+.22*i),-2.1-1.65*i,0),(.8,1.9,6.6),(T,TD)[i%2],rot=(0,0,k*8),marks={sd:lace(13,4)+edge(13,4)+(rune(5,-1,1) if 0 else []),"f":edge(2,4),"b":edge(2,4)},seed=i)
        a.box((k*4.75,-3.6,0),(.4,3.4,2.4),TL,rot=(0,0,k*8),marks={sd:rune(1,1,2+k)})
        # ---- наручи котэ
        a=s("kote",CHEST,arm(k)); sd="l" if k<0 else "r"; a.box((k*6.0,14.9,-2.35),(3.6,4.2,.8),T,marks={"f":rivets(7,8)+rune(2,1,k+2)}); a.box((k*8.35,14.9,0),(.8,4.2,3.8),T,marks={sd:bar(3,2,1,3,2,4)}); a.box((k*6.0,14.9,2.35),(3.4,3.8,.7),TD); a.box((k*6.1,17.4,0),(5.2,.8,5.2),TL); a.box((k*6.1,12.5,0),(5.2,.9,5.2),ST)
    # ---- флаг: мачта из двух колен, рея с рулоном, полосы ткани (ставит модель)
    for i,w in enumerate((1.1,.8)): r.bone("mast%d"%i,CHEST,P_BODY,((0,17.9,REST_Z),(0,0,0))).box((0,0,0),(w,10,w),ST if i==0 else TL,bevel=False)
    y=r.bone("yard",CHEST,P_BODY,((0,REST_Y,REST_Z),(0,0,0))); y.box((0,0,0),(8.0,.7,.7),TL); 
    for k in(-1,1): y.box((k*4.1,0,0),(.9,1.1,1.1),ST); y.box((k*4.6,0,0),(.4,.6,.6),G,glow=.9,bevel=False)
    r.bone("roll",CHEST,P_BODY,((0,REST_Y,REST_Z),(0,0,0))).box((0,0,0),(7.1,1.6,1.6),CL,marks={q:[(x,y,(150,122,206),0) for x in(3,10) for y in range(3)] for q in "fbtu"})
    art=emblem(); h=round(FH*2)
    for i in range(ROWS): m=[(x,y-h*i,c,g) for (x,y),(c,g) in art.items() if h*i<=y<h*i+h]; r.bone("cloth%d"%i,CHEST,P_BODY).box((0,-FH/2,0),(FW,FH+.04,.3),CL,bevel=False,marks={"f":m,"b":m})
    # ---- пояс оби и юбка кусадзури: пластины висят на ремнях и идут за ногами
    b=s("obi",LEGS,P_BODY); b.box((0,12.6,0),(9.3,1.7,5.3),K); b.box((0,12.6,-2.9),(3.0,2.2,.9),TL); b.box((0,12.6,-3.35),(1.7,1.0,.5),G,glow=.9,bevel=False); b.box((0,12.6,2.9),(3.4,1.9,.7),ST)
    for k in(-1,1):
        b.box((k*3.4,12.6,-2.8),(1.4,1.9,.8),ST); sd="l" if k<0 else "r"; g=s("kusazuri_"+("r" if k<0 else "l"),LEGS,leg(k))
        for i in range(3):
            mat=(T,TD,T)[i]; y0=10.9-1.7*i; g.box((k*2.35,y0,-2.7-.22*i),(3.9,1.9,.8),mat,rot=(8,0,0),marks={"f":lace(8,4)+edge(8,4)},seed=i); g.box((k*2.35,y0,2.7+.22*i),(3.9,1.9,.8),mat,rot=(-8,0,0),marks={"b":lace(8,4)+edge(8,4)},seed=i+3); g.box((k*(4.7+.2*i),y0,0),(.8,1.9,4.4),mat,rot=(0,0,k*7),marks={sd:lace(9,4)+edge(9,4)},seed=i+6)
        g=s("knee",LEGS,leg(k)); g.box((k*2.1,5.3,-2.5),(3.4,2.4,1.1),TL); g.box((k*2.1,5.3,-3.1),(1.1,1.0,.4),G,glow=.9,bevel=False)
        # ---- поножи сунэатэ и катушки Ботинок Путешественника
        g=s("suneate",FEET,leg(k)); g.box((k*2.1,3.6,-2.7),(3.6,4.0,.9),T,marks={"f":rivets(7,8)+rune(2,2,3)}); g.box((k*4.65,3.6,-.2),(.8,3.8,3.4),TD,marks={sd:edge(7,8)}); g.box((k*2.1,1.5,-3.8),(3.8,1.4,1.7),TL); g.box((k*2.1,5.8,0),(5.0,.7,5.1),ST); coil(g,k*2.1,3.4,3.2,k)
    # ---- ножны на левом бедре, клинок изгибается вверх; рукоять видна, когда сабля в них
    SY=((5.75,11.4,-1.6),(17,0,0)); b=s("saya",LEGS,P_BODY,SY)
    wins=[(x,2,(18,44,22),0) for x in range(2,10,1) if x%4]
    for z,y,l,a in((2.2,0,5.2,0),(7.2,.2,5.2,-5),(12.0,.95,4.8,-11)): b.box((0,y,z),(1.3,1.9,l),K,rot=(a,0,0),marks={q:wins for q in "lr"},seed=int(z))
    b.box((0,0,-.4),(1.7,2.3,.8),TL); b.box((0,.1,4.9),(1.6,2.2,.7),TL,rot=(-2,0,0)); b.box((0,1.45,14.6),(1.6,2.1,1.0),TL,rot=(-13,0,0)); b.box((-.6,.9,1.6),(1.2,1.2,2.0),ST)
    b=s("sabre",LEGS,P_BODY,SY); H=flat((74,75,80)); b.box((0,0,-1.1),(2.4,3.0,.5),ST); b.box((0,.05,-4.2),(1.1,1.5,5.8),H,marks={q:[(x,y,(38,38,42),0) for x in range(12) for y in range(3) if (x+y)%3==0] for q in "lrtu"}); b.box((0,.05,-7.3),(1.3,1.7,.6),TL); b.box((0,.95,-2.2),(.5,.4,1.0),G,glow=.95,bevel=False)
    for z,y,l,a in((2.6,0,3.2,0),(7.4,.2,3.6,-5),(11.8,.95,3.0,-11)): b.box((0,y,z),(1.42,.55,l),G,rot=(a,0,0),glow=.9,bevel=False)
    return r

def flag(up):
    """Где стоят детали флага: свёрнут (0) или поднят (1). То же считает ModelNanoThaumArmor."""
    z=REST_Z; at={"mast0":((0,17.9+9*up,z),(0,0,0)),"mast1":((0,17.9+LIFT*up,z),(0,0,0)),"yard":((0,REST_Y+LIFT*up,z),(0,0,0)),"roll":((0,REST_Y+LIFT*up,z),(0,0,0))}
    y,a=REST_Y-.3+LIFT*up,0
    for i in range(ROWS): a-=22 if i==0 else 4+7*math.sin(i*.9); at["cloth%d"%i]=((0,y,z),(a,0,0)); y-=FH*math.cos(math.radians(a)); z-=FH*math.sin(math.radians(a))
    return at
def sheet(r,out):
    W,H=430,700; F=R.ImageFont.truetype; im=R.Image.new("RGB",(W*4,H+92),(22,21,27)); d=R.ImageDraw.Draw(im); d.text((16,14),"Нано-Таум",font=F("arialbd.ttf",30),fill=(238,234,246)); d.text((16,54),"Самурайский доспех из таумия поверх нано-костюма",font=F("arial.ttf",18),fill=(160,156,172))
    for n,(yaw,on,up,cap) in enumerate(((28,1,0,"с зарядом"),(-62,1,0,"ножны"),(205,1,1,"на бегу"),(28,0,0,"без заряда"))):
        sc=Q.posed(r,on,lambda b: not(b[0].startswith("cloth") and not up) and not(b[0]=="roll" and up),flag(up)); im.paste(sc.render(yaw,W,H,cy=20.5,scale=14.5),(W*n,92)); d.text((W*n+16,H+62),cap,font=F("arial.ttf",18),fill=(200,196,210))
    im.save(out)

if __name__=="__main__":
    r=nano(); Q.save(r,"nano_thaum_armor"); sheet(r,os.path.join(Q.HERE,"concepts","out","nano_final.png"))
    Q.icons(r,"nano_thaum",("mast","yard","roll","cloth","sabre","saya"),gain=1.25,yaws=(24,18,24,24)).resize((512,128),0).save(os.path.join(Q.HERE,"concepts","out","nano_icons.png"))
