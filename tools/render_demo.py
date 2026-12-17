"""Render the public MIDI file via the compiled VST3. Run at the repo root."""
from pathlib import Path
import mido
import numpy as np
from pedalboard import load_plugin
from scipy.io import wavfile

out=Path("build")
plugin=load_plugin(str((out/"release/FartPiano_artefacts/Release/VST3/Fart Piano.vst3/Contents/x86_64-win/Fart Piano.vst3").resolve()))
messages=[]
time=0.
for event in mido.MidiFile("demo/Fart Piano.mid"):
    time+=event.time
    if not event.is_meta:
        messages.append((event.bytes(), round(time*48000)/48000))
audio=plugin.process(messages,sample_rate=48000,duration=20.,buffer_size=256)
assert abs(time-20)<.0001 and len(messages)==218 and not audio[:,-4000:].any()
audio*=.85/np.max(abs(audio))
wavfile.write(out/"Fart Piano.wav",48000,audio.T)
print("20 seconds, 48 kHz, stereo")
