"""Воксельный рендер эскизов: рисует облик до того, как писать модель.

Материалы берёт из jar-ов ТК4 и IC2 (пути в классе G), в
репозиторий чужие текстуры не кладёт.
"""
import io,math,os,random,sys,zipfile
import numpy as np
from PIL import Image,ImageFilter,ImageDraw,ImageFont
HERE=os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0,os.path.dirname(HERE))
class G:
    """Откуда берутся чужие текстуры и куда ложатся свои."""
    REPO=os.path.dirname(os.path.dirname(HERE)); ROOT=os.path.join(REPO,"src","main","resources","assets","unboundtech")
    MODS=os.path.expandvars(r"%APPDATA%\.minecraft\mods")
    TC_JARS=[os.path.join(MODS,"Thaumcraft-1.2.8.2-universal.jar"),os.path.join(REPO,"libs","Thaumcraft-1.2.8.1-dev.jar")]
    IC2_JARS=[os.path.join(MODS,"industrialcraft-2-2.8.222-ex112.jar")]
    find=staticmethod(lambda paths: next((p for p in paths if os.path.isfile(p)),None))
M=""; OUR=os.path.join(G.ROOT,"textures")+"/"
JARS={"thaumcraft":G.find(G.TC_JARS),"ic2":G.find(G.IC2_JARS)}
def source(path):
    if os.path.isabs(path): return Image.open(path).convert("RGB")
    with zipfile.ZipFile(JARS[path.split("/")[0]]) as z: return Image.open(io.BytesIO(z.read("assets/"+path))).convert("RGB")
def tile(path,box=None,mul=(1,1,1),add=0,size=16,sat=1.0):
    im=source(path); a=np.asarray(im.crop(box) if box else im).astype(float)
    s=min(a.shape[:2]); a=a[:s,:s]
    if s!=size: a=np.asarray(Image.fromarray(a.astype("uint8")).resize((size,size),Image.BOX)).astype(float)
    g=a.mean(2,keepdims=True); a=g+(a-g)*sat
    return np.clip(a*np.array(mul)+add,0,255)
S=2 # текселей на воксель
class Scene:
    def __init__(s): s.f=[]
    def box(s,c,size,mat,rot=(0,0,0),pivot=None,glow=0,alpha=1.0,bevel=True,marks=None,seed=0):
        """c - центр, size - w,h,d; rot в градусах вокруг pivot (по умолчанию центр)"""
        w,h,d=size; c=np.array(c,float); p=np.array(pivot,float) if pivot is not None else c
        rx,ry,rz=[math.radians(a) for a in rot]
        X=np.array([[1,0,0],[0,math.cos(rx),-math.sin(rx)],[0,math.sin(rx),math.cos(rx)]])
        Y=np.array([[math.cos(ry),0,math.sin(ry)],[0,1,0],[-math.sin(ry),0,math.cos(ry)]])
        Z=np.array([[math.cos(rz),-math.sin(rz),0],[math.sin(rz),math.cos(rz),0],[0,0,1]])
        R=Z@Y@X
        faces=[((0,0,-1),(1,0,0),(0,-1,0),w,h,d,"f"),((0,0,1),(-1,0,0),(0,-1,0),w,h,d,"b"),((-1,0,0),(0,0,-1),(0,-1,0),d,h,w,"l"),((1,0,0),(0,0,1),(0,-1,0),d,h,w,"r"),((0,1,0),(1,0,0),(0,0,-1),w,d,h,"t"),((0,-1,0),(1,0,0),(0,0,1),w,d,h,"u")]
        for n,u,v,fw,fh,dep,name in faces:
            n,u,v=[np.array(q,float) for q in(n,u,v)]
            o=c-p+n*dep/2-u*fw/2-v*fh/2
            tw,th=max(1,round(fw*S)),max(1,round(fh*S)); rs=random.Random(f"{seed}{name}{round(fw*7)}{round(fh*5)}{round(c[0]*3)}")
            ox,oy=rs.randrange(16),rs.randrange(16)
            t=mat[(np.arange(th)[:,None]+oy)%mat.shape[0],(np.arange(tw)[None]+ox)%mat.shape[1]].copy()
            if bevel and not glow and tw>2 and th>2:
                t[0]*=1.35; t[:,0]*=1.18; t[-1]*=.62; t[:,-1]*=.74
            g=np.full((th,tw),float(glow))
            if marks and name in marks:
                for mx,my,col,gl in marks[name]:
                    if 0<=mx<tw and 0<=my<th: t[my,mx]=col; g[my,mx]=gl
            s.f.append((R@o+p,R@u*fw,R@v*fh,R@n,np.clip(t,0,255),g,alpha))
    def render(s,yaw,W=430,H=640,scale=14.0,pitch=9,cy=15.5,cut=False):
        a=math.radians(yaw); b=math.radians(pitch); ss=2; w,h=W*ss,H*ss; sc=scale*ss
        Ry=np.array([[math.cos(a),0,math.sin(a)],[0,1,0],[-math.sin(a),0,math.cos(a)]]); Rx=np.array([[1,0,0],[0,math.cos(b),-math.sin(b)],[0,math.sin(b),math.cos(b)]]); V=Rx@Ry
        img=np.zeros((h,w,3)); cov=np.zeros((h,w)); glow=np.zeros((h,w,3)); zb=np.full((h,w),1e9); L=np.array([-.45,.75,-.55]); L/=np.linalg.norm(L)
        order=sorted(s.f,key=lambda f:(f[6]<1,-(V@(f[0]+f[1]/2+f[2]/2))[2]))
        for o,u,v,n,t,g,al in order:
            nv=V@n
            if nv[2]>=-1e-6 : continue
            O=V@(o-np.array([0,cy,0])); U=V@u; Q=V@v
            px,py=w/2+O[0]*sc,h/2-O[1]*sc; ux,uy=U[0]*sc,-U[1]*sc; vx,vy=Q[0]*sc,-Q[1]*sc
            det=ux*vy-uy*vx
            if abs(det)<1e-6: continue
            xs=[px,px+ux,px+vx,px+ux+vx]; ys=[py,py+uy,py+vy,py+uy+vy]
            x0,x1=max(0,int(min(xs))),min(w,int(max(xs))+2); y0,y1=max(0,int(min(ys))),min(h,int(max(ys))+2)
            if x0>=x1 or y0>=y1: continue
            X,Y=np.meshgrid(np.arange(x0,x1)+.5-px,np.arange(y0,y1)+.5-py)
            A=(X*vy-Y*vx)/det; B=(ux*Y-uy*X)/det; Zz=O[2]+A*U[2]+B*Q[2]
            ok=(A>=0)&(A<1)&(B>=0)&(B<1)&(Zz<zb[y0:y1,x0:x1]-1e-4)
            if not ok.any(): continue
            ti=np.minimum((B[ok]*t.shape[0]).astype(int),t.shape[0]-1); tj=np.minimum((A[ok]*t.shape[1]).astype(int),t.shape[1]-1)
            hole=np.isnan(t[ti,tj,0])   # дыры в текстуре: сквозь них видно то, что ниже
            if hole.any():
                yy_,xx_=np.nonzero(ok); ok[yy_[hole],xx_[hole]]=False; ti,tj=ti[~hole],tj[~hole]
                if not len(ti): continue
            col=t[ti,tj]; gg=g[ti,tj][:,None]; lam=.50+.62*max(0,float(n@L))+.12*max(0,-nv[2])
            c=col*np.where(gg>0,1.0,lam)
            sub=img[y0:y1,x0:x1]; sub[ok]=sub[ok]*(1-al)+c*al; cs=cov[y0:y1,x0:x1]; cs[ok]=np.maximum(cs[ok],al)
            gs=glow[y0:y1,x0:x1]
            if al==1: gs[ok]=col*gg; zb[y0:y1,x0:x1][ok]=Zz[ok]
            else: gs[ok]=np.maximum(gs[ok]*.9,col*gg*al)
        if cut: return Image.fromarray(np.dstack([np.clip(img+glow*.25,0,255),cov*255]).astype("uint8"),"RGBA")   # без фона, для иконок
        bg=np.linspace(0,1,h)[:,None,None]; back=np.array([52,50,60])*(1-bg)+np.array([26,25,31])*bg; back=np.broadcast_to(back,(h,w,3)).copy()
        yy,xx=np.mgrid[0:h,0:w]; gy=h/2+cy*sc*math.cos(b); e=((xx-w/2)/(8.5*sc))**2+((yy-gy)/(3.0*sc))**2; back*=(1-.55*np.clip(1-e,0,1))[...,None]
        out=back*(1-cov[...,None])+img*np.where(cov[...,None]>0,1,0)*np.where(cov[...,None]<1,1,1)
        gi=Image.fromarray(np.clip(glow,0,255).astype("uint8")); b1=np.asarray(gi.filter(ImageFilter.GaussianBlur(5*ss))).astype(float); b2=np.asarray(gi.filter(ImageFilter.GaussianBlur(15*ss))).astype(float)
        out=np.clip(out+b1*.55+b2*.6,0,255)
        return Image.fromarray(out.astype("uint8")).resize((W,H),Image.BOX)
