# -*- coding: utf-8 -*-
"""Голос Флюкс-Колосса: синтез, без чужих записей. Запуск: python tools/gen_rift_sounds.py"""
import os
import numpy as np,soundfile as sf
OUT=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),"src/main/resources/assets/unboundtech/sounds")
SR=44100; rnd=np.random.RandomState(7)
T=lambda s: np.arange(int(SR*s))/SR
def noise(n,lo,hi):
    """Шум в полосе частот."""
    f=np.fft.rfft(rnd.randn(n)); q=np.fft.rfftfreq(n,1/SR); f*=np.exp(-np.clip(np.log(np.maximum(q,1)/hi),0,None)**2*8)*np.exp(-np.clip(np.log(lo/np.maximum(q,1)),0,None)**2*8); x=np.fft.irfft(f,n); return x/np.abs(x).max()
def env(t,a,d): return np.clip(t/a,0,1)*np.clip((t[-1]-t)/d,0,1)
phase=lambda f: 2*np.pi*np.cumsum(f)/SR
def growl(t,f0,f1,rough=27):
    """Низкий голос: пила с биением, как у большого двигателя под нагрузкой."""
    f=f0+(f1-f0)*t/t[-1]+1.5*np.sin(2*np.pi*3.1*t); p=phase(f); x=sum(np.sin(k*p+.3*k)/k for k in range(1,14)); return x*(.62+.38*np.sin(2*np.pi*rough*t+2*np.sin(2*np.pi*1.3*t)))
def metal(t,f,decay,seed=1):
    r=np.random.RandomState(seed); return sum(np.sin(2*np.pi*f*m*t+r.rand()*6)*np.exp(-t/decay*m**.6)/(1+i*.35) for i,m in enumerate((1,1.51,2.33,2.76,3.9,5.4,6.8)))
def room(x,s=.5,mix=.3):
    """Отзвук каменного зала."""
    n=int(SR*s); h=noise(n,120,3500)*np.exp(-np.arange(n)/SR/(s*.28)); m=len(x)+n; w=np.fft.irfft(np.fft.rfft(x,m)*np.fft.rfft(h,m),m); w/=np.abs(w).max()+1e-9; y=np.zeros(m); y[:len(x)]=x/np.abs(x).max(); return y+mix*w
def save(name,x,peak=.9):
    x=np.tanh(x/np.abs(x).max()*1.5); x=x/np.abs(x).max()*peak; k=int(SR*.02); x[-k:]*=np.linspace(1,0,k)
    sf.write(os.path.join(OUT,name+".ogg"),x.astype("float32"),SR,format="OGG",subtype="VORBIS"); print(name,round(len(x)/SR,2),"c")
def breath():
    t=T(1.7); a=np.sin(np.pi*np.clip(t/.75,0,1))**1.4; b=np.sin(np.pi*np.clip((t-.8)/.85,0,1))**1.2
    x=noise(len(t),300,1500)*a*.55+noise(len(t),160,800)*b*.8+growl(t,38,33,19)*(a*.12+b*.22); c=T(.08); x[int(SR*.78):int(SR*.78)+len(c)]+=metal(c,640,.02)*.35; save("colossus_breath",room(x,.4,.25),.7)
def charge():
    t=T(1.0); p=phase(70+520*(t/t[-1])**2.2); x=(np.sin(p)+.5*np.sin(2.01*p)+.3*np.sin(3.98*p))*(t/t[-1])**.8+noise(len(t),1500,6000)*(t/t[-1])**3*.5
    for k in rnd.rand(18): i=int(SR*(k**.5)*.97); n=min(500,len(t)-i); x[i:i+n]+=rnd.randn(n)*np.exp(-np.arange(n)/90)*.7
    save("colossus_charge",room(x*env(t,.05,.03),.3,.2),.8)
def slam():
    t=T(1.1); x=np.sin(phase(42+75*np.exp(-t/.035)))*np.exp(-t/.22)*1.5+noise(len(t),80,1800)*np.exp(-t/.07)*1.2+metal(t,143,.30,3)*.28
    for k in range(9): i=int(SR*(.12+.07*k+.04*rnd.rand())); n=int(SR*.05); x[i:i+n]+=noise(n,500,3000)*np.exp(-np.arange(n)/SR/.012)*.32*(1-k/10)
    save("colossus_slam",room(x,.7,.35),.95)
def roar():
    t=T(2.3); e=env(t,.12,.9); f=np.where(t<.5,1+.35*t/.5,1.35-.45*np.clip((t-.5)/1.8,0,1)); x=growl(t,46,38,31)*f*e+growl(t,69,55,23)*.6*e+noise(len(t),350,2400)*e**2*.7+metal(t,87,1.4,5)*.25*e; save("colossus_roar",room(x,1.0,.4),.95)
def wake():
    t=T(6.0); x=growl(t,24,44,9+3)*np.clip(t/4.5,0,1)**1.5*env(t,.2,1.2)*.7+noise(len(t),40,260)*env(t,1,2)*.6
    for k in range(7):                                # детали встают на место, всё чаще
        i=int(SR*(.35+4.6*(k/7)**.75)); c=T(.9)[:len(t)-i]; x[i:i+len(c)]+=metal(c,170+38*k,.16,k)*.5+noise(len(c),200,2600)*np.exp(-c/.05)*.7
    i=int(SR*4.6); c=t[i:]-t[i]; x[i:]+=np.sin(phase(90+460*np.clip(c/1.2,0,1)))*np.clip(c/1.0,0,1)*np.clip((t[-1]-t[i:])/.3,0,1)*.6; save("colossus_wake",room(x,.9,.35),.9)
breath(); charge(); slam(); roar(); wake()
