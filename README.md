# Fart Piano

**SLAGPILE** · Twelve sounds, four knobs, and a surprisingly useful kick drum.

**[▶ Play Fart Piano in your browser](https://slagpile.github.io/FartPiano/)** · [Android APK](https://github.com/SLAGPILE/FartPiano/releases/latest/download/FartPiano.apk) · [Windows VST3](https://github.com/SLAGPILE/FartPiano/releases/latest/download/FartPiano-Windows-VST3.zip)

## Web

You can also [download the standalone player](https://github.com/SLAGPILE/FartPiano/releases/latest/download/FartPiano.html). Open the HTML file in a browser to play offline. All 12 sounds are built in. The download links in **How to play** connect to GitHub.

Tap a key or press **Play demo**. On a computer, play with **A** through **;** and use **Z** and **X** to change octaves. Try **Pads** for one-shot sounds. Drag a knob to adjust it or double-click to reset it. **Flush** stops playback.

Press **Rec** and play for up to a minute. Press **Stop** and **Save WAV** before leaving the page. Your take stays in the browser, which never needs microphone access. The player caches its files for offline use in supported browsers. If an in-app browser blocks sound, open the link in Safari or Chrome.

![Fart Piano in a desktop browser with the A, D and G keys held down](docs/web.png)

## Android

Download the signed [FartPiano.apk](https://github.com/SLAGPILE/FartPiano/releases/latest/download/FartPiano.apk) for Android 8.0 or later. The package ID is `com.slagpile.fartpiano`. It runs offline with no account, ads, analytics or requested permissions.

> [!NOTE]
> You're sideloading this APK from GitHub. Android may ask you to allow your browser or file manager to **Install unknown apps**. If [Samsung Auto Blocker](https://www.samsung.com/us/support/answer/ANS10003636/) blocks installation, you can [play in your browser](https://slagpile.github.io/FartPiano/) or temporarily turn off Auto Blocker.
>
> **Keep [Google Play Protect](https://support.google.com/googleplay/answer/2812853?hl=en) on.** It checks sideloaded apps and may offer an extra scan. If it flags the APK as harmful, stop the installation.
>
> **After installing or canceling**, turn Auto Blocker back on if you disabled it and turn off **Allow from this source** if you enabled it.

- Play chords with multiple fingers. Slide across the keys, or use **OCT −** and **OCT +** to shift the keyboard. Landscape mode gives you more keys.
- Tap the display for a preset list or use buttons **01–12**. Switch to **PADS** for one-shot sounds.
- Drag a knob vertically to adjust it. Double-tap it to reset.
- **DEMO** plays the 20-second arrangement *Worth Every Scent*. **FLUSH** stops everything.
- **REC** captures up to 60 seconds of the instrument's output in memory. Tap **STOP** and **PLAY** to listen. Use **SAVE WAV** to keep the take before closing the app. The Android document picker lets you choose the destination. Audio is mono, 48 kHz, 16-bit PCM.
- Tap the toilet artwork for help.

![Fart Piano on Android in landscape with the demo playing](docs/android.png)

The app does not use the microphone or access personal files. A recording only leaves the app if you choose to save it. A storage provider you choose may sync your WAV. The app stops playback when it leaves the foreground.

## Windows x64

Copy the extracted `Fart Piano.vst3` to a VST3 folder scanned by your DAW. Keep one copy installed. In Ableton Live, rescan under **Settings → Plug-Ins**, then add **SLAGPILE → Fart Piano** to a MIDI track. All samples are embedded. The Windows binary is unsigned.

![SLAGPILE Fart Piano VST3 editor](docs/windows.png)

Click a key to audition the sound. Turn **Tune** to transpose new notes by ±24 semitones. **Tone** adjusts high-frequency roll-off, **Release** sets the fade after key-up, and **Level** controls output. Each sound plays once. The samples intentionally vary in pitch.

**MIDI** · Note 60 plays a sample at its prepared speed. Notes 24–35, C0–B0 in Live, select presets 1–12. Place a switch just ahead of its musical note. The selection stays active until changed. Sustain and ±2 semitones of pitch bend are supported. Try [the demo MIDI](demo/Fart%20Piano.mid) at 120 BPM.

## Source and credits

The [latest release](https://github.com/SLAGPILE/FartPiano/releases/latest) includes both demo videos, the MIDI file, the WAV master, source code and SHA-256 checksums.

See [BUILD.md](BUILD.md) for builds, tests and demo renders. The Android app uses the platform audio API. The Windows plug-in uses [JUCE 8.0.10](https://github.com/juce-framework/JUCE/tree/3af3ce009f6a02f6fa651008fffb5b41743a9fab). Both share the same sample bank.

The browser version uses the Web Audio API and the same 12 sounds. See [web publishing instructions](BUILD.md#web) for local testing and GitHub Pages setup.

Code by SLAGPILE, released under [GNU AGPL version 3](LICENSE). See [sample credits](licenses/SAMPLES.txt) for the CC0 recordings. The enamel illustration was generated for this instrument. Component credits and source links are in [NOTICES.md](NOTICES.md).
