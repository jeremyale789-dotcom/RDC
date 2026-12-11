import numpy as np, wave, subprocess
SR=44100
rng=np.random.default_rng(7)
def save(name,x):
    x=np.clip(x/np.max(np.abs(x))*0.9,-1,1)
    with wave.open(name+'.wav','wb') as w:
        w.setnchannels(1);w.setsampwidth(2);w.setframerate(SR);w.writeframes((x*32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg','-v','error','-y','-i',name+'.wav','-c:a','libvorbis','-q:a','5',name+'.ogg'],check=True)
def t(d): return np.arange(int(SR*d))/SR
def lp(x,k):  # simple one-pole lowpass
    y=np.zeros_like(x);a=k
    for i in range(1,len(x)): y[i]=y[i-1]+a*(x[i]-y[i-1])
    return y
# whoosh: filtered noise with rising/falling band
d=1.2;tt=t(d);n=rng.standard_normal(len(tt))
env=np.sin(np.pi*np.clip(tt/d,0,1))**2
save('whoosh',lp(n,0.05)*env*3+lp(n,0.25)*env*0.4)
# stinger "ding" for the result: stacked bell partials + sparkle
d=2.5;tt=t(d);x=np.zeros_like(tt)
for f,a,dc in [(784,1,2.5),(1175,.7,3),(1568,.6,3.5),(2349,.35,4),(3136,.2,5)]:
    x+=a*np.sin(2*np.pi*f*tt)*np.exp(-dc*tt)
x[:200]*=np.linspace(0,1,200)
save('win',x)
# fanfare: quick major arpeggio, brassy (saw-ish)
d=1.6;tt=t(d);x=np.zeros_like(tt)
for i,f in enumerate([392,523,659,784,1047]):
    s=int(i*0.11*SR);m=tt[:len(tt)-s]
    saw=sum(np.sin(2*np.pi*f*h*m)/h for h in range(1,7))
    x[s:]+=saw*np.exp(-2.2*m)*np.minimum(1,m*60)
save('fanfare',x)
# boom: sub drop + noise burst
d=2.2;tt=t(d)
f=90*np.exp(-2.2*tt)+30
x=np.sin(2*np.pi*np.cumsum(f)/SR)*np.exp(-1.6*tt)*1.2
x+=lp(rng.standard_normal(len(tt)),0.08)*np.exp(-6*tt)*2
save('boom',x)
# thunder crack: sharp noise then rumble
d=2.8;tt=t(d);n=rng.standard_normal(len(tt))
x=n*np.exp(-30*tt)*1.2+lp(n,0.03)*np.exp(-1.3*tt)*2.5
x+=np.sin(2*np.pi*55*tt)*np.exp(-1.5*tt)*.6
save('thunder',x)
# riser (suspense before the capy): noise + rising tone
d=3.0;tt=t(d);f=200+1400*(tt/d)**2
x=np.sin(2*np.pi*np.cumsum(f)/SR)*(tt/d)**2*.6+lp(rng.standard_normal(len(tt)),0.1+0.4*0)*(tt/d)**2
save('riser',x)
# timer beeps
for name,f,d in [('beep',1000,0.18),('beep_end',600,1.0)]:
    tt=t(d);x=np.sin(2*np.pi*f*tt)*np.exp(-4*tt)*np.minimum(1,tt*400)
    if name=='beep_end': x+=np.sin(2*np.pi*f*1.5*tt)*np.exp(-3*tt)*.5
    save(name,x)
