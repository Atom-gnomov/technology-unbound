"""Квант-Ихор, скрещивание двух выбранных обликов: кафтан и крылья Архонта, рога, маска и латы Чёрного кванта.

Слово владельца: латы белые. Тёмными бывают только ткань, маска и сапоги.
Запуск: python tools/concepts/ichor_mix.py [номера]; листы ложатся в tools/concepts/out.
"""
from ichor_roots import *
W4=ribs(4); HL=ribs(6,glowrib=ICH); WL=ribs(3,"h",(150,150,152),(250,250,248),(214,214,216)); WG=ribs(4,"h",LINE,(244,244,242),(206,206,206),glowrib=ICH)
VIS=(70,150,255); NIGHT=(76,70,84); GOLD=solid(PIPE,edge=False); TIP=solid(HOT,edge=False,glow=.9)
def night(rgb):
    """Оранжевая ткань оригинала становится чёрной, золотой кант остаётся."""
    m=(rgb[...,0]>90)&(rgb[...,1]<rgb[...,0]*.62)&(rgb[...,2]<60); out=rgb.copy(); out[m]=np.array(NIGHT)*(rgb[m].mean(1,keepdims=True)/92); return out
def core(s,fly,A,o=.9):
    under(s,A,fly,BK); q_body(s,o); q_belt(s,.7)
    for k in(-1,1): q_arm(s,k,A,.8); q_leg(s,k,fly,.6,boot=False)
def shoulders(s,A,big=1.0,pipes=3,lift=0,mat=HL):
    """Ярусные наплечники с выхлопами ихора."""
    for k in(-1,1):
        P(s,on_arm(k,A,7.4,24.4+lift,0),(7.6*big,3.8,8.4),mat,rot=(0,0,(A-24)*k)); P(s,on_arm(k,A,8.4,27.2+lift,0),(5.6*big,2.0,6.8),W4,rot=(0,0,(A-32)*k)); P(s,on_arm(k,A,7.2,22.0+lift,0),(7.6*big,1.0,8.8),PG,rot=(0,0,(A-24)*k))
        for i in range(pipes):
            z=(i-(pipes-1)/2)*2.3; h=4.6+1.6*(abs(z)<1); x=11.4+.8*big; P(s,(k*x,27.0+lift+h/2,z),(1.3,h,1.3),PG,rot=(0,0,-28*k)); lit_(s,(k*(x+h*.33),26.8+lift+h*.98,z),(.9,1.6,.9),HOT,1,rot=(0,0,-28*k))
def gauntlets(s,A,stone="y"):
    for k in(-1,1):
        P(s,on_arm(k,A,6.4,13.4,0),(6.0,5.2,6.2),HL,rot=(0,0,A*k)); P(s,on_arm(k,A,6.4,16.3,0),(6.6,.9,6.8),PG,rot=(0,0,A*k)); gem(s,on_arm(k,A,6.4,14.0,-3.3),1.6,stone)
def greaves(s,fly,m=HL,feet=BL):
    for k in(-1,1):
        p,a=on_leg(k,2.2,8.0,-.2,fly); P(s,p,(4.8,4.4,5.4),m,rot=(a,0,0)); p,a=on_leg(k,2.2,6.0,-3.1,fly); P(s,p,(3.8,3.2,1.4),PG,rot=(a+10,0,0)); gem(s,(p[0],p[1],p[2]-.7),1.6,"r",rot=(a,0,45),set_=False)
        p,a=on_leg(k,2.2,3.2,-.1,fly); P(s,p,(5.2,3.4,5.8),W4,rot=(a,0,0)); p,a=on_leg(k,2.2,.9,-1.0,fly); P(s,p,(5.4,2.0,7.4),feet,rot=(a,0,0)); p,a=on_leg(k,2.2,2.0,-1.0,fly); P(s,p,(5.6,.5,7.6),PG,rot=(a,0,0))
        gem(s,on_leg(k,2.2,3.6,-3.3,fly)[0],1.3,"g")
def chest(s,big=True):
    P(s,(0,20.8,-3.0),(8.4,5.4,1.3),HL); P(s,(0,20.8,-3.9),(4.6,4.6,.9),PG,rot=(0,0,45)); lit_(s,(0,20.8,-4.5),(2.8,2.8,.7),HOT,1,rot=(0,0,45)); gem(s,(0,20.8,-5.0),1.4,"g",set_=False)
def mask(s,helmet=True,grin=True):
    """Белый шлем, внутри золотой арки капюшона тёмное лицо с горящими глазами."""
    if helmet: P(s,(0,28,0),(9.2,9.2,9.2),W4)
    P(s,(0,27.2,-4.9),(6.6,6.6,.8),BL)
    for k in(-1,1):
        lit_(s,(k*1.7,28.3,-5.4),(2.2,1.0,.4),VIS,1,rot=(0,0,14*k))
        for x,y,w,h in((3.9,25.6,1.0,5.0),(3.3,28.7,1.0,1.8),(2.4,30.2,1.6,1.2),(1.0,31.2,2.0,1.1)): P(s,(k*x,y,-5.3),(w,h,1.0),PG)
    if grin:
        for i in range(5): lit_(s,((i-2)*.95,25.0,-5.35),(.45,1.6,.3),ICH,.9)
def horn(s,pts,w0=2.7,w1=.9,m=(W4,PG),tip=HOT):
    """Рог по точкам: кольца плиты и золота, кончик светится."""
    n=len(pts)
    for k in(-1,1):
        for i in range(n-1):
            p,q=np.array(pts[i],float),np.array(pts[i+1],float); v=q-p; L=np.linalg.norm(v); w=w0+(w1-w0)*i/(n-1); c=(p+q)/2
            P(s,(k*c[0],c[1],c[2]),(w,L*1.12,w),m[i%2],rot=(math.degrees(math.asin(np.clip(v[2]/L,-1,1))),0,-k*math.degrees(math.atan2(v[0],v[1]))))
        p=pts[-1]; lit_(s,(k*p[0],p[1],p[2]),(w1,w1*1.7,w1),tip,1)
UP=[(4.4,30.4,0),(6.8,31.6,-.2),(8.9,33.6,-.6),(9.9,36.2,-1.2),(9.7,38.8,-1.8),(8.9,41.0,-2.4)]
BACK=[(3.8,32.2,-1.6),(5.4,34.6,-.8),(6.8,36.8,.8),(7.8,38.6,3.0),(8.8,39.8,5.6),(10.0,41.4,7.6)]
RAM=[(4.2,32.0,1.0),(6.6,34.8,1.6),(9.4,35.8,1.2),(11.6,34.4,0),(12.0,31.8,-1.8),(10.6,30.2,-3.8),(9.0,31.0,-5.6)]
def robe(s,fly,A,col=OR,hood=True,sleeves=True,L=11.5,flare=6,cut=0):
    tint=night if col is NIGHT else None
    for k in(-1,1):
        P(s,(k*3.95,18.3,-2.95),(2.2,11.6,.8),silk(side=("l",) if k>0 else ("r",),hem=False,seed=k,col=col)); P(s,(k*4.8,18.3,.1),(.7,11.8,5.8),silk(hem=False,seed=k+4,col=col))
        if sleeves: P(s,(6*k,18,0),(6.0,12.8,6.0),uvpaint(I1,40,16,4,12,4,mirror=k>0,mul=tint),rot=(0,0,A*k),pivot=(5*k,23,0))
    P(s,(0,18.3,3.1),(9.8,12,.8),silk(hem=False,seed=8,col=col)); P(s,(0,12.4,0),(10.4,1.5,6.6),BL); P(s,(0,12.4,-3.4),(2.6,2.4,.7),PG); gem(s,(0,12.4,-3.8),1.2,"g",set_=False)
    tails(s,fly,L,flare,col,cut)
    if hood:
        P(s,(0,28.2,.3),(10.3,10.3,10.3),uvpaint(I1,0,0,8,8,8,mul=tint)); P(s,(0,30.4,6.0),(6.0,5.0,2.0),silk(hem=False,seed=5,col=col))
def tails(s,fly,L,flare,col,cut=0,front=True):
    f=16 if fly else 0
    for k in(-1,1):
        if front: P(s,(k*4.0,12.6-L/2,-3.1),(3.0,L,.6),silk(side=("l",) if k>0 else ("r",),seed=k,cut=cut,col=col),rot=(f*.3+2,0,(flare+f*.5)*k),pivot=(k*3.6,12.6,-2.8))
        P(s,(k*5.4,12.6-L/2,.2),(.6,L,6.2),silk(seed=k+3,cut=cut,col=col),rot=(0,0,(flare+2+f*.9)*k),pivot=(k*5.0,12.6,0))
    for i,(x,w) in enumerate(((-3.3,4),(3.3,4),(0,3.6))): P(s,(x,12.1-L/2,3.3+.25*(i==2)),(w,L+1.5*(i==2),.6),silk(seed=i+7,cut=cut,col=col),rot=(-6-f*1.6,0,x*(1+f*.12)),pivot=(x,12.6,3.0))
def wings(s,fly,n=7,paint=WL,tip=GOLD,hi=48,lo=-30,L0=18,L1=9.5,rest=(-42,-84),restL=(14.5,10),y=23.2,w=2.7,z=4.8,bone=True):
    for k in(-1,1):
        for i in range(n):
            f=i/max(1,n-1)
            if fly: ang=hi+(lo-hi)*f; L=L0+(L1-L0)*f; root=(2.6+.8*f,y-4.4*f)
            else: ang=rest[0]+(rest[1]-rest[0])*f; L=restL[0]+(restL[1]-restL[0])*f; root=(2.8+.5*i,y+1-1.1*i)
            feather(s,root,ang,L,w,k,z+.22*i,paint,tip,seed=i)
        if bone: g=hi if fly else rest[0]; a=math.radians(g); P(s,(k*(2.6+4.6*math.cos(a)),y+.4+4.6*math.sin(a),z-.4),(10,1.8,1.4),PG,rot=(0,0,g*k))
def scarf(s,fly,col=OR,n=6):
    P(s,(0,23.9,0),(11.0,2.0,8.0),silk(seed=1,col=col)); P(s,(1.8,23.0,-4.1),(5.4,2.0,1.4),silk(seed=2,col=col),rot=(0,0,-14))
    for k in(-1,1):
        for i in range(n):
            y,z=(23-1.0*i,6+2.7*i) if fly else (23.0-3.0*i,5.0+.5*i+.5*math.sin(i*1.7))
            P(s,(k*(2.9+.35*i),y,z),(4.4-.2*i,3.6,.6),silk(seed=0,hem=False,cut=2 if i==n-1 else 0,side=("l","r"),col=col),rot=(-66 if fly else -8,0,4*k),seed=1)
def back(s): P(s,(0,20,4.4),(4.4,7.4,1.8),ribs(3,core=("b",GEM["g"],2)))

def horned(fly=False):
    """Архонт, надевший латы Чёрного кванта: всё сразу."""
    s=Scene(); A=20 if fly else 8; core(s,fly,A); chest(s); robe(s,fly,A,sleeves=False); shoulders(s,A,.9); gauntlets(s,A); greaves(s,fly)
    mask(s,False); horn(s,UP); gem(s,(0,32.8,-5.4),2.0,"b"); back(s); wings(s,fly); return s
def nightcoat(fly=False):
    """Белые латы под чёрным кафтаном."""
    s=Scene(); A=18 if fly else 7; core(s,fly,A); chest(s); robe(s,fly,A,NIGHT,L=12); greaves(s,fly)
    for k in(-1,1): P(s,(k*6.2,24.6,0),(6.8,1.8,7.6),HL,rot=(0,0,-14*k)); P(s,(k*7.0,25.9,0),(4.8,1.3,6.0),PG,rot=(0,0,-14*k)); P(s,on_arm(k,A,6.3,12.6,0),(5.6,3.2,5.8),HL,rot=(0,0,A*k))
    q_head(s,1.0); horn(s,BACK,2.6); gem(s,(0,32.6,-5.3),2.0,"b"); back(s); wings(s,fly,paint=WG,tip=TIP); 
    for k in(-1,1):
        for i in range(3): P(s,(k*(3.4+.3*i),23.4-3.4*i,-3.75-.1*i),(1.6,3.6,.5),silk(seed=3,hem=i==2,side=("l","r")),rot=(0,0,2*k))
    return s
def dragon(fly=False):
    """Крылья из ихорной ткани, натянутой на белые рёбра кванта."""
    s=Scene(); A=26 if fly else 9; core(s,fly,A); chest(s); shoulders(s,A,.8,0); gauntlets(s,A); greaves(s,fly); mask(s); horn(s,BACK,3.0); gem(s,(0,32.8,-5.4),2.0,"b"); P(s,(0,12.4,0),(9.8,1.6,6.2),PG); back(s)
    for i in range(4): P(s,(0,33.4-.5*i,-2.6+2.4*i),(1.1,2.6+.5*(i%2),1.8),PG,rot=(-24,0,0))
    sh=np.array((3.4,23.4)); Y=lambda a,L:np.array((math.cos(math.radians(a))*L,math.sin(math.radians(a))*L))
    wrist=sh+(Y(56,9.5) if fly else Y(66,8.5)); F=[(34,15.5),(8,15),(-20,13.5),(-48,11.5)] if fly else [(-66,17),(-74,17.5),(-82,17),(-90,15.5)]
    ends=[wrist+Y(a,L) for a,L in F]+[np.array((3.2,13.0))]; z0=5.4
    def bar(k,p,q,w,m,z):
        v=q-p; P(s,(k*(p+q)[0]/2,(p+q)[1]/2,z),(np.linalg.norm(v)+.6,w,w*.8),m,rot=(0,0,math.degrees(math.atan2(v[1],k*v[0]))))
    for k in(-1,1):
        bar(k,sh,wrist,2.0,W4,z0); lit_(s,(k*wrist[0],wrist[1]+1.4,z0),(1.1,2.4,1.1),HOT,1)
        for i,e in enumerate(ends[:-1]): bar(k,wrist,e,1.15,W4 if i else HL,z0+.05*i); lit_(s,(k*e[0],e[1],z0+.05*i),(1,1,1),HOT,1,rot=(0,0,45))
        # перепонка: полосы ткани между соседними рёбрами, край провисает
        for i in range(len(ends)-1):
            a,b=ends[i],ends[i+1]; org=wrist if i<3 else (wrist+sh)/2
            n=9
            for j in range(n):
                t=(j+.5)/n; sag=1-.24*math.sin(math.pi*t); e=org+(a+(b-a)*t-org)*sag; v=e-org; L=np.linalg.norm(v); wd=np.linalg.norm(b-a)/n
                for m in range(4):
                    c=org+v*(m+.5)/4; P(s,(k*c[0],c[1],z0+.45+.02*j+.01*m),(L/4*1.04,max(.8,wd*(m+1)/4*1.35),.3),silk(seed=1,hem=False,col=OR if m<3 else ORL),rot=(0,0,math.degrees(math.atan2(v[1],k*v[0]))))
    f=30 if fly else 0
    for i in range(6): P(s,(0,11.5-(1.0 if fly else 1.7)*i,4.0+(2.5 if fly else 1.5)*i),(3.4-.45*i,2.4,2.8),W4 if i%2==0 else PG,rot=(40-f,0,0))
    P(s,(0,(6 if fly else 2.2),(19 if fly else 13.4)),(3.2,1.0,3.2),GOLD,rot=(0,45,0)); flames(s,fly,[(-2.4,-.8,.8),(2.4,-.8,.8)],5); return s
def sixwings(fly=False):
    """Шесть крыльев, рога сходятся в кольцо над головой."""
    s=Scene(); A=24 if fly else 7; core(s,fly,A); chest(s); gauntlets(s,A); greaves(s,fly); P(s,(0,12.4,0),(10.0,1.6,6.4),PG); mask(s,True,False); back(s); gem(s,(0,32.8,-5.4),2.0,"b")
    for k in(-1,1): P(s,(k*6.4,24.8,0),(6.6,2.2,7.4),HL,rot=(0,0,-14*k)); P(s,(k*6.6,23.4,0),(7.0,.8,7.8),PG,rot=(0,0,-14*k)); P(s,on_arm(k,A,6.2,19.4,0),(5.6,4.0,5.8),silk(seed=k),rot=(0,0,A*k)); P(s,(k*4.95,27.4,.6),(.9,9.4,8.6),silk(seed=k)); 
    P(s,(0,33.0,.8),(10.6,1.0,8.6),silk(seed=2,hem=False)); P(s,(0,27.6,5.2),(10.6,10.4,.9),silk(seed=3))
    ring=[(max(1.2,7.4*math.sin(math.pi*(.18+.72*j/7))),38.4-7.4*math.cos(math.pi*(.18+.72*j/7)),.6) for j in range(8)]; horn(s,ring,2.4,1.0)
    lit_(s,(0,39.4,.6),(2.6,2.6,1.4),GEM["g"],1,rot=(0,0,45)); P(s,(0,39.4,.9),(3.8,3.8,.8),PG,rot=(0,0,45))
    P(s,(0,6.6,-3.4),(4.0,10.4,.6),silk(side=("l","r"),seed=1),rot=(3,0,0)); tails(s,fly,11,4,OR,front=False)
    if fly:
        wings(s,1,5,WG,TIP,72,44,19,16,y=25.4,z=5.6,bone=False); wings(s,1,5,WL,GOLD,28,-2,19,15,y=22.6,z=4.8); wings(s,1,5,WG,TIP,-18,-48,15,10,y=19.4,z=5.6,bone=False)
    else:
        wings(s,0,4,WG,TIP,rest=(62,40),restL=(14,11),y=24,z=5.6,bone=False); wings(s,0,5,WL,GOLD,rest=(-46,-70),restL=(15,12),y=23,z=4.8); wings(s,0,4,WG,TIP,rest=(-70,-86),restL=(17,15),y=19,z=6.2,bone=False)
    return s
def warlord(fly=False):
    """Самый тяжёлый: башенные наплечники, бараньи рога, плащ вместо крыльев."""
    s=Scene(); A=24 if fly else 13; core(s,fly,A,1.2); P(s,(0,19.4,0),(10.4,9.0,7.0),W4); 
    P(s,(0,20.8,-3.8),(9.6,6.0,1.3),HL); P(s,(0,20.8,-4.7),(5.4,5.4,.9),PG,rot=(0,0,45)); lit_(s,(0,20.8,-5.3),(3.4,3.4,.7),HOT,1,rot=(0,0,45)); gem(s,(0,20.8,-5.8),1.7,"g",set_=False)
    shoulders(s,A,1.25,0,-.6); 
    for k in(-1,1): P(s,on_arm(k,A,8.0,20.2,0),(6.8,3.0,7.4),W4,rot=(0,0,(A-12)*k)); P(s,on_arm(k,A,6.6,12.8,0),(7.4,6.8,7.6),HL,rot=(0,0,A*k)); P(s,on_arm(k,A,6.6,16.5,0),(8.0,1.0,8.2),PG,rot=(0,0,A*k)); gem(s,on_arm(k,A,6.8,13.4,-4.0),2.2,"y"); P(s,(k*5.2,9.8,0),(2.0,6.4,7.0),HL,rot=(0,0,10*k)); P(s,(k*5.8,6.4,0),(2.4,.9,7.4),PG,rot=(0,0,10*k))
    greaves(s,fly); mask(s); horn(s,RAM,3.6,1.3); gem(s,(0,32.8,-5.4),2.2,"b"); P(s,(0,33.4,1.4),(2.0,2.2,7.0),PG); P(s,(0,12.8,0),(10.8,2.0,7.4),BL); gem(s,(0,12.8,-3.9),2.0,"r"); P(s,(0,7.6,-3.9),(4.0,8.6,.7),silk(side=("l","r"),seed=1,cut=2),rot=(3,0,0))
    P(s,(0,25.0,2.0),(15.0,2.4,6.4),silk(seed=4,hem=False)); P(s,(0,25.4,5.0),(14.0,1.4,1.4),PG)
    for i in range(9):
        x=(i-4)*1.75; L=24+(i%2)*1.2; n=6; prev=np.array((24.8,5.0))
        for j in range(n):
            a=math.radians((8+4*math.sin(j*1.1)) if not fly else 40+9*j); st=L/n; nx=prev+np.array((-math.cos(a)*st,math.sin(a)*st)); c=(prev+nx)/2
            P(s,(x*(1+.05*j*(2.2 if fly else 1)),c[0],c[1]+.3*(i%2)),(1.95*(1+.05*j*(2.2 if fly else 1)),st*1.1,.6),silk(seed=i*3,hem=j==n-1,cut=0,col=OR if i%2 else (172,84,4)),rot=(-math.degrees(a),0,0),seed=i); prev=nx
    flames(s,fly,[(-2.4,-.8,.8),(2.4,-.8,.8)],7); return s
def closed(fly=False):
    """Стоя закрытая ряса; в полёте распахивается, и выходят латы и крылья. Выбран владельцем, рога убраны по его слову."""
    s=Scene(); A=24 if fly else 8; core(s,fly,A)
    if not fly:
        robe(s,fly,A,L=12,flare=5); q_head(s,.8); P(s,(0,18.2,-3.3),(6.4,11.4,.7),silk(seed=6,hem=False)); P(s,(0,18.2,-3.75),(1.2,11.4,.4),PG); P(s,(0,6.6,-3.6),(6.4,11.4,.7),silk(seed=6),rot=(2,0,0))
        P(s,(0,33.4,2.6),(7.8,2.2,5.6),silk(hem=False,seed=3)); gem(s,(0,32.4,-5.3),2.0,"b"); gem(s,(0,20.8,-4.0),2.2,"g")
        for k in(-1,1): P(s,(k*5.8,24.7,0),(6.6,1.6,7.2),HL,rot=(0,0,-15*k)); boot(s,k,fly,W4); P(s,on_arm(k,A,6.2,12.4,0),(4.8,3.0,5.0),HL,rot=(0,0,A*k)); P(s,(k*2.4,18.6,4.3),(3.0,13.0,1.4),WL,rot=(0,0,5*k)); P(s,(k*2.6,24.8,4.3),(3.6,1.6,2.0),PG)
        for y in(22,18,14.8): lit_(s,(0,y-1.4,-4.0),(.5,.9,.2),HOT,1)
        return s
    chest(s); shoulders(s,A,.9); gauntlets(s,A); greaves(s,fly); mask(s); gem(s,(0,32.8,-5.4),2.0,"b"); back(s); robe(s,fly,A,hood=False,sleeves=False,L=13,flare=15); wings(s,fly,9,WG,TIP,60,-34,19,10)
    P(s,(0,25.0,4.6),(9.4,4.6,2.4),silk(seed=5),rot=(-20,0,0)); flames(s,fly,[(-2.4,-.8,.8),(2.4,-.8,.8)],6); return s
LIST=[
 (horned,"1. Рогатый Архонт","Прямая смесь: белые латы, рога и маска, поверх кафтан, за спиной крылья",9.0,21.5),
 (nightcoat,"2. Чёрный кафтан","Белые латы под чёрной тканью с золотым кантом, рога назад, перья налиты ихором",9.4,20.5),
 (dragon,"3. Дракон","Ихорная ткань натянута на белые рёбра кванта: перепончатые крылья и хвост",7.9,21.5),
 (sixwings,"4. Шестикрылый","Рога сходятся в кольцо с зелёным ядром, в полёте раскрыты три пары крыльев",8.4,22.5),
 (warlord,"5. Воевода","Самые тяжёлые латы: башенные наплечники, бараньи рога, плащ вместо крыльев",9.2,20.0),
 (closed,"6. Превращение","На земле закрытая ряса. В полёте распахивается: латы, маска и огненные крылья",8.8,21.0)]
if __name__=="__main__":
    only=sys.argv[1:]; O=HERE+"/out/"
    for n,(make,title,sub,scale,cy) in enumerate(LIST):
        if not only or str(n+1) in only: sheet(make,title,sub,O+"mix%d.png"%(n+1),cy=cy,scale=scale)
    for i in range(2):
        rows=[Image.open(O+"mix%d.png"%(i*3+j+1)) for j in range(3)]; page=Image.new("RGB",(rows[0].width,sum(r.height for r in rows)))
        for j,r in enumerate(rows): page.paste(r,(0,j*rows[0].height))
        page.save(O+"mix_page%d.png"%(i+1))
