# Building Fart Piano

Run all commands at the repository root. Outputs stay under `build/`. No release credentials are included. The prebuilt sample bank and artwork are sufficient to compile both targets.

## Web

The complete static player is in `docs/`. It works under a project subpath with no application server or third-party scripts.

1. Serve the checkout locally with `python -m http.server 8080 --bind 127.0.0.1 --directory docs`. Open [localhost](http://127.0.0.1:8080/) and tap a key to start audio.
2. After edits to the player, score, names or bank, run `python tools/web.py`. This updates the cache version and generates a standalone `build/FartPiano.html`. Run `python tools/web.py --art` with FFmpeg after changing `assets/Launcher.png` (app icon) or `assets/Porcelain.png` (instrument artwork). The Android build also uses the generated `docs/icon-512.png`. Commit the updated files under `docs/`.
3. The planned repository is `SLAGPILE/FartPiano`. For GitHub Pages, select **Settings → Pages → Deploy from a branch → main → /docs**. Enable HTTPS. The default project URL is `https://slagpile.github.io/FartPiano/`. Update the README links if the owner or repository changes.
4. Attach `FartPiano.apk`, `FartPiano-Windows-VST3.zip` and `FartPiano-source.zip` to the latest public GitHub release. The footer links to the SLAGPILE releases page in both players. The direct links in **How to play** use the repository identified by the Pages URL or the files beside the standalone HTML. If the owner or repository changes, update the footer URL in `docs/index.html` too.

An optional browser smoke test is available as `node tests/web.cjs` with Playwright and Chromium installed. Set `CHROME_EXE` to use a local Chrome executable. Run `python tools/web.py` first to build the standalone copy. The tests serve only the website folder on the loopback interface.

## Android

Use Python 3.10+, JDK 17, Android SDK platform 36 and Android SDK Build Tools 36.0.0. Set `JAVA_HOME` and `ANDROID_HOME` to the JDK and SDK roots. The build uses aapt2, javac, D8, zipalign and apksigner directly. It needs no Maven dependencies. There are no native libraries, so one APK serves all supported Android ABIs.

```sh
python tools/build_android.py
```

This creates `build/FartPiano-unsigned.apk`. For an installable build, supply your own keystore outside the checkout using the following environment variables. Use a private environment or secret manager. The key password and store password must match.

| Variable | Value |
| --- | --- |
| FARTPIANO_KEYSTORE | Absolute path to the keystore |
| FARTPIANO_KEY_TYPE | Store type, defaults to PKCS12 |
| FARTPIANO_ALIAS | Signing key alias |
| FARTPIANO_PASSWORD | Store and key password |

```sh
python tools/build_android.py --sign
```

The build verifies the signature and alignment before writing `build/FartPiano.apk`. A local build with a different signing key cannot update the signed release. Use a separate emulator for development.

Test the engine using a JDK on PATH. The test exercises the 12 samples, chords, releases, transport, recording, WAV encoding, demo and knobs. It also renders `build/android-demo.wav`.

```sh
javac -encoding UTF-8 --release 8 -d build/test-classes android/src/com/slagpile/fartpiano/Sampler.java tests/EngineTest.java
java -ea -cp build/test-classes com.slagpile.fartpiano.EngineTest
```

## Windows VST3

Use Visual Studio 2022 Build Tools with Desktop development with C++, MSVC, the Windows SDK and CMake tools for Windows. Fetch the unmodified JUCE sources at the exact commit used for the release.

```powershell
git clone --branch 8.0.10 --depth 1 https://github.com/juce-framework/JUCE.git deps/JUCE
if ((git -C deps/JUCE rev-parse HEAD) -ne "3af3ce009f6a02f6fa651008fffb5b41743a9fab") { throw "Unexpected JUCE revision" }
.\build.cmd
```

To reuse an existing checkout, set `JUCE_DIR` to its absolute path. The single-file plug-in is the inner binary at `build/release/FartPiano_artefacts/Release/VST3/Fart Piano.vst3/Contents/x86_64-win/Fart Piano.vst3`. The script does not install it.

## Tests and media

Use Python 3.12 for the optional dependencies in `requirements.txt`. Install FFmpeg and FFprobe on PATH. The video renderer also uses local Windows fonts Cooper Black, Franklin Gothic Heavy and Consolas Bold. These fonts are not bundled.

```powershell
python -m pip install -r requirements.txt
python tests/test_plugin.py
python tools/render_demo.py
.\build\release\PrintPanel.exe
.\build\release\PrintPanel.exe 'demo/Fart Piano.mid'
python tools/movie.py
python tools/movie.py --wide
```

The still, WAV and MP4 files appear under `build/`. PrintPanel writes a temporary 1.17 GB stream named `panel.bgr` when given MIDI. Both video layouts read the same stream and use the captions in `demo/`. The score CSV stores start tick, one-based preset, MIDI note, length in ticks and velocity. Timing is 960 ticks per beat at 120 BPM.

## Sample bank

`assets/bank.bin` holds 12 sequential samples. Each entry begins with a little-endian 32-bit frame count followed by that many little-endian signed 16-bit mono PCM frames at 48 kHz. The optional `tools/prepare_bank.py` reconstructs this file and writes individual audition WAVs. It expects the [original recording collection](https://fartsoundboard.com/downloads/fart-sounds-complete.zip) at `build/cc0.zip` and checks its SHA-256 before reading any clips. Only the files named in [the credits](licenses/SAMPLES.txt) were used. The archive itself is not part of the release.
