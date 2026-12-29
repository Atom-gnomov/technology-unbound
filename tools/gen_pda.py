# -*- coding: utf-8 -*-
"""КПК Механистов: корпус, предмет в инвентаре, значки карты и панель экрана.

Корпус — сетка для BakedMesh, четыре точки карты на воксель, центр в середине
экрана (docs/design/mechanist_pda.md, §7). Координаты значков и панели читают
client/pda/PdaArt.java и client/gui/GuiMechanistPda.java.

Запуск: python tools/gen_pda.py [лист.png]
"""
import os,random,sys
import numpy as np
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,HERE)
ARGS,sys.argv=sys.argv,[sys.argv[0]]
import gen_colossus as C
import gen_gui_assets as GUI
import gen_rift_blocks as B
sys.argv=ARGS
PAL,hexes,Part=C.PAL,C.hexes,C.Part
GREEN=hexes("06300C 0C5A18 188C28 2EC844 6AF07C A8FAB2 DCFFE0 FFFFFF")
SCREEN_W,SCREEN_H=32,37                                # воксели; экран 128x148 точек

class Flip:
    """Деталь, отражённая слева направо: в игре +x сетки оказывается слева от игрока."""
    def __init__(self,part): self.p=part
    def b(self,at,size,mat,rot=(0,0,0),**kw): self.p.b((-at[0],)+tuple(at[1:]),size,mat,rot=(rot[0],-rot[1],-rot[2]),**kw)

def device(flip=False):
    P={}
    def bone(name): P[name]=Part((0,0,0)); return Flip(P[name]) if flip else P[name]
    p=bone("body"); st,br=PAL["steel"],PAL["brass"]
    # корпус со срезанными углами: три плиты разной ширины
    p.b((0,-4,3),(44,48,5),"steel",seed=1); p.b((0,-4,3.1),(40,53,4.6),"steel",seed=2); p.b((0,-4,5.6),(36,44,2),"leather",seed=3)
    # рама экрана
    for k in(-1,1): p.b((k*17.6,0,0),(3.2,40.4,2.4),"brass",seed=k); p.b((0,k*20.1,0),(38.4,3.2,2.5),"brass",seed=k+4)
    for i in(-1,1):
        for j in(-1,1): p.b((i*17.6,j*20.1,-1.2),(2.2,2.2,1),"copper",seed=i+2*j)
    p.b((0,0,.6),(SCREEN_W,SCREEN_H,.6),"black")
    # бока: кожаные накладки под пальцы на латунных скобах
    for k in(-1,1): p.b((k*22.4,-3,3),(2.4,26,6.4),"leather",seed=k); [p.b((k*22.6,y,3),(2.8,2.6,7),"brass",seed=k*y) for y in(-15,9)]
    # низ: три кнопки, решётка динамика
    for i,x in enumerate((-6,1,8)): p.b((x,-25.4,0),(5,4,1.6),"black",seed=i); p.b((x,-25.2,-.8),(3.6,2.8,1.4),("copper","brass","brass")[i],seed=i)
    p.b((15,-25.4,.2),(7,4.4,1),"steel",marks={"f":[(x,y,st[0],0) for x in range(1,6,2) for y in(1,2,3)]},seed=9)
    p.b((-15.4,-25.4,0),(5,5,1.6),"brass",seed=11)
    # антенна: стальной узел, медная обмотка, стеклянная колба с искрой
    p.b((14,24,3),(8,4,6),"steel",seed=12); p.b((14,26.6,3),(6,1.6,5),"brass",seed=12)
    for i in range(3): p.b((14,28.4+i*1.9,3),(3.8-.3*i,1.3,3.8-.3*i),"copper",seed=i)
    p.b((14,33.4,3),(5,1.4,5),"brass",seed=13)
    for a in(-1,1): p.b((14+a*2.2,37,3),(.7,6.4,.7),"steel",seed=a); p.b((14,37,3+a*2.2),(.7,6.4,.7),"steel",seed=a+3)
    p.b((14,40.6,3),(4.4,1.2,4.4),"brass",seed=14); p.b((14,41.8,3),(1.6,1.6,1.6),"brass",seed=15)
    p.b((-13,23.6,3),(9,3,5.4),"steel",seed=16); p.b((-13,25.4,3),(5,1.2,4),"brass",seed=17)
    p=bone("spark"); p.b((14,37,3),(2.4,2.4,2.4),"brass",rot=(35,45,0),glow=C.FLUX); p.b((14,37,3),(1.5,4.4,1.5),"brass",rot=(0,45,0),glow=C.FLUX,seed=2)
    p=bone("spark_off"); p.b((14,37,3),(2.4,2.4,2.4),"black",rot=(35,45,0))
    p=bone("lamp"); p.b((-15.4,-25.4,-1),(2.8,2.8,1),"steel",glow=GREEN)
    p=bone("lamp_off"); p.b((-15.4,-25.4,-1),(2.8,2.8,1),"black")
    return P

def screen():
    """Кусок карты с одной отметкой: для значка предмета и для вида со стороны."""
    p=Part((0,0,0)); n=len(p.f); p.b((0,0,.1),(SCREEN_W,SCREEN_H,.4),"black"); G,S,F,D=(0x7F,0xA9,0x4C),(0x3D,0x66,0xAE),(0x4C,0x7A,0x33),(0xE0,0xD0,0x90)
    for i in range(n,len(p.f)):
        o,u,v,nn,t,g,a=p.f[i]
        if nn[2]<-.5:
            h,w=g.shape
            for y in range(h):
                for x in range(w):
                    X,Y=x,h-1-y; river=abs(X-(12+5*np.sin(Y/6)))<2.6; c=S if river or X+Y<9 else D if abs(X-(12+5*np.sin(Y/6)))<4 else F if (X-24)**2+(Y-9)**2<70 else G
                    if y<5: c=(24,26,30)
                    t[y,x]=c
            for dx in range(-3,4):
                for dy in range(-3,4):
                    if abs(dx)+abs(dy)<=3: t[h-1-(16+dy),23+dx]=(30,20,12) if abs(dx)+abs(dy)==3 else (0xFF,0x9A,0x3A)
            for dx in range(-1,2): t[h-1-20,15+dx]=(255,255,255); t[h-1-19,15]=(255,255,255)
            g[:]=.55
        p.f[i]=(o,u,v,nn,t,g,a)
    return p

# ================= значки карты =================
CH={".":None}
def glyph(rows,colours):
    im=Image.new("RGBA",(max(map(len,rows)),len(rows)))
    for y,row in enumerate(rows):
        for x,ch in enumerate(row):
            if ch in colours: im.putpixel((x,y),colours[ch]+(255,))
    return outline(im)
def outline(im):
    """Тёмный контур вокруг рисунка, чтобы он читался на любой местности."""
    out=Image.new("RGBA",(im.width+2,im.height+2)); out.paste(im,(1,1)); src=out.copy()
    for y in range(out.height):
        for x in range(out.width):
            if src.getpixel((x,y))[3]: continue
            if any(0<=x+a<out.width and 0<=y+b<out.height and src.getpixel((x+a,y+b))[3] for a,b in((1,0),(-1,0),(0,1),(0,-1))): out.putpixel((x,y),(18,13,10,255))
    return out
FL,CY,BR,CO,IR=B.FLUX,B.CYAN,B.BRASS,B.COPPER,B.IRON
HOT=hexes("2E0C04 5E1A08 9A340C D8601A FF9438 FFC268 FFE8A8 FFFFFF"); RED=hexes("2A0606 540E0C 8A1C16 BE3224 E45A40 F58C6E FCC8B2 FFFFFF")
ICONS=[
 (["b.b.b.b.b","bIIIIIIIb",".IgggggI.","bIgwwGgIb",".IgwGGgI.","bIgGGGgIb",".IgggggI.","bIIIIIIIb","b.b.b.b.b"],{"b":BR[6],"I":IR[3],"g":GREEN[2],"G":GREEN[3],"w":GREEN[5]}),
 (["....w....","...wvp...","...wvp...","w..wvpd..","wp.wvpd.w","wpdwvpdwp","wpdwvpdwp","wpdwvpdwp","ssssssssS"],{"w":FL[7],"v":FL[6],"p":FL[5],"d":FL[4],"s":B.STONE[5],"S":B.STONE[3]}),
 (["......yyb","......yWb","......bbb",".C...rR..","CcC.rR...",".C.rR....","bbrR.....","yYb......","yyb......"],{"y":BR[7],"Y":BR[6],"b":BR[4],"W":CY[6],"r":CO[6],"R":CO[3],"c":CY[4],"C":CY[7]}),
 (["..O...O..","i..O.O..i","ioHHHHHoi","iohhhhhoi","iIIIIIIIi",".iIIIIIi.",".iiIIIii.","..iiiii..",".ss...ss."],{"I":IR[4],"i":IR[6],"h":HOT[5],"H":HOT[6],"o":HOT[4],"O":HOT[6],"s":B.STONE[4]}),
 (["r.......r","Rr.....rR",".Rr...rR.","..Bb.bB..","...bBb...","..bB.Bb..",".bB...Bb.","bB.....Bb","c.......c"],{"r":RED[6],"R":RED[4],"b":BR[7],"B":BR[5],"c":CO[5]})]
DOTS=[(GREEN[3],GREEN[5]),(FL[5],FL[7]),(CY[4],CY[6]),(HOT[4],HOT[6]),(RED[4],RED[6])]

def sheet(im):
    """Правый край листа: значки 16x16, малые, отметки."""
    for i,(rows,c) in enumerate(ICONS): g=glyph(rows,c); im.paste(g,(320+i*16,0),g)
    for i,(a,b) in enumerate(DOTS):                    # малый: ромб цвета цеха
        g=glyph(["..b..",".bba.","bbaaa",".aaa.","..a.."],{"a":a,"b":b}); im.paste(g,(320+i*16,16),g)
    done=glyph(["......G",".....Gg","G...Gg.","Gg.Gg..",".gGg...","..g...."],{"G":GREEN[4],"g":GREEN[2]}); im.paste(done,(320,32),done)
    you=glyph(["...w...","..www..","..www..",".wwgww.",".wg.gw.","wg...gw","g.....g"],{"w":(255,255,255),"g":(178,190,204)}); im.paste(you,(336,32),you)
    go=glyph(["....y....","...yyy...","..yyYyy..",".yyYYYyy.","yyyYYYyyy","...YYY...","...YYo...","...Yoo...","...ooo..."],{"y":HOT[6],"Y":HOT[5],"o":HOT[4]}); im.paste(go,(352,32),go)
    ring=Image.new("RGBA",(17,17))
    for y in range(17):
        for x in range(17):
            d=np.hypot(x-8,y-8)
            if 6.4<=d<8.4 and not(abs(x-8)<2 or abs(y-8)<2): ring.putpixel((x,y),HOT[6 if x+y<16 else 4]+(255,))
    ring=outline(ring); im.paste(ring,(368,32),ring)
    edge=glyph(["..y..",".yYy.","yYYYy"],{"y":HOT[6],"Y":HOT[4]}); im.paste(edge,(392,32),edge)
    # строка списка: обычная, под мышью, выбранная
    for i,(k,rim) in enumerate(((0,(56,53,54)),(1,(120,98,52)),(2,(203,166,76)))):
        b=Image.new("RGBA",(118,20)); r0=random.Random(i)
        face=((34,33,36),(46,43,42),(56,49,38))[k]; low=((26,25,28),(36,33,33),(42,36,28))[k]
        for y in range(20):
            for x in range(118):
                c=face if y<11 else low
                if x in(0,117) or y in(0,19): c=tuple(int(q*(1.0 if x==0 or y==0 else .55)) for q in rim)
                elif y==1 or x==1: c=tuple(min(255,q+16) for q in face)
                b.putpixel((x,y),c+(255,))
        for _ in range(16):                            # редкие потёртости вдоль
            x,y=r0.randrange(3,108),r0.randrange(3,17)
            for q in range(r0.randint(2,5)): b.putpixel((x+q,y),tuple(v+7 for v in b.getpixel((x+q,y))[:3])+(255,))
        im.paste(b,(320,64+i*20))
    # кнопка: обычная, под мышью, нажатая цель
    for i,(k,c) in enumerate(((.72,None),(1.0,None),(1.0,GREEN[3]))):
        b=GUI.tile(GUI.rim_brass(),58,16,i*9,0); GUI.shade(b,k)
        for y in range(16):
            for x in range(58):
                if x in(0,57) or y in(0,15): b.putpixel((x,y),GUI.EDGE)
                elif x==1 or y==1: r,g,bl,_=b.getpixel((x,y)); b.putpixel((x,y),(min(255,int(r*1.35)),min(255,int(g*1.35)),min(255,int(bl*1.3)),255))
                elif x==56 or y==14: r,g,bl,_=b.getpixel((x,y)); b.putpixel((x,y),(int(r*.6),int(g*.6),int(bl*.6),255))
                elif 3<x<54 and 3<y<12: b.putpixel((x,y),(30,28,26,255) if c is None else (18,44,22,255))
        im.paste(b,(320+i*60,128))

def tidy(im):
    """Убирает точки значка, оторванные от корпуса."""
    a=np.asarray(im).copy(); on=(a[...,3]>0)&(a[...,:3].sum(-1)>60); p=np.pad(on,1).astype(int); near=p[:-2,1:-1]+p[2:,1:-1]+p[1:-1,:-2]+p[1:-1,2:]
    on&=near>1; p=np.pad(on,1); rim=(p[:-2,1:-1]|p[2:,1:-1]|p[1:-1,:-2]|p[1:-1,2:])&~on; a[~on]=0; a[rim]=(20,15,12,255)
    im=Image.fromarray(a,"RGBA"); im.save(os.path.join(C.R.G.ROOT,"textures","items","mechanist_pda.png")); return im

W,H=316,208
def panel():
    frame=Image.open(os.path.join(GUI.GUI,"machine_frame.png")).convert("RGBA"); R=GUI.RIM; K=GUI.CORNER; fw,fh=176,166
    im=Image.new("RGBA",(512,256)); field=frame.crop((30,62,126,142)); box=Image.new("RGBA",(W,H))
    for y in range(0,H,field.height):
        for x in range(0,W,field.width): box.paste(field,(x,y))
    box.paste(GUI.stretch(frame.crop((20,0,84,R)),W,"x"),(0,0)); box.paste(GUI.stretch(frame.crop((20,fh-R,84,fh)),W,"x"),(0,H-R))
    box.paste(GUI.stretch(frame.crop((0,20,R,84)),H,"y"),(0,0)); box.paste(GUI.stretch(frame.crop((fw-R,20,fw,84)),H,"y"),(W-R,0))
    for sx,dx in((0,0),(fw-K,W-K)):
        for sy,dy in((0,0),(fh-K,H-K)):
            c=frame.crop((sx,sy,sx+K,sy+K))
            for y in range(K):
                for x in range(K):
                    r,g,b,a=c.getpixel((x,y)); inside=R<=dx+x<W-R and R<=dy+y<H-R
                    if not inside or a and r>b+22: box.putpixel((dx+x,dy+y),(r,g,b,a))
    # гнездо экрана: латунный кант, тень, заклёпки
    def well(x,y,w,h):
        brass=GUI.tile(GUI.rim_brass(),w+6,h+6); GUI.shade(brass,.9)
        for yy in range(h+6):
            for xx in range(w+6):
                e=min(xx,yy,w+5-xx,h+5-yy); r,g,b,_=brass.getpixel((xx,yy)); k=1.25 if e==1 and(xx==1 or yy==1) else .62 if e==1 else 1
                c=GUI.EDGE if e in(0,2) else (min(255,int(r*k)),min(255,int(g*k)),min(255,int(b*k)),255) if e<3 else (11,12,15,255)
                box.putpixel((x-3+xx,y-3+yy),c)
        for a in(x-2,x+w):
            for b in(y-2,y+h):
                for q,(i,j) in enumerate(((0,0),(1,0),(0,1),(1,1))): box.putpixel((a+i,b+j),(BR[7],BR[5],BR[5],BR[1])[q]+(255,))
    well(14,14,164,164)
    im.paste(box,(0,0)); sheet(im); im.save(os.path.join(GUI.GUI,"mechanist_pda.png")); return im

if __name__=="__main__":
    P=device(); C.bake(dict(device(True),picture=screen()),"mechanist_pda",256,"rift"); im=panel()
    whole=C.whole(P,("spark_off","lamp_off")); whole.f+=screen().f
    s=C.R.Scene(); s.f=[(o-np.array((0,8,0)),u,v,n,t,g,a) for o,u,v,n,t,g,a in whole.f]
    ic=C.icon(s,"mechanist_pda",-20,12,8,.41); ic=tidy(ic)
    if len(sys.argv)>1:
        page=Image.new("RGB",(1500,1000),(70,70,78)); page.paste(whole.render(-24,470,560,6.6,14,cy=4),(0,0)); page.paste(whole.render(160,300,360,4.4,14,cy=4),(0,570)); page.paste(ic.resize((256,256),0),(310,620),ic.resize((256,256),0))
        b=im.crop((0,0,W,H)).resize((W*3,H*3),0); page.paste(b,(480,0),b); b=im.crop((320,0,500,150)).resize((180*3-60,150*3-50),0); page.paste(b,(600,640),b); page.save(sys.argv[1])
