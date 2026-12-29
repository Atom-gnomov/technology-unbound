"""Дезинтегратор: модель и атлас. Единица 1/32 блока, дуло в -x, верх в +y.

Широкий раструб из восьми пластин, за ним клетка с Сердцем Колосса (Сердце
рисует RenderDisintegrator своей сеткой), дальше тяжёлый корпус с пятью
лампами заряда.

Запуск: python tools/gen_disintegrator.py [лист.png]
"""
import math,os,sys
HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,HERE)
ARGS,sys.argv=sys.argv,[sys.argv[0]]
import gen_machinegun as M
sys.argv=ARGS
from gen_machinegun import Part,STEEL,DARK,BRASS,THAUM,WOOD,BLACK,rivets,hexes
IRID=hexes("2B2E38 4A4F5D 717888 9BA2B1 BFC6D2 DDE2EA F8FBFF")
VOID=hexes("0B0714 140D22 1E1433 2A1C47 3B2A60 54407F 7A63A8")

def ring(p,x0,x1,r,t,pal,**kw):
    """Полый восьмигранник: видно, что внутри раструба."""
    q=r*math.tan(math.pi/8)
    for i in range(8):
        e=.01*(i%2); p.b(x0+e,r-t,-q,x1-e,r,q,pal,rot=(45*i,0,0),pivot=(0,0,0),**kw)

def gun():
    P={}
    def part(n): P[n]=Part(); return P[n]
    b=part("body")
    # ---- раструб: четыре ступени, кромка иридиевая
    ring(b,-12.2,-9,6.4,1.6,DARK); ring(b,-15.4,-12,7.8,1.7,IRID); ring(b,-18.4,-15.2,9.2,1.7,VOID); ring(b,-20.6,-18.2,10.4,1.6,IRID)
    for i in range(4): b.b(-19.4,8.6,-.8,-10,11,.8,BRASS,rot=(90*i+45,0,0),pivot=(0,0,0))
    # ---- клетка вокруг Сердца
    ring(b,-9.4,-7.6,7.2,2.2,BRASS); ring(b,4.2,6,7.2,2.2,BRASS)
    for i in range(4):
        b.b(-8,5.9,-1,5,7.5,1,IRID,rot=(90*i+45,0,0),pivot=(0,0,0)); b.b(-3.2,7.3,-1.3,.2,8.1,1.3,THAUM,rot=(90*i+45,0,0),pivot=(0,0,0))
    # ---- корпус
    side=rivets(16,13,IRID,(1,1),(14,1),(1,11),(14,11))
    b.b(5.4,-6.4,-5.4,21.4,6.6,5.4,IRID,marks={"b":side,"f":side})
    b.b(5,-7.2,-5.9,7.4,7.4,5.9,VOID); b.b(19.6,-7.2,-5.9,22,7.4,5.9,VOID)
    rune=[(x,y,THAUM[6]) for x,y in((1,2),(2,1),(3,2),(4,3),(5,2),(6,1),(7,2),(2,4),(3,5),(5,5),(6,4),(4,5))]
    for z in(-1,1):
        z0,z1=sorted((z*5.2,z*6.1)); b.b(9,-4,z0,18,3,z1,DARK); z0,z1=sorted((z*5.9,z*6.4)); b.b(9.8,-3.4,z0,17.2,2.4,z1,THAUM,marks={"b":rune,"f":rune})
    b.b(8,6.4,-2.6,19,8.2,2.6,DARK); b.b(7.6,6.4,-3,8.6,8.8,3,BRASS); b.b(18.4,6.4,-3,19.4,8.8,3,BRASS)
    # ---- кабели от корпуса к клетке
    for z in(-1,1):
        z0,z1=sorted((z*3.2,z*4.8)); b.b(-7,-9.6,z0,12,-8.2,z1,BLACK); b.b(-7.6,-9.9,z0-.2,-6,-5.4,z1+.2,BRASS); b.b(11,-9.9,z0-.2,12.6,-6,z1+.2,BRASS)
    # ---- рукоять, спуск, передняя ручка, упор
    b.b(13.2,-17,-2,17.4,-7,2,WOOD,rot=(0,0,12),pivot=(15,-7,0)); b.b(12.9,-18,-2.3,17.7,-16.6,2.3,BRASS,rot=(0,0,12),pivot=(15,-7,0))
    b.b(6.6,-11.6,-.8,14.4,-10.6,.8,BRASS); b.b(6.6,-11.6,-.8,7.6,-7,.8,BRASS); b.b(10.4,-10.2,-.45,11.4,-7,.45,STEEL)
    b.b(-3.8,-15.4,-1.7,-.2,-9.4,1.7,WOOD); b.b(-4.1,-16.2,-2,.1,-15,2,BRASS)
    b.b(22,-3.4,-2.6,27,3.6,2.6,DARK); b.b(26.6,-5.6,-3.2,29.4,5.4,3.2,WOOD); b.b(29.2,-6.2,-3.5,30.6,6,3.5,BRASS)
    # ---- свет: кольцо в горле и лампа, которую рендер ставит пять раз
    t=part("throat"); ring(t,-15.6,-14.9,6.2,.7,IRID,flat=255,glow=1)
    l=part("lamp"); l.b(-.7,8.1,-1.7,.7,8.7,1.7,IRID,flat=255,glow=1)
    return P

def bake(P):
    import gen_quantum_armour as Q
    Q.OUT=os.path.join(M.R.G.ROOT,"textures","models"); Q.MESH=os.path.join(M.R.G.ROOT,"models","weapon")
    class Rig: bones=[(n,0,0,Q.ZERO,Q.ZERO,p) for n,p in P.items()]
    Q.save(Rig,"disintegrator",256)

def sheet(P,out):
    from PIL import Image
    s=Part(); s.f+=P["body"].f; s.f+=P["throat"].f
    for i in range(5): s.f+=M.moved(P["lamp"],9.5+2*i).f
    W,H=520,360; page=Image.new("RGB",(W*2,H*2))
    for i,(yaw,pitch) in enumerate(((212,12),(150,20),(250,8),(30,14))): page.paste(s.render(yaw,W,H,8.0,pitch,cy=-3),(i%2*W,i//2*H))
    page.save(out)

if __name__=="__main__":
    P=gun(); bake(P)
    if len(sys.argv)>1: sheet(P,sys.argv[1])
