from pedalboard import load_plugin
import sys, pathlib
import numpy as np
plug=load_plugin(str(pathlib.Path(sys.argv[1] if len(sys.argv)>1 else "build/release/FartPiano_artefacts/Release/VST3/Fart Piano.vst3/Contents/x86_64-win/Fart Piano.vst3").resolve()))
def on(n=60,v=120,t=0):
    return ([144,n,v],t)
def off(n=60,t=.28):
    return ([128,n,0],t)
def play(msgs,sr=48000,buf=256,dur=.6):
    out=plug.process(msgs,sample_rate=sr,duration=dur,buffer_size=buf)
    assert out.shape==(2,int(dur*sr)) and np.all(np.isfinite(out)) and np.abs(out).max()<=1
    return out[0]
print(plug)
presets=plug.parameters['preset'].valid_values
assert len(presets)==12
for i,s in enumerate(presets):
    plug.preset=s
    x=play([on(),off()])
    assert abs(x).max()>.1 and not x[22000:].any(),(s,abs(x).max(),abs(x[-200:]).max())
    m=play([on(24+i),off(24+i,.01),on(t=.02),off(t=.30)])
    assert np.allclose(x[:9000],m[960:9960],atol=1e-4),s
    print(s,round(float(np.max(abs(x))),3))
plug.preset=presets[0]
for sr,buf in [(44100,32),(48000,256),(96000,1024)]:
    a=play([on()],sr,buf)
    b=play([on(72)],sr,buf)
    assert .95 < np.corrcoef(a[::2],b[:len(a)//2])[0,1],sr
    assert np.linalg.norm(play([on(v=32)],sr,buf))<np.linalg.norm(a)*.4
    assert not play([on(t=.1)],sr,buf)[:int(sr*.1)].any()
    print(sr,buf,'octave, velocity, note timing OK')
plug.preset='Wet Wipe'
plug.tune_st=-5
plug.tone=50
plug.release_ms=1100
plug.level_db=-9
blob=plug.raw_state
plug.preset='Falsetto'
plug.tune_st=0
plug.raw_state=blob
print('State restored', plug.preset,plug.tune_st,plug.tone,plug.release_ms,plug.level_db)
assert plug.preset=='Wet Wipe' and plug.tune_st==-5
