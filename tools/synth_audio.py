import numpy as np, subprocess, os
from scipy.signal import lfilter, fftconvolve
SR=44100
rng=np.random.default_rng(7)
N={'D2':73.42,'E2':82.41,'G2':98.0,'A2':110.0,'B2':123.47,'C3':130.81,'D3':146.83,'E3':164.81,'G3':196.0,'A3':220.0,'B3':246.94,
   'C4':261.63,'D4':293.66,'E4':329.63,'F#4':369.99,'G4':392.0,'A4':440.0,'B4':493.88,'C5':523.25,'D5':587.33,'E5':659.25,'F#5':739.99,'G5':783.99,'A5':880.0,'B5':987.77,'D6':1174.66,'F#3':185.0}
def pluck(f,dur,bright=0.5,decay=0.996):
    n=int(SR*dur); p=int(SR/f)
    x=np.zeros(n); burst=rng.uniform(-1,1,p)
    # 밝기: 여는 소리를 저역 통과로 다듬는다
    burst=lfilter([bright],[1,-(1-bright)],burst)
    x[:p]=burst
    a=np.zeros(p+2); a[0]=1; a[p]=-0.5*decay; a[p+1]=-0.5*decay
    y=lfilter([1],a,x)
    env=np.minimum(1,np.arange(n)/(0.004*SR))
    y*=env*np.exp(-np.arange(n)/(SR*dur*0.6))
    return y/ (np.abs(y).max()+1e-9)
def sine(f,dur,att=0.3,rel=0.5):
    n=int(SR*dur); t=np.arange(n)/SR
    y=np.sin(2*np.pi*f*t)+0.3*np.sin(2*np.pi*2*f*t)
    env=np.minimum(1,t/att)*np.minimum(1,(dur-t)/rel)
    return y*env
def drum(f=70,dur=0.5,noise=0.25):
    n=int(SR*dur); t=np.arange(n)/SR
    sweep=f*(1+1.5*np.exp(-t*30))
    y=np.sin(2*np.pi*np.cumsum(sweep)/SR)*np.exp(-t*9)
    y+=noise*rng.uniform(-1,1,n)*np.exp(-t*45)
    return y
def rim(dur=0.12):
    n=int(SR*dur); t=np.arange(n)/SR
    return (np.sin(2*np.pi*900*t)+0.6*np.sin(2*np.pi*1420*t))*np.exp(-t*60)
def gong(dur=2.2,base=196.0):
    n=int(SR*dur); t=np.arange(n)/SR; y=np.zeros(n)
    for k,(r,a,d) in enumerate([(1,1,1.6),(1.48,0.6,2.2),(2.02,0.5,2.8),(2.67,0.35,3.5),(3.4,0.25,4.5),(4.3,0.15,6)]):
        y+=a*np.sin(2*np.pi*base*r*t*(1+0.002*np.exp(-t*3)))*np.exp(-t*d)
    return y*np.minimum(1,t/0.01)
def reverb(x,amount=0.25,length=1.6):
    n=int(SR*length); ir=rng.normal(0,1,n)*np.exp(-np.arange(n)/(SR*length/5)); ir[:200]=0
    ir=lfilter([0.3],[1,-0.7],ir); ir/=np.sqrt((ir**2).sum())
    return x+amount*fftconvolve(x,ir)[:len(x)]
def place(buf,y,t,gain=1.0):
    i=int(t*SR); j=min(len(buf),i+len(y)); 
    if i<len(buf): buf[i:j]+=gain*y[:j-i]
def loopfold(buf,loop_n):
    out=buf[:loop_n].copy(); tail=buf[loop_n:]
    out[:len(tail)]+=tail[:loop_n]
    return out
def save(name,y,peak=0.85):
    y=y/np.abs(y).max()*peak
    raw=(y*32767).astype('<i2').tobytes()
    subprocess.run(['ffmpeg','-y','-loglevel','error','-f','s16le','-ar',str(SR),'-ac','1','-i','-','-c:a','libvorbis','-q:a','4',name],input=raw,check=True)
    print(name, round(len(y)/SR,2),'s', os.path.getsize(name)//1024,'KB')

# ---- 평시 배경 음악: 궁조 5음, 66bpm, 16마디
bpm=66; beat=60/bpm; bars=16; L=bars*4*beat
buf=np.zeros(int((L+4)*SR))
mel=[ # (마디, 박, 길이, 음)
 (0,0,2,'A4'),(0,2,1,'B4'),(0,3,1,'D5'),(1,0,3,'E5'),(1,3,1,'D5'),
 (2,0,1.5,'B4'),(2,1.5,.5,'A4'),(2,2,2,'F#4'),(3,0,4,'E4'),
 (4,0,2,'D4'),(4,2,1,'E4'),(4,3,1,'F#4'),(5,0,3,'A4'),(5,3,1,'B4'),
 (6,0,1,'D5'),(6,1,1,'B4'),(6,2,2,'A4'),(7,0,4,'A4'),
 (8,0,1,'D5'),(8,1,1,'E5'),(8,2,2,'F#5'),(9,0,2,'E5'),(9,2,1,'D5'),(9,3,1,'B4'),
 (10,0,3,'A4'),(10,3,1,'B4'),(11,0,4,'D5'),
 (12,0,1.5,'B4'),(12,1.5,.5,'A4'),(12,2,1,'F#4'),(12,3,1,'E4'),(13,0,2,'F#4'),(13,2,2,'A4'),
 (14,0,2,'E4'),(14,2,1,'F#4'),(14,3,1,'E4'),(15,0,4,'D4')]
for b,bt,d,n in mel:
    t=(b*4+bt)*beat
    place(buf,pluck(N[n],d*beat+1.2,bright=0.55),t,0.9)
    if d>=2: place(buf,pluck(N[n]*2,0.8,bright=0.3),t+0.02,0.12)  # 배음 살짝
roots=['D3','D3','B2','A2','D3','D3','E3','A2','D3','A2','B2','D3','E3','D3','A2','D3']
for b,r in enumerate(roots):
    t=b*4*beat
    place(buf,pluck(N[r],3.5,bright=0.25,decay=0.998),t,0.55)
    place(buf,pluck(N[r]*1.5,2.5,bright=0.2),t+2*beat,0.25)
    place(buf,sine(N[r],4*beat+1,att=1.2,rel=1.5),t,0.05)
    place(buf,sine(N[r]*1.5,4*beat+1,att=1.5,rel=1.5),t,0.03)
buf=reverb(buf,0.3,2.2)
save('bgm_map.ogg',loopfold(buf,int(L*SR)),0.7)

# ---- 전투 배경 음악: 우조(단조 5음), 126bpm, 16마디
bpm=126; beat=60/bpm; bars=16; L=bars*4*beat
buf=np.zeros(int((L+3)*SR))
for b in range(bars):
    t0=b*4*beat
    for bt,g in [(0,1.0),(1.5,0.6),(2,0.9),(3,0.5),(3.5,0.6)]:
        place(buf,drum(62,0.5),t0+bt*beat,0.9*g)
    for bt in [1,3]: place(buf,rim(),t0+bt*beat,0.25)
    if b%4==3:
        for k in range(8): place(buf,drum(90,0.25,0.4),t0+(2+k*0.25)*beat,0.35+0.05*k)
ost=['A3','E4','A3','D4','A3','E4','G4','E4']
for b in range(bars):
    shift= {0:1.0,1:1.0,2:0.8909,3:1.0}[ (b//2)%4 ]  # A, A, G, A
    for k,n in enumerate(ost):
        place(buf,pluck(N[n]*shift,0.35,bright=0.7),(b*4+k*0.5)*beat,0.35)
lead=[(0,0,2,'E5'),(0,2,1,'D5'),(0,3,1,'C5'),(1,0,4,'A4'),(2,0,2,'C5'),(2,2,2,'D5'),(3,0,4,'E5'),
      (4,0,1,'G5'),(4,1,1,'E5'),(4,2,2,'D5'),(5,0,3,'C5'),(5,3,1,'D5'),(6,0,2,'E5'),(6,2,2,'G5'),(7,0,4,'A5'),
      (8,0,2,'A5'),(8,2,1,'G5'),(8,3,1,'E5'),(9,0,4,'D5'),(10,0,1,'C5'),(10,1,1,'D5'),(10,2,2,'E5'),(11,0,4,'G5'),
      (12,0,2,'E5'),(12,2,2,'D5'),(13,0,2,'C5'),(13,2,2,'A4'),(14,0,1,'C5'),(14,1,1,'D5'),(14,2,1,'E5'),(14,3,1,'G5'),(15,0,4,'A5')]
for b,bt,d,n in lead:
    place(buf,pluck(N[n],d*beat+0.6,bright=0.8),(b*4+bt)*beat,0.6)
for b in range(bars):
    r='A2' if (b//2)%4!=2 else 'G2'
    place(buf,pluck(N[r],1.6,bright=0.4,decay=0.997),b*4*beat,0.7)
    place(buf,pluck(N[r],1.0,bright=0.4),(b*4+2)*beat,0.5)
buf=reverb(buf,0.18,1.2)
save('bgm_battle.ogg',loopfold(buf,int(L*SR)),0.75)

# ---- 효과음
def sfx(name,parts,dur,rv=0.15,peak=0.8):
    b=np.zeros(int(SR*(dur+0.6)))
    for y,t,g in parts: place(b,y,t,g)
    b=reverb(b,rv,0.8)
    n=len(b); fade=int(0.15*SR); b[-fade:]*=np.linspace(1,0,fade)
    save(name,b,peak)
t=np.arange(int(SR*0.05))/SR
tap=np.sin(2*np.pi*1500*t)*np.exp(-t*90)+0.5*np.sin(2*np.pi*2300*t)*np.exp(-t*120)
sfx('sfx_tap.ogg',[(tap,0,1)],0.05,0.05,0.5)
sfx('sfx_ok.ogg',[(pluck(N['A4'],0.5,0.7),0,0.8),(pluck(N['D5'],0.7,0.7),0.09,1)],0.5,0.2,0.7)
sfx('sfx_fail.ogg',[(pluck(N['E3'],0.4,0.2),0,1),(pluck(N['D3']*0.94,0.5,0.2),0.1,0.9)],0.5,0.1,0.7)
sfx('sfx_turn.ogg',[(gong(2.2),0,1),(drum(55,0.6,0.1),0,0.5)],2.0,0.3,0.8)
sfx('sfx_hit.ogg',[(drum(75,0.45,0.6),0,1),(rim(),0.0,0.4)],0.4,0.15,0.85)
sfx('sfx_win.ogg',[(pluck(N[n],0.9,0.75),i*0.13,0.9) for i,n in enumerate(['D4','F#4','A4','D5','F#5','A5'])]+[(gong(1.6,293.66),0.78,0.5)],1.9,0.3,0.8)
sfx('sfx_lose.ogg',[(pluck(N[n],1.0,0.35),i*0.22,0.9) for i,n in enumerate(['A4','G4','E4','D4','A3'])]+[(drum(50,0.8,0.1),1.1,0.7)],1.9,0.3,0.8)
