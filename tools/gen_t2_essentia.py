# -*- coding: utf-8 -*-
"""Фиал-станция, Эссентиальная Горелка, кристальная пыль и синтетические осколки.

Основа машин - общий корпус machine_side.png, поверх рисуется «лицо» 32x32.
Запуск: python tools/gen_t2_essentia.py [лист.png]
"""
import json,math,os,random,sys
from PIL import Image
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import gen_rift_blocks as B
from gen_rift_blocks import Tex,hexes
RES=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),"src/main/resources/assets/unboundtech")
SHEET=[]
def save(im,kind,name):
    im.save("%s/textures/%s/%s.png"%(RES,kind,name)); SHEET.append(im)
def dump(path,data):
    with open("%s/%s.json"%(RES,path),"w",encoding="utf-8",newline="\n") as f: json.dump(data,f,indent=2); f.write("\n")
def layer(): return Tex()
def face(t,name):
    im=Image.open(RES+"/textures/blocks/machine_side.png").convert("RGBA"); im.alpha_composite(image(t).resize(im.size,0)); save(im,"blocks",name)
def image(t):
    o=Image.new("RGBA",(32,32))
    for y in range(32):
        for x in range(32): o.putpixel((x,y),tuple(t.p[x,y]))
    return o
def frame(t,x0,y0,x1,y1):
    """Латунная рама с тёмной нишей внутри."""
    b=B.BRASS
    t.rect(x0-1,y0-1,x1+1,y1+1,B.IRON[0]); t.rect(x0,y0,x1,y1,b[4])
    t.rect(x0,y0,x1,y0,b[6]); t.rect(x0,y0,x0,y1,b[5]); t.rect(x0,y1,x1,y1,b[2]); t.rect(x1,y0,x1,y1,b[3])
    t.rect(x0+2,y0+2,x1-2,y1-2,B.IRON[0]); t.rect(x0+2,y0+2,x1-2,y0+2,b[1]); t.rect(x0+2,y0+2,x0+2,y1-2,b[1])
    for x,y in((x0,y0),(x1-1,y0),(x0,y1-1),(x1-1,y1-1)): t.rect(x,y,x+1,y+1,b[6]); t.put(x+1,y+1,b[2])
    for x in(x0+5,x1-6): t.put(x,y0+1,b[2]); t.put(x+1,y1-1,b[6])

def phial(active):
    t=layer(); frame(t,8,4,23,27); G=hexes("1C3A48 2F5F72 5C96A6 A4D4DC E8FBFF"); I=B.IRON; b=B.BRASS
    L=hexes("0E4A66 1682A4 34BCDC 9CF0FF") if active else hexes("0A2A3A 104358 1A5D74 2F7E96")
    t.rect(14,6,17,8,I[5]); t.rect(14,6,17,6,I[7]); t.rect(17,7,17,8,I[2])      # зажим
    for y in range(9,15): t.put(15,y,I[7]); t.put(16,y,I[3])                    # игла
    t.rect(13,12,18,13,b[4]); t.rect(13,12,18,12,b[6]); t.put(15,13,I[7]); t.put(16,13,I[3])  # горлышко
    for y in range(14,25):                                                       # пузырёк
        w=2 if y<16 else 3 if y==16 else 4
        for x in range(16-w,16+w):
            edge=x in(16-w,15+w) or y==24
            liquid=y>=(17 if active else 21)
            t.put(x,y,G[1] if edge else L[1 if (x*3+y*5)%7 else 2] if liquid else G[0])
        t.put(16-w,y,G[2])
    y=17 if active else 21; t.rect(13,y,18,y,L[3]); t.rect(13,15 if active else 18,13,22,G[4]); t.put(14,18,G[3])
    if active:
        for x,y in((17,20),(14,22),(16,18)): t.put(x,y,L[3])
        t.put(15,15,L[3]); t.put(15,16,L[2])
    t.rect(11,25,20,25,b[3]); t.rect(11,25,20,25,b[5]) if active else None
    for i,y in enumerate((9,13,17,21)):                                         # деления на стойках
        t.put(4,y,b[5]); t.put(5,y,b[2]); t.put(26,y,b[5]); t.put(27,y,b[2])
        t.put(4,y+1,I[1]); t.put(26,y+1,I[1])
    t.rect(3,24,5,26,hexes("36D26A")[0] if active else hexes("23402E")[0]); t.put(3,24,hexes("C8FFD8")[0] if active else hexes("3F6A4E")[0])
    return t

def burner(active):
    t=layer(); frame(t,5,9,26,27); r=random.Random(4); b=B.BRASS
    F=hexes("4A1406 9A2E08 E06414 FFA52E FFE07A FFFFE4") if active else hexes("160808 2A0E08 3E160A 5A220E 74300F 8C4418")
    for x in range(8,24):                                                       # языки: у каждого столбца своя высота
        h=[5,8,11,9,6,8,12,14,11,8,6,9,12,9,6,4][x-8]; h=h if active else max(2,h//3)
        for i in range(h):
            k=i/h; c=5 if k<.12 and active else 4 if k<.3 else 3 if k<.55 else 2 if k<.8 else 1
            t.put(x,24-i,F[c])
        if active and r.random()<.35: t.put(x,24-h-1-r.randint(0,1),F[2])
    for _ in range(10): x=r.randrange(8,23); t.put(x,24,F[1]); t.put(x+1,23,F[4])
    for x in(10,14,18,22):                                                      # прутья решётки
        for y in range(12,25): t.put(x-1,y,B.IRON[4 if y%5 else 6]); t.put(x,y,B.IRON[1])
    t.rect(8,18,23,18,B.IRON[5]); t.rect(8,19,23,19,B.IRON[1])
    t.rect(9,3,22,6,B.IRON[1])                                                   # щели вытяжки
    for x in range(10,22,3): t.rect(x,3,x+1,6,B.IRON[0]); t.rect(x+2,3,x+2,6,B.IRON[5]); t.put(x,5,F[2] if active else B.IRON[2])
    t.rect(9,2,22,2,b[6]); t.rect(9,7,22,7,b[3])
    return t

PAL=[hexes(s) for s in("5A4E10 9A8A1E D8C83A F6EC7C FFFCD0","5A1204 A02A0A E2501A FF8E4A FFD6A8","0C3458 145E92 2494CC 64CCF0 CCF4FF",
    "123C10 1F6A1A 3A9E2C 74CE58 CCF4B4","4E5058 7E828E B0B4C0 DCDFE8 FFFFFF","1A141E 342A3C 544660 7C6A8A B4A2C0")]
def shard(p):
    """Ровный двуконечный кристалл: три грани, ребро между ними и плечи, где начинается остриё."""
    o=Image.new("RGBA",(32,32)); edge=tuple(c//2 for c in p[0][:3]); ax=math.sqrt(.5)
    for y in range(32):
        for x in range(32):
            u=((x-15.5)-(y-15.5))*ax; v=((x-15.5)+(y-15.5))*ax   # u вдоль кристалла к верхнему правому углу, v поперёк
            w=min(5.0,(17.5-abs(u))*.62)
            if abs(v)>w: continue
            tip=abs(u)>9.5; k=v/w
            if w-abs(v)<.95: c=edge
            elif k<-.28: c=p[4] if tip and u>0 else p[3]
            elif k<.3: c=p[3] if tip and u>0 else p[2]
            else: c=p[2] if tip and u>0 else p[1]
            if c is not edge:
                if abs(abs(u)-9.5)<.55: c=p[4] if k<.3 else p[2]   # плечо
                elif abs(k+.28)<.13: c=p[4]                          # ребро ловит свет
                elif u<-9.5: c=p[1] if k<.3 else p[0]
            o.putpixel((x,y),(*c[:3],255))
    for x,y in((13,15),(14,14),(17,11)): o.putpixel((x,y),(255,255,255,255))
    return o
def dust(p,seed):
    o=Image.new("RGBA",(32,32)); r=random.Random(seed); f={}
    for x in range(3,29):
        h=round(13*(1-((x-15.5)/13.5)**2)+r.uniform(-1,1.2))
        for i in range(h+2): f[x,26-i]=i/(h+2)
    for (x,y),k in f.items():
        lit=(x-15)*-.02+k*.9+r.uniform(-.25,.25); c=p[max(0,min(3,int(lit*4)))]
        if (x,y-1) not in f: c=p[3]
        if (x,y+1) not in f or (x-1,y) not in f or (x+1,y) not in f: c=tuple(v//2 for v in p[0][:3])
        o.putpixel((x,y),(*c[:3],255))
    for _ in range(9):                                          # крупные крупинки
        x,y=r.randrange(7,24),r.randrange(16,25)
        if (x+1,y+1) in f and (x,y) in f: o.putpixel((x,y),(*p[4][:3],255)); o.putpixel((x+1,y),(*p[3][:3],255)); o.putpixel((x+1,y+1),(*p[0][:3],255))
    for x,y in((4,22),(27,21),(9,12),(23,13)): o.putpixel((x,y),(*p[3][:3],255)); o.putpixel((x+1,y+1),(*p[0][:3],255))
    return o

def main():
    for name,draw in(("phial_station",phial),("essentia_burner",burner)):
        face(draw(False),name+"_front"); face(draw(True),name+"_front_active")
        for end in("","_active"):
            T="unboundtech:blocks/"
            dump("models/block/%s%s"%(name,end),{"parent":"block/cube","textures":{"particle":T+"machine_side","down":T+"machine_bottom","up":T+"machine_top","north":T+name+"_front"+end,"south":T+"machine_side","east":T+"machine_side","west":T+"machine_side"}})
        dump("models/item/"+name,{"parent":"unboundtech:block/"+name})
        dump("blockstates/"+name,{"variants":{"active=%s,facing=%s"%(a,f):{"model":"unboundtech:"+name+("_active" if a=="true" else ""),**({"y":y} if y else {})} for a in("false","true") for f,y in(("north",0),("east",90),("south",180),("west",270))}})
    for i,p in enumerate(PAL):
        for n,im in(("crystal_dust",dust(p,i)),("synthetic_shard",shard(p))):
            save(im,"items","%s_%d"%(n,i)); dump("models/item/%s%s"%(n,"_%d"%i if i else ""),{"parent":"item/generated","textures":{"layer0":"unboundtech:items/%s_%d"%(n,i)}})
    if len(sys.argv)>1:
        o=Image.new("RGB",(8*164,2*164),(60,60,66))
        for i,im in enumerate(SHEET): q=im.resize((160,160),0); o.paste(q,(i%8*164,i//8*164),q)
        o.save(sys.argv[1])
main()
