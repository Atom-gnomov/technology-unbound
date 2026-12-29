# -*- coding: utf-8 -*-
"""Звуки вещей с Сердцем: выстрел Дезинтегратора и хлопок Синтезатора. Запуск: python tools/gen_heart_sounds.py"""
import os
import numpy as np,soundfile as sf
OUT=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),"src/main/resources/assets/unboundtech/sounds")
SR=44100; rnd=np.random.RandomState(11); T=lambda s:np.arange(int(SR*s))/SR
def noise(n,lo,hi):
    f=np.fft.rfft(rnd.randn(n)); q=np.fft.rfftfreq(n,1/SR); f[(q<lo)|(q>hi)]=0; x=np.fft.irfft(f,n); return x/np.abs(x).max()
phase=lambda f:2*np.pi*np.cumsum(f)/SR
def save(name,x,peak):
    x=np.tanh(x/np.abs(x).max()*1.4); x*=peak/np.abs(x).max(); k=int(SR*.03); x[-k:]*=np.linspace(1,0,k)
    sf.write(os.path.join(OUT,name+".ogg"),x.astype("float32"),SR,format="OGG",subtype="VORBIS"); print(name,round(len(x)/SR,2),"c")
# схлопывание: воздух втягивается всё быстрее, глухой низкий удар и длинный гул
t=T(1.9); hit=.34; pre=np.clip(t/hit,0,1); post=np.clip(t-hit,0,None); on=t>=hit
x=noise(len(t),180,2400)*pre**3*(~on)*.8+np.sin(phase(60+260*pre**2))*pre**2*(~on)*.5
x+=on*(np.sin(phase(30+70*np.exp(-post/.05)))*np.exp(-post/.34)*1.8+noise(len(t),40,700)*np.exp(-post/.09)*1.1+np.sin(phase(np.full(len(t),41.0)))*np.exp(-post/.7)*.6)
save("disintegrator_shot",x,.95)
# хлопок и мажорное трезвучие, как удачная противоположность craftfail
t=T(.9); x=noise(len(t),300,3000)*np.exp(-t/.018)*.9+np.sin(phase(90+140*np.exp(-t/.03)))*np.exp(-t/.07)*.8
for k,f in enumerate((523.25,659.25,783.99)): c=np.clip(t-.05*k-.03,0,None); x+=(np.sin(2*np.pi*f*c)+.3*np.sin(4.01*np.pi*f*c))*np.exp(-c/.22)*(c>0)*.28
save("synthesizer_pop",x,.7)
