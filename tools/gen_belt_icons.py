"""Иконки лент и искрового патрона.

Лента рисуется по пикселям 32×32: шесть патронов в тёмных звеньях, вид патрона
видно по цвету головок. Искровой патрон сложен из своих же иконок гильзы и
Заряженной Искры без масштабирования, чтобы не сбить сетку пикселей.

Запуск: python tools/gen_belt_icons.py [лист.png]
"""
import os,sys
import numpy as np
from PIL import Image
ITEMS=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),"src","main","resources","assets","unboundtech","textures","items")
hexes=lambda s: [tuple(int(c[i:i+2],16) for i in(0,2,4)) for c in s.split()]
BRASS=hexes("4A3813 7D5F1F B48E3C D0AC52 F3DC94"); LINK=hexes("121117 24232C 474552 807D8C"); RIM=(20,15,12)
# тень, основа, свет, блик
HEADS={"incendiary":"8E2F0A E0661A FF9E3A FFE08A","illuminating":"9A9470 E3DEB8 FFFDE8 FFFFFF","vis":"4A2470 8A4DB8 BC82E2 EBCBFF",
       "flux":"39431A 6B7A2E 97AD40 CBE07A","ball":"45434F 7B7988 AFADBC E6E5EE","spark":"0F5F78 27B4D6 6FE8FF E2FDFF"}
DROP=(2,1,0,0,1,3)   # лента провисает

def belt(kind):
    im=np.zeros((32,32,4),"uint8"); H=hexes(HEADS[kind])
    def put(x,y,c):
        if 0<=x<32 and 0<=y<32: im[y,x]=(*c,255)
    for i,d in enumerate(DROP):
        x=1+i*5; y=5+d
        for r in range(6):                       # головка сужается кверху
            for c in((1,2) if r<2 else (0,1,2,3)): put(x+c,y+r,H[3] if (r,c) in((1,1),(2,1),(3,1)) else H[2] if c<2 else H[1] if c==2 else H[0])
        for r in range(6,20):                    # гильза
            tone=(3,4,2,1) if r not in(18,) else (1,1,0,0)
            for c in range(4): put(x+c,y+r,BRASS[tone[c]])
        for r in(8,9,10,14,15,16):               # звенья: тёмная скоба со светлой кромкой
            for c in range(-1,5): put(x+c,y+r,LINK[3] if r in(8,14) and c in(0,1) else LINK[2] if r in(8,14) else LINK[1] if r in(9,15) else LINK[0])
    on=im[...,3]>0; p=np.pad(on,1); im[(p[:-2,1:-1]|p[2:,1:-1]|p[1:-1,:-2]|p[1:-1,2:])&~on]=(*RIM,255)
    return Image.fromarray(im,"RGBA")

def spark():
    case=Image.open(os.path.join(ITEMS,"casing.png")).convert("RGBA"); b=np.array(Image.open(os.path.join(ITEMS,"charged_spark.png")).convert("RGBA"))
    y,x=np.mgrid[0:128,0:128]; b[(x>70)&(y>84)]=0; b[y>74]=0   # без бирки, низ спрятан в гильзе
    im=Image.new("RGBA",(128,128)); im.alpha_composite(Image.fromarray(b),(4,0))
    im.alpha_composite(case.crop((0,0,128,30)),(0,58)); im.alpha_composite(case.crop((0,88,128,128)),(0,88))
    return im

if __name__=="__main__":
    out={"cartridge_belt_"+k:belt(k) for k in HEADS}; out["cartridge_spark"]=spark()
    for name,im in out.items(): im.save(os.path.join(ITEMS,name+".png"))
    if len(sys.argv)>1:
        page=Image.new("RGBA",(4*250,500),(90,90,100,255))
        for i,im in enumerate(out.values()): page.alpha_composite(im.resize((240,240),0),(i%4*250+5,i//4*250+5))
        page.save(sys.argv[1])
