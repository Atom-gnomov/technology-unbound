"""Запекает эскизы Квант-Гибридной брони в игровые модели.

Облик утверждён по картинкам (tools/concepts/scenes.py «Ходячий узел»,
tools/concepts/ichor.py «Механический змей»), поэтому форма и материалы берутся
оттуда, а здесь разложены по частям тела в нейтральной позе. Выход на каждую
броню: сетка quant_*.bin и два атласа, основа и свечение. Атласы сделаны из
текстур ТК4 и IC2, в репозиторий не идут (.gitignore).

Запуск: python tools/gen_quantum_armour.py
"""
import math,os,struct,sys
import numpy as np
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,os.path.join(HERE,"concepts"))
ARGS,sys.argv=sys.argv,[sys.argv[0]]
import render as R,scenes as V,ichor as I
sys.argv=ARGS
OUT=os.path.join(R.G.ROOT,"textures","models","armor"); MESH=os.path.join(R.G.ROOT,"models","armor")
HEAD,CHEST,LEGS,FEET=range(4)
P_HEAD,P_BODY,P_ARM_R,P_ARM_L,P_LEG_R,P_LEG_L,P_NECK,P_FREE=range(8)
arm=lambda k: P_ARM_L if k>0 else P_ARM_R
leg=lambda k: P_LEG_L if k>0 else P_LEG_R
ZERO=((0,0,0),(0,0,0))

class Rig:
    def __init__(s): s.bones=[]
    def bone(s,name,slot,part,dock=ZERO,fly=None):
        """Жёсткая деталь: dock — поза без заряда, fly — с зарядом. Коробки в своих координатах."""
        b=R.Scene(); s.bones.append((name,slot,part,dock,fly or dock,b)); return b
    def plate(s,name,slot,part,size,mat,dock,fly,**kw): s.bone(name,slot,part,dock,fly).box((0,0,0),size,mat,**kw)

def bloom(t,g):
    """Сияние, как на эскизе: огонь ярче своего цвета, а соседние тексели плиты подсвечены."""
    lit=t*g[...,None]; pad=np.pad(lit,((3,3),(3,3),(0,0))); k=np.exp(-np.arange(-3,4)**2/2/1.35**2); k/=k.sum()
    for ax in(0,1): pad=np.apply_along_axis(lambda v: np.convolve(v,k,"same"),ax,pad)
    b=pad[3:-3,3:-3]; near=np.clip(b.max(2)/255*.75,0,1)*(g<=0); a=np.maximum(np.clip(g*1.06,0,1),near)
    col=np.where(g[...,None]>0,np.clip(t*1.12+b*.45+14,0,255),b/np.maximum(b.max(2,keepdims=True),1)*255)
    return col,a

def save(rig,name,size=512):
    """Раскладывает грани по атласу и пишет сетку (big-endian, читает ArmourMesh)."""
    faces={}
    for _,_,_,_,_,b in rig.bones:
        for o,u,v,n,t,g,al in b.f: faces.setdefault((t.shape,np.round(t).astype("uint8").tobytes(),np.round(g,2).tobytes(),al),(t,g,al))
    base=np.zeros((size,size,3),"uint8"); glow=np.zeros((size,size,4),"uint8"); at={}; x=y=row=0
    # мягкое пятно для ореолов и полоска для нитей
    yy,xx=np.mgrid[0:32,0:32]; d=np.clip(1-np.hypot(xx-15.5,yy-15.5)/15.5,0,1); glow[size-32:,size-32:,:3]=255; glow[size-32:,size-32:,3]=(d**2*255).astype("uint8")
    glow[size-32:size-28,size-40:size-32]=255
    for key in sorted(faces,key=lambda k:(-k[0][0],-k[0][1])):
        t,g,al=faces[key]; h,w=g.shape
        if x+w>size: x,y,row=0,y+row,0
        assert y+h<=size-32,(name,"атлас мал")
        at[key]=(x,y,w,h); gg=np.clip(g,0,1)[...,None]
        base[y:y+h,x:x+w]=np.clip(t*(1-gg*.78),0,255); col,a=bloom(t,g) if al==1 else (t,np.full(g.shape,al))
        glow[y:y+h,x:x+w,:3]=np.clip(col,0,255); glow[y:y+h,x:x+w,3]=a*255
        x+=w; row=max(row,h)
    os.makedirs(MESH,exist_ok=True); quads=0
    with open(os.path.join(MESH,name+".bin"),"wb") as f:
        f.write(struct.pack(">ii",0x55544D31,len(rig.bones)))
        for nm,slot,part,dock,fly,b in rig.bones:
            e=nm.encode(); f.write(struct.pack(">H",len(e))+e+struct.pack(">bb",slot,part)+struct.pack(">12f",*dock[0],*dock[1],*fly[0],*fly[1]))
            groups=([],[],[])
            for o,u,v,n,t,g,al in b.f:
                X,Y,w,h=at[(t.shape,np.round(t).astype("uint8").tobytes(),np.round(g,2).tobytes(),al)]; q=.02
                rec=struct.pack(">19f",*o,*(o+u),*(o+u+v),*(o+v),*n,(X+q)/size,(Y+q)/size,(X+w-q)/size,(Y+h-q)/size)
                if al<1: groups[2].append(rec)
                else:
                    groups[0].append(rec)
                    if g.any(): groups[1].append(rec)
            for G in groups: f.write(struct.pack(">i",len(G))+b"".join(G)); quads+=len(G)
    Image.fromarray(base).save(os.path.join(OUT,name+".png")); Image.fromarray(glow).save(os.path.join(OUT,name+"_glow.png"))
    print(name,"деталей",len(rig.bones),"граней",quads,"атлас занят до строки",y+row)

# ================= «Ходячий узел» =================
# Квантовое берётся с настоящей квантовой брони и иридиевого блока IC2, но
# перекрашено в таумий: рёбра, лампы, заклёпки, дорожки. Свет только фиолетовый.
def shade(l): return tuple(a+(b-a)*(l/255)**1.25 for a,b in zip((17,13,23),(104,90,134)))
def qskin(x,y,w,h):
    """Развёртка квантовой брони в тёмном таумии; лампы и визор светят цветом узла."""
    m=[]
    for v in range(h*2):
        for u in range(w*2):
            c=I.Q[y+v//2,x+u//2]; lamp=c[1]>c[0]+60 or c[2]>c[0]+60
            m.append((u,v,V.VIO if (u+v)%3 else V.WHITE,.85) if lamp else (u,v,shade(float(c.mean())*(1.08 if v%2==0 and u%2==0 else .94)),0))
    return m
def trace(pts,pad=True):
    """Дорожка схемы по точкам; кончается контактом."""
    m=[]
    for (x0,y0),(x1,y1) in zip(pts,pts[1:]):
        n=max(abs(x1-x0),abs(y1-y0),1); m+=[(round(x0+(x1-x0)*t/n),round(y0+(y1-y0)*t/n),(134,74,214),.62) for t in range(n+1)]
    return m+([(pts[-1][0],pts[-1][1],V.WHITE,.95)] if pad else [])
def window(x,y,w,h,seed=0):
    """Окно в пустоту: чернота и звёзды внутри плиты."""
    q=np.random.RandomState(seed+11); m=[(x+i,y+j,(9+4*((i+j)%2),5,17+5*((i*3+j)%2)),0) for i in range(w) for j in range(h)]
    m+=[(x+i,y-1,(26,20,34),0) for i in range(w)]+[(x+i,y+h,(120,104,158),0) for i in range(w)]
    for k in range(max(2,w*h//9)): m.append((x+int(q.randint(w)),y+int(q.randint(h)),(V.WHITE,V.VIO,V.MAG)[k%3],(.95,.7,.75)[k%3]))
    return m

def void():
    r=Rig(); T,D=[np.clip(q*1.14,0,255) for q in(V.temper,V.temperD)]; vi,go,wh=V.VIO,V.GOLD,V.WHITE; rune=lambda x,y,i,g=.95: V.rune(x,y,i,vi,g)
    IR=R.tile("ic2/textures/blocks/iridium_storage_box.png",mul=(.58,.50,.77),add=-22); IR=np.clip(IR.mean((0,1))+(IR-IR.mean((0,1)))*2.4,0,255); N=V.flat((30,24,40)); L=V.flat(vi)      # пустотный иридий, основа, свет
    q=lambda x: qskin(x,20,8,12); a4=lambda x: qskin(x,20,4,12); h8=lambda x: qskin(x,8,8,8)
    b=r.bone("suit",HEAD,P_HEAD); b.box((0,28,0),(9.2,9.2,9.2),N,bevel=False,marks={"l":h8(0),"r":h8(16),"b":h8(24)}); b.box((0,24.3,0),(9.5,1.0,9.5),D); b.box((0,32.7,.4),(1.8,.8,7.4),IR)
    for k in(-1,1): b.box((k*4.8,28.2,.4),(.9,4.0,4.0),IR); b.box((k*5.2,28.2,.4),(.5,1.6,1.6),L,glow=.9,bevel=False)
    b=r.bone("suit",CHEST,P_BODY); b.box((0,18,0),(8.8,12.3,4.8),N,bevel=False,marks={"f":q(20),"b":q(32),"l":a4(16),"r":a4(28)}); b.box((0,23.4,0),(7.0,1.4,5.6),D)
    # хребет: иридиевый разъём, от него дорожки к осколкам
    b.box((0,20.4,2.8),(4.4,4.4,1.0),IR,marks={"b":window(2,2,5,5,3)}); b.box((0,15.6,2.7),(1.7,5.2,.9),D,marks={"b":[(1,y,wh if y%4==0 else vi,.9) for y in range(1,10,2)]})
    belt=r.bone("belt",LEGS,P_BODY); belt.box((0,12.5,0),(9.2,1.7,5.2),D,marks={f:trace([(1,1),(17,1)],False) for f in "fb"}); belt.box((0,12.5,-2.8),(2.6,2.2,.8),IR); belt.box((0,12.5,-3.2),(1.1,1.1,.5),L,rot=(0,0,45),glow=.95,bevel=False)
    for k in(-1,1):
        for x in(2.5,3.8): belt.box((k*x,12.5,-2.75),(.9,2.4,.9),IR,bevel=False); belt.box((k*x,12.5,-3.15),(.45,1.4,.4),L,glow=.85,bevel=False)
        b=r.bone("suit",CHEST,arm(k)); b.box((6*k,18,0),(4.7,12.3,4.7),N,bevel=False,marks={"l":a4(40),"f":a4(44),"r":a4(48),"b":a4(52)})
        # катушка на предплечье: кольца иридия, между ними ток
        b=r.bone("cuff",CHEST,arm(k)); b.box((6*k,12.7,0),(5.2,1.2,5.2),D); b.box((6*k,15.1,0),(4.95,2.4,4.95),L,glow=.6,bevel=False)
        for y in(14.1,15.1,16.1): b.box((6*k,y,0),(5.4,.62,5.4),IR if y!=15.1 else D)
        b=r.bone("suit",LEGS,leg(k)); b.box((2.0*k,7.6,0),(4.55,9.4,4.6),N,bevel=False,marks={f:a4(x)[:8*19] for f,x in zip("lfrb",(40,44,48,52))})
        b=r.bone("suit",FEET,leg(k)); b.box((2.05*k,2.9,0),(4.8,5.9,4.9),N,bevel=False,marks={f:qskin(x,26,4,6) for f,x in zip("lfrb",(0,4,8,12))}); b.box((2.05*k,.9,-.5),(5.0,1.8,6.0),D,marks={f:trace([(1,2),(10,2)]) for f in "lr"}); b.box((2.05*k,5.6,0),(5.1,.9,5.2),D)
    # маска: светящаяся щель, руны по краям, гребень, иридиевые скулы
    slit=[(8,y,wh,.95) for y in range(4,15)]+[(7,y,vi,.8) for y in range(5,14)]
    b=r.bone("mask",HEAD,P_HEAD,((0,27.8,-5.1),(0,0,0)),((0,27.8,-6.2),(0,0,0))); b.box((0,0,0),(8,8.6,1),T,marks={"f":slit+trace([(2,8),(2,10),(5,13)],False)+trace([(13,8),(13,10),(10,13)],False)+rune(1,2,0,.8)+rune(12,2,3,.8)})
    b.box((0,4.6,.2),(3,3.2,1),IR,rot=(0,0,45)); b.box((0,4.6,-.35),(1.1,1.1,.5),L,rot=(0,0,45),glow=.9,bevel=False)
    for k in(-1,1): b.box((k*3.1,-3.0,-.35),(2.2,2.6,.9),IR,rot=(0,0,k*10),marks={"f":[(1+(k<0),y,vi,.85) for y in(1,3)]})
    # нимб: десять сегментов; без заряда ложится воротником
    for i in range(10):
        a=2*math.pi*i/10+math.pi/2; out=9.6 if i!=7 else 11.0; t=(i-4.5)*18; ends=trace([(0,2),(1,2)])+trace([(8,2),(7,2)])
        r.plate("halo%d"%i,HEAD,P_NECK,(4.6,2.6,1),T if i%2 else IR,((6.6*math.sin(math.radians(t)),24.4,.6+4.4*math.cos(math.radians(t))),(0,t,0)),((out*math.cos(a),29+out*math.sin(a),6.4),(0,0,math.degrees(a)-90)),marks={f:rune(3,0,i)+(ends if i%2 else []) for f in "fb"})
    # узел в груди: зажимы кванта держат то, что горит в пустоте
    r.plate("core",CHEST,P_BODY,(3,3,3),V.flat(wh),((0,19.6,-2.3),(0,0,45)),((0,19.6,-4.4),(35,45,20)),glow=1,bevel=False)
    b=r.bone("shell",CHEST,P_BODY,((0,19.6,-2.3),(0,0,45)),((0,19.6,-4.4),(20,30,45))); b.box((0,0,0),(4.6,4.6,4.6),L,glow=.55,alpha=.33,bevel=False)
    b=r.bone("cage",CHEST,P_BODY); b.box((0,19.6,-2.5),(5.0,5.0,.5),IR,rot=(0,0,45)); b.box((0,19.6,-2.7),(3.6,3.6,.4),V.flat((12,7,20)),rot=(0,0,45),bevel=False,marks={"f":window(0,0,7,7,5)})
    for x,y in((0,3.5),(0,-3.5),(3.5,0),(-3.5,0)): b.box((x,19.6+y,-2.9),(1.5,1.5,1.0),IR); b.box((x*.86,19.6+y*.86,-3.3),(.6,.6,.5),L,glow=.95,bevel=False)
    for k in(-1,1):
        s="r" if k<0 else "l"; e=0 if k<0 else 6; sd="l" if k<0 else "r"
        r.plate("chest_"+s,CHEST,P_BODY,(3.4,7.2,1),T,((k*3.1,20,-3.1),(0,0,0)),((k*4.8,20,-5.0),(0,-24*k,-9*k)),marks={"f":trace([(3,8),(3,10),(5 if k<0 else 1,12)])+trace([(2,1),(5,1)],False)+rune(2,3,1+k)})
        r.plate("belly_"+s,CHEST,P_BODY,(3.2,3,1),IR,((k*2.2,14.8,-3.0),(0,0,0)),((k*3.0,14.6,-4.2),(0,-14*k,8*k)),marks={"f":rune(1,0,k+3,.7)})
        for i in range(3):
            w,d=round((5.6-i*.7)*2),round((5.6-i*.5)*2); m=window(2,2,w-4,d-4,i+k) if i==1 else rune(3,1,i+(k>0),.9)+trace([(4,7),(4,8),(w-3,8)])
            r.plate("shoulder%d_%s"%(i,s),CHEST,arm(k),(5.6-i*.7,1.1,5.6-i*.5),(IR,D,T)[i],((k*(8.7-.1*i),23.0-2.3*i,0),(0,0,-k*83)),((k*(8.0+i*2.1),27.4-i*2.1,0),(0,0,-k*(12+18*i))),seed=i,marks={"t":m})
        r.plate("forearm_"+s,CHEST,arm(k),(1,6.4,4.4),T,((k*8.9,15.4,-.2),(0,0,0)),((k*10.6,15.4,-.2),(0,0,3*k)),marks={sd:trace([(4,8),(4,9),(6,11)])+trace([(4,9),(2,11)])+rune(3,3,2)})
        r.plate("thigh_"+s,LEGS,leg(k),(3.6,4.6,1),T,((k*2.4,9.8,-2.9),(0,0,0)),((k*3.6,9.6,-4.0),(-14,0,7*k)),marks={"f":trace([(3,6),(3,7),(5,7)])+rune(2,1,k+1,.85)})
        r.plate("hip_"+s,LEGS,leg(k),(1,5,4),IR,((k*4.8,10.0,.4),(0,0,0)),((k*6.4,9.8,.6),(0,0,11*k)),marks={sd:rune(2,3,k+2,.8)})
        r.plate("shin_"+s,FEET,leg(k),(3.4,5.6,1),T,((k*2.1,4.2,-3.0),(0,0,0)),((k*2.1,4.1,-4.1),(-5,0,0)),marks={"f":trace([(3,7),(3,9)])+trace([(1,1),(5,1)],False)+rune(2,2,3,.85)})
        r.plate("toe_"+s,FEET,leg(k),(3.4,1.4,1.6),IR,((k*2.1,1.0,-3.7),(0,0,0)),((k*2.2,1.3,-4.9),(12,0,0)))
        r.plate("heel_"+s,FEET,leg(k),(2.8,3.4,.9),D,((k*2.1,2.6,2.9),(0,0,0)),((k*2.2,3.0,4.0),(10,0,0)),marks={"b":rune(1,1,k+1,.8)})
        for i in range(2): r.plate("wing%d_%s"%(i,s),CHEST,P_BODY,(2.1,11.5-2.6*i,.9),T if i==0 else IR,((k*(1.9+i*1.5),17-1.6*i,3.2+.5*i),(0,0,0)),((k*(1.9+i*2.6),17-1.6*i,4.9+.4*i),(12,0,(9+13*i)*k)),marks={"b":rune(0,2,i)+trace([(1,8),(1,14-5*i)])+(rune(0,16,2) if i==0 else rune(0,12,3))})
    save(r,"quant_void"); return r

def sketch(r,out,title,sub):
    """Эскизный лист из той же сетки, что идёт в игру: с зарядом, со спины, без заряда."""
    W,H=430,640; sheet=Image.new("RGB",(W*3,H+92),(22,21,27)); d=R.ImageDraw.Draw(sheet); d.text((16,14),title,font=R.ImageFont.truetype("arialbd.ttf",30),fill=(238,234,246)); d.text((16,54),sub,font=R.ImageFont.truetype("arial.ttf",18),fill=(160,156,172))
    for n,(yaw,on,cap) in enumerate(((28,1,"с зарядом"),(208,1,"со спины"),(28,0,"без заряда"))):
        sc=posed(r,on)
        im=sc.render(yaw,W,H,cy=18.5); sheet.paste(im if isinstance(im,Image.Image) else Image.fromarray(np.uint8(np.clip(im,0,255))),(W*n,92)); d.text((W*n+16,H+62),cap,font=R.ImageFont.truetype("arial.ttf",18),fill=(200,196,210))
    sheet.save(out)

# ================= «Механический змей» =================
def ichor():
    r=Rig(); s=r.bone; K,Y,X,Go,Gd,F=I.plate,I.grey,I.ink,I.gold,I.goldD,I.flat; QG,QB,ICH=I.QG,I.QB,I.ICH; vein,skin=I.vein,I.skin
    # шлем: лицо настоящей квантовой брони, поверх визор и лоб
    b=s("helmet",HEAD,P_HEAD); m=lambda x: [(i+1,j+1,c,g) for i,j,c,g in skin(x,8,8,8)]
    b.box((0,28,0),(9.4,9.4,9.4),K,marks={"f":m(8),"l":m(0),"r":m(16),"b":m(24)},bevel=False)
    b.box((0,28.3,-5.0),(7.0,1.9,.9),F(I.QBD),bevel=False); b.box((0,28.3,-5.35),(6.2,1.0,.5),F(QB),glow=.95,bevel=False)
    b.box((0,30.6,-5.0),(8.0,1.8,1.0),K); b.box((0,25.4,-5.0),(3.6,2.6,1.1),Y); b.box((0,33.0,-.6),(2.0,1.4,7.6),Go); b.box((0,31.4,-5.4),(1.3,1.3,.7),F(QG),rot=(0,0,45),glow=.95,bevel=False)
    for k in(-1,1): b.box((k*5.0,28.2,.4),(1.0,4.4,4.0),Y); b.box((k*5.6,28.2,.4),(.6,2.0,2.0),F(ICH),glow=.8,bevel=False)
    # корпус
    b=s("torso",CHEST,P_BODY); m=lambda x: [(i+1,j,c,g) for i,j,c,g in skin(x,20,8,12)]
    b.box((0,18,0),(9.0,12.4,5.0),K,marks={"f":m(20),"b":m(32)},bevel=False); b.box((0,20.6,-2.9),(3.2,3.2,.8),Go,rot=(0,0,45)); b.box((0,20.6,-3.3),(2.0,2.0,.7),F(QG),glow=.9,rot=(0,0,45),bevel=False)
    for y in(22.5,20.3,18.1): b.box((0,y,3.0),(3.0,1.4,1.2),Y,marks={"b":[(2,1,QG,.95),(3,1,QG,.95)]})
    b2=s("belt",LEGS,P_BODY); b2.box((0,12.4,0),(9.7,1.6,5.9),Go); b2.box((0,12.4,-3.05),(2.4,2.0,.8),K); b2.box((0,12.4,-3.5),(1.2,1.0,.4),F(QB),glow=.95,bevel=False)
    for k in(-1,1):
        b.box((k*2.9,21.4,-2.8),(2.9,3.4,.8),K,rot=(0,0,-7*k),marks={"f":vein(3.4,1 if k<0 else 4,QB)}); b.box((k*2.6,17.0,-2.75),(2.7,3.2,.7),Y,rot=(0,0,6*k),marks={"f":vein(3.2,2,ICH,k)}); b.box((k*4.0,14.4,-2.4),(1.0,3.6,1.0),Go,bevel=False)
        a=s("arm",CHEST,arm(k)); a.box((6*k,18,0),(4.65,12.2,4.7),I.suit,bevel=False,seed=k)
        for i,(x,y,w,mat) in enumerate(((6.6,25.1,4.8,K),(7.6,23.1,4.4,Y),(8.2,21.2,3.8,K))): a.box((k*x,y,0),(w,1.5,6.3-.3*i),mat,rot=(0,0,-(12+7*i)*k),marks={q:[(j,1,QG,.95) for j in(3,4)] for q in "fb"} if i==0 else None,seed=i)
        a.box((k*7.2,24.1,0),(4.0,.55,5.6),F(QB),rot=(0,0,-15*k),glow=.85,bevel=False)
        for y,h in((18.6,3.0),(14.6,4.8)):
            m2=vein(h,3,ICH,k)+vein(h,7,QB,2); a.box((6.15*k,y,0),(5.0,h,5.2),K if y<16 else Y,marks={q:m2 for q in "fblr"},seed=k)
        a.box((6.15*k,12.2,0),(5.4,1.1,5.7),Go); a.box((6.15*k,16.6,-2.8),(2.0,1.2,.5),F(QG),glow=.9,bevel=False)
        g=s("thigh",LEGS,leg(k)); g.box((2.0*k,7.6,0),(4.55,9.4,4.6),I.suit,bevel=False,seed=k+5); m2=vein(4.6,2 if k<0 else 6,ICH,k)+vein(4.6,5 if k<0 else 3,QB,1); g.box((2.15*k,9.0,-.1),(4.7,4.6,5.0),K,marks={q:m2 for q in "fblr"},seed=k+3)
        g=s("boot",FEET,leg(k)); g.box((2.05*k,3.2,0),(4.7,6.2,4.8),I.suit,bevel=False,seed=k+7); m2=vein(3.6,2 if k<0 else 6,ICH,k)+vein(3.6,5 if k<0 else 3,QB,1); g.box((2.15*k,3.7,-.1),(4.9,3.6,5.2),K,marks={q:m2 for q in "fblr"},seed=k+3)
        g.box((2.15*k,6.2,-2.8),(3.4,2.4,1.0),Y); g.box((2.15*k,6.2,-3.3),(1.4,1.0,.5),F(QG),glow=.9,bevel=False)
        g.box((2.15*k,1.0,-.7),(5.0,2.1,6.4),K,marks={q:[(x,2,QB if x%5 else (225,240,255),.9) for x in range(1,12)] for q in "lr"}); g.box((2.15*k,2.0,-.7),(5.2,.6,6.6),Go,bevel=False)
    # змей: детали вокруг нуля, вперёд — это -z; по пути их расставляет ModelQuantIchorArmour
    for n in range(2):
        b=s("vertebra%d"%n,CHEST,P_FREE); b.box((0,0,-1.64),(1.8,1.8,3.7),I.lava,glow=.7,bevel=False); b.box((0,0,-.9),(3,3,1.8),K if n==0 else Y,seed=n); b.box((0,0,-2.05),(3.42,3.42,.6),Go if n==0 else Gd,seed=n)
        b.box((0,1.55,-.9),(.45,.35,1.3),F(QB),glow=.95,bevel=False)
        for e in(-1,1): b.box((e*1.55,0,-.9),(.3,.4,1.2),F(QG if n else QB),glow=.9,bevel=False)
        if n==0: b.box((0,1.95,-.9),(.8,.8,.8),F(QG),rot=(45,45,0),glow=1,bevel=False)
    b=s("tail",CHEST,P_FREE); b.box((0,0,.5),(1.9,1.9,1.6),K); b.box((0,0,1.6),(1.5,1.5,.6),X)
    for k in(-1,1): b.box((k*.42,0,2.6),(.42,.42,1.6),Go,bevel=False)
    def B(b,x,y,z,w,hh,dd,mat,tilt=0,**kw): b.box((x,y,-z),(w,hh,dd),mat,rot=(tilt,0,0),**kw)
    h=s("skull",CHEST,P_FREE); B(h,0,.2,1.0,4.4,3.6,3.2,Y); B(h,0,1.3,3.0,5.2,2.2,6.2,K); B(h,0,2.6,2.2,3.2,.9,4.4,Go); B(h,0,1.4,6.4,3.6,1.6,1.6,K,tilt=8); B(h,0,.0,3.4,3.8,1.0,5.0,I.lava,glow=.85,bevel=False)
    j=s("jaw",CHEST,P_FREE,((0,-1.2,-.4),(0,0,0))); B(j,0,-.4,2.4,4.4,1.1,5.4,Y); B(j,0,-1.1,2.2,3.0,.6,4.2,Go)
    for k in(-1,1):
        B(h,k*2.65,1.5,3.6,.5,1.0,3.6,F(QB),glow=.9,bevel=False); B(h,k*2.7,2.2,3.6,.6,.5,4.2,X,bevel=False); B(h,k*1.1,1.6,7.25,1.0,.6,.3,F(QG),glow=1,bevel=False); B(h,k*2.5,-.5,.9,.7,2.6,.7,Go,tilt=-20,bevel=False)
        B(h,k*1.35,-.4,6.0,.55,1.5,.55,Go,bevel=False); B(h,k*1.35,-1.2,6.0,.35,.8,.35,F(I.HOT),glow=.9,bevel=False); B(h,k*1.5,3.7,.2,.5,1.0,3.6,K,tilt=24); B(j,k*1.1,.5,4.6,.45,.9,.45,Go,bevel=False)
        hood=s("hood_"+("r" if k<0 else "l"),CHEST,P_FREE)
        for i in range(3): w=3.4-.5*i; f=[(x,y,QB if y%4<2 else QG,.8) for x in(1,round(w*2)-2) for y in range(2,7)]; hood.box((k*(2.2+w/2),-.4-1.1*i,.9+.9*i),(w,4.6-.7*i,.6),K if i%2==0 else Y,rot=(12,-20*k,-12*k),marks={"f":f,"b":f})
    save(r,"quant_ichor"); return r

ITEMS=os.path.join(R.G.ROOT,"textures","items"); SLOTS=("helmet","chestplate","leggings","boots")
def posed(r,on=True,keep=lambda bone: True,place=None):
    """Сцена из деталей брони: в позе с зарядом или без; place ставит змеиные детали."""
    sc=R.Scene()
    for bone in r.bones:
        nm,slot,part,dock,fly,b=bone
        if not keep(bone): continue
        pos,rot=(place or {}).get(nm,fly if on else dock); rx,ry,rz=[math.radians(a) for a in rot]
        X=np.array([[1,0,0],[0,math.cos(rx),-math.sin(rx)],[0,math.sin(rx),math.cos(rx)]]); Y=np.array([[math.cos(ry),0,math.sin(ry)],[0,1,0],[-math.sin(ry),0,math.cos(ry)]]); Z=np.array([[math.cos(rz),-math.sin(rz),0],[math.sin(rz),math.cos(rz),0],[0,0,1]]); M=Z@Y@X
        for o,u,v,n,t,g,al in b.f:
            if on or al==1: sc.f.append((M@o+np.array(pos),M@u,M@v,M@n,t if on else t*(1-np.clip(g,0,1)[...,None]*.78),g if on else g*0,al))
    return sc

def icons(r,name,skip=(),place=None,px=32,gain=1.0,yaws=(24,24,24,24)):
    """Иконки 32×32: каждая вещь крупно, с тёмным кантом, как у предметов IC2."""
    sheet=Image.new("RGBA",(px*4,px))
    for slot,nm in enumerate(SLOTS):
        sc=posed(r,True,lambda b: b[1]==slot and not b[0].startswith(tuple(skip)) and (b[2]!=P_FREE or b[0] in (place or {})),place)
        big=sc.render(yaws[slot],900,900,scale=22.0,pitch=14,cy=(29,20,9,4)[slot],cut=True); box=big.getchannel("A").getbbox(); big=big.crop(box); k=(px-2)/max(big.size)
        a=np.asarray(big).astype(float); a[...,:3]*=a[...,3:]/255; w,h=max(1,round(big.width*k)),max(1,round(big.height*k))
        lay=[np.asarray(Image.fromarray(a[...,c].astype("float32")).resize((w,h),Image.BOX)) for c in range(4)]; al=lay[3]; rgb=np.dstack(lay[:3])/np.maximum(al,1)[...,None]*255
        rgb=np.clip(rgb*gain+6,0,255); im=np.zeros((px,px,4)); y,x=(px-h)//2,(px-w)//2
        im[y:y+h,x:x+w,:3]=rgb; im[y:y+h,x:x+w,3]=(al>110)*255; on=im[...,3]>0; p=np.pad(on,1); rim=(p[:-2,1:-1]|p[2:,1:-1]|p[1:-1,:-2]|p[1:-1,2:])&~on; im[rim]=(*((22,14,34) if name=="quant_void" else (44,34,24)),255)
        im=Image.fromarray(im.astype("uint8"),"RGBA"); im.save(os.path.join(ITEMS,"%s_%s.png"%(name,nm))); sheet.paste(im,(px*slot,0))
    return sheet

if __name__=="__main__":
    v=void(); i=ichor(); sketch(v,os.path.join(HERE,"concepts","out","void_quant.png"),"1б. Ходячий узел с квантом","Пустотный иридий, дорожки от рун к контактам, катушки на руках, окна в пустоту. Всё в свете узла")
    at=(-5.6,28.6,-1.5); turn=(0,0,0); icons(v,"quant_void",("wing","heel","halo3","halo4","halo5","halo6","halo7","shoulder2"),gain=1.45,yaws=(24,14,20,24)); icons(i,"quant_ichor",(),{"skull":(at,turn),"hood_r":(at,turn),"hood_l":(at,turn),"jaw":((at[0],at[1]-1.2,at[2]-.4),(-14,0,0))})
