#!/usr/bin/env python3
"""Synthesises BicLogLish's game sound effects from scratch (numpy only) and encodes them to OGG.

Every sound is original: FM bells, additive brass, filtered noise and a small Schroeder reverb.
Run: python3 tools/sfx/synth_sfx.py  (needs ffmpeg with libvorbis on PATH)
"""
import math
import os
import subprocess
import sys
import tempfile
import wave

import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "..", "app", "src", "main", "res", "raw")
rng = np.random.default_rng(7)


# ---------- building blocks ----------
def t_axis(dur):
    return np.arange(int(SR * dur)) / SR


def note(name):
    """'C6' -> Hz."""
    names = {"C": -9, "C#": -8, "D": -7, "D#": -6, "E": -5, "F": -4, "F#": -3, "G": -2, "G#": -1, "A": 0, "A#": 1, "B": 2}
    pitch, octave = name[:-1], int(name[-1])
    return 440.0 * 2 ** ((names[pitch] + (octave - 4) * 12) / 12)


def exp_env(dur, attack=0.004, decay=0.3):
    t = t_axis(dur)
    a = np.clip(t / max(attack, 1e-4), 0, 1)
    return a * np.exp(-np.maximum(t - attack, 0) / decay)


def adsr(dur, a=0.01, d=0.1, s=0.7, r=0.2):
    n = int(SR * dur)
    env = np.full(n, s)
    na, nd, nr = int(SR * a), int(SR * d), int(SR * r)
    env[:na] = np.linspace(0, 1, na, endpoint=False)
    env[na:na + nd] = np.linspace(1, s, len(env[na:na + nd]), endpoint=False)
    if nr:
        env[-nr:] *= np.linspace(1, 0, nr)
    return env


def bell(freq, dur=1.2, ratio=3.5, index=2.5, decay=0.45, bright=1.0):
    """FM bell: inharmonic modulator whose depth decays faster than the tone."""
    t = t_axis(dur)
    mod_env = np.exp(-t / (decay * 0.35)) * index * bright
    mod = np.sin(2 * np.pi * freq * ratio * t) * mod_env
    tone = np.sin(2 * np.pi * freq * t + mod)
    tone += 0.25 * np.sin(2 * np.pi * freq * 2.0 * t) * np.exp(-t / (decay * 0.5))
    return tone * exp_env(dur, 0.002, decay)


def pluck(freq, dur=0.5, decay=0.18):
    t = t_axis(dur)
    sig = sum(np.sin(2 * np.pi * freq * k * t) / k ** 1.3 * np.exp(-t * k * 3 / decay / 10) for k in range(1, 7))
    return sig * exp_env(dur, 0.002, decay)


def brass(freq, dur, attack=0.03, bright=1.0):
    """Additive saw with a filter-like envelope opening the upper harmonics: punchy, warm brass."""
    t = t_axis(dur)
    open_env = 1 - np.exp(-t / (attack * 2.5))
    sig = np.zeros_like(t)
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5.5 * t) * np.clip(t / 0.3, 0, 1)
    k = 1
    while freq * k < 9000 and k < 30:
        weight = (1 / k) * np.clip(open_env * bright * 9 / k, 0, 1)
        sig += weight * np.sin(2 * np.pi * freq * k * t * vib + k)
        k += 1
    return sig * adsr(dur, attack, 0.15, 0.75, min(0.25, dur * 0.4))


def noise(dur):
    return rng.uniform(-1, 1, int(SR * dur))


def biquad(x, kind, f0, q=0.707):
    """RBJ cookbook biquad. f0 can be a scalar or a per-sample array (swept filter)."""
    f0 = np.broadcast_to(np.asarray(f0, dtype=float), x.shape)
    y = np.zeros_like(x)
    x1 = x2 = y1 = y2 = 0.0
    for n in range(len(x)):
        w = 2 * math.pi * min(f0[n], SR * 0.45) / SR
        cw, sw = math.cos(w), math.sin(w)
        alpha = sw / (2 * q)
        if kind == "lp":
            b0, b1, b2 = (1 - cw) / 2, 1 - cw, (1 - cw) / 2
        elif kind == "hp":
            b0, b1, b2 = (1 + cw) / 2, -(1 + cw), (1 + cw) / 2
        else:  # band-pass, constant peak gain
            b0, b1, b2 = alpha, 0.0, -alpha
        a0, a1, a2 = 1 + alpha, -2 * cw, 1 - alpha
        yn = (b0 * x[n] + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2) / a0
        x2, x1, y2, y1 = x1, x[n], y1, yn
        y[n] = yn
    return y


def sweep(f_start, f_end, dur, curve=2.0):
    t = np.linspace(0, 1, int(SR * dur))
    return f_start * (f_end / f_start) ** (t ** curve if curve != 1 else t)


def glide(f_start, f_end, dur, shape="exp"):
    freqs = np.geomspace(f_start, f_end, int(SR * dur))
    return np.sin(2 * np.pi * np.cumsum(freqs) / SR)


def comb(x, delay, g):
    y = x.copy()
    for start in range(delay, len(y), delay):
        end = min(start + delay, len(y))
        y[start:end] += g * y[start - delay:end - delay]
    return y


def allpass(x, delay, g=0.5):
    y = np.zeros_like(x)
    xd = np.concatenate([np.zeros(delay), x])[: len(x)]
    y[:] = -g * x + xd
    for start in range(delay, len(y), delay):
        end = min(start + delay, len(y))
        y[start:end] += g * y[start - delay:end - delay]
    return y


def reverb(x, size=1.0, wet=0.25, tail=1.2):
    """Small stereo Schroeder reverb. Returns (left, right)."""
    x = np.concatenate([x, np.zeros(int(SR * tail))])
    outs = []
    for side, spread in ((0, 0), (1, 23)):
        acc = np.zeros_like(x)
        for d, g in ((1557, 0.80), (1617, 0.79), (1491, 0.81), (1422, 0.82)):
            acc += comb(x, int((d + spread) * size), g * min(size, 1.05) * 0.98)
        acc = allpass(acc, 225 + spread, 0.5)
        acc = allpass(acc, 556 + spread, 0.5)
        acc = biquad(acc, "lp", 5500)
        outs.append(x * (1 - wet) + acc * wet * 0.18)
    return outs[0], outs[1]


def place(buf, sig, at):
    """Mixes sig into buf at time `at`, with a short fade-out so a cut-off tail never clicks."""
    sig = sig.copy()
    fade = min(len(sig), int(SR * 0.012))
    sig[-fade:] *= np.linspace(1, 0, fade)
    i = int(at * SR)
    end = min(len(buf), i + len(sig))
    buf[i:end] += sig[: end - i]
    return buf


def canvas(dur):
    return np.zeros(int(SR * dur))


def finish(name, mono, wet=0.22, size=0.9, tail=0.9, gain_db=-1.5):
    left, right = reverb(mono, size, wet, tail) if wet > 0 else (mono, mono.copy())
    stereo = np.stack([left, right], axis=1)
    # Trim silence at the end, fade the last 20 ms, normalise to the target peak.
    loud = np.where(np.abs(stereo).max(axis=1) > 1e-3)[0]
    if len(loud):
        stereo = stereo[: loud[-1] + 1]
    fade = min(len(stereo), int(SR * 0.02))
    stereo[-fade:] *= np.linspace(1, 0, fade)[:, None]
    peak = np.abs(stereo).max() or 1
    stereo = stereo / peak * 10 ** (gain_db / 20)
    write_ogg(name, stereo)


def write_ogg(name, stereo):
    os.makedirs(OUT, exist_ok=True)
    pcm = (np.clip(stereo, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        path = tmp.name
    with wave.open(path, "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    dest = os.path.join(OUT, f"sfx_{name}.ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-c:a", "libvorbis", "-q:a", "5", dest], check=True)
    os.unlink(path)
    print(f"sfx_{name}.ogg  {len(stereo) / SR:.2f}s")


# ---------- the sounds ----------
def correct():
    """Bright two-partial chime. Played at higher rates as the combo climbs (pentatonic)."""
    f = note("G5")
    sig = canvas(0.9)
    place(sig, bell(f, 0.9, ratio=2.0, index=1.6, decay=0.32) * 0.8, 0)
    place(sig, bell(f * 2, 0.6, ratio=3.5, index=1.0, decay=0.18) * 0.35, 0)
    place(sig, pluck(f, 0.3, 0.08) * 0.3, 0)
    finish("correct", sig, wet=0.18)


def typed_correct():
    """Sparkling up-arpeggio with a high shimmer: you typed it right."""
    buf = canvas(1.0)
    for i, n in enumerate(["C6", "E6", "G6", "C7"]):
        place(buf, bell(note(n), 0.7, ratio=3.0, index=1.4, decay=0.25) * (0.55 + 0.1 * i), 0.045 * i)
    shimmer = biquad(noise(0.5), "hp", 7000) * exp_env(0.5, 0.05, 0.12) * 0.12
    place(buf, shimmer, 0.12)
    finish("typed_correct", buf, wet=0.25)


def wrong():
    """Soft, low two-note fall. Tells you without punishing."""
    buf = canvas(0.6)
    for i, (n, d) in enumerate((("A3", 0.18), ("E3", 0.32))):
        t = t_axis(d)
        tone = np.sin(2 * np.pi * note(n) * t) + 0.3 * np.sin(2 * np.pi * note(n) * 2 * t)
        place(buf, tone * exp_env(d, 0.006, d * 0.45) * 0.7, 0.11 * i)
    thump = glide(160, 60, 0.12) * exp_env(0.12, 0.002, 0.04) * 0.5
    place(buf, thump, 0.0)
    finish("wrong", buf, wet=0.12, gain_db=-5)


def combo():
    """Riser into a bright major arpeggio and chord: combo milestone."""
    buf = canvas(1.6)
    riser = biquad(noise(0.45), "bp", sweep(400, 6000, 0.45), q=2.5) * np.linspace(0, 1, int(SR * 0.45)) ** 2 * 0.5
    place(buf, riser, 0.0)
    for i, n in enumerate(["C5", "E5", "G5", "C6", "E6", "G6"]):
        place(buf, pluck(note(n), 0.35, 0.12) * 0.5, 0.30 + 0.035 * i)
    for n in ["C6", "E6", "G6", "C7"]:
        place(buf, bell(note(n), 1.1, ratio=2.0, index=1.2, decay=0.4) * 0.35, 0.52)
    place(buf, glide(90, 45, 0.25) * exp_env(0.25, 0.002, 0.1) * 0.6, 0.5)
    finish("combo", buf, wet=0.3, size=1.0)


def combo_break():
    """Quick descending glassy tumble."""
    buf = canvas(0.8)
    for i, n in enumerate(["E6", "C6", "A5", "E5"]):
        place(buf, bell(note(n), 0.35, ratio=4.1, index=1.8, decay=0.12) * 0.5, 0.05 * i)
    place(buf, glide(220, 70, 0.3) * exp_env(0.3, 0.003, 0.1) * 0.4, 0.18)
    finish("combo_break", buf, wet=0.25, gain_db=-4)


def tick():
    """Tiny coin tick, for XP counting up."""
    t = t_axis(0.06)
    sig = (np.sin(2 * np.pi * 2637 * t) + 0.6 * np.sin(2 * np.pi * 3951 * t)) * exp_env(0.06, 0.001, 0.015)
    finish("tick", sig, wet=0, gain_db=-8)


def orb():
    """Bubbly pop as an XP orb lands in the bar."""
    sig = canvas(0.15)
    place(sig, glide(500, 1500, 0.09) * exp_env(0.09, 0.002, 0.035), 0)
    place(sig, 0.3 * bell(note("E7"), 0.15, ratio=2.0, index=0.8, decay=0.05), 0)
    finish("orb", sig, wet=0.1, gain_db=-6)


def level_up():
    """Brass fanfare (G G G C), timpani hit and a cymbal swell into a big chord."""
    buf = canvas(3.2)
    swell = biquad(noise(0.6), "hp", 5000) * np.linspace(0, 1, int(SR * 0.6)) ** 3 * 0.12
    place(buf, swell, 0.0)
    melody = [("G4", 0.0, 0.12), ("G4", 0.14, 0.12), ("G4", 0.28, 0.12), ("C5", 0.45, 0.4)]
    for n, at, d in melody:
        place(buf, brass(note(n), d + 0.08, 0.015) * 0.6, at + 0.5)
        place(buf, brass(note(n) / 2, d + 0.08, 0.02) * 0.25, at + 0.5)
    chord_at = 1.0
    for n in ["C4", "E4", "G4", "C5", "E5"]:
        place(buf, brass(note(n), 1.6, 0.03, bright=1.2) * 0.22, chord_at)
    for n in ["C6", "G6", "C7"]:
        place(buf, bell(note(n), 1.8, ratio=2.0, index=1.0, decay=0.7) * 0.18, chord_at)
    place(buf, glide(110, 70, 0.6) * exp_env(0.6, 0.003, 0.25) * 0.9, chord_at)
    place(buf, biquad(noise(0.1), "lp", 900) * exp_env(0.1, 0.001, 0.03) * 0.5, chord_at)
    crash = biquad(noise(1.8), "hp", 5000) * exp_env(1.8, 0.002, 0.45) * 0.09
    place(buf, crash, chord_at)
    finish("level_up", buf, wet=0.3, size=1.05, tail=1.4)


def achievement():
    """Magic: fast pentatonic run up two octaves over a swelling pad, then a sparkle."""
    buf = canvas(2.4)
    run = ["C5", "D5", "E5", "G5", "A5", "C6", "D6", "E6", "G6", "A6", "C7"]
    for i, n in enumerate(run):
        place(buf, bell(note(n), 0.6, ratio=3.0, index=1.2, decay=0.22) * 0.32, 0.035 * i)
    t = t_axis(2.0)
    pad = sum(np.sin(2 * np.pi * note(n) * t * (1 + 0.003 * j)) for j, n in enumerate(["C5", "E5", "G5", "B5"]))
    place(buf, pad * adsr(2.0, 0.5, 0.3, 0.6, 0.9) * 0.08, 0.1)
    for n in ["E7", "G7", "C8"]:
        place(buf, bell(note(n), 0.8, ratio=2.0, index=0.6, decay=0.3) * 0.15, 0.45)
    finish("achievement", buf, wet=0.35, size=1.05, tail=1.4)


def chest_shake():
    """Wooden knock and rattle as the chest wobbles."""
    buf = canvas(0.35)
    place(buf, biquad(noise(0.08), "bp", 650, q=4) * exp_env(0.08, 0.001, 0.02) * 1.4, 0.0)
    place(buf, glide(150, 90, 0.1) * exp_env(0.1, 0.002, 0.03) * 0.6, 0.0)
    for at in (0.04, 0.07, 0.11, 0.16):
        click = biquad(noise(0.02), "bp", 2800 + rng.uniform(-600, 600), q=6) * exp_env(0.02, 0.0005, 0.005) * 0.6
        place(buf, click, at)
    finish("chest_shake", buf, wet=0.08, gain_db=-3)


def chest_open():
    """Whoosh, boom, then a shower of coins and a sparkle chord."""
    buf = canvas(2.8)
    whoosh = biquad(noise(0.35), "bp", sweep(300, 4000, 0.35), q=1.5) * np.linspace(0, 1, int(SR * 0.35)) ** 2 * 0.6
    place(buf, whoosh, 0.0)
    place(buf, glide(120, 40, 0.5) * exp_env(0.5, 0.002, 0.18) * 1.0, 0.33)
    place(buf, biquad(noise(0.15), "lp", 1200) * exp_env(0.15, 0.001, 0.04) * 0.6, 0.33)
    coin_freqs = [note(n) for n in ["E6", "G6", "A6", "C7", "D7", "E7", "G7"]]
    for i in range(34):
        at = 0.36 + rng.gamma(2.0, 0.18)
        f = coin_freqs[rng.integers(len(coin_freqs))] * rng.uniform(0.99, 1.01)
        place(buf, bell(f, 0.25, ratio=2.76, index=1.6, decay=0.07) * rng.uniform(0.12, 0.28), at)
    for n in ["C6", "E6", "G6", "C7"]:
        place(buf, bell(note(n), 1.6, ratio=2.0, index=1.0, decay=0.6) * 0.2, 0.36)
    finish("chest_open", buf, wet=0.3, size=1.0, tail=1.2)


def goal():
    """Triumphant two-chord sting: daily goal reached."""
    buf = canvas(2.4)
    for n in ["G3", "B3", "D4", "G4"]:
        place(buf, brass(note(n), 0.28, 0.012) * 0.25, 0.0)
    for n in ["C4", "E4", "G4", "C5", "E5"]:
        place(buf, brass(note(n), 1.3, 0.02, bright=1.2) * 0.22, 0.3)
    for n in ["C6", "E6", "G6", "C7"]:
        place(buf, bell(note(n), 1.6, ratio=2.0, index=1.2, decay=0.6) * 0.16, 0.3)
    timp = glide(100, 65, 0.5) * exp_env(0.5, 0.003, 0.2) * 0.8
    place(buf, timp, 0.3)
    place(buf, biquad(noise(1.3), "hp", 5000) * exp_env(1.3, 0.002, 0.4) * 0.07, 0.3)
    finish("goal", buf, wet=0.3, size=1.0, tail=1.3)


def quest():
    """Two-note 'ta-da' with a shimmer: quest complete."""
    buf = canvas(1.4)
    place(buf, bell(note("C6"), 0.5, ratio=2.0, index=1.4, decay=0.18) * 0.5, 0.0)
    place(buf, pluck(note("C5"), 0.3, 0.1) * 0.3, 0.0)
    place(buf, bell(note("G6"), 1.1, ratio=2.0, index=1.4, decay=0.4) * 0.55, 0.12)
    place(buf, pluck(note("G5"), 0.5, 0.2) * 0.3, 0.12)
    place(buf, biquad(noise(0.6), "hp", 6500) * exp_env(0.6, 0.05, 0.18) * 0.1, 0.15)
    finish("quest", buf, wet=0.28)


def tap():
    """Soft UI tap."""
    t = t_axis(0.03)
    sig = np.sin(2 * np.pi * 1100 * t[:len(exp_env(0.03))]) * exp_env(0.03, 0.0005, 0.006)
    sig = sig + biquad(noise(0.03), "bp", 3000, q=3) * exp_env(0.03, 0.0005, 0.004) * 0.4
    finish("tap", sig, wet=0, gain_db=-10)


def flip():
    """Card swish."""
    d = 0.14
    sig = biquad(noise(d), "bp", sweep(1200, 4500, d, 1.0), q=1.2) * np.sin(np.linspace(0, np.pi, int(SR * d))) ** 2
    finish("flip", sig, wet=0.05, gain_db=-7)


def ignite():
    """Fire catching: rising roar, crackle, low boom. Streak fire."""
    buf = canvas(1.6)
    roar = biquad(noise(0.7), "lp", sweep(200, 3000, 0.7)) * np.linspace(0, 1, int(SR * 0.7)) ** 1.5 * 0.8
    place(buf, roar, 0.0)
    tail = biquad(noise(0.8), "lp", 1500) * exp_env(0.8, 0.002, 0.25) * 0.6
    place(buf, tail, 0.7)
    for _ in range(25):
        at = 0.3 + rng.uniform(0, 1.0)
        crack = biquad(noise(0.01), "hp", 2500) * exp_env(0.01, 0.0003, 0.002) * rng.uniform(0.3, 0.8)
        place(buf, crack, at)
    place(buf, glide(90, 40, 0.5) * exp_env(0.5, 0.003, 0.2) * 0.9, 0.68)
    finish("ignite", buf, wet=0.2, gain_db=-2)


def whoosh():
    """Transition whoosh for overlays sliding in."""
    d = 0.4
    env = np.sin(np.linspace(0, np.pi, int(SR * d))) ** 3
    sig = biquad(noise(d), "bp", sweep(500, 3500, d, 1.0), q=1.0) * env
    finish("whoosh", sig, wet=0.1, gain_db=-6)


ALL = [correct, typed_correct, wrong, combo, combo_break, tick, orb, level_up, achievement,
       chest_shake, chest_open, goal, quest, tap, flip, ignite, whoosh]

if __name__ == "__main__":
    wanted = set(sys.argv[1:])
    for fn in ALL:
        if not wanted or fn.__name__ in wanted:
            fn()
