# -*- coding: utf-8 -*-
"""Отделка Разломов (docs/design/rift_kinds.md, 3а): кладка пяти цехов, мох и
иней, щебень, корни, сосульки и треснувший кожух реактора.

Рисунок кирпича, плиты, колонны и лампы берётся из gen_rift_blocks.py, у цеха
меняются палитры и добавляются свои детали. Цех микросхем остаётся как был.

Запуск: python tools/gen_rift_wear.py [лист.png]   (после gen_rift_blocks.py и gen_rift_halls.py)
"""
import os,random,sys
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
import gen_rift_blocks as B
from gen_rift_blocks import *
mix=lambda a,b,k:[tuple(round(x*(1-k)+y*k) for x,y in zip(p,q)) for p,q in zip(a,b)]
BASE={n:getattr(B,n) for n in("STONE","SLATE","BRASS","CYAN")}
SILVER=hexes("14181E 2A323C 434F5C 5F6E7C 7F909E A3B4C0 CBD8E0 F2F8FA")
GUN=hexes("0C0D0F 1C1F23 30353B 474E56 636B74 858E97 ADB5BC DDE2E6")
SHOP={
 "crystals":(hexes("0E1219 19212C 253141 34455B 476079 607D98 83A1B8 B0CAD9"),SILVER,hexes("180A30 2C1458 4A2690 7040C8 9A6AEC C09CFA E0CCFF FFFFFF")),
 "wands":(hexes("12130B 1F2114 2D311F 3E442D 525A3D 69724F 88916A AEB58C"),BASE["BRASS"],hexes("08240E 0E401A 18682C 2C9A48 58CC70 96ECA4 D2FCD8 FFFFFF")),
 "foundry":(hexes("170B07 29150F 3D2119 532E24 6C4032 875442 A6705A C99A80"),hexes("240E08 45200F 6A3518 8E4E26 B06C38 CC8E54 E6B680 FAE0BC"),hexes("3A1604 6A2C08 A04C10 D47420 F29A3C FFC06A FFE2AC FFFFFF")),
 "armory":(hexes("0E0F11 181A1D 25282C 34383D 474C52 5D636A 7A8188 A2A8AE"),GUN,hexes("2A0606 540E0C 8A1C16 BE3224 E45A40 F58C6E FCC8B2 FFFFFF")),
}
MOSS=hexes("141F0C 22340F 334C16 486820 62862E 82A544")
ICE=hexes("2F5480 4675A6 6A9CCB 93BEE6 BCDDF8 EAF7FF")
RUB=B.STONE

def palettes(stone,brass,glow):
    B.STONE,B.BRASS,B.CYAN=stone,brass,glow; B.SLATE=mix(BASE["SLATE"],stone,.6)
def reset():
    for n,v in BASE.items(): setattr(B,n,v)

def adorn(t,kind,crack):
    """Чем кладка этого цеха отличается, кроме цвета."""
    r=random.Random(kind+str(crack))
    if kind=="crystals":                              # осколки, проросшие в швах
        for x,y in((6,7),(21,15),(12,23)) if not crack else((25,7),(9,23)):
            for i,h in enumerate((2,4,3)):
                for q in range(h): t.put(x+i,y-q,SHOP[kind][2][6 if q==h-1 else 5 if i==1 else 3])
            t.put(x+1,y+1,SHOP[kind][2][2])
    elif kind=="wands":                               # деревянные клинья между камнями
        W=hexes("23150A 442A14 6B4522 8F6235")
        for x,y in((6,1),(22,9),(6,17),(22,25)):
            if r.random()<.75:
                t.rect(x,y,x+1,y+4,W[2]); t.put(x,y,W[3]); t.put(x,y+1,W[3]); t.put(x+1,y+4,W[0]); t.put(x+1,y+3,W[1]); t.put(x+2,y+4,W[0])
    elif kind=="foundry":                             # сажа сверху камней и окалина
        for row in range(4):
            for x in range(32):
                if r.random()<.33: t.put(x,row*8+r.randint(0,2),B.STONE[1])
        for x,y in((4,13),(18,5),(26,21)): t.put(x,y,SHOP[kind][2][3]); t.put(x+1,y,SHOP[kind][2][1])
    else:                                             # стальные скобы с заклёпками
        for x,y in((13,3),(29,11)) if not crack else((13,19),):
            for q in range(5): t.put(x-2+q,y,GUN[5]); t.put(x-2+q,y+1,GUN[3]); t.put(x-2+q,y+2,GUN[0])
            t.put(x-2,y,GUN[7]); t.put(x+2,y,GUN[7])

def blot(t,seed,n,pal,spread=7,top=False):
    """Пятно, которое растёт от точки: края рваные, в середине светлее."""
    r=random.Random(seed)
    for _ in range(n):
        x,y=r.randrange(32),(r.choice((0,8,16,24)) if top else r.randrange(32)); w=r.randint(3,spread)
        for i in range(w):
            h=max(1,round((1-abs(i-w/2)/(w/2+.01))*r.uniform(1.5,4)))
            for q in range(h):
                k=len(pal)-2 if q==0 else 2 if q<h-1 else 0
                t.put((x+i)%32,y+q,pal[min(len(pal)-1,k+(r.random()<.25))])

def moss(t,seed): blot(t,seed,9,MOSS,8,True); blot(t,seed+1,3,MOSS,5); return t
def frost(t,seed):
    blot(t,seed,9,ICE,9,True); r=random.Random(seed)
    for _ in range(4):                                # веточки инея
        x,y=r.randrange(3,29),r.randrange(4,28)
        for i in range(r.randint(3,5)):
            t.put(x+i,y-i,ICE[4]); t.put(x+i,y-i+1,ICE[1])
            if i%2: t.put(x+i+1,y-i,ICE[3])
    return t

def rubble():
    t=Tex(); r=random.Random(5)
    for _ in range(17):
        x,y,w,h=r.randrange(1,27),r.randrange(1,27),r.randint(2,5),r.randint(2,4); k=r.choice((3,4,4,5))
        t.rect(x,y,x+w,y+h,RUB[k]); t.rect(x,y,x+w,y,RUB[k+2]); t.rect(x,y+h,x+w,y+h,RUB[1]); t.rect(x+w,y+1,x+w,y+h,RUB[k-2])
        t.p[x,y]=(0,0,0,0); t.p[min(31,x+w),min(31,y+h)]=(0,0,0,0)
    for _ in range(14): x,y=r.randrange(31),r.randrange(31); t.put(x,y,RUB[4]); t.put(x+1,y,RUB[2])
    return t
def carpet(pal,seed,share):
    """Клочья: каждый из мелких кусков своего тона, края рваные, просветы видны."""
    t=Tex(); r=random.Random(seed); f={}
    for _ in range(share):                            # пятно ползёт от точки случайным шагом
        x,y=r.randrange(32),r.randrange(32)
        for _ in range(r.randint(14,34)):
            w,h=r.randint(2,4),r.randint(1,2); k=r.choice((1,2,2,3))
            for i in range(w):
                for j in range(h): f[(x+i)%32,(y+j)%32]=k
            x+=r.choice((-2,-1,1,2)); y+=r.choice((-1,0,1))
    for (x,y),k in f.items():
        if (x,(y-1)%32) not in f: k=min(len(pal)-1,k+1)
        if (x,(y+1)%32) not in f: k=0
        t.put(x,y,pal[k])
    for _ in range(30):                               # листики или кристаллики
        x,y=r.choice(sorted(f)); t.put(x,y,pal[-2]); t.put(x+1,y,pal[-1] if r.random()<.4 else pal[-2]); t.put(x+1,y+1,pal[0])
    return t

def wires():
    t=Tex(); r=random.Random(9)
    for x,n,p in((6,24,B.COPPER),(12,14,B.IRON),(18,28,B.IRON),(25,18,B.COPPER)):
        for y in range(n):
            q=x+round(1.6*math.sin(y/4+x)); t.put(q,y,p[5]); t.put(q+1,y,p[2]); 
        for d in(-1,0,1,2): t.put(q+d,n+(d%2),B.COPPER[6]); t.put(q+d,n+1+(d%2),B.COPPER[4])
        t.put(q,n-1,B.IRON[1]); t.put(q+1,n-1,B.IRON[1])
    return t
def roots():
    t=Tex(); r=random.Random(12); W=hexes("20140A 382412 553A1E 75532E 97713F")
    def grow(x,y,n,w):
        for i in range(n):
            t.put(round(x),y,W[3]); t.put(round(x)+1,y,W[1]) if w>1 else None
            if w>2: t.put(round(x)-1,y,W[4])
            if r.random()<.16 and n-i>5: grow(x+r.choice((-1,1)),y+1,(n-i)//2,1)
            x+=r.choice((-.6,0,0,.6)); y+=1
            if y>31: return
    for x,n,w in((5,20,2),(11,29,3),(17,16,2),(22,27,3),(28,14,2)): grow(x,0,n,w)
    for _ in range(9): x=r.randrange(2,30); t.put(x,r.randrange(0,4),MOSS[4]); t.put(x+1,r.randrange(0,3),MOSS[2])
    return t
def icicles():
    t=Tex()
    for x,w,n in((3,4,20),(9,3,11),(14,5,27),(21,3,14),(26,4,22)):
        for y in range(n):
            k=max(1,round(w*(1-y/n)))
            for i in range(k):
                t.put(x+(w-k)//2+i,y,ICE[5] if i==0 and k>1 else ICE[1] if i==k-1 and k>2 else ICE[3])
        t.put(x+w//2,n,ICE[5])
    return t
def leak():
    GL=hexes("0C2406 1A4409 2E720E 4EA61A 7ED434 B4F264 E4FFB0 FFFFFF")
    t=Tex(B.IRON[0],77); t.plate(0,0,31,31,B.IRON,4,1.4)
    HZ=hexes("3A2606 B4831E F0C24A")
    for x in range(32):
        for y in(*range(1,5),*range(27,31)): t.put(x,y,HZ[2 if y in(1,27) else 1] if (x+y)//4%2 else B.IRON[1])
    for x,y in((2,7),(28,7),(2,23),(28,23)): t.rivet(x,y,B.BRASS)
    r=random.Random(3); path=[]; x=15
    for y in range(6,26):                             # трещина и свет из неё
        w=1+(4<abs(16-y)<8)+2*(abs(16-y)<=4)
        path.append((x,y,w)); x+=r.choice((-1,0,1))
    for x,y,w in path: t.rect(x-w-1,y,x+w+1,y,B.IRON[0])
    for x,y,w in path:
        for i in range(-w,w+1): t.put(x+i,y,GL[6 if abs(i)<w/2 else 5 if abs(i)<w else 3])
    for x,y,dx in((11,12,-1),(20,14,1),(12,20,-1),(20,20,1)):
        for i in range(4): t.put(x+dx*i,y-i//2,GL[4 if i<2 else 2]); t.put(x+dx*i,y-i//2+1,B.IRON[0])
    return t

def main():
    kinds=[k for k in KINDS]
    states={n:{} for n in("brick","tile","step","pillar","lamp")}
    item=lambda n:dump("models/item/%s.json"%n,{"parent":"unboundtech:block/"+n})
    def one(tex,name,seed=None): tex.save(name); cube(name,{"all":name}); item(name)
    for kind in kinds:
        own=kind in SHOP; end="_"+kind if own else ""
        if own: palettes(*SHOP[kind])
        names=["rift_brick"+end+s for s in("","_1","_2")]
        if own:
            for i,n in enumerate(names[:2]):
                t=brick(11+i,i); adorn(t,kind,i==1); one(t,n)
            one(brick(13,0),names[2])                 # спокойный камень: он стоит чаще других
            t=tile(21); one(t,"rift_tile"+end)
            dump("models/block/rift_step%s.json"%end,{"parent":"block/half_slab","textures":{k:T("rift_tile"+end) for k in("bottom","top","side")}}); item("rift_step"+end)
            pillar_side().save("rift_pillar_side"+end); pillar_top().save("rift_pillar_top"+end)
            cube("rift_pillar"+end,{"end":"rift_pillar_top"+end,"side":"rift_pillar_side"+end},"block/cube_column"); item("rift_pillar"+end)
            one(lamp(),"rift_lamp"+end)
            names=[names[0]]+[names[2]]*3+[names[1]]
        else: names=[names[0]]*3+names[1:]
        for wear,paint in(("overgrown",moss),("frozen",frost)):
            t=brick(11,0)
            if own: adorn(t,kind,False)
            one(paint(t,40+len(kind)),"rift_brick%s_%s"%(end,wear))
            one(paint(brick(13,0),70+len(kind)),"rift_brick%s_%s_1"%(end,wear))
        # погасшая лампа: то же стекло, но тёмное
        g=B.CYAN; B.CYAN=[tuple(round(c*.32+10) for c in g[min(7,max(0,i-1))]) for i in range(8)]
        t=lamp(); t.crack(9,6,12,B.IRON[0]); one(t,"rift_lamp%s_dark"%end); B.CYAN=g
        reset()
        M=lambda n:{"model":"unboundtech:"+n}
        states["brick"]["kind=%s,wear=whole"%kind]=[M(n) for n in names]
        for wear in("overgrown","frozen"): states["brick"]["kind=%s,wear=%s"%(kind,wear)]=[M("rift_brick%s_%s"%(end,wear)),M("rift_brick%s_%s_1"%(end,wear)),M(names[0] if not own else names[1])]
        states["tile"]["kind="+kind]=[M("rift_tile"+end),{**M("rift_tile"+end),"y":180}] if own else [M("rift_tile"),M("rift_tile"),M("rift_tile_1")]
        states["step"]["kind="+kind]=M("rift_step"+end); states["pillar"]["kind="+kind]=M("rift_pillar"+end)
        states["lamp"]["kind=%s,lit=true"%kind]=M("rift_lamp"+end); states["lamp"]["kind=%s,lit=false"%kind]=M("rift_lamp%s_dark"%end)
    for n,v in states.items(): dump("blockstates/rift_%s.json"%n,{"variants":v})
    for wear,floor,top in(("collapsed",rubble(),wires()),("overgrown",carpet(MOSS,21,11),roots()),("frozen",carpet(ICE,34,11),icicles())):
        n="rift_litter_"+wear; floor.save(n)
        dump("models/block/%s.json"%n,{"ambientocclusion":False,"textures":{"particle":T(n),"all":T(n)},"elements":[{"from":[0,.25,0],"to":[16,.25,16],"shade":False,"faces":{"up":{"uv":[0,0,16,16],"texture":"#all"},"down":{"uv":[0,16,16,0],"texture":"#all"}}}]})
        n="rift_hanging_"+wear; top.save(n); dump("models/block/%s.json"%n,{"parent":"block/cross","textures":{"cross":T(n)}})
    for b in("litter","hanging"):
        dump("blockstates/rift_%s.json"%b,{"variants":{"wear="+w:[{"model":"unboundtech:rift_%s_%s"%(b,w)},{"model":"unboundtech:rift_%s_%s"%(b,w),"y":90}] for w in("collapsed","overgrown","frozen")}})
        dump("models/item/rift_%s.json"%b,{"parent":"item/generated","textures":{"layer0":T("rift_%s_collapsed"%b)}})
    leak().save("rift_leak"); dump("models/block/rift_leak.json",{"parent":"block/orientable","textures":{"front":T("rift_leak"),"side":T("rift_shelf"),"top":T("rift_shelf")}}); item("rift_leak")
    dump("blockstates/rift_leak.json",{"variants":{"facing="+f:{"model":"unboundtech:rift_leak",**({"y":r} if r else {})} for f,r in(("north",0),("east",90),("south",180),("west",270))}})
    if len(sys.argv)>1:
        S=B.SHEET; c=9; o=Image.new("RGB",(c*140,((len(S)+c-1)//c)*140),(60,60,66))
        for i,(n,im) in enumerate(S): q=im.resize((132,132),0); o.paste(q,(i%c*140+4,i//c*140+4),q)
        o.save(sys.argv[1])
main()
