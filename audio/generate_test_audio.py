#!/usr/bin/env python3
"""
Generate calibrated, DC-balanced stereo test audio files for PhaseCheck.

Outputs (48 kHz, 16-bit stereo PCM WAV, zero third-party dependencies):
  - stereo_check_full.wav        Full automated couch/TV check (~31 s)
  - stereo_check_close_mic.wav   Pulse-focused track for close-mic L/R check (~16 s)
  - test_manifest.json           Exact timestamps & signal specs (shared with app & video)

Signal design notes:
  * 48,000 Hz stereo PCM (native to Android, HDMI, AV receivers, TVs, YouTube).
  * 1.8 s initial silence + gentle 440 Hz wake-up tone so HDMI/Bluetooth/AVR DACs
    wake up cleanly before the first sync marker or pulse.
  * Distinct linear FM chirp sync markers before each step so the Android app can
    lock on passively when audio is played on a TV (USB/Cast/Plex/YouTube).
  * Asymmetric DC-balanced pulse: 2.0 ms positive lobe / 8.0 ms negative recovery
    tail (4:1 peak asymmetry, energy ~80-650 Hz — solidly in bookshelf/tower
    woofer passband, above typical 80 Hz subwoofer crossover).
  * 3-band low-mid phase sum test (100-155 Hz, 160-240 Hz, 250-360 Hz) comparing
    L-only, R-only, L+R In-Phase, and L-R Out-of-Phase so room standing waves
    cannot fool the polarity verdict.
  * Conservative peak levels (<= -2 dBFS single channel, <= -7 dBFS per channel
    on dual-channel sums) to avoid clipping downstream DACs or codecs.
"""

import json
import math
import os
import random
import struct
import wave

SAMPLE_RATE = 48000
MAX_INT16 = 32767


def fade_envelope(n: int, total: int, fade_samples: int) -> float:
    if fade_samples <= 0:
        return 1.0
    if n < fade_samples:
        return 0.5 * (1.0 - math.cos(math.pi * n / fade_samples))
    if n >= total - fade_samples:
        rem = total - 1 - n
        return 0.5 * (1.0 - math.cos(math.pi * rem / fade_samples))
    return 1.0


def generate_chirp(f_start: float, f_end: float, duration_s: float, amplitude: float) -> list[float]:
    n_samples = int(round(duration_s * SAMPLE_RATE))
    fade = min(int(0.010 * SAMPLE_RATE), n_samples // 4)
    out = []
    for n in range(n_samples):
        t = n / SAMPLE_RATE
        phase = 2.0 * math.pi * (f_start * t + 0.5 * (f_end - f_start) * (t * t) / duration_s)
        env = fade_envelope(n, n_samples, fade)
        out.append(amplitude * env * math.sin(phase))
    return out


def generate_tone(freq: float, duration_s: float, amplitude: float, fade_ms: float = 25.0) -> list[float]:
    n_samples = int(round(duration_s * SAMPLE_RATE))
    fade = min(int(fade_ms * 0.001 * SAMPLE_RATE), n_samples // 4)
    out = []
    for n in range(n_samples):
        t = n / SAMPLE_RATE
        env = fade_envelope(n, n_samples, fade)
        out.append(amplitude * env * math.sin(2.0 * math.pi * freq * t))
    return out


def generate_asymmetric_pulse(
    t_pos_ms: float = 2.0,
    t_neg_ms: float = 8.0,
    amplitude: float = 0.80,
) -> list[float]:
    """
    DC-balanced asymmetric pulse: sharp positive excursion followed by a slower
    negative recovery tail (exact zero mean after rounding correction).
    """
    n_pos = int(round(t_pos_ms * 0.001 * SAMPLE_RATE))
    n_neg = int(round(t_neg_ms * 0.001 * SAMPLE_RATE))
    samples = []
    pos_sum = 0.0
    for i in range(n_pos):
        x = math.sin(math.pi * (i + 0.5) / n_pos)
        samples.append(amplitude * x)
        pos_sum += amplitude * x

    neg_shape = [math.sin(math.pi * (i + 0.5) / n_neg) for i in range(n_neg)]
    neg_shape_sum = sum(neg_shape)
    scale = pos_sum / neg_shape_sum
    for s in neg_shape:
        samples.append(-scale * s)

    # Zero-pad 2 ms before & 4 ms after for clean transient boundaries
    pre = [0.0] * int(0.002 * SAMPLE_RATE)
    post = [0.0] * int(0.004 * SAMPLE_RATE)
    return pre + samples + post


def generate_multisine_band(
    f_low: float,
    f_high: float,
    duration_s: float,
    amplitude: float,
    num_components: int = 9,
    seed: int = 42,
    fade_ms: float = 55.0,
) -> list[float]:
    """
    Deterministic multi-sine band signal with fixed random phases (Schroeder-like
    low crest factor) so every playback & channel comparison is bit-identical and
    immune to single-frequency room standing-wave nulls.
    """
    rng = random.Random(seed)
    freqs = [
        f_low + (f_high - f_low) * i / max(1, num_components - 1)
        for i in range(num_components)
    ]
    # Schroeder phases minimize crest factor dramatically vs random phases
    phases = [-(math.pi * i * (i + 1)) / num_components for i in range(num_components)]
    # Slight deterministic jitter avoids periodic beat peaks
    phases = [p + rng.uniform(-0.15, 0.15) for p in phases]

    n_samples = int(round(duration_s * SAMPLE_RATE))
    raw = [0.0] * n_samples
    for f, ph in zip(freqs, phases):
        w = 2.0 * math.pi * f / SAMPLE_RATE
        for n in range(n_samples):
            raw[n] += math.sin(w * n + ph)

    peak = max(abs(x) for x in raw) or 1.0
    fade = min(int(fade_ms * 0.001 * SAMPLE_RATE), n_samples // 4)
    return [amplitude * (x / peak) * fade_envelope(n, n_samples, fade) for n, x in enumerate(raw)]


def generate_band_noise(
    f_low: float,
    f_high: float,
    duration_s: float,
    amplitude: float,
    seed: int = 101,
    fade_ms: float = 40.0,
) -> list[float]:
    """
    Log-spaced multi-sine pseudo-pink noise across [f_low, f_high] for full-range
    driver/presence and level-balance checking (zero external filter deps).
    """
    rng = random.Random(seed)
    num_components = 48
    log_lo = math.log(f_low)
    log_hi = math.log(f_high)
    freqs = [math.exp(log_lo + (log_hi - log_lo) * i / (num_components - 1)) for i in range(num_components)]
    phases = [rng.uniform(0.0, 2.0 * math.pi) for _ in range(num_components)]
    # Subtle -3 dB/octave pink weighting approximated across log-spaced tones is equal-amp per bin!
    n_samples = int(round(duration_s * SAMPLE_RATE))
    raw = [0.0] * n_samples
    for f, ph in zip(freqs, phases):
        w = 2.0 * math.pi * f / SAMPLE_RATE
        for n in range(n_samples):
            raw[n] += math.sin(w * n + ph)

    peak = max(abs(x) for x in raw) or 1.0
    fade = min(int(fade_ms * 0.001 * SAMPLE_RATE), n_samples // 4)
    return [amplitude * (x / peak) * fade_envelope(n, n_samples, fade) for n, x in enumerate(raw)]


class StereoBuilder:
    def __init__(self) -> None:
        self.left: list[float] = []
        self.right: list[float] = []
        self.events: list[dict] = []

    @property
    def cursor_s(self) -> float:
        return len(self.left) / SAMPLE_RATE

    def add_silence(self, duration_s: float) -> None:
        n = int(round(duration_s * SAMPLE_RATE))
        self.left.extend([0.0] * n)
        self.right.extend([0.0] * n)

    def add_mono_to_both(self, samples: list[float], polarity_r: float = 1.0, label: str = "") -> tuple[float, float]:
        start = self.cursor_s
        self.left.extend(samples)
        if polarity_r == 1.0:
            self.right.extend(samples)
        else:
            self.right.extend([s * polarity_r for s in samples])
        end = self.cursor_s
        if label:
            self.events.append({"id": label, "start_s": round(start, 4), "end_s": round(end, 4)})
        return start, end

    def add_left_only(self, samples: list[float], label: str = "") -> tuple[float, float]:
        start = self.cursor_s
        self.left.extend(samples)
        self.right.extend([0.0] * len(samples))
        end = self.cursor_s
        if label:
            self.events.append({"id": label, "start_s": round(start, 4), "end_s": round(end, 4)})
        return start, end

    def add_right_only(self, samples: list[float], label: str = "") -> tuple[float, float]:
        start = self.cursor_s
        self.left.extend([0.0] * len(samples))
        self.right.extend(samples)
        end = self.cursor_s
        if label:
            self.events.append({"id": label, "start_s": round(start, 4), "end_s": round(end, 4)})
        return start, end

    def write_wav(self, path: str) -> None:
        assert len(self.left) == len(self.right)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        buf = bytearray(len(self.left) * 4)
        for i, (l_val, r_val) in enumerate(zip(self.left, self.right)):
            li = max(-MAX_INT16, min(MAX_INT16, int(round(l_val * MAX_INT16))))
            ri = max(-MAX_INT16, min(MAX_INT16, int(round(r_val * MAX_INT16))))
            struct.pack_into("<hh", buf, i * 4, li, ri)
        with wave.open(path, "wb") as wf:
            wf.setnchannels(2)
            wf.setsampwidth(2)
            wf.setframerate(SAMPLE_RATE)
            wf.writeframes(buf)


def build_full_check(out_dir: str) -> dict:
    sb = StereoBuilder()
    pulse = generate_asymmetric_pulse(t_pos_ms=2.0, t_neg_ms=8.0, amplitude=0.80)
    full_noise = generate_band_noise(200.0, 4200.0, 0.90, amplitude=0.45, seed=101)
    # 3 well-spaced low-mid bands for phase cancellation check (immune to single room mode)
    phase_bands = [
        ("low", 100.0, 155.0, 201),
        ("mid", 160.0, 240.0, 202),
        ("upper", 250.0, 360.0, 203),
    ]
    phase_band_signals = {
        name: generate_multisine_band(lo, hi, 0.85, amplitude=0.42, num_components=9, seed=seed)
        for name, lo, hi, seed in phase_bands
    }

    # Marker chirps — mutually orthogonal sweeps for passive TV sync
    marker_left = generate_chirp(1500.0, 2800.0, 0.18, 0.45)
    marker_right = generate_chirp(2800.0, 1500.0, 0.18, 0.45)
    marker_phase = generate_chirp(3000.0, 4500.0, 0.18, 0.45)

    # 1. Intro & wake-up (HDMI / Bluetooth / receiver DAC stabilization)
    sb.add_silence(1.50)
    sb.add_mono_to_both(generate_tone(440.0, 0.35, 0.16, fade_ms=40.0), label="wakeup")
    sb.add_silence(0.85)

    # 2. Step 1: LEFT speaker check (marker on LEFT only so polarity swap can't cancel it!)
    sb.add_left_only(marker_left, label="marker_left")
    sb.add_silence(0.45)
    for k in range(5):
        sb.add_left_only(pulse, label=f"left_pulse_{k}")
        sb.add_silence(0.55 - len(pulse) / SAMPLE_RATE)
    sb.add_silence(0.20)
    sb.add_left_only(full_noise, label="left_presence")
    sb.add_silence(0.75)

    # 3. Step 2: RIGHT speaker check (marker on RIGHT only so polarity swap can't cancel it!)
    sb.add_right_only(marker_right, label="marker_right")
    sb.add_silence(0.45)
    for k in range(5):
        sb.add_right_only(pulse, label=f"right_pulse_{k}")
        sb.add_silence(0.55 - len(pulse) / SAMPLE_RATE)
    sb.add_silence(0.20)
    sb.add_right_only(full_noise, label="right_presence")
    sb.add_silence(0.75)

    # 4. Step 3: Acoustic In-Phase vs Out-of-Phase check (marker on LEFT only — zero cancellation!)
    sb.add_left_only(marker_phase, label="marker_phase")
    sb.add_silence(0.45)
    for name, _, _, _ in phase_bands:
        sig = phase_band_signals[name]
        # In-phase L+R
        sb.add_mono_to_both(sig, polarity_r=1.0, label=f"phase_in_{name}")
        sb.add_silence(0.30)
        # Out-of-phase L-R (R inverted)
        sb.add_mono_to_both(sig, polarity_r=-1.0, label=f"phase_out_{name}")
        sb.add_silence(0.45)

    # Gentle completion chime (C5 -> E5 -> G5)
    sb.add_mono_to_both(generate_tone(523.25, 0.16, 0.18, fade_ms=20.0), label="done_1")
    sb.add_silence(0.05)
    sb.add_mono_to_both(generate_tone(659.25, 0.16, 0.18, fade_ms=20.0), label="done_2")
    sb.add_silence(0.05)
    sb.add_mono_to_both(generate_tone(783.99, 0.30, 0.18, fade_ms=25.0), label="done_3")
    sb.add_silence(1.00)

    wav_path = os.path.join(out_dir, "stereo_check_full.wav")
    sb.write_wav(wav_path)
    return {
        "file": "stereo_check_full.wav",
        "sample_rate": SAMPLE_RATE,
        "duration_s": round(sb.cursor_s, 4),
        "events": sb.events,
    }


def build_close_mic_check(out_dir: str) -> dict:
    """Short alternating pulse-only file for close-mic Left vs Right polarity check."""
    sb = StereoBuilder()
    pulse = generate_asymmetric_pulse(t_pos_ms=2.0, t_neg_ms=8.0, amplitude=0.80)
    marker_left = generate_chirp(1500.0, 2800.0, 0.18, 0.45)
    marker_right = generate_chirp(2800.0, 1500.0, 0.18, 0.45)

    sb.add_silence(1.00)
    sb.add_mono_to_both(generate_tone(440.0, 0.25, 0.15, fade_ms=30.0), label="wakeup")
    sb.add_silence(0.60)

    sb.add_left_only(marker_left, label="marker_left")
    sb.add_silence(0.45)
    for k in range(7):
        sb.add_left_only(pulse, label=f"left_pulse_{k}")
        sb.add_silence(0.50 - len(pulse) / SAMPLE_RATE)

    sb.add_silence(1.50)

    sb.add_right_only(marker_right, label="marker_right")
    sb.add_silence(0.45)
    for k in range(7):
        sb.add_right_only(pulse, label=f"right_pulse_{k}")
        sb.add_silence(0.50 - len(pulse) / SAMPLE_RATE)

    sb.add_silence(0.50)
    sb.add_mono_to_both(generate_tone(659.25, 0.22, 0.16, fade_ms=20.0), label="done")
    sb.add_silence(0.80)

    wav_path = os.path.join(out_dir, "stereo_check_close_mic.wav")
    sb.write_wav(wav_path)
    return {
        "file": "stereo_check_close_mic.wav",
        "sample_rate": SAMPLE_RATE,
        "duration_s": round(sb.cursor_s, 4),
        "events": sb.events,
    }


def main() -> None:
    script_dir = os.path.dirname(os.path.abspath(__file__))
    full_manifest = build_full_check(script_dir)
    close_manifest = build_close_mic_check(script_dir)
    manifest = {
        "sample_rate": SAMPLE_RATE,
        "pulse": {
            "t_pos_ms": 2.0,
            "t_neg_ms": 8.0,
            "amplitude": 0.80,
            "pre_pad_ms": 2.0,
            "post_pad_ms": 4.0,
        },
        "markers": {
            "left": {"f_start": 1500.0, "f_end": 2800.0, "duration_s": 0.18},
            "right": {"f_start": 2800.0, "f_end": 1500.0, "duration_s": 0.18},
            "phase": {"f_start": 3000.0, "f_end": 4500.0, "duration_s": 0.18},
        },
        "phase_bands": [
            {"name": "low", "f_low": 100.0, "f_high": 155.0},
            {"name": "mid", "f_low": 160.0, "f_high": 240.0},
            {"name": "upper", "f_low": 250.0, "f_high": 360.0},
        ],
        "tracks": {
            "full": full_manifest,
            "close_mic": close_manifest,
        },
    }
    manifest_path = os.path.join(script_dir, "test_manifest.json")
    with open(manifest_path, "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)

    # Sanity verification
    pulse = generate_asymmetric_pulse()
    dc = sum(pulse) / len(pulse)
    p_pos = max(pulse)
    p_neg = min(pulse)
    print(f"Generated {full_manifest['file']} ({full_manifest['duration_s']:.2f} s)")
    print(f"Generated {close_manifest['file']} ({close_manifest['duration_s']:.2f} s)")
    print(f"Pulse check: len={len(pulse)} samples, peak+={p_pos:.4f}, peak-={p_neg:.4f}, asymmetry={p_pos/abs(p_neg):.2f}:1, DC={dc:.6e}")


if __name__ == "__main__":
    main()
