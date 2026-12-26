# PhaseCheck

Offline Android app for checking **stereo (2.0)** and **front-stage (3.0 with Center)** speaker wiring — detecting swapped Left/Right channels, flipped `+/−` polarity, missing speakers, and level imbalance using your phone's microphone.

Works with any stereo or 3.0 AV receiver, hi-fi amplifier, or powered speaker setup (Denon, Marantz, Yamaha, Onkyo, Sony, etc.).

<p align="center">
  <img src="docs/screenshots/hero-showcase.png" alt="PhaseCheck screenshots in Light mode, Dark mode, and 3.0 Center check" width="100%" />
</p>

## Features

- **Automatic Light & Dark mode:** Follows your Android system theme — warm paper manual (`#F5F2ED`) by day, matte walnut-charcoal listening room (`#1E1C19`) with matte off-white speakers by night.
- **Simple by default, detailed on demand:** Plain-English pass/fail verdicts, a binding-post wiring diagram, and step-by-step fix instructions. Expand **Technical details** for dB levels, noise floor, balance, 3-band bass phase deltas, pulse overlay waveforms, correlation scores, and a shareable diagnostic report.
- **Check tab** *(connect your phone to the receiver via Bluetooth or AUX)*
  - **From your seat (~25 s):** Plays calibrated chirp-synced stereo pulses and a 3-band low-mid phase sum test from your phone to the receiver.
  - **Up close (2-step L/R or 3-step L/R/C):** Hold your phone ~15–20 cm in front of each woofer to eliminate room reflections and **automatically detect both L/R cable swap and `+/−` polarity inversion**. Optionally enable **Also check center speaker (3.0)** to verify a Center speaker against L & R in the woofer band (`80–800 Hz`).
- **TV sync tab:** No Bluetooth needed — share the bundled lossless 48 kHz WAVs directly from the app (or play `audio/stereo_check_tv.mp4` via USB, Plex, Cast, or unlisted YouTube upload). The phone passively locks onto embedded chirp markers and grades the speakers automatically.
- **Tones tab:** Looping manual signals grouped by purpose (*Channel check*, *Bass phase*, *Center speaker*, and *Driver checks* including tweeter pink noise and woofer polarity pops).

<p align="center">
  <img src="docs/screenshots/modes-showcase.png" alt="PhaseCheck TV sync and Manual tones screens" width="82%" />
</p>

## Generated Test Media (`audio/`)

- `stereo_check_full.wav` — 22.9 s lossless 48 kHz / 16-bit stereo PCM test track (also bundled inside the app).
- `stereo_check_close_mic.wav` — 13.1 s pulse-only lossless 48 kHz stereo PCM track.
- `stereo_check_tv.mp4` — 1280×720 H.264 + 320 kbps 48 kHz AAC-LC stereo video with on-screen step cards.
- `generate_test_audio.py` — Zero-dependency Python generator script.
- `generate_tv_video.swift` — macOS AVFoundation video renderer (uses relative paths).
- `test_manifest.json` — Exact event timestamps and signal definitions.

## Quick Setup Tips

1. For **Left / Right** checks, set your receiver Sound Mode to **Stereo** or **Direct** (disable Dolby Surround, Virtual, or Multi-Ch Stereo so channels do not cross-bleed).
2. For the optional **Center (3.0)** close-mic step over Bluetooth, switch your receiver to **Dolby Surround** or **Multi-Ch Stereo** right before Step 3, then switch back afterward.
3. Start at a comfortable, moderate volume.
4. For **Up close**, point the bottom microphone edge of your phone ~15–20 cm straight toward the main woofer (not the tweeter).

> **Room calibration tip:** AVR room calibration (such as Audyssey) can sometimes flag false-positive phase errors due to wall reflections or crossover designs. If wiring matches visually (`+` to `+`, `−` to `−`) and PhaseCheck reports in-phase, it is generally safe to ignore the warning.

## How the Signal Processing Works

- **48,000 Hz stereo PCM** throughout (native for Android, HDMI, AVRs, and TVs).
- **Exact FFT matched-filter chirp sync:** Single-channel linear FM chirps (`L: 1500→2800 Hz`, `R: 2800→1500 Hz`, `Phase/Center: 3000→4500 Hz`, 180 ms) absorb arbitrary Bluetooth/HDMI/TV latency and cannot cancel out at dead center when one speaker is inverted.
- **Phase-invariant pulse stacking:** Stacks 5 (full) or 7 (close-mic) DC-balanced asymmetric pulses (`2 ms` `+` / `8 ms` `−`, `4:1` peak asymmetry) across a periodic comb before fine-aligning and averaging coherently. This keeps working even when phone mic DSP, bass-reflex ports, or Bluetooth codecs rotate pulse phase.
- **Relative polarity comparison:** Compares Left vs. Right (and Center vs. L/R in the `80–800 Hz` woofer band) rather than trusting absolute polarity, avoiding false alarms from chain-wide inversion.
- **3-band bass phase sum test:** Schroeder-phase multi-sines across `100–155 Hz`, `160–240 Hz`, and `250–360 Hz` compare `L+R` (in-phase) vs. `L−R` (out-of-phase) RMS energy to defeat single-frequency room standing waves.
- **Raw mic preference:** Attempts `MediaRecorder.AudioSource.UNPROCESSED` first (falling back to `MIC` / `VOICE_RECOGNITION`) and disables attached `AGC`, `NoiseSuppressor`, and `AcousticEchoCanceler` effects when available.

## Privacy

PhaseCheck works **100% offline** with no analytics, no accounts, no network permissions, and no tracking. Microphone audio is analyzed strictly in memory on your device and never saved or uploaded.

## Build & Test

Open `android/` in **Android Studio**, or build from the command line:

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For a properly signed release APK (no secrets are committed):

```bash
export RELEASE_STORE_FILE=/path/to/your-release.jks
export RELEASE_STORE_PASSWORD=...
export RELEASE_KEY_ALIAS=...
export RELEASE_KEY_PASSWORD=...
./gradlew assembleRelease
```

If those environment variables are not set, local `release` builds fall back to the default Android debug keystore for convenient sideloading.

## Regenerate Test Audio & Video

```bash
python3 audio/generate_test_audio.py
cp audio/stereo_check_full.wav audio/stereo_check_close_mic.wav android/app/src/main/res/raw/
swift audio/generate_tv_video.swift   # macOS (AVFoundation)
```

## Requirements

- Android 8.0+ (`minSdk 26`, `targetSdk 35`)
- JDK 17+ and Android SDK 35 (to build)
- Python 3.9+ (optional, to regenerate WAV files)
- macOS with Swift / AVFoundation (optional, to regenerate `stereo_check_tv.mp4`)

## License

[MIT](LICENSE)
