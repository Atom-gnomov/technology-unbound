"""Эскизы: 1 — Ходячий узел (квант-броня), 2 — Таумонавт, 3 — Экзо-голем (мобы и босс).

Запуск: python tools/concepts/scenes.py 1|2|3, картинки ложатся в tools/concepts/out.
"""
from render import *
TC=M+"thaumcraft/textures/"; IC=M+"ic2/textures/blocks/"
nano=tile(OUR+"models/armor/nano_thaum_armor_1.png",(104,20,136,40),add=10)
temper=tile(TC+"blocks/thaumiumblock.png",mul=(.80,.74,.92),sat=.75,add=-8)
temperD=tile(TC+"blocks/thaumiumblock.png",mul=(.5,.46,.56),sat=.6)
brass=tile(IC+"bronze_tank_cap.png",mul=(.98,1.18,1.25),sat=.72,add=-6)
brassD=tile(IC+"bronze_tank_side.png",mul=(.62,.74,.8),sat=.65)
steel=tile(TC+"blocks/metalbase.png",mul=(1.25,1.27,1.32),add=8)
stone=tile(TC+"blocks/golem_stone_side.png",mul=(.82,.80,.86))
stone2=tile(TC+"blocks/es_2.png",mul=(.9,.86,.86),sat=.7)
def weave(c,seed=1,amp=9):
    rs=np.random.RandomState(seed); a=np.zeros((16,16,3))+np.array(c,float)
    for y in range(16):
        for x in range(16): a[y,x]+=(amp if (x+y)%4<2 else -amp*.6)+rs.randint(-4,5)
    return np.clip(a,0,255)
robe=weave((52,40,66)); robeT=weave((92,70,44),3); coat=weave((58,44,36),4); coatL=weave((40,31,27),5); leather=weave((74,50,32),6)
lead=tile(TC+"blocks/metalbase.png",mul=(.95,1.0,1.12)); copper=tile(IC+"bronze_tank_side.png",mul=(.95,.80,.72)); black=np.zeros((16,16,3))+14.
def flat(c): return np.zeros((16,16,3))+np.array(c,float)
VIO=(186,110,255); GOLD=(255,196,70); WHITE=(245,232,255); MAG=(214,70,235)
def rune(x,y,i,col,g):
    R=["1.1","1.1","111",".1.",".1."],["11.","1.1","11.","1..","1.1"],[".1.","1.1",".1.",".1.","111"],["1.1",".1.","111",".1.","1.1"],["111","..1",".1.","1..","111"]
    return [(x+a,y+b,col,g) for b,row in enumerate(R[i%5]) for a,ch in enumerate(row) if ch=="1"]
def body(s,mat,arm=0,legs=True,lean=0):
    s.box((0,18,0),(8.2,12.2,4.2),mat,bevel=False)
    for k in(-1,1):
        s.box((6*k,18,0),(3.6,12,4),mat,rot=(0,0,arm*k),pivot=(5*k,23,0),bevel=False,seed=k)
        if legs: s.box((2.05*k,6,0),(3.9,12,4),mat,bevel=False,seed=k+5)
def node(on=True):
    s=Scene(); body(s,nano,arm=9 if on else 2); e=1 if on else 0; A=9 if on else 2
    s.box((0,28,0),(8.3,8.3,8.3),nano,bevel=False)
    # безликая маска со щелью
    z=-5.9 if on else -4.7
    slit=[(8,y,WHITE if on else (50,44,60),.95*e) for y in range(4,15)]+[(7,y,VIO if on else (40,34,50),.8*e) for y in range(5,14)]
    s.box((0,27.8,z),(8,8.6,1),temper,marks={"f":slit+rune(1,2,0,VIO if on else(70,50,96),.7*e)+rune(12,2,3,VIO if on else(70,50,96),.7*e)})
    s.box((0,32.4,z+.3),(3,3.2,1),temper,rot=(0,0,45))
    # нимб
    n=10
    for i in range(n):
        if i==7 and on: continue
        a=2*math.pi*i/n+math.pi/2
        if on: c=(9.6*math.cos(a),29+9.6*math.sin(a),5.2); r=(0,0,math.degrees(a)-90)
        else:
            t=(i-(n-1)/2)*18; c=(6.4*math.sin(math.radians(t)),23.2,1.0+4.0*math.cos(math.radians(t))); r=(0,t,0)
        s.box(c,(4.6,2.6,1),temper if i%2 else temperD,rot=r,marks={q:rune(3,0,i,VIO if on else(66,48,90),.95*e) for q in "fb"})
    # узел в клетке
    if on:
        s.box((0,19.6,-3.6),(3,3,3),flat(WHITE),rot=(35,45,20),glow=1,bevel=False)
        s.box((0,19.6,-3.6),(4.6,4.6,4.6),flat(VIO),rot=(20,30,45),glow=.55,alpha=.33,bevel=False)
    else: s.box((0,19.6,-2.6),(2.4,2.4,1.4),flat((74,58,96)),rot=(0,0,45))
    for k in(-1,1):
        d=1.7*e
        s.box((k*(3.1+d),20,-3.0-d*.9),(3.4,7.2,1),temper,rot=(0,-24*k*e,-9*k*e),marks={"f":rune(2,3,1+k,VIO if on else(66,48,90),.9*e)})       # грудные створки
        s.box((k*(2.2+d*.5),14.6,-2.8-d*.6),(3.2,3,1),temperD,rot=(0,-14*k*e,8*k*e))
        for i in range(3):                                                             # плечи: веер осколков
            if not on:
                s.box((k*(8.5-.15*i),23.2-2.3*i,0),(1.1,3.0,5.2-.4*i),temper if i!=1 else temperD,rot=(0,0,k*7),seed=i); continue
            s.box((k*(8.0+i*2.1),27.0-i*2.1,0),(5.6-i*.7,1.1,5.6-i*.5),temper if i!=1 else temperD,rot=(0,0,-k*(12+18*i)),seed=i)
        s.box((k*(9.2+1.6*e),15.4,-.2),(1,6.4,4.4),temper,rot=(0,0,(A+3)*k),marks={"l" if k<0 else "r":rune(3,4,2,VIO if on else(66,48,90),.9*e)})
        s.box((k*(3.5+1.5*e),10.2-.6*e,-2.8-1.0*e),(3.6,4.6,1),temper,rot=(-14*e,0,7*k*e))
        s.box((k*(4.6+1.6*e),10.4-.6*e,.6),(1,5,4),temperD,rot=(0,0,11*k*e))
        s.box((k*2.1,3.9,-2.7-1.1*e),(3.4,6.2,1),temper,rot=(-5*e,0,0),marks={"f":rune(2,3,3,VIO if on else(66,48,90),.7*e)})
        for i in range(2):                                                             # спинные осколки: тяга полем
            s.box((k*(1.9+i*2.6*(.55+.45*e)),17-1.6*i,3.0+e*(1.6+.4*i)),(2.1,11.5-2.6*i,.9),temper if i==0 else temperD,rot=(12*e,0,(9+13*i)*k*e),marks={"b":rune(0,3,i,VIO if on else(66,48,90),.9*e)})
        if on:                                                                         # нити поля
            for (x,y,z0,x1,y1,z1) in((0,19.6,-3.6,5.2*k,24.4,-1.8),(0,19.6,-3.6,4.8*k,17.0,-4.4),(5.2*k,24.4,-1.8,10.4*k,17.6,-1.8)):
                m=np.array([(x+x1)/2,(y+y1)/2,(z0+z1)/2]); L=math.dist((x,y,z0),(x1,y1,z1)); ang=math.degrees(math.atan2(y1-y,x1-x)); s.box(m,(L,.32,.32),flat(GOLD),rot=(0,0,ang),glow=.9,bevel=False)
    return s
def diver(on=True):
    s=Scene(); body(s,coatL,arm=5); e=1 if on else 0
    # шлем: шар ступенями
    s.box((0,28.6,0),(10.4,7.6,10.4),brass); s.box((0,28.6,0),(11.4,5,8),brass,seed=2); s.box((0,28.6,0),(8,5,11.4),brass,seed=3); s.box((0,33,0),(7.4,1.6,7.4),brass); s.box((0,34.4,0),(2.4,1.6,2.4),brassD)
    def port(c,rot,sz):
        s.box(c,(sz,sz,1.0),brassD,rot=rot); g=flat((255,186,84) if on else (34,30,28)); q=int((sz-1.6)*2)
        n=np.array([0,0,-1.]) if rot[1]==0 else np.array([math.copysign(1,c[0]),0,0])
        s.box(np.array(c)+n*.45,(sz-1.8,sz-1.8,.6),g,rot=rot,glow=.5*e,bevel=False,marks={k:[(2,2,(255,244,214) if on else (92,86,80),.6*e),(3,2,(255,244,214) if on else (92,86,80),.6*e),(2,3,(255,244,214) if on else (92,86,80),.6*e)] for k in"fblr"})
        if rot[1]==0:
            for t in(-1,0,1): s.box(np.array(c)+np.array([t*1.5,0,-.95]),(.45,sz-1.4,.4),brass,bevel=False)
            for a in(-1,1):
                for b in(-1,1): s.box(np.array(c)+np.array([a*(sz/2-.3),b*(sz/2-.3),-.7]),(1,1,.7),brass)
    port((0,28.7,-5.9),(0,0,0),6.8)
    for k in(-1,1): port((k*5.9,28.9,0),(0,90,0),4.6)
    s.box((0,24.2,0),(12.4,1.6,8.4),brassD)
    for i in(-2,-1,0,1,2): s.box((i*2.5,24.3,-4.4),(1,1,.7),brass)
    # плащ
    s.box((0,17.6,0),(9.4,12,5.6),coat); s.box((0,17,-3.0),(1.6,11.6,.6),leather); 
    for y in(21,18.6,16.2): s.box((0,y,-3.5),(1,1,.5),brass)
    for k in(-1,1):
        s.box((k*2.9,6.6,-1.9),(4.4,11.4,1.6),coat,rot=(5,0,3*k),pivot=(k*2.9,12,-1.9)); s.box((k*4.6,6.6,0),(1.6,11.4,5.4),coat,rot=(0,0,6*k),pivot=(k*4.6,12,0)); s.box((k*2.5,6.6,2.5),(5,11.4,1.4),coat,rot=(-7,0,2*k),pivot=(k*2.5,12,2.5))
        s.box((k*3.1,1.7,-2.9),(4.8,1.4,1.1),lead,rot=(5,0,3*k),pivot=(k*2.9,12,-1.9)); s.box((k*5.2,1.7,0),(1.1,1.4,5.8),lead,rot=(0,0,6*k),pivot=(k*4.6,12,0))
        s.box((k*6.7,19.2,0),(4.8,10.4,5),coat,rot=(0,0,6*k),pivot=(5*k,23,0)); s.box((k*7.6,13.2,0),(5.4,3.4,5.6),brass,rot=(0,0,6*k)); s.box((k*8,10.9,0),(3.8,2.4,4.2),leather,rot=(0,0,6*k))
        s.box((k*2.2,1.3,-.8),(4.4,2.6,6.8),lead,seed=9)
    s.box((0,12.2,0),(10,1.8,6.2),leather); s.box((0,12.2,-3.4),(3,2.6,.8),brass); s.box((0,12.2,-3.9),(1.8,1.6,.3),flat(MAG if on else(40,28,44)),glow=.8*e,bevel=False)
    # бак на спине
    s.box((0,13.2,6.2),(7.4,1.8,6.2),brassD); s.box((0,25.6,6.2),(7.4,1.8,6.2),brass); s.box((0,27,6.2),(2.4,1.6,2.4),brassD)
    if on: s.box((0,18.2,6.2),(5.2,8.0,4.4),flat(MAG),glow=.75,bevel=False)
    else: s.box((0,14.5,6.2),(5.2,.7,4.4),flat((70,30,80)),bevel=False)
    for a in(-1,1):
        for b in(-1,1): s.box((a*3.2,19.4,6.2+b*2.6),(.8,11,.8),brass,bevel=False)
    s.box((0,19.4,6.2),(6,11,5),flat((150,190,205)),alpha=.20,bevel=False)
    for k in(-1,1):                                                                    # шланги
        for i in range(9):
            t=i/8; x=k*(3.4+3.6*math.sin(t*math.pi)); y=25.6+3.2*math.sin(t*math.pi*.9); z=5.6-6.2*t; s.box((x,y,z),(1.3,1.3,1.3),copper if i%2 else leather,rot=(20*i,25*i,0),bevel=False)
        for i in range(9):
            t=i/8; s.box((k*(4+4.9*math.sin(t*1.75)),15-2.6*t+1.0*math.sin(t*3.1),5.6-4.2*t),(1.1,1.1,1.1),copper if i%2 else black+20,bevel=False)
    return s
def exo(on=True):
    s=Scene(); e=1 if on else 0; dy=0 if on else -1.0
    body(s,robe,arm=4); s.box((0,28,0),(8.2,8.2,8.2),flat((26,20,34)),bevel=False)
    # капюшон и монокль
    s.box((0,32.4,.4),(9.8,1.4,9.6),robe); s.box((0,28,4.6),(9.8,9.6,1.4),robe)
    for k in(-1,1): s.box((k*4.8,28,.4),(1.2,9.4,9.4),robe); s.box((k*2.3,6,-2.2),(4.4,12,1),robe,rot=(4,0,2*k),pivot=(0,12,0)); s.box((k*2.3,6,2.3),(4.6,12,1),robe,rot=(-6,0,2*k),pivot=(0,12,0)); s.box((k*2.3,.7,-3.1),(4.6,1.2,.8),robeT)
    s.box((-1.8,28.6,-4.7),(4,4,1.4),brass); s.box((-1.8,28.6,-5.6),(2.6,2.6,1),flat((255,120,50) if on else(52,30,24)),glow=.95*e,bevel=False); s.box((1.9,28.6,-4.4),(4.2,.9,.6),leather); s.box((2.3,28.4,-4.4),(1.4,.8,.5),flat((235,225,210) if on else(70,66,66)),glow=.3*e,bevel=False)
    # ядро и ремни
    s.box((0,19.4,-2.8),(6.6,6.6,1.4),stone); s.box((0,19.4,-3.7),(3.2,3.2,1),flat((255,140,50) if on else(66,44,34)),rot=(0,0,45),glow=.9*e,bevel=False)
    for i,(x,y) in enumerate(((-2.5,21.9),(2.5,21.9),(-2.5,16.9),(2.5,16.9))): s.box((x,y,-3.7),(1.2,1.2,.6),brass)
    for k in(-1,1): s.box((k*3.6,21.6,-2.5),(1.4,7,.7),leather,rot=(0,0,16*k)); s.box((k*3.4,14.6,-2.5),(1.4,5,.7),leather,rot=(0,0,-18*k))
    s.box((0,12.2,0),(9.4,2,5.6),steel); s.box((0,18.4,3.4),(3,14,1.6),steel); 
    for y in(13,16,19,22): s.box((0,y,4.4),(4.4,1.2,1),brass)
    s.box((0,24.6+dy*.3,2.6),(15,1.6,2.4),steel)
    # ноги: стойки, колени, поршни
    for k in(-1,1):
        s.box((k*5.0,9.2,.2),(1.4,6,2),steel,rot=(0,0,4*k)); s.box((k*5.4,3.2,.2),(1.4,6,2),steel); s.box((k*5.4,6.2,0),(2.2,2.6,3),brass); s.box((k*6.2,9.1,1.4),(.8,5,.8),copper,bevel=False); s.box((k*6.2,3.4,1.4),(.8,4,.8),flat((190,192,200)),bevel=False)
        s.box((k*3.0,1.0,-.8),(5.6,2,7),steel); s.box((k*3.0,2.2,-3.4),(4.4,1.2,1.6),brass)
        # катушки
        x=k*6.4; b=26+dy
        s.box((x,b,3.2),(3.8,1.4,3.8),steel)
        for i in range(5): s.box((x,b+1.5+i*1.35,3.2),(3.0-.18*i,.85,3.0-.18*i),copper,seed=i); s.box((x,b+2.1+i*1.35,3.2),(1.7,.6,1.7),black+12,bevel=False)
        s.box((x,b+9.1,3.2),(2.6,2.6,2.6),brass,rot=(0,45,0)); 
        if on: s.box((x,b+9.1,3.2),(3.6,3.6,3.6),flat((190,120,255)),rot=(30,45,10),glow=.45,alpha=.28,bevel=False)
    if on:
        rs=random.Random(5); pts=[(-6.4,35.1,3.2)]
        for i in range(1,9): pts.append((-6.4+12.8*i/9,35.1+rs.uniform(-2.2,2.4),3.2+rs.uniform(-.8,.8)))
        pts.append((6.4,35.1,3.2))
        for a,b in zip(pts,pts[1:]):
            m=[(p+q)/2 for p,q in zip(a,b)]; s.box(m,(math.dist(a[:2],b[:2])+.2,.42,.42),flat((236,214,255)),rot=(0,0,math.degrees(math.atan2(b[1]-a[1],b[0]-a[0]))),glow=1,bevel=False)
    # левая рука - стойка, правая - перчатка голема
    s.box((-8.6,20.4,0),(1.3,6,2),steel,rot=(0,0,-4)); s.box((-9.0,14.6,0),(1.3,6,2),steel,rot=(0,0,-4)); s.box((-8.9,17.4,0),(2.2,2.4,3),brass); s.box((-7.6,12.6,0),(5,2.6,5),leather)
    y=dy*1.4
    s.box((8.2,22,0),(5.4,4.6,6.4),stone2); s.box((8.8,18.4,0),(2.6,3.4,2.8),steel); s.box((9.6,12.6+y,-.4),(7.4,8.4,8.0),stone,marks={"f":rune(3,5,1,(255,150,60) if on else(80,60,50),.95*e)+rune(8,5,4,(255,150,60) if on else(80,60,50),.95*e),"r":rune(3,5,2,(255,150,60) if on else(80,60,50),.95*e)+rune(9,5,3,(255,150,60) if on else(80,60,50),.95*e)})
    s.box((9.6,16.6+y,-.4),(8.2,1.4,8.8),brass); s.box((9.6,9.0+y,-.4),(8.0,1.3,8.6),steel)
    for i in range(3): s.box((7.2+i*2.4,6.4+y,-2.6),(2.0,4.4,2.4),stone2,rot=(10,0,0),seed=i)
    s.box((5.6,8.0+y,1.4),(1.9,3.6,2.2),stone2,rot=(0,0,-18)); s.box((9.6,6.6+y,1.8),(5.6,3.6,2.2),stone2,rot=(-8,0,0),seed=4)
    for k in(-1,1): s.box((9.6+k*2.4,19.2+y*.5,2.8),(.9,5.6,.9),copper,bevel=False)
    return s
def sheet(fn,make,title,sub,out,cy=16.5,scale=13.2,offyaw=28):
    W,H=430,640; im=Image.new("RGB",(W*3+0,H+92),(22,21,27)); d=ImageDraw.Draw(im); f=lambda n,b=0: ImageFont.truetype("C:/Windows/Fonts/"+("arialbd.ttf" if b else "arial.ttf"),n)
    on,off=make(True),make(False)
    for i,(s,yaw,t) in enumerate(((on,28,"с зарядом"),(on,208,"со спины"),(off,offyaw,"без заряда"))):
        im.paste(s.render(yaw,W,H,scale,9,cy),(W*i,92)); d.text((W*i+16,H+92-34),t,font=f(18),fill=(205,200,215))
    d.text((16,12),title,font=f(30,1),fill=(238,232,248)); d.text((16,54),sub,font=f(18),fill=(170,164,184)); im.save(out)
if __name__=="__main__":
    which=sys.argv[1]
    if which=="1": sheet("",node,"1. Ходячий узел","Плиты держит поле узла на груди. Нет тока: плиты защёлкиваются на теле, нимб ложится воротником",HERE+"/out/c1.png",cy=18.5,scale=12.6)
    if which=="2": sheet("",diver,"2. Таумонавт","Латунный водолазный шлем, свинцовый плащ. Жидкость в баке на спине показывает заряд",HERE+"/out/c2.png",cy=17.5,scale=13,offyaw=208)
    if which=="3": sheet("",exo,"3. Экзо-голем","Роба внутри силового каркаса: ядро голема, катушки на плечах, каменная перчатка",HERE+"/out/c3.png",cy=18.5,scale=12.6)
