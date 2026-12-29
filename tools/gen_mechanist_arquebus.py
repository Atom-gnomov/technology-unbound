# -*- coding: utf-8 -*-
"""Аркебуза Механистов: раскраска модели ModelFluxArquebus (128x64, здесь вдвое крупнее)
и значок Предохранителя. У модели четыре полосы материала: сталь, ствол, ложа, латунь;
справа внизу белое поле для свечения, его цвет задаёт рендер.

Запуск: python tools/gen_mechanist_arquebus.py [лист.png]
"""
import os,random,sys
from PIL import Image
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import gen_rift_folk as F
import gen_colossus as C
from gen_colossus import Part,whole,icon,hexes
ROOT=os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)),"../src/main/resources/assets/unboundtech"))
STEEL=hexes("121317 1D1F25 2A2D35 3A3E48 4E535F 666C79 878D9A B0B6C0")
COPPER=hexes("3A1608 5E2710 8A3E1A B25A28 D27C40 EA9E60 F8C48C FFE4C0")
WOOD=hexes("140A08 22110D 351B14 4A281C 603626 7A4832 966044 B27E5C")
BRASS=hexes("2E2008 4A350E 6A4E16 8C6A20 AE8830 CCA848 E4C870 F6E6A8")
VERD=hexes("1E4438 2E6350 4A8A70")
W,H=256,128
def art():
    r=random.Random(77); im=Image.new("RGBA",(W,H)); p=im.load()
    def put(x,y,c):
        if 0<=x<W and 0<=y<H: p[x,y]=(*c,255)
    # сталь: куски разной ширины со своим кантом
    x=0
    while x<W:
        w=r.choice((14,18,22))
        for y in range(32):
            for i in range(w): put(x+i,y,STEEL[5 if y%16==0 or i==0 else 1 if y%16==15 or i==w-1 else 3])
        for _ in range(4):
            a,b,n=r.randint(2,w-6),r.randint(2,28),r.randint(2,4)
            for i in range(n): put(x+a+i,b,STEEL[r.choice((2,4))])
        x+=w
    # ствол: воронёная сталь, через каждые двенадцать пикселей медная обмотка
    for x in range(W):
        for y in range(32,64):
            q=(y-32)%8; put(x,y,STEEL[(4,3,2,2,2,1,1,0)[q]])
        if x%28 in range(0,8):
            for y in range(32,64): put(x,y,COPPER[(1,5,3,1)[x%28%4] if (y-32)%8 not in(0,7) else (2,6,4,2)[x%28%4] if (y-32)%8==0 else 0])
    for _ in range(46):
        x,y=r.randint(0,W-6),r.randint(33,62)
        if x%28>8 and x%28<23:
            for i in range(r.randint(2,4)): put(x+i,y,STEEL[r.choice((0,4))])
    # ложа: тёмное дерево досками, кожаная обмотка с прошивкой
    for y in range(64,96):
        row=(y-64)//8
        for x in range(W):
            q=(y-64)%8; put(x,y,WOOD[5 if q==0 else 0 if q==7 else 3+(row%2)])
        for _ in range(9):
            a,n=r.randint(0,W-14),r.randint(5,13)
            for i in range(n): 
                if (y-64)%8 in(2,4,5): put(a+i,y,WOOD[r.choice((2,5))])
    for x0 in range(20,W,64):
        for x in range(x0,x0+14):
            for y in range(64,96): put(x,y,hexes("2A1E1A 3C2C26 523E36 6A5248")[1 if (x-x0)%7 else 0])
            if (x-x0)%7==3:
                for y in range(65,96,3): put(x,y,BRASS[5]); put(x,y+1,BRASS[2])
    # латунь: пластины с заклёпками, в углах прозелень
    x=0
    while x<W:
        w=r.choice((16,20,24))
        for y in range(96,128):
            for i in range(w): put(x+i,y,BRASS[6 if (y-96)%16==0 or i==0 else 1 if (y-96)%16==15 or i==w-1 else 4])
        for b in(99,115):
            for a in(3,w-5): put(x+a,b,BRASS[7]); put(x+a+1,b,BRASS[5]); put(x+a,b+1,BRASS[2]); put(x+a+1,b+1,BRASS[1])
        for _ in range(3):
            a,b=r.randint(1,w-5),r.randint(98,125)
            for i in range(r.randint(2,4)): put(x+a+i,b,BRASS[r.choice((3,5))])
        for b in(110,126):
            for i in range(r.randint(2,6)): put(x+1+i,b,VERD[r.randint(0,2)])
        x+=w
    old=Image.open(os.path.join(ROOT,"textures/models/flux_arquebus.png")).convert("RGBA").resize((W,H),0)
    im.paste(old.crop((208,116,W,H)),(208,116)); im.save(os.path.join(ROOT,"textures/models/mechanist_arquebus.png")); return im
def fuse():
    """Стеклянная трубка в двух медных колпачках, внутри Искра."""
    p=Part((0,0,0))
    for k in(-1,1): p.b((0,k*6.6,0),(6.4,3.6,6.4),"copper",seed=k+2); p.b((0,k*9,0),(3,1.8,3),"brass",seed=k+2); p.b((0,k*4.4,0),(7.2,1.2,7.2),"brass",seed=k+4)
    p.b((0,0,0),(3,8,3),"brass",glow=F.ROSE)
    for x in(-1,1):
        for z in(-1,1): p.b((x*2.7,0,z*2.7),(.9,8,.9),"glass")
    return p
if __name__=="__main__":
    a=art(); s=C.R.Scene(); s.f=fuse().f; i=icon(s,"mechanist_fuse",30,14,-40,1.45)
    if len(sys.argv)>1:
        page=Image.new("RGB",(W*5+340,H*5),(70,70,78)); page.paste(a.resize((W*5,H*5),0),(0,0)); b=i.resize((320,320),0); page.paste(b,(W*5+10,10),b); page.save(sys.argv[1])
