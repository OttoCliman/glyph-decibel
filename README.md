# Glyph Decibel

A real-time sound level meter for the **Nothing Phone (3) Glyph Matrix**.

## What it does

Glyph Decibel turns your phone's rear LED matrix into a minimal VU meter. It listens through the microphone and displays the ambient sound level in real time — a thin needle sweeps across sparse marker dots, with a peak-hold indicator and a live dB readout.

**Long press** the Glyph Button to toggle between VU meter and waveform view.

## Features

- **Minimal VU meter** — 7 marker dots, thin needle, single-pixel pivot
- **Peak hold** — bright dot tracks the loudest recent level
- **dB readout** — numeric display at the bottom (25–100 dB range)
- **Wave view** — alternate visualization showing real-time audio waveform
- **VU ballistics** — fast attack, slow release, like a real analog meter
- Calibrated for real-world use (~50 dB normal speech at arm's length)

## Requirements

- Nothing Phone (3) with system version 20250801 or later
- [Glyph Matrix SDK](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit) (included as `GlyphMatrixSDK.aar` in `app/libs/`)

## Build

1. Clone this repo
2. Open in Android Studio (Hedgehog or later)
3. Place `GlyphMatrixSDK.aar` in `app/libs/` (download from the [Glyph Matrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit))
4. Build & run on your Nothing Phone (3)

## Setup

1. Install the app
2. Grant microphone permission when prompted
3. Open **Settings > Glyph > Glyph Toys > Manage Glyph Toys**
4. Enable "Decibel" in the toy list
5. Swipe to the Decibel toy in the Glyph Toys carousel

## Architecture

```
DecibelToyService (GlyphMatrixService)
    ├── AudioMeter — real-time microphone capture & RMS-to-dB conversion
    └── DecibelRenderer — 25×25 matrix visualization
        ├── VU meter view (needle + markers + peak + dB number)
        └── Wave view (waveform bars + negative dB display)
```

## Controls

| Action | Effect |
|--------|--------|
| Short press | Activate/cycle to this toy |
| Long press | Toggle VU meter ↔ waveform view |

## License

MIT
