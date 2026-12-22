# Pulso EQ

**Global DSP Engine by Himig** — A modern, true-AMOLED Android system-wide equalizer and audio DSP engine built with Jetpack Compose, Liquid Glass visuals, and dual audio processing backends.

![Platform](https://img.shields.io/badge/Platform-Android%209%2B%20(API%2028--36)-3CE2FF?style=flat-square)
![Version](https://img.shields.io/badge/Release-v1.0.0-10E89A?style=flat-square)
![License](https://img.shields.io/badge/License-Apache%202.0-B469FF?style=flat-square)

---

## Overview

Pulso EQ brings studio-grade equalization, tone shaping, multiband compression, and headphone correction across Android apps — designed to integrate seamlessly alongside [Himig](https://github.com/kurixutian/Himig) without double-processing audio.

---

## Screenshots

| Equalizer | Dynamics | Profiles & AutoEQ | Signal Path |
| :---: | :---: | :---: | :---: |
| ![Equalizer](screenshots/01_equalizer_framed.png) | ![Dynamics](screenshots/02_dynamics_framed.png) | ![Profiles & AutoEQ](screenshots/03_profiles_autoeq_framed.png) | ![Signal Path](screenshots/04_signal_path_framed.png) |

| Apps & Guard | Audio Engine | Appearance & About |
| :---: | :---: | :---: |
| ![Apps & Guard](screenshots/05_apps_guard_framed.png) | ![Audio Engine](screenshots/06_settings_engine_framed.png) | ![Appearance & About](screenshots/07_settings_appearance_framed.png) |

---

## Features

### Dual Audio Engine Architecture
- **Native DP Engine (`DynamicsProcessing`, API 28+)** — Hardware-backed global Session `0` and per-app audio session pool with zero echo and low battery overhead.
  - PreEQ / PostEQ, Preamp (`-12 dB` to `+12 dB`), Limiter (configurable threshold & ratio), per-channel Balance (`L/R`), and Dual-Channel Split (independent Left/Right GEQ & PEQ).
  - Click-free **~100 ms smooth gain-ramp bypass** when toggling EQ or switching playback states.
  - **AudioFlinger Session Dump Tracking** (with optional `DUMP` permission) and HAL aux effect probing.
- **Pro PCM Engine (Experimental, Opt-In)** — Real-time floating-point PCM DSP pipeline via `MediaProjection` playback capture supporting:
  - True RBJ biquad PEQ / GEQ filtering
  - **Stereo Stage** (Stereo Expand, Crossfeed with adjustable strength, Mono Downmix)
  - **Algorithmic Reverb** with 5 presets (`Studio`, `Room`, `Hall`, `Plate`, `Cathedral`) and full controls (Mix, Size, Damp, Pre-Delay, Pre-Delay Mix, Filter, Fade)

### Equalizer & Tone Shaping
- **Graphic EQ (GEQ)** — Switchable **5-band** (`60`–`14K Hz`) or **10-band** (`31`–`16K Hz`) vertical faders with 14 built-in presets: `Flat`, `Bass Boost`, `Vocal`, `Rock`, `Electronic`, `Acoustic`, `Pop`, `Jazz`, `Classical`, `Hip-Hop`, `R&B`, `Warm`, `Treble Boost`, `V-Shape`.
- **Parametric EQ (PEQ)** — Configurable RBJ biquad filters (`PK`, `LSC`, `HSC`, etc.) with frequency, gain, and Q controls, selectable **31-band** or **64-band** curve resolution.
- **Interactive Frequency Response Graph** — Live visual plot sampled directly from the pure Kotlin RBJ biquad math engine.
- **Tone Shaping** — Low-shelf Bass Boost (configurable frequency `40–250 Hz`), High-shelf Treble Boost, and anti-mud headroom management.
- **Multiband Compression (MBC) & Limiter** — Dedicated Dynamics control card with per-band cutoff, attack/release, ratio, threshold, knee, noise gate, expander ratio, and pre/post gain.

### AutoEQ & Device/App Profiles
- **Curated Offline AutoEQ Catalog** — 25 built-in headphone/IEM/TWS/target profiles (Harman Over-Ear 2018, Harman IE 2019, Sony WH-1000XM5/XM4, AirPods Pro 2, Galaxy Buds2 Pro, Moondrop Chu II/Aria/Blessing 3, Truthear Hexa/Zero:RED, 7Hz Salnotes Zero, Tangzu Wan'er SG, KZ ZSN Pro, Sennheiser HD 600/HD 650/IE 200, ATH-M50x, Koss Porta Pro, Beyerdynamic DT 770/DT 990 Pro, HiFiMAN Sundara, Sony WF-1000XM5, Pixel Buds Pro, Studio Reference Flat) with instant search.
- **Online AutoEQ Client** — Fetch community AutoEQ profiles on demand.
- **AutoEQ `.txt` Import** — Parse and apply standard AutoEQ parametric EQ text files.
- **JSON Import / Export** — Versioned (`schemaVersion = 1`) profile serialization compatible with Himig's `eq_device_profiles_v1` JSON schema.
- **Auto-Switch Device Profiles** — Automatically saves and loads EQ profiles on Bluetooth, USB DAC, or Wired headset routing changes (`AudioDeviceCallback`).
- **Auto-Switch Per-App Profiles** — Assign custom EQ profiles per installed app.

### Himig Anti-Double-DSP Guard
- Hard-excludes `com.kurixutian.himig` and `com.kurixutian.himig.debug` by default — never attaches per-app audio effects to Himig.
- Automatically bypasses Global Session `0` whenever Himig's `MediaSession` is `STATE_PLAYING` or `STATE_BUFFERING` (with ~1.5 s transition debounce and smooth ~100 ms gain ramp).

### System Integration & UI
- **Liquid Glass AMOLED UI** — True `#000000` dark surfaces with `backdrop` & `shapes` Liquid Glass surfaces, expandable tuning sliders, and seamless border options.
- **7 Color Themes** — `Dynamic (Wallpaper)`, `Cyber Cyan`, `Electric Violet`, `Acid Emerald`, `Solar Amber`, `Hyper Magenta`, `Stealth Silver`.
- **3 Bundled Font Families** — `Manrope`, `Plus Jakarta Sans`, and `Inter`.
- **Live Spectrum Visualizer** — Opt-in FFT ambient underlay (requires `RECORD_AUDIO` permission).
- **Global Pulso Signal Path Sheet** — Visual breakdown of the active audio routing and DSP chain.
- **Quick Settings Tile** — Toggle Pulso EQ directly from the notification shade.
- **Boot Auto-Start & Reliability Card** — Optional service restart on boot, plus quick links to Notification Access, Battery Optimization, and Accessibility settings.

---

## Architecture

```
com.kurixutian.pulso
├── engine.math     # Pure Kotlin RBJ biquad math, Tone curves, AutoEQ parser, GEQ/PEQ models (JVM-testable)
├── engine.dsp      # Android DynamicsProcessing backend, session pool, ramp controller, FFT mapper
├── engine.pcm      # Optional Pro PCM engine (processor, algorithmic reverb, capture transport)
├── session         # Foreground DSP service, Himig guard, output router, QS tile, boot receiver
├── data            # SharedPreferences persistence, JSON codec, offline/online AutoEQ catalog
└── ui              # Jetpack Compose screens, Liquid Glass components, themes & ViewModel
```

---

## Build & Test

### Requirements
- Android SDK (`compileSdk 37`, `targetSdk 36`, `minSdk 28`)
- JDK 11+
- Gradle wrapper (`./gradlew`)

### Run Unit Tests & Build Debug
```bash
./gradlew testDebugUnitTest assembleDebug
```

### Build Signed Release APK
Provide signing credentials via `pulso-signing.properties` (or `keystore.properties`, or the `PULSO_SIGNING_PROPS` environment variable):
```properties
storeFile=/path/to/pulso-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```
Then run:
```bash
./gradlew assembleRelease
```
The signed APK will be generated at `app/build/outputs/apk/release/app-release.apk`.

---

## Permissions

| Permission | Purpose |
|---|---|
| `MODIFY_AUDIO_SETTINGS` | Attach and control Android `DynamicsProcessing` audio effects |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep the DSP engine active across apps |
| `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Optional experimental Pro PCM playback capture engine |
| `POST_NOTIFICATIONS` | Foreground service status notification |
| `RECORD_AUDIO` | Opt-in FFT spectrum visualizer |
| `INTERNET` | Optional online AutoEQ profile fetching |
| `RECEIVE_BOOT_COMPLETED` | Optional auto-start DSP service on boot |

Notification Listener access is optional and used to detect active playback and auto-bypass when Himig is playing.

---

## License

Licensed under the [Apache License, Version 2.0](LICENSE).

© Kurixutian — *Pulso EQ by Himig*
