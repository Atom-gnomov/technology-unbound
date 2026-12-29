# -*- coding: utf-8 -*-
"""Мастеровой: сервитор ростом с человека, пять инструментов и пять линз на одном атласе.

Каркас, латунная грудь, медные трубки по рукам, фартук с подпалинами, под колпаком
одна линза, на спине катушка (docs/design/mechanist_artisan.md, §7).
Запуск: python tools/gen_rift_artisan.py [лист.png]
"""
import os,random,sys
import numpy as np
from PIL import Image
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import gen_rift_folk as F
import gen_colossus as C
from gen_colossus import Part,PAL,AMBER,CYAN,hexes,vents,gear,bake
PAL["wood"]=hexes("1E1209 35200F 4F3118 6B4524 865B33 A27547 BD9262 D9B78A")
GREEN=hexes("06210F 0C3D1C 14642E 239246 45BF68 86E39C C9F7D2 FFFFFF")
VIOLET=hexes("1E0A3C 3A1670 5C2898 7A3AC8 9850EA B478FA D8B4FF FFFFFF")
RED=F.RED; HEAT=hexes("7A2408 B8420C E8701C FFA03C FFC868 FFE8A8 FFF8DC FFFFFF")
MOLTEN=hexes("4A1406 7E260A B0420E D8661C F08A34 FFB25C FFD890 FFF0C8")
KINDS=(("circuits",GREEN),("crystals",VIOLET),("wands",CYAN),("foundry",AMBER),("armory",RED))
base=C.paint
def paint(kind,w,h,rs):
    """Дерево: волокна вдоль, редкий сучок. Остальное как у прочих обитателей."""
    if kind!="wood": return base(kind,w,h,rs)
    p=PAL["wood"]; t=np.empty((h,w,3)); tone=[rs.choice((3,3,4,2)) for _ in range(w)]
    for y in range(h):
        for x in range(w):
            if rs.random()<.12: tone[x]=rs.choice((2,3,4))
            t[y,x]=p[max(1,min(6,tone[x]+(1 if x==0 else -1 if x==w-1 else 0)))]
    if w>1 and h>6: y=rs.randrange(2,h-2); t[y,w//2]=p[1]; t[y-1,w//2]=p[5]
    t[0]=p[5]; t[h-1]=p[1]; return t
C.paint=paint
RIVET=lambda w,h: [(x,y,PAL["brass"][k],0) for a,b in((1,1),(w-3,1),(1,h-3),(w-3,h-3)) for x,y,k in((a,b,7),(a+1,b,5),(a,b+1,4),(a+1,b+1,0))]
def burns(w,h,n,seed):
    """Подпалины на фартуке: чёрная середина, рыжий край."""
    r=random.Random(seed); out=[]
    for _ in range(n):
        x,y=r.randrange(1,w-2),r.randrange(3,h-2)
        out+=[(x+a,y+b,PAL["leather"][k],0) for a,b,k in((-1,0,1),(1,0,1),(0,-1,2),(0,1,1),(1,1,2),(-1,-1,2)) if 0<x+a<w-1 and 0<y+b<h-1]+[(x,y,PAL["black"][3],0)]
    return out
def artisan():
    P={}
    def bone(name,*pivot): P[name]=Part(pivot); return P[name]
    p=bone("body",0,14,0)                             # каркас: четыре стойки, внутри видно шестерню
    p.b((0,13.4,0),(8,3,5),"steel"); p.b((0,14.8,0),(8.8,1.6,5.8),"leather"); p.b((0,14.8,-3),(2.6,2.2,.8),"brass"); p.b((0,19.4,1.2),(2.4,9.6,2.4),"steel",seed=2); p.b((0,19.4,0),(6,7,1.6),"black")
    for k in(-1,1):
        p.b((k*4,19.4,-1.4),(1.4,9,1.4),"steel",seed=k); p.b((k*4,19.4,1.8),(1.4,9,1.4),"steel",seed=k+3); p.b((k*3.4,18,.2),(.8,6,2),"copper",seed=k)
        p.b((k*2.6,24.6,-1.4),(1.2,1.2,3.4),"leather",seed=k); p.b((k*3,20.2,3.3),(1.2,2.4,3),"brass",seed=k)
    gear(p,(0,17.4,-1.2),2.6,.9)
    p.b((0,21.2,-2.6),(9.4,5.8,1.6),"brass",marks={"f":RIVET(9,6)}); p.b((0,21.4,-3.5),(4,2.6,.6),"copper",seed=1); p.b((0,23.9,0),(9,1.4,5.4),"steel",seed=4); p.b((0,19.8,2.6),(8,7.6,1),"steel",seed=5,marks={"b":vents(2,1,2,4)})
    p.b((-3,17.2,-2.6),(1.6,1.6,1),"brass",seed=7); p.b((3.2,17,-2.4),(1.2,3,1.2),"copper",seed=8)
    p=bone("reel",0,20.4,5.2)                         # катушка на спине крутится, пока он жив
    p.b((0,20.4,5.2),(5.6,3.8,3.8),"copper"); p.b((0,20.4,5.2),(5.5,3.8,3.8),"copper",rot=(45,0,0),seed=1); p.b((0,20.4,5.2),(9.4,1,1),"steel")
    for k in(-1,1): gear(p,(k*3.2,20.4,5.2),2.9,.8,axis="x",seed=k)
    p=bone("apron",0,14.4,-3.1)
    p.b((0,9.8,-3.3),(8.4,9.4,.8),"leather",marks={"f":burns(8,9,3,5)}); p.b((1.9,10.6,-3.9),(3,3,.8),"leather",seed=3); p.b((1.4,12.4,-3.9),(.8,2.2,.8),"steel"); p.b((2.6,12.2,-3.9),(.8,1.6,.8),"brass")
    for k in(-1,1): p.b((k*4.4,11,-1.2),(.8,7,4.2),"leather",seed=k,marks={"l" if k<0 else "r":burns(4,7,1,k)})
    p=bone("head",0,24.6,0)                           # колпак с козырьком, под ним одна линза
    p.b((0,25,0),(3,1.8,3),"steel"); p.b((0,28.4,.1),(7.4,5.4,7.2),"steel",seed=1,marks={"b":vents(1,1,1,5)}); p.b((0,31.3,.1),(5.6,1,5.4),"steel",seed=2); p.b((0,32,.1),(2,1,2),"brass"); p.b((0,26.2,.1),(8.2,1.2,8),"brass",seed=2)
    p.b((0,28.4,-3.8),(6,3.8,.8),"black"); p.b((0,30.7,-4.2),(7.6,1,2.6),"steel",seed=3); p.b((0,28.3,-4.2),(4,4,1),"brass",seed=5); p.b((0,28.3,-4.2),(3.9,3.9,.9),"brass",rot=(0,0,45),seed=6)
    for k in(-1,1): p.b((k*4,28.4,.4),(1.2,2.8,2.8),"copper",seed=k); p.b((k*4.6,28.4,.4),(.8,1.2,1.2),"steel",seed=k)
    for name,pal in KINDS+(("off",None),):
        p=bone("lens_"+name,0,24.6,0); p.b((0,28.3,-4.8),(2.6,2.6,.6),"black",glow=pal)
    for s,k in(("r",1),("l",-1)):
        p=bone("arm_"+s,k*5.8,23,0); x=k*6.1
        p.b((x,20.2,0),(2.6,5.6,2.8),"steel",seed=k); p.b((x+k*1.6,20.2,.3),(1,6,1),"copper",seed=k); p.b((x,23.4,0),(3.8,3.4,4.6),"brass",seed=k); p.b((x,25.2,0),(2.6,.8,3),"steel",seed=k)
        p=bone("fore_"+s,x,17.4,0)
        p.b((x,17.4,0),(3.2,2.4,3.4),"brass",seed=k+2); p.b((x,14.6,0),(2.8,4,3),"steel",seed=k+4); p.b((x+k*1.6,15,.3),(1,5,1),"copper",seed=k+4); p.b((x,12.9,0),(3.8,1.6,4),"leather",seed=k); p.b((x,11.5,0),(2.6,1.6,2.8),"steel",seed=k+6)
        for i in(-1,0,1): p.b((x+k*.9,10.5,i),(.9,1.8,.8),"steel",seed=i)
        p.b((x-k*1.2,10.8,-1),(.8,1.6,.9),"steel",seed=9)
        p=bone("leg_"+s,k*2.4,13,0); x=k*2.4
        p.b((x,10.2,0),(3,5.8,3.2),"steel",seed=k+8); p.b((x+k*1.6,10,.6),(.8,4.6,1),"copper",seed=k+8)
        p=bone("shin_"+s,x,7.4,0)
        p.b((x,7.4,-.2),(3.4,2.4,3.8),"brass",seed=k+10); p.b((x,4.6,.1),(3,4.6,3.2),"steel",seed=k+10); p.b((x,4.6,2),(1,4.6,1),"copper",seed=k); p.b((x,1.3,-.8),(4,2.6,6.4),"leather",seed=k+1); p.b((x,1,-4),(4.2,1.9,1.4),"steel",seed=k); p.b((x,2.9,.2),(3.8,.9,4),"brass",seed=k)
    X=6.1                                             # инструменты висят вниз вдоль предплечья
    p=bone("circuits",X,11.2,0)
    p.b((X,10.4,0),(1.9,4.8,1.9),"wood"); p.b((X,7.6,0),(3,.9,3),"brass"); p.b((X,5.4,0),(2,3.4,2),"copper"); p.b((X,.8,0),(1.2,8,1.2),"steel"); p.b((X,-2.6,0),(1.9,1.2,1.9),"brass",seed=1); p.b((X,13.4,.2),(1,2,1),"black")
    p=bone("circuits_cold",X,11.2,0); p.b((X,-4.4,0),(1.3,3,1.3),"copper",seed=2)
    p=bone("circuits_hot",X,11.2,0); p.b((X,-4.4,0),(1.3,3,1.3),"copper",glow=HEAT)
    p=bone("crystals",X,11.2,0)
    p.b((X,11.4,0),(8.4,1.2,1.2),"steel"); p.b((X,6.8,0),(4.4,7.6,4.4),"steel",seed=1,marks={f:vents(1,2,1,2) for f in"fb"}); p.b((X,10.9,0),(3.4,1.2,3.4),"brass"); p.b((X,2.6,0),(3.4,1.4,3.4),"brass",seed=1); p.b((X,-1,0),(1.5,6.4,1.5),"steel",seed=2)
    for k in(-1,1): p.b((X+k*3.6,11.4,0),(2.4,1.8,1.8),"leather",seed=k); p.b((X+k*2.8,6.6,0),(1.4,5.6,1.8),"copper",seed=k)
    p.b((X,-4.4,0),(2.2,1.2,1.2),"steel",seed=3)
    p=bone("crystals_cold",X,11.2,0); p.b((X,3.8,0),(3.8,1.2,3.8),"black")
    p=bone("crystals_hot",X,11.2,0); p.b((X,3.8,0),(3.8,1.2,3.8),"black",glow=VIOLET); p.b((X,-5,0),(1.5,1,1.5),"black",glow=VIOLET)
    p=bone("wands",X,11.2,0)                          # набалдашник только сверху, снизу голая проволока
    p.b((X,6.4,0),(1.7,15.6,1.7),"wood",seed=1); p.b((X,14.8,0),(2.6,2,2.6),"brass"); p.b((X,16,0),(1.4,1,1.4),"copper"); p.b((X,8.2,0),(2.1,.9,2.1),"brass",seed=2); p.b((X,.2,0),(2.4,3,2.4),"copper",seed=1)
    for i,(a,b) in enumerate(((-.9,.9),(.9,.9),(0,-1.1))): p.b((X+a,-2.8,b),(.7,3.2,.7),"copper",rot=(14*b,0,-14*a),seed=i)
    p=bone("wands_cold",X,11.2,0); p.b((X,-2.6,0),(1.2,1.6,1.2),"black")
    p=bone("wands_hot",X,11.2,0); p.b((X,-3,0),(1.9,2.2,1.9),"black",glow=CYAN)
    p=bone("foundry",X,11.2,0)                        # чаша открыта вперёд: вытянутой руке это вверх
    p.b((X,6.8,.6),(1.3,11,1.3),"steel"); p.b((X,11.2,.6),(2,3.4,2),"leather"); p.b((X,-1.6,2),(6,6,.9),"steel",seed=1); p.b((X,1,.2),(6,.9,3.8),"steel",seed=2); p.b((X,-4.2,.2),(6,.9,3.8),"steel",seed=3); p.b((X,-4.9,-1.2),(2,1,1.6),"brass")
    for k in(-1,1): p.b((X+k*2.6,-1.6,.2),(.9,6,3.8),"steel",seed=k); p.b((X+k*3.1,-1.6,-1),(.6,6.4,1),"brass",seed=k)
    p=bone("foundry_cold",X,11.2,0); p.b((X,-1.6,.4),(4.4,4.4,2.6),"black",glow=MOLTEN)
    p=bone("foundry_hot",X,11.2,0); p.b((X,-1.6,0),(4.4,4.4,3),"black",glow=HEAT)
    p=bone("armory",X,11.2,0)
    p.b((X,13.2,.8),(1.9,3.6,2.4),"wood",seed=1); p.b((X,15.4,2),(2.1,3.2,3.4),"wood",seed=2); p.b((X,8.8,0),(3,4.4,3),"steel",seed=1); p.b((X,9.6,1.8),(1,1.6,1.4),"copper"); p.b((X,10.4,-1.8),(.9,2.2,1.2),"brass",seed=3); p.b((X,2.6,1.1),(2.6,5,1),"wood",seed=3)
    for k in(-1,1): p.b((X+k*.95,2,0),(1.7,10,1.7),"steel",seed=k+2)
    for y in(5.6,-1.8): p.b((X,y,0),(4.2,1,2.4),"brass",seed=int(y))
    p=bone("armory_cold",X,11.2,0); [p.b((X+k*.95,-3.2,0),(1,.6,1),"black",seed=k) for k in(-1,1)]
    p=bone("armory_hot",X,11.2,0); [p.b((X+k*.95,-3.2,0),(1.2,.7,1.2),"black",glow=RED) for k in(-1,1)]
    return P
TREE={"reel":"body","apron":"body","head":"body","arm_r":"body","arm_l":"body","leg_r":"body","leg_l":"body","fore_r":"arm_r","fore_l":"arm_l","shin_r":"leg_r","shin_l":"leg_l"}
TREE.update({"lens_"+n:"head" for n in("off",*[k for k,_ in KINDS])}); TREE.update({n+s:"fore_r" for n,_ in KINDS for s in("","_cold","_hot")})
def others(name,hot=False): return {"lens_off"}|{"lens_"+n for n,_ in KINDS if n!=name}|{n+s for n,_ in KINDS for s in("","_cold","_hot") if n!=name}|{name+("_cold" if hot else "_hot")}
if __name__=="__main__":
    A=artisan(); bake(A,"mechanist_artisan",512,"rift")
    if len(sys.argv)>1:
        F.TREE=TREE; page=Image.new("RGB",(1900,1240)); walk={"leg_r":(16,0,0),"shin_r":(-14,0,0),"leg_l":(-12,0,0),"shin_l":(-10,0,0),"apron":(8,0,0),"arm_l":(14,0,-4),"fore_l":(22,0,0)}
        for i,(n,_) in enumerate(KINDS):
            carry=dict(walk,arm_r=(18,0,5),fore_r=(52,0,0)); page.paste(F.pose(A,carry,others(n)).render(32,380,620,16,10,cy=15),(i*380,0))
            strike=dict(arm_r=(62,0,4),fore_r=(26,0,0),arm_l=(40,0,8),fore_l=(40,0,0),body=(-8,0,0)); page.paste(F.pose(A,strike,others(n,True)).render(62 if i!=1 else 205,380,620,12,30,cy=15),(i*380,620))
        page.save(sys.argv[1])
