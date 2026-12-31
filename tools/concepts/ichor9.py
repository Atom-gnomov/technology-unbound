"""Ещё девять эскизов Квант-Ихорной брони: владелец сомневается в механическом змее.

Везде квант виден белой плитой, синим визором и зелёными жилками, ихор - золотом и светом.
Запуск: python tools/concepts/ichor9.py, три листа по три ложатся в tools/concepts/out.
"""
from ichor import *
def panel(base,seam=.80):
    """Гладкая плита: ровный тон, расшивка по краю и пара заклёпок, без ряби."""
    a=np.zeros((16,16,3))+np.array(base,float); rs=np.random.RandomState(5); a+=rs.randint(-3,4,(16,16,1))
    a[7]*=seam; a[8]*=1.06
    for x,y in((2,2),(13,2),(2,13),(13,13)): a[y,x]*=.66
    return np.clip(a,0,255)
white=panel((206,205,198))
silk=np.zeros((16,16,3))+np.array((206,142,48),float)
for x,d in enumerate((.90,.96,1.03,1.10,1.06,.98,.90,.86,.92,1.0,1.08,1.12,1.04,.96,.90,.88)): silk[:,x]*=d
cloth=np.clip(silk,0,255); clothD=cloth*.66
brass=tile(TC+"blocks/goldbase.png",mul=(.92,.74,.46))
night=tile(IC+"blocks/iridium_storage_box.png",mul=(.30,.30,.38),add=-4)
VIS=(70,150,255); VEIN=(70,240,110); PALE=(255,250,225)
def lit(s,c,size,col,g=.9,**kw): s.box(c,size,flat(col),glow=g,bevel=False,**kw)
def veins(w,h,x=1,col=VEIN): return [(x,y,col,.85) for y in range(1,round(h*S)-1) if y%5]
def visor(s,y=28.4,z=-4.4,w=6.6,h=1.3):
    s.box((0,y,z),(w+.8,h+.8,.6),night); lit(s,(0,y,z-.35),(w,h,.3),VIS,.95)
def base(s,fly,mat=white,trim=gold,head=True,limbs=True,spread=14):
    A=spread if fly else 6
    figure(s,suit,A,0,fly,head)
    if limbs: quant_limbs(s,A,fly,mat,trim)
    s.box((0,19.8,0),(9.0,7.6,5.2),mat,marks={"f":veins(9,7.6,3)+veins(9,7.6,14),"b":veins(9,7.6,9)}); s.box((0,14.2,0),(8.6,3.4,4.8),grey); s.box((0,12.2,0),(9.2,1.4,5.4),trim)
    return A
def jets(s,fly,pts,n=6):
    if not fly: return
    for x,y,z in pts:
        for i in range(n): lit(s,(x,y-1.6*i,z+.25*i),(2.4-.3*i,1.5,2.4-.3*i),HOT if i<2 else ICH,.95-.1*i,rot=(0,45,0),alpha=.95-.11*i)
def wheel(s,c,r,n,mat,phase=0,th=1.1,teeth=True,glow=0,depth=.8):
    cx,cy,cz=c
    for i in range(n):
        a=2*math.pi*i/n+phase; deg=math.degrees(a)
        s.box((cx+r*math.cos(a),cy+r*math.sin(a),cz),(th,2*math.pi*r/n*1.08,depth),mat,rot=(0,0,deg),glow=glow,bevel=not glow)
        if teeth and i%2==0: s.box((cx+(r+th)*math.cos(a),cy+(r+th)*math.sin(a),cz),(th,th*1.1,depth*.9),mat,rot=(0,0,deg))

def halo(fly=False):
    s=Scene(); base(s,fly)
    s.box((0,28,0),(8.7,8.7,8.7),white); visor(s); s.box((0,31.6,-4.5),(5.2,1.2,.6),gold); lit(s,(0,31.6,-4.9),(1.0,1.0,.3),PALE,1,rot=(0,0,45))
    wheel(s,(0,28,5.6),8.4,24,gold,teeth=False,th=1.3); wheel(s,(0,28,5.9),7.0,20,lava,teeth=False,th=.7,glow=.75,depth=.4)
    for i in range(8):
        a=math.pi*i/4+math.pi/8; r=12.8 if fly else 10.4; L=5.2 if i%2 else 3.6
        if fly: L*=1.5; r+=1.6
        s.box((r*math.cos(a),28+r*math.sin(a),5.6),(L,1.3,.7),gold if i%2 else white,rot=(0,0,math.degrees(a))); lit(s,((r+L/2+.7)*math.cos(a),28+(r+L/2+.7)*math.sin(a),5.6),(.9,.9,.6),HOT,rot=(0,0,45))
    s.box((0,20.4,-2.9),(3.2,3.2,.8),gold,rot=(0,0,45)); lit(s,(0,20.4,-3.4),(1.8,1.8,.5),PALE,1,rot=(0,0,45))
    for k in(-1,1): s.box((k*5.6,24.3,0),(4.4,1.5,5.8),white,rot=(0,0,-9*k)); s.box((k*5.8,25.3,0),(3.0,.7,4.6),gold,rot=(0,0,-9*k))
    jets(s,fly,[(-2,-.5,.6),(2,-.5,.6)])
    return s

def paladin(fly=False):
    s=Scene(); A=base(s,fly,spread=18)
    s.box((0,20.4,-.2),(10.6,8.0,6.4),white,marks={"f":veins(10.6,8,2)+veins(10.6,8,18)}); s.box((0,20.6,-3.6),(2.0,6.6,.7),gold); s.box((0,22.0,-3.7),(6.2,1.8,.7),gold); lit(s,(0,22.0,-4.2),(1.3,1.3,.4),HOT,1,rot=(0,0,45))
    for k in(-1,1):
        for i,(x,y,w,h,d) in enumerate(((7.6,24.0,7.0,3.6,8.0),(8.6,26.4,5.6,1.8,7.0),(9.4,28.0,3.0,1.6,5.0))):
            s.box((k*x,y,0),(w,h,d),white if i<2 else gold,rot=(0,0,-12*k),seed=i+k); s.box((k*x,y-h/2,0),(w+.4,.6,d+.4),gold,rot=(0,0,-12*k))
        lit(s,(k*8.0,23.8,-4.2),(1.4,1.4,.4),VEIN,.9,rot=(0,0,45))
        s.box(on_leg(k,2.3,6.4,-2.9,fly)[0],(4.6,3.4,1.0),gold,rot=(on_leg(k,2.3,6.4,0,fly)[1],0,0))
    s.box((0,28.2,0),(9.2,9.6,9.2),white); s.box((0,28.0,-4.8),(1.2,7.8,.6),gold); visor(s,29.0,-4.8,7.0,1.1); s.box((0,33.6,0),(3.2,1.4,9.6),gold)
    for i in range(7): s.box((0,35.2+[0,1.2,2.0,2.4,2.0,1.0,0][i],-3.6+1.3*i),(1.4,3.0,1.2),cloth,seed=i)
    s.box((0,8.6,-3.3),(3.8,8.2,.6),cloth,marks={"f":veins(3.8,8.2,4,HOT)})
    for x in range(-4,5):
        h=19+(x%3); s.box((x*1.45,23.5-h/2,4.2+(2.4 if fly else .3)+.2*abs(x)),(1.5,h,.6),cloth if x%2 else clothD,rot=(22 if fly else 4,0,(2.5 if fly else .8)*x),pivot=(x*1.45,23.5,4),seed=x)
    jets(s,fly,[(-3,1,2.5),(3,1,2.5)],7)
    return s

def pharaoh(fly=False):
    s=Scene(); A=base(s,fly,spread=64,trim=gold)
    s.box((0,28,0),(8.6,8.6,8.6),gold); s.box((0,27.4,-4.5),(6.8,7.0,.7),brass); visor(s,28.8,-4.9,5.8,1.0); s.box((0,23.2,-4.6),(1.8,3.4,.9),gold); s.box((0,21.6,-4.6),(2.4,.9,1.1),night)
    s.box((0,32.9,.2),(10.2,1.6,9.8),gold); s.box((0,31.6,-4.9),(1.2,2.6,.9),white); lit(s,(0,33.2,-5.2),(1.1,1.1,.4),VEIN,1,rot=(0,0,45))
    for k in(-1,1):
        for i in range(8):
            y=32.0-1.35*i; s.box((k*(5.0+.22*i),y,.4),(1.8+.14*i,1.25,8.4-.3*i),gold if i%2==0 else night,marks={"f":[(x,1,VIS,.7) for x in range(1,3)]} if i%2 else None,seed=i)
        for i in range(5): s.box((k*(4.2),22.6-1.2*i,-3.0),(2.4,1.1,.8),gold if i%2==0 else night,seed=i)
    for i,(w,y,m) in enumerate(((12.6,23.8,gold),(10.8,22.7,night),(9.0,21.6,gold),(6.6,20.6,white))): s.box((0,y,-2.7-.12*i),(w,1.1,.8),m,seed=i)
    lit(s,(0,19.0,-3.2),(2.0,2.0,.5),HOT,1,rot=(0,0,45))
    for x,w,h in((0,3.2,8.6),(-2.9,2.4,6.2),(2.9,2.4,6.2)):
        s.box((x,11.6-h/2,-3.0),(w,h,.7),gold if x==0 else white,marks={"f":[(i,y,VIS if y%4<2 else ICH,.8) for i in(2,3) for y in range(1,round(h*S)-1)]} if x==0 else None)
    for k in(-1,1):
        n=9 if fly else 5
        for i in range(n):
            t=i/(n-1); x,y=6.6+1.2*(i%2), 22-11*t
            L=(11.5-5*t) if fly else (5.4-1.6*t)
            c=on_arm(k,A,x+(L/2 if fly else .9),y,1.6+.12*i)
            s.box(c,(L,1.5,.5),gold if i%3 else white,rot=(0,0,k*(A-24*t-6) if fly else k*(A-72)),marks={"f":[(j,1,HOT if j%4<2 else ICH,.85) for j in range(2,round(L*S)-2)]},seed=i)
    jets(s,fly,[(-2,-.5,.6),(2,-.5,.6)],4)
    return s

def diver(fly=False):
    s=Scene(); A=base(s,fly,spread=12,head=False)
    s.box((0,27.8,0),(6.6,6.8,6.6),grey); visor(s,28.6,-3.4,4.8,1.6); lit(s,(0,25.9,-3.45),(3.0,.7,.3),VEIN)
    s.box((0,28.4,0),(10.8,10.4,10.8),flat((150,200,255)),alpha=.13,bevel=False)
    for x in(-5.4,5.4):
        for z in(-5.4,5.4): s.box((x,28.4,z),(.9,10.4,.9),gold)
    for y in(23.3,33.6):
        for z in(-5.4,5.4): s.box((0,y,z),(11.6,.9,.9),gold)
        for x in(-5.4,5.4): s.box((x,y,0),(.9,.9,11.6),gold)
    s.box((0,23.0,0),(11.0,1.2,9.0),brass); s.box((0,34.8,0),(4.0,1.4,4.0),white); lit(s,(0,36.2,0),(1.4,1.4,1.4),HOT,1,rot=(35,45,0))
    s.box((0,18.8,3.8),(9.6,11.0,2.0),grey)
    for k in(-1,1):
        s.box((k*3.0,19.4,6.6),(4.0,11.0,4.0),brass); s.box((k*3.0,19.6,6.6),(4.4,6.6,4.4),flat((255,232,190)),alpha=.18,bevel=False); lit(s,(k*3.0,18.6,8.7),(2.2,5.6,.5),ICH,.8)
        s.box((k*3.0,25.6,6.6),(2.6,1.6,2.6),white); s.box((k*3.0,13.2,6.6),(3.0,1.8,3.0),night)
        for i in range(9):
            t=i/8; lit(s,(k*(4.6+2.6*math.sin(t*2.4)),25.0-10*t,5.4-7.4*t*t),(1.2,1.4,1.2),HOT if i%3==0 else ICH,.6,rot=(20*i,0,0))
        for y in(9.2,3.0): p,a=on_leg(k,2.3,y,-.1,fly); s.box(p,(5.4,1.5,6.0),brass,rot=(a,0,0))
        p,a=on_leg(k,2.3,.9,-.8,fly); s.box(p,(5.6,2.6,7.4),night,rot=(a,0,0))
        c=on_arm(k,A,6.3,12.6,0); s.box(c,(5.8,2.4,6.0),brass,rot=(0,0,A*k))
    s.box((0,20.6,-3.0),(4.2,4.2,.9),brass,rot=(0,0,45)); lit(s,(0,20.6,-3.6),(2.2,2.2,.4),PALE,1,rot=(0,0,45))
    jets(s,fly,[(-3,11.0,6.6),(3,11.0,6.6)],7)
    return s

def alchemist(fly=False):
    s=Scene(); A=base(s,fly,mat=night,trim=gold,spread=24,head=False)
    s.box((0,27.6,.4),(7.0,7.4,6.8),night)
    for k in(-1,1): lit(s,(k*1.7,28.2,-3.2),(1.8,.9,.4),VIS,1)
    s.box((0,25.4,-3.2),(4.0,2.4,.8),gold); lit(s,(0,25.4,-3.7),(.9,1.7,.3),ICH)
    s.box((0,32.2,0),(10.0,2.0,9.6),cloth); s.box((0,33.6,1.2),(7.4,1.6,7.2),cloth,seed=2); s.box((0,34.6,3.4),(4.0,1.4,4.0),cloth,seed=4)
    for k in(-1,1): s.box((k*4.7,27.6,.4),(1.2,8.0,9.0),cloth,seed=k); s.box((k*4.7,27.6,-4.0),(1.4,8.2,.7),gold)
    s.box((0,31.4,-4.1),(8.4,.9,.8),gold); s.box((0,27.8,4.6),(9.6,8.0,1.2),cloth,seed=7)
    for k in(-1,1):
        o=9 if fly else 0
        s.box((k*3.4,8.8,-2.9),(3.2,12.6,.8),cloth,rot=(3-o,0,(6+o)*k),pivot=(k*3,15,-2.9),seed=k,marks={"f":veins(3.2,12.6,0 if k>0 else 5,HOT)})
        s.box((k*4.8,8.8,.4),(1.0,12.6,6.2),cloth,rot=(0,0,(7+1.6*o)*k),pivot=(k*4.4,15,0),seed=k+3)
        s.box((k*5.4,24.2,0),(5.0,2.0,6.6),cloth,rot=(0,0,-14*k)); s.box((k*5.6,23.0,0),(5.4,.6,7.0),gold,rot=(0,0,-14*k))
        s.box(on_arm(k,A,6.6,13.4,0),(6.0,3.0,6.2),cloth,rot=(0,0,A*k),seed=k+9)
    for x,h in((-2.8,5),(0,8),(2.8,5)): s.box((x,11-h/2,3.6),(2.8,h+9,.8),cloth,rot=(-5 if not fly else 20,0,x*(1.4 if fly else .6)),pivot=(x,15,3.6),seed=x)
    for i,x in enumerate((-3.4,-1.2,1.2,3.4)):
        lit(s,(x,10.6,-3.4),(1.3,2.2,1.0),(ICH,VEIN,VIS,HOT)[i],.8); s.box((x,12.0,-3.4),(.8,.6,.8),brass)
    for i in range(6):
        a=math.pi*i/3+.4; R=13.0 if fly else 9.6; y=(19+5*math.sin(a*2)) if fly else 21+1.5*math.sin(a*2)
        if not fly and i%2: continue
        c=(R*math.cos(a),y,R*.7*math.sin(a)); col=(ICH,VEIN,VIS)[i%3]
        lit(s,c,(2.2,2.6,2.2),col,.7,rot=(10,30*i,14)); s.box(c,(3.0,3.4,3.0),flat((220,235,255)),alpha=.16,bevel=False,rot=(10,30*i,14)); s.box((c[0],c[1]+2.2,c[2]),(1.2,1.2,1.2),brass,rot=(10,30*i,14))
    return s

def seraph(fly=False):
    s=Scene(); A=16 if fly else 5; figure(s,white,A,0,fly,False)
    s.box((0,19.6,0),(8.8,7.8,4.9),white,marks={"f":[(x,y,VEIN,.85) for y in range(2,14) for x in (9-y//2,8+y//2) ],"b":veins(8.8,7.8,8,HOT)+veins(8.8,7.8,9,HOT)})
    lit(s,(0,19.6,-2.9),(1.8,1.8,.5),PALE,1,rot=(0,0,45)); s.box((0,12.4,0),(8.6,.9,4.8),gold)
    for k in(-1,1):
        s.box(on_arm(k,A,6.1,12.2,0),(4.3,1.0,4.6),gold,rot=(0,0,A*k)); lit(s,on_arm(k,A,8.2,17,0),(.3,9,1.0),ICH,.85,rot=(0,0,A*k))
        for y in(8,3): p,a=on_leg(k,2.05,y,-2.2,fly); lit(s,p,(.8,3.6,.4),HOT if y==8 else VIS,.85,rot=(a,0,0))
    s.box((0,28,0),(8.2,8.4,8.2),white); s.box((0,28,-4.2),(6.6,7.0,.5),night); lit(s,(0,28.6,-4.5),(5.6,.7,.3),VIS,1); lit(s,(0,27.0,-4.5),(.7,3.4,.3),VIS,.9)
    wheel(s,(0,35.4,0),0,1,gold,teeth=False)
    for i in range(12):
        a=2*math.pi*i/12; lit(s,(4.2*math.cos(a),34.4,4.2*math.sin(a)),(2.1,.6,.9),HOT,.95,rot=(0,90-math.degrees(a),0))
    for k in(-1,1):
        for i in range(3):
            if fly: ang=(52,14,-26)[i]; L=(17,14,11)[i]; root=(3.6,22.5-3.2*i)
            else: ang=(-66,-76,-86)[i]; L=(15,13,11)[i]; root=(4.0+1.0*i,22-1.4*i)
            a=math.radians(ang); gap=2.4 if fly else .8
            c=(k*(root[0]+math.cos(a)*(L/2+gap)),root[1]+math.sin(a)*(L/2+gap),4.6+.9*i)
            s.box(c,(L,2.4,.5),white,rot=(0,0,k*ang if k>0 else 180-ang),marks={"f":[(j,2,HOT if j%5<2 else ICH,.9) for j in range(2,round(L*S)-2)],"b":[(j,2,ICH,.9) for j in range(2,round(L*S)-2)]},seed=i)
            s.box((c[0],c[1],c[2]-.4),(L*.55,.7,.4),gold,rot=(0,0,k*ang if k>0 else 180-ang))
    jets(s,fly,[(-2,-.5,.6),(2,-.5,.6)],4)
    return s

def clockwork(fly=False):
    s=Scene(); A=base(s,fly,mat=brass,trim=gold,spread=20); t=.35 if fly else 0
    wheel(s,(0,21.5,4.6),7.6,22,brass,t); wheel(s,(0,21.5,4.6),2.4,10,gold,-t)
    for i in range(6): a=math.pi*i/3+t; beam(s,(0,21.5,4.6),(7.0*math.cos(a),21.5+7.0*math.sin(a),4.6),.8,brass)
    for x,y,r,n in((-9.6,29.0,3.6,12),(9.0,31.0,2.6,10),(8.6,13.0,3.0,11)):
        if fly: x*=1.55; y+=1
        wheel(s,(x,y,5.4),r,n,gold,t*3); lit(s,(x,y,5.4),(1.2,1.2,1.2),ICH)
    s.box((0,28,0),(8.5,8.5,8.5),brass); s.box((0,32.8,0),(9.4,1.2,9.4),gold); s.box((0,34.6,0),(6.4,2.6,6.4),night); s.box((0,36.2,0),(7.4,.7,7.4),gold)
    wheel(s,(1.9,28.4,-4.8),1.9,10,gold,teeth=False,th=.8); lit(s,(1.9,28.4,-4.9),(2.4,2.4,.4),VIS,.95); lit(s,(-2.1,28.4,-4.5),(2.0,.8,.4),VEIN,1)
    for x in range(-3,4): s.box((x*.9,25.3,-4.6),(.5,2.2,.5),night)
    s.box((0,20.4,-2.9),(6.0,6.0,.6),night); wheel(s,(0,20.4,-3.5),2.4,12,gold,t,th=.7,depth=.5); lit(s,(0,20.4,-3.6),(1.8,1.8,.5),PALE,1,rot=(0,0,45))
    beam(s,(0,20.4,-4.1),(0,23.0,-4.1),.4,white); beam(s,(0,20.4,-4.1),(1.7,19.6,-4.1),.4,white)
    for k in(-1,1):
        wheel(s,(k*7.0,24.6,-.6),2.8,11,gold,k*t*2); s.box((k*6.0,24.0,.8),(4.6,2.2,4.4),brass); lit(s,(k*7.0,24.6,-1.2),(1.0,1.0,.4),VEIN)
        p,a=on_leg(k,4.6,6.2,0,fly); s.box(p,(.8,3.6,3.6),gold,rot=(a+45,0,0))
    jets(s,fly,[(-2,-.5,.6),(2,-.5,.6)],5)
    return s

def shards(fly=False):
    s=Scene(); A=22 if fly else 8; figure(s,night,A,0,fly); d=2.3 if fly else 1.0
    for x,y in((0,20),(-2,17),(2,23),(-2.5,22.5),(2.5,16.5)): lit(s,(x,y,-2.25),(.6,3.2,.2),ICH,.9,rot=(0,0,x*18))
    lit(s,(0,20,-2.6),(3.0,3.0,1.0),HOT,1,rot=(0,0,45)); lit(s,(0,20,-3.2),(1.4,1.4,.4),PALE,1,rot=(0,0,45))
    def plate_at(x,y,z,w,h,dd,rot,i,mat=white,col=VEIN):
        c=(x*(1+.16*(d-1)),y+(y-20)*.06*(d-1),z*(1+.22*(d-1)))
        s.box(c,(w,h,dd),mat,rot=(rot[0]*d*.7,rot[1],rot[2]*d*.8),marks={"f":[(1+i%3,q,col,.85) for q in range(1,round(h*S)-1)]},seed=i)
    for i,(x,y,w,h,r) in enumerate(((-3.4,22.4,3.4,4.0,14),(3.4,22.4,3.4,4.0,-14),(-3.0,16.6,3.0,4.2,-9),(3.0,16.6,3.0,4.2,9),(0,13.2,3.6,2.2,0))): plate_at(x,y,-3.4,w,h,.9,(0,0,r),i)
    for i,(x,y,w,h,r) in enumerate(((0,21,7.6,6.0,0),(0,15.5,6,3.4,8))): plate_at(x,y,3.4,w,h,.9,(6,0,r),i+9,col=HOT)
    for k in(-1,1):
        for i,(x,y,w,h,dd,r) in enumerate(((7.4,25.2,5.0,2.0,6.4,-22),(9.0,22.0,3.4,2.4,5.0,-36),(8.6,16.0,2.6,4.6,4.6,6),(9.2,10.2,3.0,3.0,4.0,20))):
            plate_at(k*x,y,0,w,h,dd,(0,0,r*k),i+k+3,white if i!=1 else gold,VIS)
        for i,(y,h,r) in enumerate(((8.6,4.4,8),(3.2,4.6,-6))):
            p,a=on_leg(k,3.8,y,-.8,fly); plate_at(p[0],p[1],p[2],2.2,h,4.6,(0,0,r*k),i+k,white,VEIN)
    s.box((0,28,0),(7.4,7.8,7.4),night); lit(s,(0,28.6,-3.9),(5.2,1.0,.3),VIS,1)
    for i,(x,y,z,w,h,dd) in enumerate(((0,33.0,-.5,7.0,1.6,6.8),(-5.2,28.4,0,1.4,6.6,6.4),(5.2,28.4,0,1.4,6.6,6.4),(0,27.8,5.0,6.8,6.4,1.2),(0,24.9,-4.8,4.6,2.0,.9))):
        plate_at(x,y,z,w,h,dd,(0,0,(0,6,-6,0,0)[i]),i+2)
    for i in range(7):
        a=math.pi*(i/6)*1.0; R=8.0 if fly else 6.4; h=2.4+(1.8 if i==3 else (1.0 if i in(2,4) else 0))
        s.box((R*math.cos(a),29+R*math.sin(a)*1.05,1.0),(1.2,h,.9),gold,rot=(0,0,math.degrees(a)-90)); lit(s,((R+h/2+.8)*math.cos(a),29+(R+h/2+.8)*math.sin(a)*1.05,1.0),(.8,.8,.8),HOT,1,rot=(0,0,45))
    rs=random.Random(8)
    for i in range(22 if fly else 10): lit(s,(rs.uniform(-13,13),rs.uniform(-1,9 if fly else 3),rs.uniform(-6,6)),(.8,.8,.8),HOT if i%2 else ICH,.8,rot=(20*i,31*i,0))
    return s

def phoenix(fly=False):
    s=Scene(); A=base(s,fly,spread=30)
    s.box((0,28,0),(8.6,8.6,8.6),white); visor(s,28.8,-4.4,7.0,1.2)
    s.box((0,27.0,-5.4),(3.0,2.2,2.2),gold); s.box((0,26.2,-6.8),(2.0,1.6,1.4),gold); s.box((0,25.3,-7.4),(1.1,1.2,.9),brass)
    for i,(z,h,a) in enumerate(((-3.0,3.6,-8),(-1.0,5.0,14),(1.2,6.4,30),(3.4,5.6,48),(5.2,4.4,64))):
        lit(s,(0,32.2+h/2-.6*i,z+.6*i),(1.1,h,1.4),ICH if i%2 else HOT,.6,rot=(a,0,0))
    for k in(-1,1):
        s.box((k*4.6,29.6,1.6),(.8,2.0,5.6),gold,rot=(22,0,0))
        for row,(y,x,n,m) in enumerate(((24.8,6.4,3,gold),(23.2,7.4,3,brass),(21.4,8.0,2,lava))):
            for i in range(n):
                s.box((k*(x+.7*i),y-.5*i,-1.6+1.7*i),(2.6,3.2,1.5),m,rot=(0,0,(34+8*i)*k),glow=.45 if row==2 else 0,seed=row*4+i)
    s.box((0,20.6,-2.9),(3.4,3.4,.8),gold,rot=(0,0,45)); lit(s,(0,20.6,-3.4),(1.9,1.9,.5),RED,.85,rot=(0,0,45))
    for x in(-3,-1.5,0,1.5,3):
        L=13-abs(x); s.box((x*1.4,12.4-L/2,3.6+abs(x)*.2+(2.4 if fly else 0)),(1.6,L,.6),gold,rot=(30 if fly else 9,0,x*(6 if fly else 2.4)),pivot=(x,12.4,3.4),seed=x); lit(s,(x*(1.9 if fly else 1.6),12.4-L-.4,5.0+(7 if fly else .6)),(1.7,2.4,.7),ICH if x else HOT,.85,rot=(30 if fly else 9,0,45))
    n=11 if fly else 6
    for k in(-1,1):
        for i in range(n):
            f=i/(n-1)
            if fly: ang=68-112*f; L=17-7*f; root=(3.4+1.4*(1-f),22.5-4*f)
            else: ang=-58-28*f; L=13-3*f; root=(3.6+.4*i,23-1.2*i)
            a=math.radians(ang); rot=(0,0,ang if k>0 else 180-ang)
            s.box((k*(root[0]+math.cos(a)*L*.34),root[1]+math.sin(a)*L*.34,4.0+.14*i),(L*.68,2.0,.6),gold if i%2 else brass,rot=rot,seed=i)
            s.box((k*(root[0]+math.cos(a)*L*.84),root[1]+math.sin(a)*L*.84,4.1+.14*i),(L*.34,1.5,.45),lava,rot=rot,glow=.7,bevel=False)
    for k in(-1,1):
        for x in(-1.2,0,1.2): p,a=on_leg(k,2.15+x,.4,-4.2,fly); s.box(p,(.8,.9,1.8),gold,rot=(a,0,0))
    jets(s,fly,[(-2,-1,.6),(2,-1,.6)],5)
    return s

LIST=[
 (halo,"1. Нимб","Чистый белый квант, за головой солнечное кольцо. В полёте лучи расходятся",10.2,22.0),
 (paladin,"2. Паладин","Тяжёлый латный квант: ярусные наплечники, гребень, плащ из ихорной ткани",10.0,20.0),
 (pharaoh,"3. Фараон","Полосатый платок, золотая маска, ожерелье. В полёте перья раскрываются по рукам",10.4,19.5),
 (diver,"4. Батискаф","Купол на голове и два бака с ихором за спиной, шланги к рукам",10.6,19.5),
 (alchemist,"5. Алхимик","Капюшон, синие глаза, длинный плащ. В полёте вокруг кружат колбы",10.4,19.0),
 (seraph,"6. Серафим","Самый строгий: гладкий белый костюм и шесть отдельных клинков-крыльев",9.8,20.0),
 (clockwork,"7. Часовщик","Латунь и шестерни, в груди циферблат. В полёте шестерни раскручиваются",10.0,21.0),
 (shards,"8. Осколки","Плиты кванта висят над телом на силе ихора. В полёте расходятся шире",10.4,20.0),
 (phoenix,"9. Феникс","Клюв, огненный гребень, хвост. В полёте раскрывает крылья",9.4,20.0)]
if __name__=="__main__":
    only=sys.argv[1:]; O=HERE+"/out/"
    made=[]
    for n,(make,title,sub,scale,cy) in enumerate(LIST):
        if only and str(n+1) not in only: continue
        path=O+"ichor_new%d.png"%(n+1); sheet(make,title,sub,path,cy=cy,scale=scale); made.append(path)
    if not only:
        for i in range(3):
            rows=[Image.open(p) for p in made[i*3:i*3+3]]; page=Image.new("RGB",(rows[0].width,sum(r.height for r in rows)))
            for j,r in enumerate(rows): page.paste(r,(0,j*rows[0].height))
            page.save(O+"ichor_page%d.png"%(i+1))
