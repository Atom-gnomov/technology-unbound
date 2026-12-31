"""Квант-Ихор от первоисточников: детали взяты прямо из текстур ихорной брони KAMI и кванта IC2.

Узнаваемое у ихора: жжёно-оранжевая ткань, золотая арка капюшона, распахнутый кафтан с ремнём,
чёрно-серый обшлаг, чёрные сапоги, камни (синий, жёлтый, красный, зелёный), белые крылья.
Узнаваемое у кванта: ребристые белые плиты в тёмной обводке, зелёное шашечное ядро, синий визор.
Запуск: python tools/concepts/ichor_roots.py [номера]; листы ложатся в tools/concepts/out.
"""
from ichor import *
def rgba(path):
    with zipfile.ZipFile(JARS[path.split("/")[0]]) as z: return np.asarray(Image.open(io.BytesIO(z.read("assets/"+path))).convert("RGBA")).astype(float)
I1,I2=rgba(TC+"models/ichor_gem1.png"),rgba(TC+"models/ichor_gem2.png")
Q1,Q2=rgba(IC+"armor/quantum_1.png"),rgba(IC+"armor/quantum_2.png")
LINE=(58,58,56); RIB=(232,232,230); RIBD=(186,186,186); OR=(190,95,4); ORD=(138,66,2); ORL=(212,116,22); PIPE=(206,166,34); PIPEL=(240,208,84); INK=(30,30,32); INKL=(54,53,56); GR=(142,142,142)
GEM=dict(b=(40,70,255),y=(255,226,40),r=(255,36,30),g=(30,232,60))
def shine(rgb):
    """Светятся только камни, ядра и визор: чистые насыщенные точки."""
    hi,lo=rgb.max(2),rgb.min(2); g=((hi-lo)>205)*.9; g=np.where((rgb[...,2]>110)&(rgb[...,0]<60),.9,g)
    return np.where((rgb[...,0]>150)&(rgb[...,1]>60)&(rgb[...,1]<175)&(rgb[...,2]<60),0,g)
def P(s,c,size,paint,rot=(0,0,0),pivot=None,seed=0,alpha=1.0):
    """Коробка, у которой каждую грань рисует paint(имя,ширина,высота) -> (rgb с nan-дырами, свечение)."""
    n0=len(s.f); s.box(c,size,flat((0,0,0)),rot=rot,pivot=pivot,bevel=False,seed=seed,alpha=alpha)
    for i,name in zip(range(n0,n0+6),"fblrtu"):
        o,u,v,n,t,g,al=s.f[i]; r=paint(name,t.shape[1],t.shape[0])
        s.f[i]=(o,u,v,n)+r+(al,)
def uvpaint(tex,ux,uy,w,h,d,mirror=False,mul=None):
    """Развёртка как у ModelBox: берём настоящие пиксели брони."""
    R=dict(l=(0,d,d,h),f=(d,d,w,h),r=(d+w,d,d,h),b=(2*d+w,d,w,h),t=(d,0,w,d),u=(d+w,0,w,d))
    def paint(name,tw,th):
        nm={"l":"r","r":"l"}.get(name,name) if mirror else name
        x,y,a,b=R[nm]; q=tex[uy+y:uy+y+b,ux+x:ux+x+a]
        if mirror: q=q[:,::-1]
        q=q[(np.arange(th)*b//th)][:,(np.arange(tw)*a//tw)]; rgb=q[...,:3].copy(); g=shine(rgb)
        dk=(rgb[...,2]>100)&(rgb[...,0]<40)&(rgb[...,1]<60); rgb[dk]=(50,96,255); g[dk]=.95
        if mul is not None: rgb=np.where(g[...,None]>0,rgb,mul(rgb))
        rgb[q[...,3]<128]=np.nan; return rgb,g
    return paint
def ribs(step=4,axis="v",line=LINE,a=RIB,b=RIBD,core=None,glowrib=None):
    """Квантовая плита: рёбра и тёмная обводка по краю каждой грани."""
    def paint(name,tw,th):
        t=np.zeros((th,tw,3)); g=np.zeros((th,tw)); Y,X=np.mgrid[0:th,0:tw]; k=(X-(tw%step)//2 if (axis=="v" or name in"tu") else Y)%step
        t[:]=a; t[k>=step-step//2]=b
        if glowrib is not None:
            m=k==step-1; t[m]=glowrib; g[m]=.8
        if tw>3 and th>3:
            for e in((0,slice(None)),(-1,slice(None)),(slice(None),0),(slice(None),-1)): t[e]=line; g[e]=0
        elif tw>3: t[:,0]=t[:,-1]=line; g[:,0]=g[:,-1]=0
        if core and name in core[0] and tw>5 and th>5:
            cx,cy=tw//2,th//2; q=core[2] if len(core)>2 else 2; t[cy-q-1:cy+q+1,cx-q-1:cx+q+1]=line; g[cy-q-1:cy+q+1,cx-q-1:cx+q+1]=0
            for y in range(cy-q,cy+q):
                for x in range(cx-q,cx+q): on=((x-cx)//2+(y-cy)//2)%2; t[y,x]=np.array(core[1])*(1 if on else .55); g[y,x]=.95 if on else .4
        return t,g
    return paint
FD=(.93,1.0,1.07,1.10,1.04,.97,.88,.80,.86,.96,1.03,1.08,1.02,.94,.86,.82)
def silk(hem=True,side=(),top=False,col=OR,seed=0,cut=0,cuff=False):
    """Ихорная ткань: жжёный оранж, крупные складки, золотой кант; cut - рваный низ."""
    rs=random.Random(seed); off=rs.randrange(16)
    def paint(name,tw,th):
        t=np.zeros((th,tw,3)); g=np.zeros((th,tw))
        for x in range(tw): t[:,x]=np.array(col)*FD[(x+off)%16]
        n=np.random.RandomState(seed+ord(name)).randint(0,9,(th,tw)); t[n==0]*=.93; t[n==1]*=1.05
        if name in"tu": return t,g
        if cuff and th>5: t[-5:-3]=INK; t[-3:]=GR; t[-1]=(108,108,108)
        elif hem and th>3: t[-2]=PIPE; t[-1]=PIPE; t[-2,::3]=PIPEL
        if top: t[0:2]=PIPE; t[0,::3]=PIPEL
        if "l" in side: t[:,:2]=PIPE; t[::3,0]=PIPEL
        if "r" in side: t[:,-2:]=PIPE; t[::3,-1]=PIPEL
        if cut:
            for x in range(tw):
                k=(0,1,3,2,4,1,0,2)[(x+off)%8]*cut//2
                if k: t[th-k:,x]=np.nan
        return t,g
    return paint
def solid(c,dark=.78,edge=True,glow=0):
    def paint(name,tw,th):
        t=np.zeros((th,tw,3))+np.array(c,float); Y,X=np.mgrid[0:th,0:tw]; t[(X*3+Y*5)%11==0]*=.92
        if edge and tw>2 and th>2: t[0]=np.minimum(255,np.array(c)*1.28); t[-1]=np.array(c)*dark*.8; t[:,-1]=np.array(c)*dark
        return t,np.full((th,tw),float(glow))
    return paint
PG=solid(PIPE); BL=solid(INK); BK=solid(INKL)
def gem(s,c,size,k,rot=(0,0,45),set_=True,face=-1):
    """Камень гранёный: светлая грань, тёмная грань, золотая оправа."""
    col=np.array(GEM[k] if isinstance(k,str) else k,float)
    def paint(name,tw,th):
        Y,X=np.mgrid[0:th,0:tw]; t=np.zeros((th,tw,3))+col; t[X+Y<tw*.62]=np.minimum(255,col*.6+130); t[X+Y>(tw+th)*.68]=col*.62
        return t,np.full((th,tw),.8)
    w=size
    if set_: P(s,(c[0],c[1],c[2]-face*.25),(w+1.1,w+1.1,.7),PG,rot=rot)
    P(s,(c[0],c[1],c[2]+face*.3),(w,w,.8),paint,rot=rot)
# --- части, снятые с оригиналов
def under(s,A,fly,mat=BL): 
    P(s,(0,18,0),(8,12,4),mat)
    for k in(-1,1):
        P(s,(6*k,18,0),(3.9,12,3.9),mat,rot=(0,0,A*k),pivot=(5*k,23,0)); P(s,on_leg(k,2,6,0,fly)[0],(3.9,12,3.9),mat,rot=(on_leg(k,2,6,0,fly)[1],0,0))
def q_head(s,o=1.2,mul=None): P(s,(0,28,0),(8+o,8+o,8+o),uvpaint(Q1,0,0,8,8,8,mul=mul))
def q_body(s,o=.9,mul=None): P(s,(0,18,0),(8+o,12+o*.4,4+o),uvpaint(Q1,16,16,8,12,4,mul=mul))
def q_arm(s,k,A,o=.9,mul=None): P(s,(6*k,18,0),(4+o,12+o*.4,4+o),uvpaint(Q1,40,16,4,12,4,mirror=k>0,mul=mul),rot=(0,0,A*k),pivot=(5*k,23,0))
def q_leg(s,k,fly,o=.6,mul=None,boot=True):
    p,a=on_leg(k,2.05,6,0,fly); P(s,p,(4+o*.6,12+o*.4,4+o),uvpaint(Q2,0,16,4,12,4,mirror=k>0,mul=mul),rot=(a,0,0))
    if boot: P(s,p,(4+o*.6+.5,12+o*.4+.5,4+o+.6),uvpaint(Q1,0,16,4,12,4,mirror=k>0,mul=mul),rot=(a,0,0))
def q_belt(s,o=1.0,mul=None): P(s,(0,18,0),(8+o,12+o*.5,4+o),uvpaint(Q2,16,16,8,12,4,mul=mul))
def i_hood(s,o=2.4,y=28.2): P(s,(0,y,.2),(8+o,8+o,8+o),uvpaint(I1,0,0,8,8,8))
def i_coat(s,o=1.8): P(s,(0,18,0),(8+o,12+o*.4,4+o),uvpaint(I1,16,16,8,12,4))
def i_sleeve(s,k,A,o=1.8): P(s,(6*k,18,0),(4+o,12+o*.4,4+o),uvpaint(I1,40,16,4,12,4,mirror=k>0),rot=(0,0,A*k),pivot=(5*k,23,0))
def i_leg(s,k,fly,o=1.0):
    p,a=on_leg(k,2.05,6,0,fly); P(s,p,(4+o*.6,12+o*.4,4+o),uvpaint(I2,0,16,4,12,4,mirror=k>0),rot=(a,0,0))
def boot(s,k,fly,m=BL,g_="g",h=4.6):
    p,a=on_leg(k,2.1,h/2,0,fly); P(s,p,(4.9,h,5.0),m,rot=(a,0,0)); p,a=on_leg(k,2.1,1.0,-1.4,fly); P(s,p,(4.9,2.2,5.6),m,rot=(a,0,0))
    p,a=on_leg(k,2.1,h,0,fly); P(s,p,(5.4,1.1,5.5),PG,rot=(a,0,0))
    if g_: p,a=on_leg(k,2.1,2.9,-2.7,fly); gem(s,p,1.5,g_,rot=(a,0,45))
def coat_tails(s,fly,L=11,flare=6,front=True,seed=0,cut=0,top=12.6,backs=((-3.2,3.8),(3.2,3.8),(0,3.4))):
    """Полы кафтана: спереди распахнуты, сзади три клина."""
    f=16 if fly else 0
    for k in(-1,1):
        if front: P(s,(k*3.7,top-L/2,-2.9),(3.2,L,.6),silk(side=("l",) if k>0 else ("r",),seed=seed+k,cut=cut),rot=(f*.3+2,0,(flare+f*.5)*k),pivot=(k*3.4,top,-2.6))
        P(s,(k*5.1,top-L/2,.2),(.6,L,5.8),silk(seed=seed+k+3,cut=cut),rot=(0,0,(flare+2+f*.9)*k),pivot=(k*4.8,top,0))
    for i,(x,w) in enumerate(backs): P(s,(x,top-L/2-.5,3.0+.25*(i==2)),(w,L+1.5*(i==2),.6),silk(seed=seed+i+7,cut=cut),rot=(-6-f*1.6,0,x*(1+f*.12)),pivot=(x,top,2.8))
def flames(s,fly,pts,n=6,c1=HOT,c2=ICH):
    if fly:
        for x,y,z in pts:
            for i in range(n): lit_(s,(x,y-1.6*i,z+.3*i),(2.3-.3*i,1.6,2.3-.3*i),c1 if i<2 else c2,.95-.11*i,rot=(0,45,0),alpha=.95-.12*i)
def lit_(s,c,size,col,g=.9,**kw): s.box(c,size,flat(col),glow=g,bevel=False,**kw)
def feather(s,root,ang,L,w,k,z,paint,tip=None,seed=0):
    a=math.radians(ang); r=(0,0,ang if k>0 else 180-ang); f=lambda t:(k*(root[0]+math.cos(a)*L*t),root[1]+math.sin(a)*L*t,z)
    P(s,f(.42),(L*.84,w,.6),paint,rot=r,seed=seed)
    if tip: P(s,f(.92),(L*.2,w*.62,.5),tip,rot=r)

def orig_ichor(fly=False):
    s=Scene(); under(s,5,False,solid((150,112,92),edge=False)); P(s,(0,28,0),(8,8,8),solid((168,126,102),edge=False)); i_hood(s,1.2,28); i_coat(s,1.0)
    for k in(-1,1): lit_(s,(k*2,28,-4.1),(1.6,.8,.2),(240,240,240),.0); i_sleeve(s,k,5,1.0); i_leg(s,k,False,.6); p,a=on_leg(k,2.05,6,0,False); P(s,p,(4.9,12.4,5.2),uvpaint(I1,0,16,4,12,4,mirror=k>0))
    return s
def orig_quant(fly=False):
    s=Scene(); under(s,5,False,BK); P(s,(0,28,0),(8,8,8),BK); q_head(s,1.1); q_body(s,1.0); q_belt(s,.6)
    for k in(-1,1): q_arm(s,k,5); q_leg(s,k,False)
    return s

# --- облики
WHITEWING=ribs(3,"h",(150,150,152),(250,250,248),(214,214,216))
def archon(fly=False):
    """Кафтан ихора поверх целого кванта, на спине крылья KAMI из плит."""
    s=Scene(); A=16 if fly else 6; under(s,A,fly,BK); q_body(s,.9); q_belt(s,.7); q_head(s,.8)
    for k in(-1,1):
        q_leg(s,k,fly,.6,boot=False); boot(s,k,fly); q_arm(s,k,A,.7); i_sleeve(s,k,A,2.0)
        P(s,(k*5.6,24.6,0),(6.4,1.8,7.2),ribs(3),rot=(0,0,-14*k)); P(s,(k*6.4,25.7,0),(4.4,1.2,5.6),PG,rot=(0,0,-14*k))
        P(s,(k*3.75,18.3,-2.95),(2.5,11.6,.8),silk(side=("l",) if k>0 else ("r",),hem=False,seed=k)); P(s,(k*4.7,18.3,.1),(.7,11.8,5.8),silk(hem=False,seed=k+4))
        p,a=on_leg(k,2.1,8.6,-2.9,fly); P(s,p,(3.6,3.2,.9),ribs(3),rot=(a,0,0)); gem(s,(p[0],p[1],p[2]-.5),1.5,"r",rot=(a,0,45))
    P(s,(0,18.3,3.1),(9.8,12,.8),silk(hem=False,seed=8)); P(s,(0,12.4,0),(10.4,1.5,6.6),BL); P(s,(0,12.4,-3.4),(2.6,2.4,.7),PG); gem(s,(0,12.4,-3.8),1.2,"g",set_=False)
    coat_tails(s,fly,11.5)
    i_hood(s,2.3); P(s,(0,32.6,3.2),(7.4,2.6,5.0),silk(hem=False,seed=3)); P(s,(0,30.4,6.0),(6.0,5.0,2.0),silk(hem=False,seed=5)); gem(s,(0,32.3,-5.1),1.9,"b")
    P(s,(0,20,4.4),(4.2,7.4,1.8),ribs(3,core=("b",GEM["g"],2)))
    for k in(-1,1):
        n=7
        for i in range(n):
            f=i/(n-1)
            if fly: ang=48-78*f; L=18-8.5*f; root=(2.6+.8*f,23.2-4.4*f)
            else: ang=-42-42*f; L=14.5-4.5*f; root=(2.8+.5*i,24.2-1.1*i)
            feather(s,root,ang,L,2.7,k,4.6+.22*i,WHITEWING,solid(PIPE,edge=False),seed=i)
        a=math.radians(48 if fly else -42); P(s,(k*(2.6+4.6*math.cos(a)),23.6+4.6*math.sin(a),4.2),(10,1.8,1.4),PG,rot=(0,0,(48 if fly else -42)*k))
    return s

def halves(fly=False):
    """Левая половина - ихор, правая - квант, посередине шов."""
    s=Scene(); A=20 if fly else 7; under(s,A,fly,BK)
    cut=lambda paint,side:(lambda name,tw,th:_half(paint,name,tw,th,side))
    def _half(paint,name,tw,th,side):
        t,g=paint(name,tw,th); t=t.copy()
        if name=="f" or name=="u" or name=="t": (t.__setitem__((slice(None),slice(0,tw//2)),np.nan) if side>0 else t.__setitem__((slice(None),slice(tw//2,None)),np.nan))
        if name=="b": (t.__setitem__((slice(None),slice(tw//2,None)),np.nan) if side>0 else t.__setitem__((slice(None),slice(0,tw//2)),np.nan))
        if (name=="l" and side>0) or (name=="r" and side<0): t[:]=np.nan
        return t,g
    P(s,(0,28,0),(9.2,9.2,9.2),cut(uvpaint(Q1,0,0,8,8,8),-1)); P(s,(0,28,0),(8.2,8.2,8.2),BL); P(s,(0,28.2,.2),(10.6,10.4,10.6),cut(uvpaint(I1,0,0,8,8,8),1)); lit_(s,(2.0,27.8,-4.3),(2.0,1.1,.4),HOT,1)
    P(s,(0,18,0),(9.0,12.4,5.0),cut(uvpaint(Q1,16,16,8,12,4),-1)); P(s,(0,18,0),(9.8,12.6,5.8),cut(uvpaint(I1,16,16,8,12,4),1))
    q_arm(s,-1,A,1.0); q_leg(s,-1,fly,.8); i_sleeve(s,1,A,2.2); boot(s,1,fly,h=5.4)
    # шов: золото, под ним свет
    for y in range(-6,6): x=(.35,-.35,.1,-.5,.45,0)[y%6]; P(s,(x,18+y,-2.95),(1.3,1.3,.6),PG,rot=(0,0,(12,-14,8,-10)[y%4])); lit_(s,(x,18+y,-3.3),(.5,1.1,.3),HOT,.95)
    P(s,(0,28.2,-5.35),(.9,10.4,.5),PG); lit_(s,(0,28.2,-5.65),(.4,9.6,.2),HOT,.95)
    for x,y,w,h in((3.9,25.4,1.0,4.6),(3.3,28.2,1.1,1.6),(2.4,29.8,1.6,1.4),(1.2,31.0,1.6,1.2)): P(s,(x,y,-5.3),(w,h,.6),PG)
    gem(s,(0,32.6,-5.5),1.9,"b")
    for y in range(-5,6): P(s,((.3,-.3)[y%2],18+y,2.95),(1.2,1.3,.5),PG,rot=(0,0,(12,-12)[y%2]))
    for z in range(-4,6,2): P(s,((.3,-.3)[z//2%2],33.3,z),(1.2,.7,2.2),PG)
    P(s,(0,20.4,-3.6),(4.4,4.4,1.0),PG,rot=(0,0,45)); P(s,(-.0,20.4,-4.2),(2.7,2.7,.7),lambda n,w,h:(np.where((np.mgrid[0:h,0:w][0]>np.mgrid[0:h,0:w][1])[...,None],np.array(GEM["g"],float),np.array(HOT,float)),np.full((h,w),.9)),rot=(0,0,45))
    # квантовая сторона: тяжёлый наплечник и клинок-крыло
    P(s,on_arm(-1,A,7.0,24.2,0),(6.6,4.2,7.4),ribs(4,core=("fl",GEM["g"],2)),rot=(0,0,-A+10)); P(s,on_arm(-1,A,7.6,27.0,0),(5.0,1.6,6.0),solid(LINE),rot=(0,0,-A+10)); P(s,on_arm(-1,A,6.2,13.6,0),(5.8,4.6,6.0),ribs(4),rot=(0,0,-A))
    p,a=on_leg(-1,2.1,7.2,-2.8,fly); P(s,p,(4.0,3.6,1.2),ribs(3,core=("f",GEM["g"],1)),rot=(a,0,0))
    for i in range(3): feather(s,(3.4,23-2.6*i),(38-34*i) if fly else (-64-9*i),(17-3*i) if fly else 14-2*i,2.8,-1,4.0+.5*i,ribs(4,"h",core=None),solid(GEM["g"],edge=False,glow=.7),seed=i)
    # ихорная сторона: оборка на плече, полы, лента ткани
    P(s,on_arm(1,A,6.6,23.6,0),(7.0,3.6,7.6),silk(seed=2),rot=(0,0,A-10)); P(s,on_arm(1,A,6.8,25.8,0),(5.6,1.6,6.4),silk(seed=4,hem=False),rot=(0,0,A-10)); gem(s,on_arm(1,A,6.8,23.8,-4.0),1.7,"y")
    f=14 if fly else 0
    for x,z,w,d,r in((3.4,-3.0,3.2,.7,(3,0,7+f*.6)),(5.0,.2,.7,6.2,(0,0,9+f)),(2.9,3.2,4.6,.7,(-6-f*1.6,0,5+f*.4))): P(s,(x,6.4,z),(w,12.0,d),silk(side=("l",) if z<0 else (),seed=int(x*3)),rot=r,pivot=(x,12.6,z))
    P(s,on_leg(1,2.1,8.4,0,fly)[0],(4.6,6.0,4.8),silk(seed=6,hem=False),rot=(on_leg(1,2.1,8.4,0,fly)[1],0,0)); p,a=on_leg(1,1.7,7.6,-2.8,fly); gem(s,p,1.6,"r",rot=(a,0,45)); P(s,(0,12.4,0),(10.2,1.5,6.4),BL); gem(s,(0,12.4,-3.4),1.5,"b")
    for i in range(4): P(s,(1.0+2.0*i,14.0,4.0+.25*(i%2)),(2.2,20.5-1.5*(i%2),.6),silk(seed=i,cut=0),rot=(-6-(26 if fly else 0),0,(2+1.6*i)*(1.8 if fly else 1)),pivot=(1.0+1.8*i,24.4,3.6),seed=i)
    P(s,(4.4,24.6,3.6),(8.6,1.6,2.0),PG)
    return s

def black(fly=False):
    """Квант, выкрашенный в чёрный сапог ихора: рёбра налиты оранжевым светом."""
    s=Scene(); A=22 if fly else 9; under(s,A,fly,BL); B=ribs(4,line=(16,16,18),a=(52,50,54),b=(34,33,37)); H=ribs(6,line=(16,16,18),a=(50,48,52),b=(34,33,37),glowrib=ICH)
    dark=lambda rgb: np.stack([rgb.mean(2)*.25+8]*3,2)+np.array((3,0,2))
    q_body(s,1.0,dark); q_belt(s,.7,dark)
    for k in(-1,1):
        q_arm(s,k,A,.9,dark); q_leg(s,k,fly,.6,dark)
        P(s,on_arm(k,A,7.4,24.4,0),(7.6,3.8,8.4),H,rot=(0,0,(A-24)*k)); P(s,on_arm(k,A,8.4,27.2,0),(5.6,2.2,6.8),B,rot=(0,0,(A-32)*k)); P(s,on_arm(k,A,7.2,22.0,0),(7.4,1.0,8.6),PG,rot=(0,0,(A-24)*k))
        for i,(z,h) in enumerate(((-2.4,4.6),(0,6.2),(2.4,4.6))): P(s,(k*(12.0+.3*i),28.6+h/2-1.6,z),(1.3,h,1.3),PG,rot=(0,0,-28*k)); lit_(s,(k*(12.0+.3*i+h*.36),28.4+h*.98-1.4,z),(.9,1.6,.9),HOT,1,rot=(0,0,-28*k))
        P(s,on_arm(k,A,6.4,13.4,0),(6.0,5.4,6.2),H,rot=(0,0,A*k)); P(s,on_arm(k,A,6.4,16.4,0),(6.6,.9,6.8),PG,rot=(0,0,A*k)); gem(s,on_arm(k,A,6.4,14.0,-3.3),1.6,"y")
        p,a=on_leg(k,2.2,8.0,-.2,fly); P(s,p,(4.9,4.2,5.4),H,rot=(a,0,0)); p,a=on_leg(k,2.2,6.2,-3.2,fly); P(s,p,(3.8,3.4,1.6),PG,rot=(a+10,0,0)); gem(s,(p[0],p[1],p[2]-.8),1.6,"r",rot=(a,0,45),set_=False)
        p,a=on_leg(k,2.2,2.6,-.2,fly); P(s,p,(5.4,5.0,6.0),B,rot=(a,0,0)); p,a=on_leg(k,2.2,1.0,-3.4,fly); P(s,p,(4.6,2.0,2.4),PG,rot=(a,0,0))
    P(s,(0,20.6,-3.1),(8.6,5.6,1.4),H); P(s,(0,20.8,-4.0),(4.6,4.6,.9),PG,rot=(0,0,45)); lit_(s,(0,20.8,-4.6),(2.8,2.8,.7),HOT,1,rot=(0,0,45)); P(s,(0,12.4,0),(9.8,1.6,6.2),PG)
    # голова: чёрный квант с аркой капюшона вместо визора и рогами
    P(s,(0,28,0),(9.2,9.2,9.2),B)
    P(s,(0,27.2,-4.7),(6.6,6.6,.6),BL); 
    for k in(-1,1):
        lit_(s,(k*1.7,28.3,-5.1),(2.2,1.0,.4),HOT,1,rot=(0,0,14*k))
        for x,y,w,h in((3.9,25.6,1.0,5.0),(3.3,28.7,1.0,1.8),(2.4,30.2,1.6,1.2),(1.0,31.2,2.0,1.1)): P(s,(k*x,y,-5.0),(w,h,.9),PG)
        for i in range(6):
            t=i/5; P(s,(k*(5.0+5.2*math.sin(t*1.9)),30.4+8.4*t,.4-1.6*t),(2.7-1.9*t,2.3,2.7-1.9*t),PG if i%2 else solid(INKL),rot=(0,0,(-52+62*t)*k))
        lit_(s,(k*9.6,40.0,-1.4),(.9,1.7,.9),HOT,1)
    gem(s,(0,32.6,-5.2),2.0,"b")
    for i in range(5): lit_(s,((i-2)*.95,25.0,-5.05),(.45,1.6,.3),ICH,.9)
    # рваный шарф из ихорной ткани
    P(s,(0,23.9,0),(11.0,2.2,8.0),silk(seed=1)); P(s,(1.8,23.0,-4.0),(5.4,2.0,1.4),silk(seed=2),rot=(0,0,-14))
    for k in(-1,1):
        for i in range(6):
            t=i/5; y=(23.0-3.2*i*.95) if not fly else 23.0-1.0*i; z=(4.4+.5*i+.5*math.sin(i*1.7)) if not fly else 5+2.7*i
            P(s,(k*(2.9+.35*i),y,z),(4.6-.25*i,3.6,.6),silk(seed=0,hem=False,cut=2 if i==5 else 0,side=("l","r")),rot=(-8 if not fly else -66,0,4*k),seed=1)
    flames(s,fly,[(-2.4,-.8,.8),(2.4,-.8,.8)],7)
    return s

def priest(fly=False):
    """Жрец: колокол рясы, высокая митра с золотой аркой, над головой висит ядро кванта."""
    s=Scene(); A=34 if fly else 14; under(s,A,fly,BK); q_body(s,.9); i_coat(s,2.0)
    dy=0
    for i,(w,d,y,h) in enumerate(((11.0,7.4,10.2,4.6),(13.2,9.4,6.6,4.4),(15.4,11.6,2.8,4.6))): P(s,(0,y,0),(w,h,d),silk(seed=1,hem=i==2)); P(s,(0,y-h/2+.2,0),(w+.5,.7,d+.5),PG if i<2 else solid(INK))
    P(s,(0,7.0,-5.9),(4.8,11.6,1.0),ribs(4),rot=(11,0,0)); 
    for i,k in enumerate("bygr"): gem(s,(0,11.0-2.6*i,-5.7-.5*i),1.4,k)
    for k in(-1,1):
        for i,(x,h,w) in enumerate(((6.4,6.0,5.4),(6.8,5.0,6.8),(7.2,3.6,8.2))): P(s,on_arm(k,A,x,20.6-4.6*i,0),(w,5.0,w+.6),silk(seed=k,hem=False,cuff=i==2),rot=(0,0,A*k))
        P(s,on_arm(k,A,7.0,9.0,0),(3.8,2.6,3.8),ribs(3),rot=(0,0,A*k)); P(s,(k*5.4,24.6,0),(7.2,1.7,8.0),ribs(4),rot=(0,0,-12*k)); P(s,(k*5.6,23.5,0),(7.6,.8,8.4),PG,rot=(0,0,-12*k))
        P(s,(k*2.9,15.4,-4.0),(2.2,16,.8),ribs(4,"h"),rot=(4,0,2*k)); P(s,(k*3.1,7.2,-4.8),(2.6,1.4,.9),PG)
    # митра
    q_head(s,.6)
    for i in range(6):
        w=(10.6,10.4,9.4,7.6,5.2,2.6)[i]; P(s,(0,31.8+2.1*i,.2+.15*i),(w,2.2,w*(1.0-.09*i)),silk(seed=2,hem=False)); P(s,(0,31.8+2.1*i,-(w*(1.0-.09*i))/2-.1+.15*i),(1.6,2.2,.5),PG)
    for k in(-1,1):
        P(s,(k*5.0,28.0,.4),(1.0,8.6,9.8),silk(seed=k)); P(s,(k*4.7,26.6,-4.9),(1.3,6.0,.9),PG); P(s,(k*3.9,30.2,-5.1),(1.8,1.3,.9),PG); P(s,(k*2.6,31.4,-5.2),(2.0,1.2,.9),PG); P(s,(k*2.4,21.0,5.0),(2.6,9.6,.6),ribs(4,"h"),rot=(-6,0,3*k))
    P(s,(0,28.0,5.2),(10.6,8.8,1.0),silk(seed=5)); P(s,(0,32.4,-5.3),(4.0,1.2,.9),PG); gem(s,(0,35.2,-4.7),2.4,"b")
    # парящее ядро и кольцо плит
    q=48.2 if not fly else 49.4; lit_(s,(0,q,0),(2.6,2.6,2.6),GEM["g"],1,rot=(35,45,0))
    n=8; R=11.5
    for i in range(n):
        a=2*math.pi*i/n+(.4 if fly else .1); yy=8; c=(R*1.3*math.cos(a),yy+1.4*math.sin(2*a),R*1.3*math.sin(a))
        if fly: P(s,c,(3.6,5.4,.9),ribs(4,core=("fb",GEM["g"],1)),rot=(0,90-math.degrees(a),0),seed=i)
    for i in range(4):
        a=math.pi/2*i+.6; P(s,(3.6*math.cos(a),q,3.6*math.sin(a)),(1.9,3.4,.6),ribs(3),rot=(0,90-math.degrees(a),0))
    return s

def gems(fly=False):
    """Четыре камня ихора выросли в кристаллы и держат плиты кванта."""
    s=Scene(); A=24 if fly else 10; under(s,A,fly,solid(OR)); q_body(s,1.0); q_belt(s,.7); q_head(s,1.1)
    def crystal(c,L,w,k,rot,seed=0):
        col=np.array(dict(b=(44,84,236),y=(244,178,30),r=(222,40,34),g=(34,190,72))[k],float)
        def paint(name,tw,th):
            t=np.zeros((th,tw,3))+col*(.92 if name in"fl" else .66); g=np.full((th,tw),.22)
            t[:,:max(1,tw//3)]=np.minimum(255,col*.55+130)*(1 if name in"flt" else .75); Y,X=np.mgrid[0:th,0:tw]; t[(X+Y+seed)%9==0]=np.minimum(255,col*.7+90); return t,g
        R=np.radians(rot); up=np.array((-math.sin(R[2])*math.cos(R[0]),math.cos(R[2])*math.cos(R[0]),math.sin(R[0]))); c=np.array(c,float)
        P(s,c+up*L*.42,(w,L*.84,w),paint,rot=rot); P(s,c+up*L*.92,(w*.58,L*.22,w*.58),paint,rot=rot)
    e=1.35 if fly else 1
    for k in(-1,1):
        q_arm(s,k,A,.9); q_leg(s,k,fly,.6)
        P(s,on_arm(k,A,6.9,24.2,0),(6.2,3.2,6.8),ribs(4),rot=(0,0,(A-16)*k)); P(s,on_arm(k,A,6.9,22.4,0),(6.6,.9,7.2),PG,rot=(0,0,(A-16)*k))
        for i,(x,z,L,w,r) in enumerate(((7.0,0,9.5,2.8,-28),(9.2,-1.6,6.6,2.2,-52),(5.4,1.6,6.8,2.0,-10),(8.4,2.4,5.6,1.8,-44))): crystal((k*x,25.2,z),L*e,w,"y",(0,0,r*k),i)
        for i,(z,L,r) in enumerate(((-.4,5.2,-34),(1.6,4.2,-20))): c=on_arm(k,A,8.2,13.6+1.6*i,z); crystal(c,L*e,1.6,"y",(0,0,(r+A)*k),i)
        P(s,on_arm(k,A,6.2,13.2,0),(5.6,3.0,5.8),silk(seed=k),rot=(0,0,A*k))
        p,a=on_leg(k,2.2,7.4,-2.8,fly); P(s,p,(4.2,3.4,1.2),PG,rot=(a,0,0)); crystal((p[0],p[1]-1.2,p[2]-.4),5.0*e,1.9,"r",(-24,0,-12*k),1); crystal((p[0]+1.3*k,p[1]-1.0,p[2]-.2),3.6*e,1.4,"r",(-14,0,-34*k),2)
        p,a=on_leg(k,4.4,3.0,1.0,fly); crystal(p,5.4*e,1.8,"g",(24,0,-32*k),1); p,a=on_leg(k,3.4,2.4,2.6,fly); crystal(p,4.2*e,1.5,"g",(48,0,-14*k),2)
        P(s,(k*3.4,8.6,-3.2),(2.6,7.4,.6),silk(seed=k,cut=2),rot=(3,0,8*k),pivot=(k*3.2,12.4,-3)); P(s,(k*2.7,7.6,3.4),(4.6,9.4,.6),silk(seed=k+2,cut=2),rot=(-10-(24 if fly else 0),0,4*k),pivot=(k*2.7,12.4,3))
    for i,(x,L,w,r) in enumerate(((0,10.0,2.6,0),(-2.6,7.6,2.2,16),(2.6,7.6,2.2,-16),(-4.4,5.4,1.8,34),(4.4,5.4,1.8,-34))): crystal((x,31.6,-1.4+.5*abs(x)),L*e,w,"b",(12,0,r),i)
    P(s,(0,32.6,0),(10.2,1.6,10.0),PG); P(s,(0,12.4,0),(9.8,1.5,6.2),BL); gem(s,(0,12.4,-3.4),1.6,"r")
    P(s,(0,20.6,-3.2),(5.6,5.6,.8),PG,rot=(0,0,45)); 
    for i,(x,y,k) in enumerate(((0,1.45,"b"),(1.45,0,"y"),(0,-1.45,"g"),(-1.45,0,"r"))): gem(s,(x,20.6+y,-3.7),1.7,k,set_=False)
    P(s,(0,20,3.4),(6.4,7.0,1.4),ribs(4,core=("b",GEM["g"],2)))
    for i,(x,L,r,k) in enumerate(((-2.6,9,34,"b"),(2.6,9,-34,"g"),(-2.4,8,62,"r"),(2.4,8,-62,"y"))): crystal((x,20-2*(i>1),4.0),L*e,2.2,k,(24,0,r),i)
    if fly:
        for i in range(8):
            a=math.pi*i/4; crystal((12.5*math.cos(a),8+2*math.sin(a*2),9*math.sin(a)),4.0,1.5,"bygr"[i%4],(0,0,0),i)
    return s

def molten(fly=False):
    """Живой ихор вытекает из-под плит: плиты держатся на нём, как льдины."""
    s=Scene(); A=22 if fly else 9; rs=random.Random(4)
    def goo(name,tw,th):
        Y,X=np.mgrid[0:th,0:tw]; q=goo.q; v=np.sin(X*.8+q*1.9+np.sin(Y*.21+q)*1.8)+np.sin(Y*.17+X*.3+q*2.7); t=np.zeros((th,tw,3)); g=np.zeros((th,tw))
        for lim,c,gl in((-9,(112,44,4),0),(-1.0,(168,74,4),0),(-.2,(214,104,10),.25),(.7,(255,158,34),.55),(1.45,(255,226,128),.85)): m=v>=lim; t[m]=c; g[m]=gl
        return t,g
    goo.q=0
    under(s,A,fly,goo); P(s,(0,28,0),(8.6,8.6,8.6),goo); P(s,(0,18,0),(8.8,12.2,4.8),goo)
    R4=ribs(4); 
    def fl(c,size,rot=(0,0,0),core=None): P(s,c,size,ribs(4,core=core),rot=rot)
    e=.9 if fly else 0
    P(s,(0,28.6,-3.9-e*.4),(9.8,5.4,2.6),uvpaint(Q1,0,0,8,8,8)); fl((0,33.0+e,.4),(9.0,1.6,8.6),(4,0,0)); fl((-4.9-e,28.6,1.4),(1.4,7.0,5.6),(0,0,4)); fl((4.9+e,28.6,1.4),(1.4,7.0,5.6),(0,0,-4)); fl((0,28.4,5.0+e),(7.0,6.6,1.3)); fl((0,24.4-e*.3,-4.7),(4.6,1.6,1.4))
    fl((-2.75-e*.6,21.4,-3.1-e*.3),(4.4,4.6,1.3),(0,0,7)); fl((2.75+e*.6,21.4,-3.1-e*.3),(4.4,4.6,1.3),(0,0,-7)); fl((-2.2-e*.4,16.0-e*.4,-3.0),(3.4,3.4,1.2),(0,0,-6)); fl((2.2+e*.4,16.0-e*.4,-3.0),(3.4,3.4,1.2),(0,0,6))
    gem(s,(0,19.2,-3.6),3.0,"g"); fl((0,21.0,3.2+e),(7.6,5.6,1.3),(0,0,3)); fl((0,15.0,3.0+e),(5.6,3.4,1.2),(0,0,-5))
    for k in(-1,1):
        fl(on_arm(k,A,7.6+e,24.0+e,0),(6.2,2.6,6.6),(0,0,(A-20)*k)); fl(on_arm(k,A,8.5+e,20.2,0),(1.4,4.6,5.0),(0,0,(A+4)*k),("lr",GEM["g"],1)); fl(on_arm(k,A,8.4+e,14.0,0),(1.6,5.4,5.4),(0,0,(A-4)*k)); fl(on_arm(k,A,6.2,13.6,-2.9-e*.4),(4.4,5.0,1.2),(0,0,A*k)); fl(on_arm(k,A,6.2,20.0,-2.7),(3.6,3.2,1.0),(0,0,(A+5)*k))
        for y,h,z,r in((8.6,5.0,-2.8-e*.4,5),(2.2,3.6,-3.0-e*.4,-4)): p,a=on_leg(k,2.3,y,z,fly); fl(p,(3.8,h,1.2),(a,0,r*k),("f",GEM["g"],1) if y>5 else None)
        for y,h in((8.0,5.4),(2.0,3.4)): p,a=on_leg(k,4.6+e*.6,y,0,fly); fl(p,(1.2,h,4.6),(a,0,-4*k))
        p,a=on_leg(k,2.2,2.6,2.8+e*.5,fly); fl(p,(3.8,4.8,1.1),(a,0,0)); p,a=on_leg(k,2.2,9.0,2.6,fly); fl(p,(3.6,3.6,1.0),(a,0,3*k))
    # гребень и плащ из живого ихора
    for i in range(7):
        x=(i-3)*1.45; h=(3.2,5.2,7.4,9.6,7.0,5.6,3.0)[i]; P(s,(x,33.6+h/2,1.4+.4*abs(i-3)),(1.5,h,2.2),goo,rot=(16+(18 if fly else 0),0,-x*3.2),pivot=(x,33.6,1),seed=i); lit_(s,(x*1.12,33.8+h*(.97 if not fly else .85),1.4+h*(.3 if not fly else .62)+.4*abs(i-3)),(.9,1.2,.9),HOT,1,rot=(0,0,45))
    n=9
    for i in range(n):
        x=(i-(n-1)/2)*1.25; L=(15,18.5,14,20,22,19,15.5,19,14)[i]; r=(-8-.6*abs(x)) if not fly else -34; goo.q=i*1.7
        P(s,(x,23.5-L/2,3.9),(1.4,L,1.0+.4*(i%2)),goo,rot=(r,0,x*(1.5 if not fly else 6)),pivot=(x,23.5,3.6),seed=i)
        a=math.radians(-r); zr=math.radians(x*(1.5 if not fly else 6)); LL=L+1.4; lit_(s,(x+math.sin(zr)*LL,23.5-LL*math.cos(a)*math.cos(zr),3.9+LL*math.sin(a)),(1.2,1.6,1.2),HOT if i%2 else ICH,.9)
    if fly:
        for k in(-1,1):
            for i in range(8):
                f=i/7; ang=58-88*f; L=17-7*f; ar=math.radians(ang); 
                feather(s,(3.6,22.4-3.2*f),ang,L,2.0,k,5.0+.2*i,goo,solid(HOT,edge=False,glow=.9),seed=i)
            for i in range(3): ar=math.radians((50,18,-14)[i]); P(s,(k*(3.6+7*math.cos(ar)),22+7*math.sin(ar),4.5),(6.6-i,2.8,.9),R4,rot=(0,0,(50,18,-14)[i]*k))
    for i in range(16 if fly else 6): lit_(s,(rs.uniform(-10,10),rs.uniform(-1.5,6 if fly else .4),rs.uniform(-6,6)),(.9,.9,.9),HOT if i%2 else ICH,.8,rot=(20*i,31*i,0))
    return s

LIST=[
 (archon,"1. Архонт","Целый квант, поверх него кафтан и капюшон ихора. Крылья ихора собраны из плит кванта",9.3,20.5),
 (halves,"2. Две половины","Слева квант, справа ихор, посередине золотой шов",10.4,18.5),
 (black,"3. Чёрный квант","Плиты кванта в цвете сапог ихора, рёбра налиты ихором. Рога, шарф, все четыре камня",9.6,20.5),
 (priest,"4. Жрец","Колокол рясы, митра с золотой аркой, над ней парит зелёное ядро кванта",8.9,24.5),
 (gems,"5. Самоцветы","Четыре камня ихора проросли кристаллами сквозь квант",9.6,20.5),
 (molten,"6. Живой ихор","Вместо тела текучий ихор, плиты кванта плавают на нём, как льдины",9.6,20.5)]
if __name__=="__main__":
    only=sys.argv[1:]; O=HERE+"/out/"
    if not only:
        im=Image.new("RGB",(1720,612),(22,21,27)); d=ImageDraw.Draw(im); f=ImageFont.truetype("C:/Windows/Fonts/arialbd.ttf",24)
        for i,(m,y) in enumerate(((orig_ichor,28),(orig_ichor,208),(orig_quant,28),(orig_quant,208))): im.paste(m().render(y,430,560,12.5,9,16),(430*i,52))
        d.text((16,12),"Оригинал: ихор",font=f,fill=(255,238,205)); d.text((876,12),"Оригинал: квант",font=f,fill=(255,238,205)); im.save(O+"roots_orig.png")
    for n,(make,title,sub,scale,cy) in enumerate(LIST):
        if not only or str(n+1) in only: sheet(make,title,sub,O+"roots%d.png"%(n+1),cy=cy,scale=scale)
    if not only or "page" in only:
        for i in range(2):
            rows=[Image.open(O+"roots%d.png"%(i*3+j+1)) for j in range(3)]; page=Image.new("RGB",(rows[0].width,sum(r.height for r in rows)))
            for j,r in enumerate(rows): page.paste(r,(0,j*rows[0].height))
            page.save(O+"roots_page%d.png"%(i+1))
