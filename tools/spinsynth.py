import numpy as np, wave, subprocess
from scipy.signal import butter, lfilter
SR=44100; D=9.3
N=int(SR*D); tt=np.arange(N)/SR
rng=np.random.default_rng(11)
def bp(x,lo,hi,o=2):
    b,a=butter(o,[lo/(SR/2),hi/(SR/2)],'band'); return lfilter(b,a,x)
def hp(x,f): b,a=butter(2,f/(SR/2),'high'); return lfilter(b,a,x)
def lp(x,f): b,a=butter(2,f/(SR/2),'low'); return lfilter(b,a,x)
def add(buf,x,t0):
    s=int(t0*SR); e=min(len(buf),s+len(x))
    if s<len(buf): buf[s:e]+=x[:e-s]
# --- velocidad angular de la ruleta (grados por fotograma, medido del video): arranca ~1.0s, máx ~1.3s, frena hasta parar ~4.7s
def omega(t):
    f=t*24
    up=np.clip((f-22)/10,0,1)
    down=np.clip(1-(f-32)/(112-32),0,1)
    return 52*np.where(f<32,up,down)
fine=np.arange(0,D,1/SR)
w=omega(fine)                       # °/frame
theta=np.cumsum(w*24/SR)            # grados totales
pegs=np.floor(theta/45).astype(int)
tick_t=fine[np.where(np.diff(pegs)>0)[0]]
# limita la densidad (>16/s suena a zumbido): quita ticks demasiado juntos
keep=[];last=-1
for t in tick_t:
    if t-last>=1/16: keep.append(t); last=t
tick_t=np.array(keep)
print(len(tick_t),'ticks',tick_t[:3],tick_t[-3:])
PENTA=[523.25,587.33,659.25,783.99,880.0,1046.5]
def render(n):
    out=np.zeros(N)
    base=PENTA[n-1]
    # entrada: swoosh descendente + golpe al caer
    d=0.5;m=int(SR*d);t=np.arange(m)/SR
    sw=bp(rng.standard_normal(m),300,4000)*np.sin(np.pi*t/d)**2
    add(out,sw*0.9,0.0)
    th=np.sin(2*np.pi*(70+60*np.exp(-t*30))*np.arange(int(SR*0.5))/SR)*np.exp(-np.arange(int(SR*0.5))/SR*9)
    add(out,th*1.1,0.30)
    # zumbido que sigue la velocidad
    amp=np.clip(w/52,0,1)
    ph=2*np.pi*np.cumsum(70+170*amp)/SR
    hum=(np.sin(ph)+0.4*np.sin(2*ph)+0.2*np.sin(3*ph))*amp**1.2*0.22
    out+=hum
    out+=lp(rng.standard_normal(N),1800)*amp**1.5*0.10
    # ticks "tok" (madera/marimba): tono según la ruleta, baja un poco al frenar
    for t in tick_t:
        sp=np.interp(t,fine,w)/52
        f=base*(1.0-0.10*(1-sp))
        m=int(SR*0.09);k=np.arange(m)/SR
        tok=np.sin(2*np.pi*f*k)*np.exp(-k*55)+0.5*np.sin(2*np.pi*f*2.76*k)*np.exp(-k*90)
        tok+=hp(rng.standard_normal(m),3000)*np.exp(-k*300)*0.6
        add(out,tok*(0.45+0.45*(1-sp)),t)
    # parada: golpe seco + rebote
    ts=112/24
    k=np.arange(int(SR*0.35))/SR
    clunk=np.sin(2*np.pi*(190*np.exp(-k*6)+110)*k)*np.exp(-k*14)+0.4*np.sin(2*np.pi*430*k)*np.exp(-k*30)
    add(out,clunk*1.2,ts)
    # revelación: n campanitas ascendentes (la ruleta N toca N notas) + brillo
    scale=[1,9/8,5/4,3/2,5/3,2,9/4,5/2]
    t0=5.0;t1=7.4
    for i in range(n):
        tn=t0+(t1-t0)*i/max(1,n)
        f=base*scale[i]*(1 if n>1 else 1)
        k=np.arange(int(SR*1.2))/SR
        bell=sum(a*np.sin(2*np.pi*f*r*k)*np.exp(-k*dc) for r,a,dc in [(1,1,3),(2.01,.5,4),(3.02,.3,6),(4.2,.15,9)])
        add(out,bell*(0.35+0.5*(i+1)/n),tn)
    sh=hp(rng.standard_normal(int(SR*2.4)),5000)*(np.linspace(0,1,int(SR*2.4))**2)*0.16
    add(out,sh,5.0)
    # salida: swoosh
    d=0.6;m=int(SR*d);t=np.arange(m)/SR
    add(out,bp(rng.standard_normal(m),500,5000)*np.sin(np.pi*t/d)**2*0.8,8.45)
    out=out/np.max(np.abs(out))*0.9
    return out
for n in range(1,7):
    x=render(n)
    with wave.open(f'spinnew{n}.wav','wb') as wf:
        wf.setnchannels(1);wf.setsampwidth(2);wf.setframerate(SR);wf.writeframes((np.clip(x,-1,1)*32767).astype('<i2').tobytes())
    subprocess.run(['ffmpeg','-v','error','-y','-i',f'spinnew{n}.wav','-c:a','libvorbis','-q:a','5',f'spinnew{n}.ogg'],check=True)
