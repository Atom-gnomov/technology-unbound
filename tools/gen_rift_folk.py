# -*- coding: utf-8 -*-
"""Обитатели ярусов Разлома: Таумонавт, его гарпун, Дефектная Турель и головка пресса.

Облик Таумонавта взят с утверждённого эскиза (tools/concepts/scenes.py, 2):
латунный шлем с горящей решёткой, свинцовый плащ в косую нитку, бак на спине.
Запуск: python tools/gen_rift_folk.py [лист.png]
"""
import math,os,random,sys
import numpy as np
from PIL import Image
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import gen_colossus as C
from gen_colossus import Part,PAL,AMBER,FLUX,CYAN,hexes,lines,vents,gear,bake,whole
PAL["coat"]=hexes("120D0B 1E1714 2B211D 392D27 483A32 594A40 6E5D50 89766A")
PAL["lead"]=hexes("15181C 22272D 323941 434C56 56616C 6E7A86 8D99A4 B4BEC6")
ROSE=hexes("2A1040 5A2484 8E3CC0 BE58E4 DC74F8 EC90FF F6ACFF FFD0FF")
YELLOW=hexes("5A3A08 94640E CC9418 F0BE34 FFDC60 FFEE98 FFFAD8 FFFFFF")
RED=hexes("300404 5E0A08 9C1810 D83020 FF5A40 FF9A80 FFD8CC FFFFFF")
metal=C.paint
def paint(kind,w,h,rs):
    """Плащ: косая нитка в два пикселя, складки и прошитый край. Остальное как у Колосса."""
    if kind not in("coat","lead"): return metal(kind,w,h,rs)
    if kind=="lead": 
        t=metal("brass",w,h,rs); q=PAL["brass"]; look={tuple(map(float,c)):i for i,c in enumerate(q)}
        return np.array([[PAL["lead"][look.get(tuple(c),3)] for c in row] for row in t],float)
    p=PAL["coat"]; t=np.empty((h,w,3))
    folds=sorted(rs.sample(range(1,max(2,w-1)),min(max(w//5,0),max(1,w-2)))) if w>4 else []
    for y in range(h):
        for x in range(w):
            k=3 if (x+y)%4<2 else 2
            if x in folds: k-=1
            if x-1 in folds: k+=1
            if x==0: k=4
            if x==w-1: k=1
            if y==0: k=4
            if y==h-1: k=1
            t[y,x]=p[max(0,min(7,k))]
    if h>9 and w>6:
        for x in range(1,w-1): t[h-3,x]=p[5 if x%3 else 2]
        for _ in range(w*h//120):                     # потёртости и подпалины
            x,y=rs.randrange(1,w-2),rs.randrange(2,h-4); t[y,x]=p[5]; t[y,x+1]=p[5]; t[y+1,x]=p[1]
    return t
C.paint=paint

def straps(w,h): return [(x,y,PAL["leather"][4 if y==h//2 else 3],0) for y in range(h//2,h//2+2) for x in range(1,w-1)]
def thaumonaut():
    P={}
    def bone(name,*pivot): P[name]=Part(pivot); return P[name]
    p=bone("body",0,15,0)                             # плащ, ремень с лампой, медные застёжки
    p.b((0,22,0),(15,14,9),"coat"); p.b((0,15.6,0),(15.8,2.6,9.8),"leather"); p.b((0,15.6,-5.2),(5,4.4,1.6),"brass"); p.b((0,15.6,-6.1),(2.8,2.4,.8),"brass",glow=ROSE)
    for i,y in enumerate((19,22.4,25.8)): p.b((0,y,-4.7),(2.6,1.8,1),"copper" if i%2 else "brass",seed=i)
    p.b((0,29,0),(17,2.4,11),"brass",seed=1); p.b((0,30.4,0),(13,1.4,12),"copper",seed=1)
    for k in(-1,1):
        p.b((k*3.8,9.6,-4.0),(7.4,10.4,1.4),"coat",rot=(4,0,2*k),pivot=(k*3.8,14.6,-4),seed=k); p.b((k*3.8,9.0,4.0),(7.4,11.6,1.4),"coat",rot=(-5,0,-2*k),pivot=(k*3.8,14.6,4),seed=k+3)
        p.b((k*7.4,9.8,0),(1.4,10,7),"coat",rot=(0,0,-4*k),pivot=(k*7.4,14.6,0),seed=k+6); p.b((k*8.2,28,0),(6.4,3,10.6),"lead",rot=(0,0,-14*k),seed=k); p.b((k*5.6,22,-4.9),(2,12,.8),"leather",seed=k)
        p.b((k*6.2,16.2,-4.6),(3.4,3.6,2.4),"leather",seed=k+2)
    p=bone("helm",0,31,0)                             # шлем: короб с заклёпками, решётка, боковые окна
    p.b((0,37,0),(14,11.6,14),"brass",seed=2); p.b((0,43.2,0),(11,1.6,11),"brass",seed=3); p.b((0,44.4,0),(5,1.6,5),"copper",seed=3); p.b((0,45.6,0),(2.2,1.6,2.2),"steel")
    p.b((0,37.2,-7.3),(10.6,9.2,1.2),"copper"); p.b((0,37.2,-7.8),(8.4,7,1),"brass",glow=YELLOW)
    for x in(-3.1,-1.05,1.05,3.1): p.b((x,37.2,-8.5),(.8,7.4,.8),"brass",seed=int(x*2))
    for y in(33.2,41.2): p.b((0,y,-8.4),(10.2,1.2,1.2),"brass",seed=int(y))
    for k in(-1,1):
        p.b((k*4.9,37.2,-8.4),(1.2,9.2,1.2),"brass",seed=k); p.b((k*7.4,37.4,-.6),(1.2,7,7),"copper",seed=k); p.b((k*8,37.4,-.6),(.8,4.2,4.2),"brass",glow=YELLOW,seed=k)
        p.b((k*8.5,37.4,-.6),(.6,.8,5.4),"brass",seed=k); p.b((k*8.5,37.4,-.6),(.6,5.4,.8),"brass",seed=k+4)
        p.b((k*6.4,33.2,6.6),(2.6,2.6,4.4),"copper",rot=(-38,0,0),seed=k)
    p.b((0,37,7.4),(8,7,1.2),"brass",seed=9,marks={"b":vents(1,1,2,6)})
    p=bone("tank",0,22,5)                             # рама бака; стекло спереди открыто взгляду
    for y,h in((13.4,2.6),(29.4,2.6)): p.b((0,y,9),(12.4,h,9.4),"brass",seed=int(y))
    p.b((0,21.4,4.8),(11,14,1.2),"steel",seed=5)
    for k in(-1,1):
        for z in(5.6,12.8): p.b((k*5.4,21.4,z),(1.4,14,1.4),"brass",seed=int(z)*k)
        p.b((k*4,31.4,8),(2.2,3,2.2),"copper",seed=k)
    p.b((0,21.4,13),(12.2,1.2,1.2),"copper",seed=6); p.b((6.4,16,9),(1.6,3,3),"steel",seed=6); p.b((7.2,16,9),(1.2,1.4,5),"rust",seed=6)
    p=bone("fluid",0,22,5); p.b((0,20.8,9.2),(9.4,12.6,6.8),"brass",glow=ROSE); p.b((0,27.3,9.2),(9,.6,6.4),"brass",glow=hexes("7434A8 A052DC C07CF2 DBAAFC F0D6FF F8E8FF FFFFFF FFFFFF"))
    p=bone("shards",0,22,5)                           # разбитый бак: зубцы стекла и лужица на дне
    glass=hexes("1C2C30 2C454C 426670 5E8C98 82B4C0 A8D4DC D2F0F4 FFFFFF"); PAL["glass"]=glass
    for i,(x,y,r,h) in enumerate(((-4,16,8,5),(-1.4,15.6,-14,3.4),(2,16.2,10,4.6),(4.2,15.4,-8,3),(-3.4,27.2,20,3.4),(3,26.6,-16,4.6))): p.b((x,y,12.6),(2,h,.5),"glass",rot=(0,0,r),seed=i)
    p.b((0,15,9.2),(9.2,.8,6.6),"brass",glow=FLUX[:4]+FLUX[1:5])
    for s,k in(("r",1),("l",-1)):                     # руки: рукав, латунный наруч, рукавица
        p=bone("arm_"+s,k*9.4,27.4,0); x=k*11
        p.b((x,22.6,0),(6,12,7),"coat",seed=k); p.b((x,28,0),(6.8,3,7.8),"lead",seed=k+5); p.b((x,16.4,0),(7.4,4.4,8.4),"brass",seed=k,marks={f:straps(8,4) for f in"fb"}); p.b((x,12.8,0),(5.4,4,6),"leather",seed=k)
        p=bone("leg_"+s,k*3.9,14,0); x=k*3.9
        p.b((x,9,0),(6.6,10,7),"coat",seed=k+8); p.b((x,2.2,-.6),(7.8,4.4,9.6),"lead",seed=k); p.b((x,1.2,-5.8),(6.6,2.4,2),"steel",seed=k); p.b((x,4.9,0),(7.6,1.4,8.2),"brass",seed=k)
    p=bone("gun",11,13,0)                             # гарпунное ружьё под правой рукой, ствол вниз вдоль руки
    p.b((11,8,0),(4.4,12,4.4),"steel"); p.b((11,11.4,3.2),(3.4,6,3),"copper"); p.b((11,3.4,0),(5.4,2,5.4),"brass"); p.b((11,13.6,-3.4),(3,3,3),"brass",rot=(0,0,45)); p.b((13.6,9,0),(1.4,7,2.4),"brass",seed=2)
    p=bone("hook",11,13,0); p.b((11,.8,0),(1.4,5,1.4),"steel"); p.b((11,-2,0),(2.6,2.6,2.6),"steel",rot=(0,45,0))
    for k in(-1,1): p.b((11+k*2,-.6,0),(1.2,3.4,1.2),"steel",rot=(0,0,-38*k),seed=k)
    p=bone("anchor",-11,12,0)                         # якорь: шток поперёк кулака, лапы внизу
    p.b((-11,1,0),(2.4,26,2.4),"lead"); p.b((-11,14.6,0),(4.4,4.4,1.8),"steel",rot=(0,0,45)); p.b((-11,8.8,0),(2,2,11),"leather"); p.b((-11,-12,0),(3.2,4.4,13),"lead",seed=1)
    for k in(-1,1): p.b((-11,-9.6,k*8),(3,6.4,3.4),"lead",rot=(-32*k,0,0),seed=k); p.b((-11,-5.8,k*9.6),(4,3.4,2),"steel",rot=(-32*k,0,0),seed=k)
    return P
TREE={"helm":"body","tank":"body","fluid":"tank","shards":"tank","arm_r":"body","arm_l":"body","gun":"arm_r","hook":"gun","anchor":"arm_l"}

def harpoon():
    P={"dart":Part((0,0,0)),"link":Part((0,0,0))}; P["link"].b((0,0,0),(2.2,.9,3),"brass"); p=P["dart"]             # летит остриём в -z
    p.b((0,0,1),(1.4,1.4,10),"steel"); p.b((0,0,-5),(2.6,2.6,2.6),"steel",rot=(0,0,45)); p.b((0,0,-6.8),(1.6,1.6,2.2),"brass",rot=(0,0,45)); p.b((0,0,6.4),(2.4,2.4,1.6),"copper")
    for k in(-1,1): p.b((k*2,0,-2.8),(1.2,1.2,4),"steel",rot=(0,38*k,0),seed=k)
    return P

def turret():
    P={}
    def bone(name,*pivot): P[name]=Part(pivot); return P[name]
    p=bone("base",0,0,0)                              # тренога на болтах и поворотный круг
    p.b((0,1,0),(12,2,12),"steel",seed=1); p.b((0,1.2,0),(12.4,1.4,12.4),"brass",rot=(0,45,0)); p.b((0,5,0),(6,7,6),"steel",seed=2); p.b((0,8.6,0),(9,1.6,9),"brass",seed=2)
    for i in range(4): a=math.radians(45+90*i); p.b((5.4*math.cos(a),4,5.4*math.sin(a)),(1.6,6,1.6),"copper",rot=(0,-45-90*i,0),seed=i); p.b((6.6*math.cos(a),2.4,6.6*math.sin(a)),(2.2,1.2,2.2),"steel",seed=i)
    p=bone("head",0,12.6,0)
    p.b((0,12.8,.6),(9.6,7,10),"steel",seed=3,marks={"l":vents(2,2,2,5),"r":vents(2,2,2,5)}); p.b((0,16.8,.8),(7.6,1.4,8),"brass",seed=3); p.b((0,12.8,-5),(7.4,5.6,1.8),"brass",seed=4)
    for k in(-1,1): p.b((k*5.4,12.8,-1),(1.6,4.6,6),"copper",seed=k); p.b((k*3.2,17.6,3),(1.2,3.6,1.2),"steel",rot=(18,0,10*k),seed=k); p.b((k*3.2+k*.4,19.4,3.6),(1.8,1.4,1.8),"copper",seed=k)
    p.b((3.2,14.8,-5.6),(3.4,.8,1.8),"rust",rot=(0,0,-24)); p.b((-4.2,9.4,2.4),(2,1.4,6),"rust",rot=(0,20,0))
    for name,kind in(("lens_off",None),("lens",AMBER),("lens_hot",RED)):
        p=bone(name,0,12.6,0); p.b((0,12.8,-6.2),(3.8,3.8,1.4),"black",glow=kind); p.b((0,12.8,-5.9),(5,1.2,1.4),"brass"); p.b((0,12.8,-5.8),(1.2,5,1.4),"brass")
    return P

def press():
    P={"head":Part((0,0,0)),"rod":Part((0,0,0))}      # ноль у нижнего края блока, головка висит под ним
    p=P["head"]; p.b((0,-4,0),(15,6,15),"steel",marks={f:[(x,y,PAL["brass"][5] if (x+y)//3%2 else PAL["black"][1],0) for y in(3,4,5) for x in range(1,14)] for f in"fblr"}); p.b((0,-.6,0),(11,1.6,11),"brass")
    for x in(-4.8,0,4.8):
        for z in(-4.8,0,4.8): p.b((x,-7.4,z),(2.4,1.6,2.4),"steel",rot=(0,45,0),seed=int(x+3*z))
    p=P["rod"]; p.b((0,8,0),(4,16,4),"steel"); p.b((0,8,0),(4.6,3,4.6),"copper"); return P

def pose(P,turn={},skip=()):
    """Лист: детали с поворотами по дереву, как это делает MeshRig."""
    s=C.R.Scene()
    def mat(n):
        r=turn.get(n,(0,0,0)); rx,ry,rz=(math.radians(a) for a in r); X=np.array([[1,0,0],[0,math.cos(rx),-math.sin(rx)],[0,math.sin(rx),math.cos(rx)]]); Y=np.array([[math.cos(ry),0,math.sin(ry)],[0,1,0],[-math.sin(ry),0,math.cos(ry)]]); Z=np.array([[math.cos(rz),-math.sin(rz),0],[math.sin(rz),math.cos(rz),0],[0,0,1]])
        M=Z@Y@X; up=TREE.get(n)
        if up is None: return M,P[n].pivot
        A,o=mat(up); return A@M,o+A@(P[n].pivot-P[up].pivot)
    for n,p in P.items():
        if n in skip: continue
        M,o=mat(n)
        for a,u,v,nn,t,g,al in p.f: s.f.append((M@a+o,M@u,M@v,M@nn,t,g,al))
    return s
if __name__=="__main__":
    D,H,T,W=thaumonaut(),harpoon(),turret(),press()
    bake(D,"thaumonaut",512,"rift"); bake(H,"harpoon",128,"rift"); bake(T,"rift_turret",256,"rift"); bake(W,"rift_press",128,"rift")
    if len(sys.argv)>1:
        page=Image.new("RGB",(1720,1240)); calm={"arm_r":(8,0,4),"arm_l":(8,0,-4),"anchor":(-14,0,0)}
        for i,(yaw,turn,skip) in enumerate(((28,calm,("shards",)),(205,calm,("shards",)),(205,calm,("fluid",)),(-30,{"arm_r":(84,0,0),"arm_l":(-20,0,-6)},("shards",)))): page.paste(pose(D,turn,skip).render(yaw,430,760,12,9,cy=20),(i*430,0))
        page.paste(whole(T,("lens_off","lens_hot")).render(28,430,480,20,16,cy=10),(0,760)); page.paste(whole(T,("lens_off","lens")).render(150,430,480,20,16,cy=10),(430,760)); page.paste(whole(H).render(60,430,480,24,16,cy=0),(860,760)); page.paste(whole(W).render(28,430,480,18,-14,cy=0),(1290,760)); page.save(sys.argv[1])
