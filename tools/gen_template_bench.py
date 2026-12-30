# -*- coding: utf-8 -*-
"""Стол Шаблонов и четыре листа преобразования.
Запуск: python tools/gen_template_bench.py [лист.png]"""
import math,os,random,sys
from PIL import Image
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from gen_rift_blocks import Tex,hexes,dump,box,BRASS,IRON,CYAN,ROOT
PAPER=hexes("5C4426 8C6C40 B89A66 D8C08C E8D6A8 F4E8C6 FCF6E0")
INK=hexes("20304C 3A5478 6484A4"); SHEET=[]
def save(im,name): im.save("%s/textures/%s.png"%(ROOT,name)); SHEET.append(im)
def parchment(seed,rows=32):
    """Лист с загнутым углом, волокнами и тёмным краем."""
    t=Tex(PAPER[4],seed); r=t.r
    for _ in range(46):
        x,y,n=r.randrange(1,28),r.randrange(1,31),r.randint(2,5); c=PAPER[r.choice((3,5,5))]
        for i in range(n): t.put(min(30,x+i),y,c)
    for i in range(32):
        t.put(i,0,PAPER[5]); t.put(i,31,PAPER[2]); t.put(0,i,PAPER[5]); t.put(31,i,PAPER[2])
    for x,y in((1,30),(30,1),(5,31),(18,31),(31,12)): t.put(x,y,PAPER[1])
    return t
def line(t,x0,y0,x1,y1,c):
    n=max(abs(x1-x0),abs(y1-y0),1)
    for i in range(n+1): t.put(round(x0+(x1-x0)*i/n),round(y0+(y1-y0)*i/n),c)
GLYPHS=[(0,1,2,4,7),(1,3,4,5,7),(0,2,4,6,8),(0,3,6,7,8),(1,2,4,6,7),(0,1,4,5,8),(2,4,5,7,8)]   # знаки 3x3
def glyph(t,x,y,k,c):
    for i in GLYPHS[k%7]: t.put(x+i%3,y+i//3,c)
def drawing(frame=None):
    """Чертёж слитка в трёх видах и две строки знаков; при записи знаки загораются по одному."""
    t=parchment(5); a,b,c=INK
    for p in((5,7,15,7),(5,7,3,11),(15,7,18,11),(3,11,18,11),(3,11,3,15),(18,11,18,15),(3,15,18,15)): line(t,*p,a)
    for x in range(5,17,3): line(t,x,12,x-1,14,c)                       # штриховка грани
    line(t,3,18,18,18,b); t.put(3,17,b); t.put(3,19,b); t.put(18,17,b); t.put(18,19,b)   # размерная линия
    for i in range(40):
        g=i/40*math.tau; t.put(round(25+3.6*math.cos(g)),round(9+3.6*math.sin(g)),b)
    line(t,25,3,25,15,c); line(t,20,9,30,9,c)
    line(t,2,2,12,2,b); line(t,2,3,8,3,c)
    for i in range(12):
        x,y=3+i%6*5-(i%6>4),22+i//6*5; lit=frame is not None and i<=frame*1.5
        if lit: t.rect(x-1,y-1,x+3,y+3,CYAN[5] if i>=frame*1.5-1.5 else hexes("BFE4E0")[0])
        glyph(t,x,y,i*3+i//6,(CYAN[2] if lit else a))
    return t.im
def wood(seed):
    """Доска: длинные волокна, сучок, стыки."""
    P=hexes("23150B 3A2413 54361D 6E4928 86603A A27A4C BE9866"); t=Tex(P[3],seed); r=t.r
    for y0,h in((0,10),(11,9),(21,11)):
        k=r.choice((3,4)); t.rect(0,y0,31,y0+h-1,P[k])
        for _ in range(9):
            x,y,n=r.randrange(-4,28),y0+r.randrange(1,h-1),r.randint(6,16); c=P[k+r.choice((-1,-1,1))]
            for i in range(n): t.put(x+i,y+(i>n//2 and r.random()<.2),c)
        t.rect(0,y0,31,y0,P[k+1]); t.rect(0,y0+h-1,31,y0+h-1,P[1])
    for x,y in((8,5),(23,26)):
        for dx in range(-2,3):
            for dy in range(-1,2):
                if abs(dx)+abs(dy)<3: t.put(x+dx,y+dy,P[1 if abs(dx)+abs(dy)<2 else 2])
    return t.im
def well():
    """Чернильница: медно-латунный стакан с окошком заряда; верхняя треть листа - крышка."""
    t=Tex(BRASS[3],3); t.plate(0,0,31,31,BRASS,3,1.4); t.rect(0,8,31,10,BRASS[1]); t.rect(0,11,31,11,BRASS[6])
    t.rect(9,14,22,26,IRON[0]); t.rect(11,16,20,24,CYAN[2]); t.rect(11,20,20,24,CYAN[4]); t.rect(12,20,19,20,CYAN[6]); t.rect(12,17,13,23,CYAN[5])
    for x,y in((3,14),(27,14),(3,25),(27,25)): t.rivet(x,y)
    return t.im
def shape(kind):
    """Силуэт материала 14x11 в трёх тонах: '1' тёмный, '2' средний, '3' светлый."""
    drop="......1.......\n.....121......\n.....121......\n....12321.....\n....12321.....\n...1233221....\n...1232221....\n...1222221....\n...1222211....\n....11211.....\n.....111......"
    bar="..............\n....111111111.\n...13333333321\n..133333333221\n.1222222222121\n.1222222221111\n.122222222211.\n.11111111111..\n..............\n..............\n.............."
    s=(drop if kind==0 else bar).split("\n"); return s
TONES=[hexes("22362A 578357 C4E4C0"),hexes("3A0850 9A20C4 E89CFF"),hexes("7A2A06 E0701C FFD68A"),hexes("07060C 3A3446 8A82A4")]
def leaf(kind):
    """Развёрнутый лист в рамке цвета материала: силуэт вверху, формула внизу."""
    o=Image.new("RGBA",(32,32)); src=parchment(40+kind).im; T=TONES[kind]; r=random.Random(kind)
    x0,x1=lambda y:4+(y in(9,10,21)),lambda y:27-(y in(13,14,24))
    for y in range(1,31):
        for x in range(x0(y),x1(y)+1):
            if x+y>=54: continue                                       # срезанный угол
            edge=x in(x0(y),x1(y)) or y in(1,30) or x+y==53
            o.putpixel((x,y),(PAPER[0] if edge else src.getpixel((x,y))[:3])+(255,))
    def put(x,y,c):
        if o.getpixel((x,y))[3]: o.putpixel((x,y),c+(255,))
    for x in range(7,25):                                              # рамка: светлый верх, тёмный низ
        put(x,3,T[1]); put(x,4,T[2] if x<20 else T[1]); put(x,18,T[1]); put(x,19,T[0])
    for y in range(3,20): put(7,y,T[1]); put(8,y,T[2] if 4<y<12 else T[1]) if 4<=y<=18 else None; put(24,y,T[0]); put(23,y,T[1]) if 4<=y<=18 else None
    for x,y in((7,3),(24,3),(7,19),(24,19)): put(x,y,T[0])
    for j,row in enumerate(shape(kind)):
        for i,c in enumerate(row):
            if c!=".": put(9+i,6+j,T[int(c)-1])
    if kind==2:
        for x in(12,15,18): put(x,11,T[0]); put(x,12,T[2])             # насечки закалки
    if kind==3: put(13,8,(150,96,214)); put(17,9,(150,96,214)); put(12,11,(110,60,170))
    for i in range(4): glyph_im(put,7+i*5-(i==3),22,kind*2+i,INK[0])
    for i in range(5):
        put(7+i*2,27,INK[1]); put(8+i*2,27,INK[1] if i%2 else INK[2])
    return o
def glyph_im(put,x,y,k,c):
    for i in GLYPHS[k%7]: put(x+i%3,y+i//3,c)
def main():
    save(drawing(),"blocks/template_sheet"); save(wood(9),"blocks/template_wood"); save(well(),"blocks/template_ink")
    strip=Image.new("RGBA",(32,256))
    for f in range(8): strip.paste(drawing(f),(0,32*f))
    save(strip,"blocks/template_sheet_active")
    with open(ROOT+"/textures/blocks/template_sheet_active.png.mcmeta","w",newline="\n") as f: f.write('{"animation":{"frametime":5}}\n')
    T="unboundtech:blocks/"
    def all6(t,uv=None): return {f:(t,uv) for f in "north south east west up down".split()}
    tilt={"origin":[8,10,8],"axis":"x","angle":-22.5}
    E=[]
    for x in(1.5,12.5):
        E+=[box([x,0,2.5],[x+2,7,4.5],all6("wood",[0,0,3,11])),box([x,0,11.5],[x+2,11,13.5],all6("wood",[4,0,7,16])),box([x+.4,3,4.5],[x+1.6,4.4,11.5],all6("wood",[0,6,11,8]))]
    E.append(box([3.5,3.2,12],[12.5,4.4,13],all6("wood",[1,11,14,13])))
    board={f:("wood",[0,0,16,1.5]) for f in("north","south","east","west")}; board["up"]=("wood",[0,0,16,14]); board["down"]=("wood",[0,2,16,16])
    E.append(box([0,9,1],[16,10,15],board,tilt))
    E.append(box([0.5,10,1],[15.5,10.7,1.8],all6("brass",[0,0,15,2]),tilt))
    page={"up":("page",[16,16,0,0])}; page.update({f:("page",[0,0,16,.5]) for f in("north","south","east","west")})
    E.append(box([1.2,10,2.6],[10.4,10.12,12.6],page,tilt))
    side=("ink",[0,5,16,16]); E.append(box([11.8,10,11],[14.4,12.2,13.6],{"north":side,"south":side,"east":side,"west":side,"up":("brass",[4,4,12,12])},tilt))
    E.append(box([12.8,12.2,12],[13.4,14.6,12.6],all6("brass",[2,2,4,12]),tilt))
    for end in("","_active"):
        dump("models/block/template_bench%s.json"%end,{"parent":"block/block","ambientocclusion":False,"textures":{"particle":T+"template_wood","wood":T+"template_wood","brass":T+"rift_brass","ink":T+"template_ink","page":T+"template_sheet"+end},"elements":E})
    dump("models/item/template_bench.json",{"parent":"unboundtech:block/template_bench"})
    dump("blockstates/template_bench.json",{"variants":{"active=%s,facing=%s"%(a,f):{"model":"unboundtech:template_bench"+("_active" if a=="true" else ""),**({"y":y} if y else {})} for a in("false","true") for f,y in(("north",0),("east",90),("south",180),("west",270))}})
    for k in range(4):
        save(leaf(k),"items/transmutation_sheet_%d"%k)
        dump("models/item/transmutation_sheet%s.json"%("_%d"%k if k else ""),{"parent":"item/generated","textures":{"layer0":"unboundtech:items/transmutation_sheet_%d"%k}})
    if len(sys.argv)>1:
        o=Image.new("RGB",(8*200,400),(60,60,66)); show=[i for i in SHEET if i.size==(32,32)]+[strip.crop((0,32*5,32,32*6))]
        for i,im in enumerate(show): q=im.resize((192,192),0); o.paste(q,(i%4*200 if i<4 else (i-4)*200,i//4*200),q) if i<8 else None
        o.save(sys.argv[1])
if __name__=="__main__": main()
