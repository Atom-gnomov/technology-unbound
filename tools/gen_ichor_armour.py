"""Запекает Квант-Ихорную броню, облик «Превращение» (эскиз 6 из concepts/ichor_mix.py, без рогов).

Стоя это закрытая ряса с капюшоном, в полёте полы расходятся, капюшон падает на
спину, наружу выходят белые латы кванта и крылья. У детали две позы: dock — на
земле, fly — в полёте. В имени после черты записаны размеры в этих позах и доля
пути, на которой деталь движется: «hood|1,1,1|1,.28,.42|0,.5». Так формат сетки
остаётся общим, а числа живут в одном месте; читает их ModelQuantIchorArmour.

Запуск: python tools/gen_ichor_armour.py [картинка]
"""
import math,os,sys
import numpy as np
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,HERE)
import gen_quantum_armour as Q
ARGS,sys.argv=sys.argv,[sys.argv[0]]
import ichor_mix as X
from ichor_mix import P,PG,BL,BK,W4,HL,WG,TIP,GOLD,HOT,ICH,VIS,OR,PIPE,PIPEL,Q1,Q2,I1,uvpaint,silk,ribs,gem,lit_,GEM
sys.argv=ARGS
HEAD,CHEST,LEGS,FEET=Q.HEAD,Q.CHEST,Q.LEGS,Q.FEET; ONE=(1,1,1)
def build():
    r=Q.Rig()
    def bone(name,slot,part,dock=((0,0,0),(0,0,0)),fly=None,s0=ONE,s1=ONE,when=(0,1)):
        t=lambda v: ",".join("%g"%round(q,3) for q in v)
        return r.bone("|".join((name,t(s0),t(s1),t(when))),slot,part,dock,fly)
    at=lambda x,y,z,*rot: ((x,y,z),rot or(0,0,0))
    # --- голова: настоящий шлем кванта, капюшон, под ним маска
    b=bone("suit",HEAD,0); P(b,(0,28,0),(9.08,9.08,9.08),BK); P(b,(0,28,0),(9.25,9.25,9.25),uvpaint(Q1,0,0,8,8,8))
    b=bone("mask",HEAD,0,at(0,28,0),at(0,28,0),(.72,.72,.70),ONE,(.25,.7)); P(b,(0,0,0),(9.7,9.7,9.7),W4); P(b,(0,-.8,-5.15),(6.6,6.6,.8),BL)
    for k in(-1,1):
        lit_(b,(k*1.7,.3,-5.65),(2.2,1.0,.4),VIS,1,rot=(0,0,14*k))
        for x,y,w,h in((3.9,-2.4,1.0,5.0),(3.3,.7,1.0,1.8),(2.4,2.2,1.6,1.2),(1.0,3.2,2.0,1.1)): P(b,(k*x,y,-5.55),(w,h,1.0),PG)
    for i in range(5): lit_(b,((i-2)*.95,-3.0,-5.6),(.45,1.6,.3),ICH,.9)
    b=bone("hood",HEAD,0,at(0,23.6,5.2),at(0,23.4,4.4,96,0,0),ONE,(.92,.28,.42),(0,.5)); P(b,(0,4.6,-4.9),(10.8,10.8,10.8),uvpaint(I1,0,0,8,8,8)); b.f[5][4][:]=np.nan   # дна у капюшона нет, иначе под подбородком видна черта
    P(b,(0,6.8,1.1),(6.0,5.0,2.0),silk(hem=False,seed=5)); P(b,(0,10.0,-2.6),(7.8,2.2,5.6),silk(hem=False,seed=3))
    b=bone("brow",HEAD,0,at(0,32.4,-5.6),at(0,33.0,-5.6)); gem(b,(0,0,0),2.0,"b")
    # --- корпус и кафтан
    b=bone("suit",CHEST,1); P(b,(0,18,0),(8.75,12.7,4.7),BK); P(b,(0,18,0),(8.95,12.4,4.95),uvpaint(Q1,16,16,8,12,4))
    P(b,(0,18.3,3.1),(9.8,12,.8),silk(hem=False,seed=8))
    for k in(-1,1): P(b,(k*3.95,18.3,-2.95),(2.2,11.6,.8),silk(side=("l",) if k>0 else("r",),hem=False,seed=k)); P(b,(k*4.85,18.3,.1),(.7,11.8,5.8),silk(hem=False,seed=k+4))
    b=bone("plate",CHEST,1,at(0,20.8,.4),at(0,20.8,-3.0),(.96,1,1),ONE,(.3,.7)); P(b,(0,0,0),(8.4,5.4,1.3),HL); P(b,(0,0,-.9),(4.6,4.6,.9),PG,rot=(0,0,45)); lit_(b,(0,0,-1.5),(2.8,2.8,.7),HOT,1,rot=(0,0,45))
    b=bone("heart",CHEST,1,at(0,20.8,-4.1),at(0,20.8,-5.0),ONE,(.62,.62,.62),(.2,.7)); gem(b,(0,0,0),2.2,"g")
    b=bone("core",CHEST,1,at(0,20,1.4),at(0,20,4.4),(.9,.9,.6),ONE,(.2,.6)); P(b,(0,0,0),(4.4,7.4,1.8),ribs(3,core=("b",GEM["g"],2)))
    # --- пояс и полы
    b=bone("suit",LEGS,1); P(b,(0,18,0),(8.7,12.35,4.7),uvpaint(Q2,16,16,8,12,4)); P(b,(0,12.4,0),(10.4,1.5,6.6),BL); P(b,(0,12.4,-3.5),(2.6,2.4,.9),PG); gem(b,(0,12.4,-4.1),1.2,"g",set_=False)
    for i,(x,w) in enumerate(((-3.3,4),(3.3,4),(0,3.6))):
        b=bone("back"+"rlm"[i],LEGS,1,at(x,12.6,3.0,-6,0,x),at(x,12.6,3.0,-30,0,x*2.9),when=(0,.6)); P(b,(0,-6.3-.6*(i==2),.3+.25*(i==2)),(w,12+1.2*(i==2),.6),silk(seed=i+7))
    for k in(-1,1):
        s="r" if k<0 else "l"; edge=("l",) if k>0 else("r",)
        b=bone("front"+s,LEGS,1,at(k*3.6,12.6,-2.9,5,0,4*k),at(k*3.6,12.6,-2.9,8,0,23*k),when=(0,.6)); P(b,(k*.4,-6,-.3),(3.0,12,.6),silk(side=edge,seed=k))
        # закрытая половина подола собирается к своей поле
        b=bone("front"+s,LEGS,1,at(k*3.3,12.4,-3.5,5,0,0),at(k*3.6,12.4,-3.0,8,0,23*k),ONE,(.1,.98,.4),(0,.5)); P(b,(-k*1.65,-5.8,0),(3.3,11.6,.6),silk(side=edge,seed=6))
        b=bone("side"+s,LEGS,1,at(k*5.0,12.6,0,0,0,7*k),at(k*5.0,12.6,0,0,0,31*k),when=(0,.6)); P(b,(k*.4,-6,.2),(.6,12,6.2),silk(seed=k+3))
        b=bone("leaf"+s,CHEST,1,at(k*3.25,18.2,-3.3),at(k*3.6,18.2,-3.0),ONE,(.1,.98,.5),(0,.5)); P(b,(-k*1.62,0,0),(3.25,11.4,.7),silk(seed=6,hem=False)); P(b,(-k*2.95,0,-.35),(.6,11.4,.4),PG)
        for y in(-1.4,-4.0,-5.0): lit_(b,(-k*3.1,y+.4,-.6),(.3,.7,.12),HOT,1)
        # --- руки
        b=bone("suit",CHEST,2+(k>0)); P(b,(6*k,18,0),(4.6,12.6,4.6),BK); P(b,(6*k,18,0),(4.8,12.4,4.8),uvpaint(Q1,40,16,4,12,4,mirror=k>0))
        b=bone("sleeve"+s,CHEST,2+(k>0),at(6*k,24.4,0),at(6*k,24.4,0),ONE,(.97,.34,.97),(.05,.55)); P(b,(0,-6.4,0),(6.0,12.8,6.0),uvpaint(I1,40,16,4,12,4,mirror=k>0))
        b=bone("shoulder"+s,CHEST,2+(k>0),at(k*6.6,24.7,0,0,0,-13*k),at(k*8.0,25.3,0,0,0,-5*k),(.92,.38,.84),ONE,(.2,.7)); P(b,(0,0,0),(6.9,3.8,8.4),HL); P(b,(-k*.1,2.9,0),(5.0,2.0,6.8),W4); P(b,(k*.3,-2.3,0),(7.2,1.0,8.8),PG)
        b=bone("pipes"+s,CHEST,2+(k>0),at(k*8.0,24.4,0),at(k*9.9,26.6,0,0,0,-28*k),(.4,.03,.4),ONE,(.55,.95))
        for i in range(3): h=4.6+1.6*(i==1); P(b,(0,h/2,(i-1)*2.3),(1.3,h,1.3),PG); lit_(b,(0,h+.4,(i-1)*2.3),(.9,1.6,.9),HOT,1)
        b=bone("gauntlet"+s,CHEST,2+(k>0),at(k*6.1,12.3,0),at(k*6.2,13.6,0),(.88,.62,.88),ONE,(.25,.7)); P(b,(0,0,0),(6.0,5.2,6.2),HL); P(b,(0,2.9,0),(6.6,.9,6.8),PG); gem(b,(0,.4,-3.3),1.6,"y")
        # --- крылья: нижние перья спрятаны внутри верхнего, в полёте расходятся веером
        n=9
        for i in range(n):
            f=i/(n-1); L=19-9*f; turn=lambda a: a if k>0 else 180-a
            b=bone("wing%d%s"%(i,s),CHEST,1,at(k*2.6,24.6,4.7,0,0,turn(-88)),at(k*(2.6+.8*f),23.2-4.4*f,4.8+.22*i,0,0,turn(60-94*f)),(13/L,1.15,2) if i==0 else(min(1,12/L),.8,.9),ONE,(.3+.025*i,.8+.025*i)); X.feather(b,(0,0),0,L,2.7,1,0,WG,TIP,seed=i)
        b=bone("wingbone"+s,CHEST,1,at(k*.8,24.9,5.0,0,0,turn(0)),at(k*2.3,23.5,4.3,0,0,turn(60)),(.36,.9,1.3),ONE,(.3,.8)); P(b,(5,0,0),(10,1.8,1.4),PG)
        # --- ноги
        b=bone("suit",LEGS,4+(k>0)); P(b,(2.0*k,7.6,0),(4.55,9.4,4.6),BK); P(b,(2.05*k,6,0),(4.6,12.3,4.75),uvpaint(Q2,0,16,4,12,4,mirror=k>0)); P(b,(2.35*k,8.4,-.1),(4.7,4.0,5.2),HL)
        b=bone("knee"+s,LEGS,4+(k>0),at(k*2.35,6.4,-1.9),at(k*2.35,6.4,-3.0,10,0,0),(.9,.9,.8),ONE,(.3,.7)); P(b,(0,0,0),(3.8,3.2,1.4),PG); gem(b,(0,0,-.7),1.6,"r",set_=False)
        b=bone("suit",FEET,4+(k>0)); P(b,(2.05*k,2.9,0),(4.7,5.9,4.8),BK); P(b,(2.35*k,3.4,0),(4.7,3.4,5.4),W4); P(b,(2.35*k,5.5,0),(4.9,.9,5.7),PG); P(b,(2.35*k,.95,-.8),(4.7,2.0,6.8),BL); P(b,(2.35*k,2.0,-.8),(4.9,.5,7.0),PG); gem(b,(2.35*k,3.7,-2.9),1.3,"g")
        b=bone("jet"+s,FEET,4+(k>0),at(k*2.2,-.1,.4),at(k*2.2,-.1,.4),(.3,.02,.3),ONE,(.4,.9))
        for i in range(6): lit_(b,(0,-.8-1.6*i,.2*i),(2.3-.3*i,1.6,2.3-.3*i),HOT if i<2 else ICH,.95-.11*i,rot=(0,45,0),alpha=.95-.12*i)
    return r
def pose(r,f,keep=lambda slot: True):
    """Сцена на доле f между землёй и полётом; те же формулы, что в ModelQuantIchorArmour."""
    place={}; sc=X.Scene()
    for nm,slot,part,dock,fly,b in r.bones:
        if not keep(slot): continue
        s0,s1,w=[[float(q) for q in p.split(",")] for p in nm.split("|")[1:]]; t=min(1,max(0,(f-w[0])/(w[1]-w[0]))); t=t*t*(3-2*t)
        mix=lambda a,c: np.array(a)+(np.array(c)-np.array(a))*t; S=mix(s0,s1); rx,ry,rz=np.radians(mix(dock[1],fly[1])); pos=mix(dock[0],fly[0])
        if S.min()<.05: continue
        A=np.array([[1,0,0],[0,math.cos(rx),-math.sin(rx)],[0,math.sin(rx),math.cos(rx)]]); B=np.array([[math.cos(ry),0,math.sin(ry)],[0,1,0],[-math.sin(ry),0,math.cos(ry)]]); C=np.array([[math.cos(rz),-math.sin(rz),0],[math.sin(rz),math.cos(rz),0],[0,0,1]]); M=C@B@A
        dim=t if nm[:4]=="wing" else 1
        for o,u,v,n,q,g,al in b.f: n=M@(n/S); sc.f.append((M@(o*S)+pos,M@(u*S),M@(v*S),n/np.linalg.norm(n),q*(1-np.clip(g,0,1)[...,None]*.78*(1-dim)),g*dim,al))
    return sc
def sheet(r,out):
    W,H=400,600; views=((28,0,"стоя"),(208,0,"со спины"),(-24,.35,"раскрывается"),(-24,1,"в полёте"),(156,1,"в полёте со спины")); im=Image.new("RGB",(W*len(views),H),(22,21,27))
    for i,(yaw,f,t) in enumerate(views): im.paste(pose(r,f).render(yaw,W,H,8.8,9,20),(W*i,0))
    im.save(out)
if __name__=="__main__":
    r=build(); sheet(r,sys.argv[1] if len(sys.argv)>1 else os.path.join(HERE,"concepts","out","ichor_game.png")); Q.save(r,"quant_ichor")   # save закрашивает дыры, поэтому последним
