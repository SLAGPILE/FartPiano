"""Build fixed 48 kHz sampler bank from CC0 recordings. Run at project root."""
import numpy as np, zipfile, pathlib, subprocess
from scipy import signal
from scipy.io import wavfile
SR = 48000
def fetch(i):
    with zipfile.ZipFile('build/cc0.zip') as z: data=z.read(z.namelist()[i])
    buf = subprocess.check_output(['ffmpeg','-v','error','-f','mp3','-i','pipe:0','-ac','1','-ar',str(SR),'-f','f32le','pipe:1'],input=data)
    x=np.frombuffer(buf,dtype='<f4').astype(float)
    x=signal.sosfilt(signal.butter(3,32,'highpass',fs=SR,output='sos'),x)
    nz=np.where(abs(x)>.06*abs(x).max())[0]
    x=x[max(0,nz[0]-150):nz[-1]+1700]
    x/=abs(x).max()
    return x

import struct, hashlib
archive=pathlib.Path('build/cc0.zip')
if hashlib.sha256(archive.read_bytes()).hexdigest() != '137c50091ef73d04573babaa6fac992f3ce0b79ec47a2ea7d183883625dbdeb6':
    # Individual files in an updated archive may be ordered differently.
    raise ValueError("Use the original bank.bin if the archive has changed")
c=130.81278265
def speed(x,ratio):
    return signal.resample_poly(x,1000,round(1000*ratio))
def trim(i,start=0,end=6):
    return fetch(i)[int(start*SR):int(end*SR)]
def add(x,y,k):
    out=np.zeros(max(len(x),len(y)))
    out[:len(x)]+=x
    out[:len(y)]+=k*y
    return out
def kick():
    x=speed(trim(98),c/2/176)
    t=np.arange(len(x))/SR
    tail=np.interp(SR*(t+.019*(1-np.exp(-t*88))),np.arange(len(x)),x,right=0)
    return add(signal.sosfilt(signal.butter(2,260,fs=SR,output='sos'),tail)*np.exp(-t*11),trim(24),.75)
def cut(x,d):
    return x[:round(SR*d)]*np.exp(-np.arange(min(len(x),round(SR*d)))/(SR*d*.38))
sounds=[
 ('Grand Fart','108',speed(trim(108),c/121)),
 ('Brass Blast','1',speed(trim(1,.252),c/205)),
 ('Tiny Toot','52',speed(trim(52),c/148)),
 ('Subwoofer','19',trim(19,.06)),
 ('Wet Wipe','143',speed(trim(143),c/151)),
 ('Falsetto','29',speed(trim(29),2*c/407)),
 ('Brown Note','98',speed(trim(98),c/176)),
 ('Air Biscuit','105',speed(trim(105),c/197)),
 ('Butt Kick','98 24',kick()),
 ('Snare Spray','6 7 96',add(add(cut(trim(6),.265),trim(7),.8),cut(trim(96),.29),.32)),
 ('Hi-Splat','7',cut(speed(trim(7),1.6),.08)),
 ('Rim Shart','114',trim(114,0,.155))]
pathlib.Path('build/samples').mkdir(exist_ok=True)
with zipfile.ZipFile(archive) as z, open('assets/bank.bin','wb') as bank, open('build/samples/Sources.txt','w') as manifest:
    print('Source recordings from https://fartsoundboard.com/download/ (CC0)\nhttps://fartsoundboard.com/downloads/fart-sounds-complete.zip\n',file=manifest)
    for idx,(name,ids,x) in enumerate(sounds):
        start=max(0,np.where(abs(x)>.13*abs(x).max())[0][0]-130)
        x=x[start:]
        x[:80]*=np.linspace(0,1,80)
        x[-750:]*=np.linspace(1,0,750)**2
        # Match the loudest 50 ms of each articulation and soften outliers.
        rms=max(np.sqrt(np.mean(y*y)) for y in np.array_split(x,max(1,len(x)//2400)))
        x=np.tanh(x*.40/rms)
        data=(x*29000).astype('<i2')
        bank.write(struct.pack('<I',len(x)))
        bank.write(data.tobytes())
        wavfile.write(f'build/samples/{idx+1:02} {name}.wav',SR,data)
        print(f'{idx+1:02} {name}  {len(x)/SR:.3f}s  '+', '.join(z.namelist()[int(i)] for i in ids.split()),file=manifest)
pathlib.Path('source/Names.h').write_text('#pragma once\ninline constexpr const char* bankNames[] = {\n'+''.join(f'    "{name}",\n' for name,_,_ in sounds)+'};\n')
