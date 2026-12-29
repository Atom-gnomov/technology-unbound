# -*- coding: utf-8 -*-
"""Рад-Щупальце: ствол из шести колец, присоски, зев на четыре лепестка, плевок и голос. Всё своё.

Прожилки и глотка в атласе белёсые: зелёный или фиолетовый цвет им даёт рендер.
Запуск: python tools/gen_rad_tentacle.py [лист.png]
"""
import math,os,random,sys
import numpy as np
from PIL import Image
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import gen_colossus as C
from gen_colossus import Part,PAL,hexes,bake
PAL["hide"]=hexes("0D0F0D 191C19 272B26 363B34 484E44 5E6556 7B826E A1A78E")
PAL["belly"]=hexes("17120F 2A211B 40332A 584739 70604B 8C7A5F AA987A CDBE9E")
PAL["bone"]=hexes("2A2418 4A4029 6E6140 938457 B4A677 D0C49A E6DEBF FAF6E4")
PAL["ash"]=hexes("131311 22221F 33332E 46463F 5B5B52 737368 8F8F83 B4B4A6")
PALE=hexes("4C5A44 7C8E70 A6B898 C8D8BA E0ECD4 F0F8E8 FAFFF4 FFFFFF")
base=C.paint
def paint(kind,w,h,rs):
    """Кожа: складки поперёк, бородавки и пятна. Брюхо светлее, с присосками. Пепел: комья и трещины."""
    if kind not in("hide","belly","ash","bone"): return base(kind,w,h,rs)
    p=PAL[kind]; k=np.full((h,w),3); at=lambda x,y,v: k.__setitem__((y,x),v) if 0<=x<w and 0<=y<h else None
    if kind=="bone":
        for y in range(h):
            for x in range(w): at(x,y,6-3*y//max(1,h)+(1 if x==0 else -1 if x==w-1 else 0))
    elif kind=="ash":
        for _ in range(w*h//6):
            x,y,v=rs.randrange(w),rs.randrange(h),rs.choice((2,4,4,5)); at(x,y,v); at(x+1,y,v); at(x,y+1,v-1)
        for _ in range(max(1,w*h//60)):
            x,y=rs.randrange(w),0
            for _ in range(rs.randint(3,h+2)): at(x,y,0); at(x+1,y,5); x+=rs.choice((-1,0,1)); y+=1
    else:
        if kind=="belly": k[:]=4
        for _ in range(w*h//(16 if kind=="hide" else 40)): # пятна
            x,y,v=rs.randrange(w),rs.randrange(h),rs.choice((2,2,4) if kind=="hide" else (3,5)); [at(x+a,y+b,v) for a,b in((0,0),(1,0),(0,1),(1,1),(2,0))[:rs.randint(3,5)]]
        y=rs.randint(1,2)
        while y<h:                                    # складка: рваная тень и гребень под ней
            x=rs.randint(-2,1)
            while x<w:
                n=rs.randint(4,8); d=rs.choice((0,0,1))
                for i in range(n): at(x+i,y+d,1 if 0<i<n-1 else 2); at(x+i,y+d+1,4 if kind=="hide" else 5)
                x+=n+rs.choice((1,2,3))
            y+=rs.randint(4,6)
        if kind=="hide":
            for _ in range(w*h//50): x,y=rs.randrange(w),rs.randrange(h); at(x,y,6); at(x+1,y,4); at(x,y+1,1)
    if kind in("hide","belly") and w>3:
        for y in range(h): k[y,0]=min(6,k[y,0]+1); k[y,w-1]=max(0,k[y,w-1]-2)
    q=np.array(p,float); return q[np.clip(k,0,7)]
C.paint=paint

def vein(w,h,seed,n=1,wide=True):
    """Прожилка снизу доверху: светлая середина и тёмный ободок кожи."""
    r=random.Random(seed); out={}
    for i in range(n):
        x=(i+.5)*w/n+r.uniform(-1,1)
        for y in range(h-1,-1,-1):
            c=int(min(w-2,max(1,x))); out[c,y]=(PALE[5],.95)
            for s in(-1,1): out.setdefault((c+s,y),(PAL["hide"][0],0))
            if wide and r.random()<.35: out[c+r.choice((-1,1)),y]=(PALE[2],.6)
            x+=r.choice((-1,-.5,0,0,.5,1))
    return [(x,y,c,g) for (x,y),(c,g) in out.items() if 0<=x<w]
def cracks(w,h,seed):
    r=random.Random(seed); out={}
    for _ in range(max(2,w*h//45)):
        x,y=r.randrange(w),r.randrange(h)
        for _ in range(r.randint(3,8)): out[x,y]=(PALE[6 if r.random()<.5 else 4],.95); x+=r.choice((-1,0,1,1)); y+=r.choice((0,1))
    return [(x,y,c,g) for (x,y),(c,g) in out.items() if 0<=x<w and 0<=y<h]
WIDE=(13,12,10.6,9.4,8.4,7.6); STEP=7.4
def tentacle():
    P={}
    def bone(name,*pivot): P[name]=Part(pivot); return P[name]
    p=bone("root",0,0,0)                              # вспученная земля: комья пепла и корни
    r=random.Random(4)
    for i in range(9):
        a=360*i/9+r.uniform(-9,9); q=math.radians(a); d=9.4+r.uniform(-1,1.6); s=r.uniform(5,7.4)
        p.b((d*math.cos(q),1+r.uniform(0,1),d*math.sin(q)),(s,r.uniform(3,5),s*.8),"ash",rot=(r.uniform(-14,14),-a,24),seed=i)
    for i in range(5):
        a=72*i+20; q=math.radians(a)
        for d,s,y,t in((10,4.6,2.4,-20),(15,3.4,1.2,-8),(19,2.2,.6,-4)): p.b((d*math.cos(q),y,d*math.sin(q)),(6.4,s,s),"hide",rot=(0,-a,t),seed=i+int(d))
    for i,w in enumerate(WIDE):                       # кольцо: прямой и повёрнутый короб, у брюха светлая полоса
        y=i*STEP; h=STEP+1.8; p=bone("seg%d"%i,0,y,0); c=(0,y+h/2-.6,0); n=int(round(w)); m=int(round(h))
        p.b(c,(w,h,w*.82),"hide",seed=i,marks={f:vein(n if f in"fb" else int(round(w*.82)),m,i*7+ord(f),1,i<4) for f in"blr"})
        p.b((0,c[1]-.2,0),(w*.76,h-.6,w*.76),"hide",rot=(0,45,0),seed=i+9); p.b((0,c[1]-.1,-w*.41),(w*.56,h-.4,1.6),"belly",seed=i)
        for k in(-1,1):                               # присоски в два ряда вразбежку, шипы по бокам
            z=2.9-.22*i; p.b((k*w*.13,c[1]+k*1.9,-w*.41-1.1),(z,z,1.2),"belly",seed=i*2+k,marks={"f":[(a,b,PAL["belly"][0 if a==b==1 else 1],0) for a in(1,) for b in(1,)]})
            if i<5: p.b((k*w*.5,c[1]+1.4,1.2),(1.6,3.6,1.8),"bone",rot=(0,0,-38*k),seed=i*k)
        if i%2: p.b((0,c[1]+1,w*.44),(1.8,3.4,1.6),"bone",rot=(42,0,0),seed=i)
        p=bone("crack%d"%i,0,y,0)             # рисуется только светом, поверх кольца
        p.b(c,(w+.3,h-.4,w*.82+.3),"hide",seed=i,marks={f:cracks(n,m,i*5+ord(f)) for f in"fblr"})
    top=6*STEP; p=bone("head",0,top,0)
    p.b((0,top+2.6,0),(11.4,6.6,10.6),"hide",seed=20,marks={f:vein(11,7,60+ord(f),2) for f in"blr"}); p.b((0,top+2.6,0),(9.4,6.2,9.4),"hide",rot=(0,45,0),seed=21); p.b((0,top+2.2,-5),(6,6,1.6),"belly",seed=21)
    for i in range(4): a=math.radians(45+90*i); p.b((5.4*math.cos(a),top+4.4,5.4*math.sin(a)),(2.2,4.4,2.2),"bone",rot=(0,-45-90*i,-34),seed=i)
    p=bone("throat",0,top+5,0); p.b((0,top+6.4,0),(7.4,2.4,7.4),"belly",glow=PALE); p.b((0,top+7.8,0),(4.4,2.2,4.4),"belly",rot=(0,45,0),glow=PALE,seed=1)
    for i,(x,z) in enumerate(((0,-1),(1,0),(0,1),(-1,0))):
        p=bone("petal%d"%i,x*4.6,top+5.2,z*4.4); W,D=((8.4,2.6) if x==0 else (2.6,8.4)); cx,cz=x*5,z*4.8
        p.b((cx,top+9.6,cz),(W,9.6,D),"hide",seed=30+i,marks={"flbr"[(0,2,1,3)[0]] if z<0 else "b" if z>0 else "r" if x>0 else "l":vein(8,10,70+i,1)})
        p.b((x*3.7,top+9.4,z*3.5),(W*.72 if x==0 else 1,8.4,1 if x==0 else D*.72),"belly",glow=None,seed=40+i,marks={("b" if z<0 else "f") if x==0 else ("l" if x>0 else "r"):[(a,b,PALE[3 if b>3 else 2],.75) for b in range(3,8) for a in range(1,5) if (a+b)%3]})
        p.b((x*4.2,top+15.6,z*4),(W*.62 if x==0 else 2.4,4,2.4 if x==0 else D*.62),"hide",rot=(-16*z,0,16*x),seed=50+i)
        for j in(-1,0,1):
            tx,tz=(j*2.6,z*3.4) if x==0 else (x*3.4,j*2.6); p.b((tx,top+(16.4 if j==0 else 13.4),tz),(1.2,3.6,1.2),"bone",rot=(24*z,0,-24*x),seed=i*3+j)
    return P
TREE={"head":"seg5","throat":"head"}; TREE.update({"petal%d"%i:"head" for i in range(4)}); TREE.update({"seg%d"%i:"seg%d"%(i-1) for i in range(1,6)}); TREE.update({"crack%d"%i:"seg%d"%i for i in range(6)})

def voice():
    import soundfile as sf
    out=os.path.join(C.R.G.ROOT,"sounds"); SR=44100; rnd=np.random.RandomState(5); T=lambda s: np.arange(int(SR*s))/SR
    def noise(n,lo,hi):
        f=np.fft.rfft(rnd.randn(n)); q=np.fft.rfftfreq(n,1/SR); f[(q<lo)|(q>hi)]*=.03; x=np.fft.irfft(f,n); return x/np.abs(x).max()
    ph=lambda f: 2*np.pi*np.cumsum(f)/SR
    def wet(t,n,seed):                                # хлюпанье: короткие пузыри с уходящим вверх тоном
        r=np.random.RandomState(seed); x=np.zeros(len(t))
        for _ in range(n):
            i=int(r.rand()*len(t)*.85); m=min(int(SR*r.uniform(.02,.07)),len(t)-i); u=np.arange(m)/SR; f=r.uniform(140,420); x[i:i+m]+=np.sin(ph(f*(1+9*u)))*np.exp(-u/.016)*r.uniform(.4,1)
        return x
    def save(name,x,peak):
        x=np.tanh(x/np.abs(x).max()*1.4); x=x/np.abs(x).max()*peak; x[-900:]*=np.linspace(1,0,900); sf.write(os.path.join(out,name+".ogg"),x.astype("float32"),SR,format="OGG",subtype="VORBIS"); print(name,round(len(x)/SR,2))
    t=T(2.2); e=np.clip(t/1.2,0,1)*np.clip((2.2-t)/.5,0,1); save("tentacle_grow",noise(len(t),40,320)*e*.9+noise(len(t),900,3200)*e*(.4+.6*(np.sin(2*np.pi*11*t)>.5))*.22+np.sin(ph(34+16*t))*e*.6+wet(t,34,1)*.5,.9)
    t=T(.55); save("tentacle_spit",noise(len(t),250,2600)*np.exp(-((t-.09)/.05)**2)+np.sin(ph(210-230*t))*np.exp(-t/.09)*.8+wet(t,9,2)*.6,.8)
    t=T(.8); save("tentacle_whip",noise(len(t),500,5200)*np.exp(-((t-.26)/.085)**2)*.9+np.where(t>.36,np.sin(ph(64+70*np.exp(-np.clip(t-.36,0,1)/.03)))*np.exp(-np.clip(t-.36,0,1)/.09)*1.3,0),.9)
    for k in(1,2):
        t=T(.5); f=(150-60*k)*(1+.5*np.exp(-t/.08)); save("tentacle_hurt_%d"%k,sum(np.sin(j*ph(f))/j for j in range(1,9))*np.exp(-t/.13)*(.6+.4*np.sin(2*np.pi*37*t))+wet(t,10,3+k)*.7+noise(len(t),200,1500)*np.exp(-t/.04)*.5,.75)
    t=T(2.0); f=np.linspace(120,36,len(t)); save("tentacle_death",sum(np.sin(j*ph(f))/j for j in range(1,11))*np.exp(-t/.7)*(.6+.4*np.sin(2*np.pi*23*t))+noise(len(t),150,1400)*np.exp(-((t-1.0)/.45)**2)*.5+wet(t,26,9)*.5,.9)

if __name__=="__main__":
    A=tentacle(); bake(A,"rad_tentacle",256,"rift"); voice()
    if len(sys.argv)>1:
        import gen_rift_folk as F
        C.paint=paint; F.TREE=TREE; page=Image.new("RGB",(1680,860)); hide={"crack%d"%i for i in range(6)}
        opened={"petal0":(46,0,0),"petal2":(-46,0,0),"petal1":(0,0,-46),"petal3":(0,0,46)}; bend={"seg%d"%i:(4,0,3) for i in range(1,6)}
        for i,(yaw,turn,skip) in enumerate(((28,{},hide),(28,dict(bend,**opened),hide),(205,{"seg%d"%i:(-6,0,-4) for i in range(1,6)},hide),(150,dict(bend,**opened),set()))): page.paste(F.pose(A,turn,skip).render(yaw,420,860,11,14,cy=30),(i*420,0))
        page.save(sys.argv[1])
