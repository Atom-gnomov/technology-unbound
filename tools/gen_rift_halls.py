# -*- coding: utf-8 -*-
"""Блоки ярусов Разлома (docs/design/rift_halls.md): обстановка, щит, генератор, ловушки.

Палитры и приёмы общие с gen_rift_blocks.py: каждая вещь собрана из кусков
материала, у каждого свой тёмный кант и светлая кромка.

Запуск: python tools/gen_rift_halls.py [лист.png]
"""
import math,os,sys
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from gen_rift_blocks import *
import gen_rift_blocks as B
HAZ=hexes("3A2606 5E400C 8A6114 B4831E D8A530 EFC458 F8DF90 FFF4CC")
PAPER=hexes("4A3A22 6E5836 94794E B39866 CDB382 E0CA9C EEDDB8 FAF0D8")
WOOD=hexes("1A100A 2B1B10 40291A 573A25 704D32 8A6343 A67E58 C49C74")
GREEN=hexes("06210F 0C3D1C 14642E 239246 45BF68 86E39C C9F7D2 FFFFFF")
RED=hexes("2A0606 540E0C 8A1C16 BE3224 E45A40 F58C6E FCC8B2 FFFFFF")
AMBER=hexes("3A1604 6A2C08 A04C10 D47420 F29A3C FFC06A FFE2AC FFFFFF")

# ---- четыре знака рубильников: издалека должны читаться без подсказки
def sign(t,i,cx,cy,pal,k=5,dark=None):
    """Знак 13x13 вокруг центра, линия в два пикселя с тенью под ней."""
    cells=set()
    def dot(x,y): cells.update({(x,y),(x+1,y),(x,y+1),(x+1,y+1)})
    if i==0:                                          # кольцо с точкой
        for a in range(0,360,6): dot(round(5.2*math.cos(math.radians(a))),round(5.2*math.sin(math.radians(a))))
        dot(0,0)
    elif i==1:                                        # треугольник с перекладиной
        for q in range(12): dot(-6+q//2,5-q); dot(6-q//2,5-q)
        for x in range(-6,7): dot(x,5)
        for x in range(-3,4): dot(x,0)
    elif i==2:                                        # молния
        for x,y in((3,-6),(2,-5),(1,-4),(0,-3),(-1,-2),(-2,-1),(-3,0),(-2,0),(-1,0),(0,0),(1,0),(2,0),(3,0),(2,1),(1,2),(0,3),(-1,4),(-2,5)): dot(x,y)
    else:                                             # два полумесяца спинами друг к другу
        for a in range(-70,71,6):
            x,y=5*math.cos(math.radians(a)),6*math.sin(math.radians(a)); dot(round(-6.6+x),round(y)); dot(round(6.6-x),round(y))
    for x,y in cells: 
        if (x+1,y+1) not in cells: t.put(cx+x+1,cy+y+1,dark or pal[0])
    for x,y in cells: t.put(cx+x,cy+y,pal[k+1] if (x-1,y) not in cells or (x,y-1) not in cells else pal[k-1] if (x+1,y) not in cells or (x,y+1) not in cells else pal[k])

def panel(seed):
    t=Tex(IRON[0],seed); t.plate(0,0,31,31,BRASS,3,1.0); t.rect(3,3,28,28,IRON[0]); t.plate(4,4,27,27,SLATE,1,.6)
    for x,y in((1,1),(29,1),(1,29),(29,29)): t.rivet(x,y,COPPER)
    return t
def wire(t,x0,x1,y=15):
    for x in range(x0,x1+1):
        for a,c in((-1,COPPER[1]),(0,COPPER[6]),(1,COPPER[4]),(2,COPPER[1])): t.put(x,y+a,c)
def scheme(i):
    t=panel(120+i)
    if i<4: 
        wire(t,0,6); wire(t,25,31); sign(t,i,15,15,CYAN)
        for x in(5,25): t.plate(x-1,13,x+1,18,BRASS,4,.1)
    elif i==4:                                        # провод со стрелкой по ходу тока
        wire(t,0,31)
        for q in range(7):
            for x in range(11,19-abs(q-3)*2+3): t.put(x,12+q,CYAN[5 if q<3 else 4 if q==3 else 3])
        for q in range(7): t.put(10,12+q,IRON[0])
    elif i==5:                                        # генератор: барабан с обмоткой, провод вниз
        t.plate(7,8,24,20,IRON,4,.3)
        for x in range(9,23,3): 
            for y in range(9,20): t.put(x,y,COPPER[6 if y<12 else 4]); t.put(x+1,y,COPPER[2])
        t.plate(5,11,7,17,BRASS,4,.1); t.plate(24,11,26,17,BRASS,4,.1); t.rect(14,12,17,16,CYAN[5]); t.put(14,12,CYAN[7])
        for y in range(21,32):
            for a,c in((-1,COPPER[1]),(0,COPPER[6]),(1,COPPER[4]),(2,COPPER[1])): t.put(15+a,y,c)
    else:                                             # затвор: плиты и стрелка вниз
        for y in(6,11,16): t.plate(7,y,24,y+3,IRON,4,.3)
        for q in range(5):
            for x in range(11+q,21-q): t.put(x,20+q,HAZ[5 if q<2 else 4])
        for y in range(25,32):
            for a,c in((-1,COPPER[1]),(0,COPPER[6]),(1,COPPER[4]),(2,COPPER[1])): t.put(15+a,y,c)
    return t
def breaker(i):
    """Эмалевая табличка со знаком сверху, прорезь для ручки снизу."""
    t=Tex(IRON[0],140+i); t.plate(0,0,31,31,IRON,3,1.0); t.plate(6,1,25,18,PAPER,5,.5); sign(t,i,15,9,SLATE,1,PAPER[3])
    t.rect(12,20,19,30,IRON[0]); t.rect(13,21,18,29,IRON[1])
    for y in(20,30): t.put(12,y,BRASS[5]); t.put(19,y,BRASS[5])
    for y in range(20,31): t.put(11,y,BRASS[3]); t.put(20,y,BRASS[2])
    for x,y in((1,1),(29,1),(1,29),(29,29),(3,22),(27,22)): t.rivet(x,y)
    return t
def glow(pal,lit): 
    t=Tex(pal[4 if lit else 1],3)
    for y in range(N):
        for x in range(N): d=max(abs(x-15.5),abs(y-15.5)); t.put(x,y,(pal[6] if d<6 else pal[5] if d<11 else pal[4]) if lit else (pal[2] if d<7 else pal[1]))
    return t
def handle(): t=Tex(RED[0],150); t.plate(0,0,31,31,RED,3,1.0); t.rect(6,4,9,27,RED[5]); return t
def metal(pal,k,seed): t=Tex(pal[0],seed); t.plate(0,0,31,31,pal,k,1.3); return t

def shutter():
    t=Tex(IRON[0],160)
    for y in(0,8,16,24):                              # четыре плиты внахлёст
        t.plate(0,y,31,y+7,IRON,4,.9); t.rect(0,y+7,31,y+7,IRON[0])
        for x in range(0,32): t.put(x,y+1,IRON[5])
    for x in(2,28): 
        for y in(3,11,19,27): t.rivet(x,y)
    for y in range(32):                               # латунная рейка посередине
        for a,k in((13,1),(14,4),(15,6),(16,5),(17,3),(18,1)): t.put(a,y,BRASS[k])
    for y in(3,19): t.rect(14,y,17,y+1,IRON[1])
    return t
def stripes():
    t=tile(24,False)
    for y in range(5,27):
        for x in range(5,27):
            band=(x+y)//5%2
            if t.r.random()<.93: t.put(x,y,(HAZ[4] if (x+y)%5 else HAZ[5]) if band else SLATE[0] if (x+y)%5 else SLATE[1])
    for _ in range(5): 
        x,y=t.r.randint(6,22),t.r.randint(6,24); t.rect(x,y,x+t.r.randint(2,4),y+1,SLATE[3])
    return t
def vent():
    t=Tex(BRASS[0],170); t.plate(0,0,31,31,BRASS,3,1.1); [t.rivet(x,y,COPPER) for x,y in((2,2),(28,2),(2,28),(28,28))]
    t.ring(15.5,15.5,9,12.6,COPPER,4); t.disc(15.5,15.5,8.8,lambda d,x,y:IRON[0])
    for y in(9,14,19): t.rect(8,y,23,y+1,IRON[5]); t.rect(8,y+2,23,y+2,IRON[2])
    for x,n in((10,5),(15,7),(21,4)):                 # накипь под соплом
        for y in range(28-n,31): t.put(x,y,PAPER[5]); t.put(x+1,y,PAPER[4])
    return t
def press_mouth():
    t=Tex(IRON[0],175); t.plate(0,0,31,31,IRON,3,1.0); t.rect(3,3,28,28,IRON[0])
    for i in range(3,29): 
        t.put(i,3,HAZ[4 if i//3%2 else 0]); t.put(i,28,HAZ[4 if i//3%2 else 0]); t.put(3,i,HAZ[4 if i//3%2 else 0]); t.put(28,i,HAZ[4 if i//3%2 else 0])
    t.plate(11,11,20,20,BRASS,2,.3); return t
def belt(frame):
    """Лента с планками, едет к верху текстуры."""
    t=Tex(IRON[0],180); t.plate(0,0,31,31,IRON,2,0,False); r=random.Random(5)
    marks=[(r.randint(4,24),r.randint(0,31)) for _ in range(12)]
    for y in range(32):
        q=(y+frame*2)%8
        for x in range(4,28): t.put(x,y,IRON[4 if q==0 else 1 if q==2 else 3 if q==1 else 2])
    for x,y in marks: 
        for i in range(3): t.put(x+i,(y-frame*2)%32,IRON[1])
    for y in range(32):
        for x,k in((0,1),(1,4),(2,5),(3,2),(28,1),(29,4),(30,3),(31,0)): t.put(x,y,BRASS[k])
    for y in(4,20): t.rivet(1,y); t.rivet(29,y)
    return t
def belt_side():
    t=tile(33,False); t.plate(0,0,31,8,IRON,2,.4)
    for x in(4,15,26): t.ring(x,4,0,3,BRASS,4)
    return t
def shelf(): t=Tex(IRON[0],190); t.plate(0,0,31,31,IRON,4,1.4); return t
def crate(v):
    t=Tex(WOOD[0],195+v)
    for y in(0,8,16,24): t.plate(0,y,31,y+7,WOOD,3+(y//8+v)%2,1.4)
    pal=(BRASS,COPPER)[v]
    for a in((0,0,4,31),(27,0,31,31)): t.plate(*a,pal,3,.6)
    for x in(1,28): 
        for y in(2,14,27): t.rivet(x,y,IRON)
    if v==0: t.rect(8,8,23,22,WOOD[1]); gear(t,15.5,15,5,IRON,7)
    else: 
        for x in range(9,23): t.put(x,15,PAPER[5]); t.put(x,17,PAPER[3])
        t.plate(8,12,23,20,PAPER,5,.6); [t.rect(10,y,21-y%4,y,PAPER[1]) for y in(14,16,18)]
    return t
def jar():
    t=Tex(FLUX[2],200)
    for y in range(N):
        for x in range(N): t.put(x,y,FLUX[5 if x<6 else 4 if x<20 else 3] if y>8 else CYAN[2])
    for x,y in((9,14),(20,20),(13,25),(24,13)): t.rect(x,y,x+1,y+1,FLUX[7])
    for y in range(2,30): t.put(4,y,FLUX[7]); t.put(5,y,FLUX[6])
    return t
def duct():
    t=Tex(COPPER[0],210)
    for x in range(N):
        k=(1,3,5,6,6,5,4,4,4,3,3,3,3,2,2,2,2,2,2,2,1,1,1,1,1,1,1,1,1,0,0,0)[x]
        for y in range(N): t.put(x,y,COPPER[k])
    for _ in range(9): x,y=t.r.randint(5,24),t.r.randint(0,28); t.rect(x,y,x+1,y+2,COPPER[2])
    for x,y0,n in((8,4,9),(9,4,14),(19,16,8),(20,16,12)):
        for y in range(y0,min(32,y0+n)): t.put(x,y,VERD[1 if (x+y)%3 else 2])
    return t
def flange(): t=Tex(BRASS[0],211); t.plate(0,0,31,31,BRASS,3,1.0); [t.rivet(x,14) for x in(3,11,19,27)]; return t
def drawing():
    """Чертёж на столе: шестерня, размерные линии, пятно от кружки."""
    t=Tex(PAPER[0],220); t.plate(0,0,31,31,PAPER,5,1.0); ink=hexes("2A3A5A")[0]; faint=hexes("7E8CA0")[0]
    for a in range(0,360,4): 
        r=8+(1.6 if math.cos(math.radians(a*8))>0 else 0); t.put(round(12+r*math.cos(math.radians(a))),round(14+r*math.sin(math.radians(a))),ink)
    for a in range(0,360,12): t.put(round(12+3*math.cos(math.radians(a))),round(14+3*math.sin(math.radians(a))),ink)
    for x in range(2,24,2): t.put(x,14,faint)
    for y in range(3,26,2): t.put(12,y,faint)
    for y in(5,8,11): t.rect(24,y,29-y%3,y,ink)
    t.rect(4,27,20,27,ink); t.put(4,26,ink); t.put(20,26,ink); t.ring(24.5,22.5,3,4,WOOD,5)
    for x,y in((0,0),(1,0),(0,1),(31,31),(30,31),(31,30)): t.put(x,y,PAPER[2])
    return t
def generator(stage):
    """Лицо генератора: шкала, гнездо предохранителя и лампа состояния."""
    t=Tex(IRON[0],230); t.plate(0,0,31,31,SLATE,3,.8); t.plate(0,0,31,3,BRASS,3,.8); t.plate(0,28,31,31,BRASS,3,.8)
    t.ring(9.5,12.5,4.4,6.6,BRASS,4); t.disc(9.5,12.5,4.3,lambda d,x,y:PAPER[5] if d<3.6 else PAPER[3])
    end=(5,15) if stage<2 else (13,9)
    for q in range(6): t.put(round(9.5+(end[0]-9.5)*q/5),round(12.5+(end[1]-12.5)*q/5),RED[2])
    t.plate(18,6,28,20,IRON,2,.3); t.rect(20,8,26,18,IRON[0])
    if stage!=1:                                      # предохранитель в зажимах
        t.plate(21,8,25,10,BRASS,4,.1); t.plate(21,16,25,18,BRASS,4,.1); t.rect(22,11,24,15,FLUX[5] if stage==2 else FLUX[2]); t.put(22,11,FLUX[7] if stage==2 else FLUX[4])
    else: 
        for y in(8,17): t.rect(21,y,22,y+1,COPPER[4]); t.rect(24,y,25,y+1,COPPER[4])
        t.put(23,12,IRON[4]); t.put(22,14,IRON[3])
    lamp=(AMBER,RED,CYAN)[stage]; t.rect(5,22,26,25,IRON[1])
    for i in range(5): t.rect(6+i*4,23,8+i*4,24,lamp[5] if stage==2 or stage==1 and i==2 else lamp[2])
    return t
def coil():
    t=Tex(COPPER[0],240)
    for x in range(N):
        for y in range(N): t.put(x,y,COPPER[(6,4,3,1)[x%4]] if 3<y<28 else BRASS[(5,4,3,2)[y%4]])
    for y in(4,27): t.rect(0,y,31,y,BRASS[0])
    for x in range(0,32,4): t.put(x,8+x%5,COPPER[7])
    return t
def cabinet(stage):
    t=archive(False); t.plate(4,4,27,27,SLATE,3,.8)
    if stage<2:                                       # две створки с аркебузой на гербе
        t.rect(15,5,16,26,IRON[0]); t.plate(5,5,14,26,SLATE,4,.6); t.plate(17,5,26,26,SLATE,4,.6)
        for x in range(8,24): t.put(x,13,BRASS[6]); t.put(x,14,BRASS[3]); t.put(x,15,IRON[0])
        for a in range(5): t.put(20+a//2,15+a,WOOD[5]); t.put(21+a//2,15+a,WOOD[3])
        t.plate(12,18,19,23,BRASS,4,.2); lamp=(RED,GREEN)[stage]; t.rect(14,20,17,21,lamp[5]); t.put(14,20,lamp[7])
    else:                                             # пусто: ложемент и открытые дверцы
        t.rect(6,5,25,26,IRON[0]); t.rect(7,6,24,25,FLUX[0]); t.plate(8,13,23,16,RED,1,.3); t.rect(9,14,22,14,RED[0])
        t.plate(4,5,6,26,SLATE,4,.2); t.plate(25,5,27,26,SLATE,4,.2)
    return t

ROT={"north":0,"east":90,"south":180,"west":270}
def variants(name,table,item):
    dump("blockstates/%s.json"%name,{"variants":{k:{"model":"unboundtech:"+m,**({"y":r} if r else {})} for k,(m,r) in table.items()}}); dump("models/item/%s.json"%name,{"parent":"unboundtech:block/"+item})
def facing(name,models=None): variants(name,{"facing="+f+("" if models is None else ",stage=%d"%i):(m,r) for f,r in ROT.items() for i,m in enumerate(models or [name])},(models or [name])[0])
def model(name,tex,els=None,parent="block/block",**kw):
    d={"parent":parent,"textures":{k:T(v) for k,v in tex.items()}}
    if els: d["elements"]=els
    d.update(kw); dump("models/block/%s.json"%name,d)
def solid(a,b,t,rot=None,uv=None,skip=()): return box(a,b,{f:(t,uv) for f in ALLF if f not in skip},rot)

def halls():
    # ---- стеллаж: стойки, полки и что на них лежит
    shelf().save("rift_shelf"); crate(0).save("rift_crate_0"); crate(1).save("rift_crate_1"); jar().save("rift_jar")
    posts=[solid([x,0,z],[x+1.5,16,z+1.5],"iron",uv=[2,0,4,16]) for x in(0,14.5) for z in(0,14.5)]; shelves=[solid([0.2,y,.2],[15.8,y+1.2,15.8],"iron") for y in(0,8)]
    loads=[[solid([2,1.2,2],[8.6,6.6,9],"a"),solid([9.4,1.2,4],[14,5.2,13],"b"),solid([2.4,9.2,3],[13.4,14.4,12],"b"),solid([3,1.2,10],[7.4,4.6,14],"b")],
           [solid([3,1.2,2.4],[13,7,12.6],"a"),*[solid([x,9.2,z],[x+3,13.4,z+3],"jar") for x,z in((2.4,3),(6.4,8),(10.6,4),(3,11))],*[solid([x+.6,13.4,z+.6],[x+2.4,14.4,z+2.4],"iron") for x,z in((2.4,3),(6.4,8),(10.6,4),(3,11))]],
           [solid([1.8,1.2,3],[6.8,6,8.4],"b"),solid([7.8,1.2,6],[14.2,7.4,14],"a"),solid([2,9.2,8],[9,13.6,14.2],"a"),solid([10.4,9.2,3],[13.4,13.4,6],"jar")]]
    for i,load in enumerate(loads): model("rift_rack_%d"%i,{"particle":"rift_shelf","iron":"rift_shelf","a":"rift_crate_0","b":"rift_crate_1","jar":"rift_jar"},posts+shelves+load)
    state("rift_rack",[("rift_rack_%d"%i,r) for i in range(3) for r in(0,90,180,270)])
    # ---- стол с чертежом
    drawing().save("rift_drawing"); metal(WOOD,3,221).save("rift_plank")
    model("rift_table",{"particle":"rift_plank","wood":"rift_plank","iron":"rift_shelf","paper":"rift_drawing","brass":"rift_brass"},[
        *[solid([x,0,z],[x+2,h,z+2],"iron",uv=[2,0,4,16]) for x in(1,13) for z,h in((1.4,9.2),(12.6,12.6))],solid([2,4,12.8],[14,5.4,14.2],"brass"),solid([2,3,2],[14,4,3],"iron"),
        solid([0,10.6,0],[16,12,16],"wood",{"origin":[8,11,8],"axis":"x","angle":-22.5} if False else {"origin":[8,11.3,8],"axis":"x","angle":-22.5}),
        box([1.4,12,1.2],[14.6,12.15,14.4],{"up":("paper",[0,0,16,16])},{"origin":[8,11.3,8],"axis":"x","angle":-22.5}),
        solid([2,12,.4],[14,12.8,1.2],"brass",{"origin":[8,11.3,8],"axis":"x","angle":-22.5})]); facing("rift_table")
    # ---- труба
    duct().save("rift_duct"); flange().save("rift_flange")
    pipe8=lambda r,y0,y1,t,uv:[box([8-r,y0,8-r*.42],[8+r,y1,8+r*.42],{f:(t,uv) for f in ALLF[:4]}|{"up":(t,None),"down":(t,None)},{"origin":[8,8,8],"axis":"y","angle":a}) for a in(0,45)]+[box([8-r*.42,y0,8-r],[8+r*.42,y1,8+r],{f:(t,uv) for f in ALLF[:4]}|{"up":(t,None),"down":(t,None)},{"origin":[8,8,8],"axis":"y","angle":a}) for a in(0,45)]
    model("rift_duct",{"particle":"rift_duct","pipe":"rift_duct","band":"rift_flange"},pipe8(4.4,0,16,"pipe",[3,0,10,16])+pipe8(5.2,0,2.2,"band",[2,6,12,9])); state("rift_duct",[("rift_duct",0)])
    # ---- пол
    stripes().save("rift_stripes"); cube("rift_stripes",{"all":"rift_stripes"}); state("rift_stripes",[("rift_stripes",0),("rift_stripes",180)])
    strip=Image.new("RGBA",(N,N*16)); [strip.paste(belt(f).im,(0,N*f)) for f in range(16)]; strip.save(os.path.join(ROOT,"textures/blocks/rift_belt.png")); SHEET.append(("rift_belt",belt(0).im)); dump("textures/blocks/rift_belt.png.mcmeta",{"animation":{"frametime":1}})
    belt_side().save("rift_belt_side"); model("rift_belt",{"top":"rift_belt","side":"rift_belt_side","bottom":"rift_tile"},parent="block/cube_bottom_top"); facing("rift_belt")
    # ---- ловушки
    vent().save("rift_vent"); model("rift_vent",{"front":"rift_vent","side":"rift_brick","top":"rift_brick"},parent="block/orientable"); facing("rift_vent")
    press_mouth().save("rift_press"); model("rift_press",{"bottom":"rift_press","side":"rift_brick","top":"rift_brick"},parent="block/cube_bottom_top"); facing("rift_press",None)
    # ---- питание
    for i in range(7): scheme(i).save("rift_scheme_%d"%i); cube("rift_scheme_%d"%i,{"side":"rift_scheme_%d"%i,"end":"rift_brass"},"block/cube_column")
    variants("rift_scheme",{"sign=%d"%i:("rift_scheme_%d"%i,0) for i in range(7)},"rift_scheme_0")
    glow(CYAN,True).save("rift_lit"); glow(AMBER,False).save("rift_unlit"); handle().save("rift_handle")
    for down in(0,1):                                 # ручка и лампа торчат со всех сторон: в стене лишнего не видно
        els=[box([0,0,0],[16,16,16],{**{f:("face",None) for f in ALLF[:4]},"up":("end",None),"down":("end",None)})]
        for f in els[0]["faces"]: els[0]["faces"][f]["cullface"]=f
        y=(5,0.8)[down]
        for q in range(4):
            def turn(a,b):
                p=[(a[0]-8,a[2]-8),(b[0]-8,b[2]-8)]
                for _ in range(q): p=[(-z,x) for x,z in p]
                xs,zs=sorted(v[0]+8 for v in p),sorted(v[1]+8 for v in p); return [xs[0],a[1],zs[0]],[xs[1],b[1],zs[1]]
            els+=[solid(*turn([7,min(y+1,5.2),-1.6],[9,min(y+1,5.2)+1.4,0]),"iron"),solid(*turn([5.4,y-.4 if down else y+.4,-3],[10.6,y+1.4 if down else y+2.2,-1.4]),"handle"),solid(*turn([12.6,1.2,-.7],[15,3.6,0]),"lamp")]
        for live in(0,1):
            for i in range(4): model("rift_breaker_%d%d%d"%(down,live,i),{"particle":"rift_breaker_%d"%i,"face":"rift_breaker_%d"%i,"end":"rift_shelf","iron":"rift_shelf","handle":"rift_handle","lamp":"rift_lit" if live else "rift_unlit"},els)
    for i in range(4): breaker(i).save("rift_breaker_%d"%i)
    variants("rift_breaker",{"down=%s,live=%s,sign=%d"%(str(bool(d)).lower(),str(bool(l)).lower(),i):("rift_breaker_%d%d%d"%(d,l,i),0) for d in(0,1) for l in(0,1) for i in range(4)},"rift_breaker_000")
    shutter().save("rift_shutter"); cube("rift_shutter",{"all":"rift_shutter"}); variants("rift_shutter",{"sinking=false":("rift_shutter",0),"sinking=true":("rift_shutter",0)},"rift_shutter")
    coil().save("rift_coil")
    for s in range(3):
        generator(s).save("rift_generator_%d"%s)
        drum=[box([2.5,6.2,8-3.9 if a else 4.1],[13.5,13.8,11.9],{**{f:("coil",[0,0,16,16]) for f in("north","south","up","down")},"east":("end",None),"west":("end",None)},{"origin":[8,10,8],"axis":"x","angle":a}) for a in(0,45)]
        model("rift_generator_%d"%s,{"particle":"rift_brass","brass":"rift_brass","iron":"rift_shelf","coil":"rift_coil","end":"rift_pylon_end","face":"rift_generator_%d"%s,"lamp":("rift_unlit","rift_unlit","rift_lit")[s]},[
            solid([0,0,1],[16,3,16],"iron"),*drum,solid([1,3,5],[2.6,15,11],"brass"),solid([13.4,3,5],[15,15,11],"brass"),solid([0,7.4,6],[1,12.6,10],"iron"),solid([15,7.4,6],[16,12.6,10],"iron"),
            box([2,1,0],[14,13,2.6],{"north":("face",None),"south":("iron",None),"up":("brass",[2,13,14,16]),"down":("iron",None),"east":("brass",[2,2,5,14]),"west":("brass",[2,2,5,14])}),
            solid([6.4,14.6,6.4],[9.6,16,9.6],"lamp"),solid([5.6,14.2,5.6],[10.4,15,10.4],"brass")])
    facing("rift_generator",["rift_generator_%d"%s for s in range(3)])
    for s in range(3): cabinet(s).save("rift_locker_%d"%s); model("rift_locker_%d"%s,{"front":"rift_locker_%d"%s,"side":"rift_archive_side","top":"rift_archive_side"},parent="block/orientable")
    facing("rift_locker",["rift_locker_%d"%s for s in range(3)])

if __name__=="__main__":
    halls()
    if len(sys.argv)>1:
        W=8; z=160; im=Image.new("RGB",(W*(z+8),((len(SHEET)+W-1)//W)*(z+8)),(70,70,78))
        for i,(n,t) in enumerate(SHEET): im.paste(t.resize((z,z),0),(i%W*(z+8)+4,i//W*(z+8)+4),t.resize((z,z),0))
        im.save(sys.argv[1])
