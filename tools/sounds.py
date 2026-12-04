"""Erzeugt alle Sounds der Mod synthetisch (gefiltertes Rauschen) als .ogg.

Aufruf (im Projektordner):  python3 tools/sounds.py
Benoetigt: numpy, scipy, ffmpeg
"""
import os
import subprocess
import tempfile
import wave

import numpy as np
from scipy import signal

SR = 32000
ZIEL = "src/main/resources/assets/naturkatastrophen/sounds"
rng = np.random.default_rng(42)


def rauschen(sek):
    return rng.standard_normal(int(sek * SR))


def braun(sek):
    x = np.cumsum(rauschen(sek))
    x = signal.sosfilt(signal.butter(1, 8, "hp", fs=SR, output="sos"), x)
    return x / np.abs(x).max()


def bp(x, lo, hi, ordnung=2):
    return signal.sosfilt(signal.butter(ordnung, [lo, hi], "bp", fs=SR, output="sos"), x)


def lp(x, f, ordnung=2):
    return signal.sosfilt(signal.butter(ordnung, f, "lp", fs=SR, output="sos"), x)


def hp(x, f, ordnung=2):
    return signal.sosfilt(signal.butter(ordnung, f, "hp", fs=SR, output="sos"), x)


def langsam(sek, tempo, tiefe=0.5):
    """Langsame zufaellige Huellkurve (0..1)."""
    n = int(sek * SR)
    punkte = max(4, int(sek * tempo))
    st = rng.random(punkte + 3)
    x = np.interp(np.linspace(0, punkte, n), np.arange(punkte + 3), st)
    x = lp(x, tempo * 2, 1)
    x = (x - x.min()) / (x.max() - x.min() + 1e-9)
    return 1 - tiefe + tiefe * x


def schleife(x, ueberblend=1.0):
    """Macht einen nahtlosen Loop durch Ueberblenden von Ende und Anfang."""
    n = int(ueberblend * SR)
    kopf, rest = x[:n], x[n:]
    ende = rest[-n:]
    t = np.linspace(0, 1, n)
    rest[-n:] = ende * np.cos(t * np.pi / 2) + kopf * np.sin(t * np.pi / 2)
    return rest


def knistern(sek, dichte, lo, hi, laenge=0.02):
    n = int(sek * SR)
    out = np.zeros(n)
    for _ in range(int(sek * dichte)):
        l = int(laenge * SR * (0.5 + rng.random()))
        s = rng.integers(0, n - l - 1)
        burst = rng.standard_normal(l) * np.exp(-np.linspace(0, 6, l)) * (0.3 + rng.random())
        out[s:s + l] += burst
    return bp(out, lo, hi)


def norm(x, spitze=0.89, druck=3.0):
    """Normalisieren mit sanfter Kompression, damit leise Anteile hoerbar werden."""
    x = x - x.mean()
    x = np.tanh(x / np.abs(x).max() * druck)
    return x / np.abs(x).max() * spitze


def schreiben(name, x):
    os.makedirs(ZIEL, exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as f:
        tmp = f.name
    with wave.open(tmp, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    ziel = os.path.join(ZIEL, name + ".ogg")
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", tmp, "-c:a", "libvorbis", "-q:a", "5", ziel],
                   check=True)
    os.remove(tmp)
    print("  ", ziel, f"{len(x) / SR:.1f}s")


# ------------------------------------------------------------------ Sounds

def tornado():
    s = 9.0
    roehren = bp(braun(s), 70, 650, 2) * langsam(s, 0.8, 0.45) * 1.6
    heulen = bp(rauschen(s), 450, 1300, 2) * langsam(s, 1.5, 0.7) * 0.3
    pfeifen = bp(rauschen(s), 2200, 3800, 3) * langsam(s, 2.0, 0.8) * 0.05
    truemmer = knistern(s, 14, 400, 3000, 0.03) * 0.25
    return norm(hp(schleife(roehren + heulen + pfeifen + truemmer, 1.0), 45, 2))


def erdbeben():
    s = 7.0
    tief = lp(braun(s), 110, 4) * 1.6 * langsam(s, 1.2, 0.5)
    mittel = bp(braun(s), 90, 320, 2) * langsam(s, 2.5, 0.7) * 1.6
    brechen = knistern(s, 9, 150, 1200, 0.06) * 1.2
    poltern = knistern(s, 4, 40, 160, 0.25) * 2.0
    return norm(hp(schleife(tief + mittel + brechen + poltern, 1.0), 55, 3))


def tsunami():
    s = 8.0
    welle = 0.35 + 0.65 * np.sin(np.linspace(0, np.pi * 2.0, int(s * SR))) ** 2
    rauschen_ = bp(rauschen(s), 180, 3500, 2) * welle * langsam(s, 1.5, 0.4)
    tosen = lp(braun(s), 260, 2) * 1.2 * langsam(s, 0.7, 0.3)
    zischen = hp(rauschen(s), 4000, 2) * welle ** 2 * 0.12
    return norm(schleife(rauschen_ + tosen + zischen, 1.0))


def vulkan_ausbruch():
    s = 5.0
    n = int(s * SR)
    t = np.linspace(0, s, n)
    knall = lp(rauschen(s), 3000, 2) * np.exp(-t * 14) * 0.7
    druck = lp(braun(s), 200, 3) * np.exp(-t * 0.9) * 3.0
    mittel = bp(braun(s), 90, 900, 2) * np.exp(-t * 1.6) * 3.0
    trummer = knistern(s, 30, 300, 2500, 0.03) * np.exp(-t * 0.8) * 0.8
    attack = np.clip(t / 0.01, 0, 1)
    return norm(hp((knall + druck + mittel + trummer) * attack, 50, 3))


def vulkan_grollen():
    s = 8.0
    tief = lp(braun(s), 140, 3) * 1.5 * langsam(s, 1.0, 0.4) + bp(braun(s), 90, 320, 2) * 1.2 * langsam(s, 2.0, 0.6)
    blubbern = np.zeros(int(s * SR))
    for _ in range(int(s * 6)):
        start = rng.integers(0, len(blubbern) - SR // 4)
        l = int(SR * (0.04 + rng.random() * 0.08))
        tt = np.arange(l) / SR
        f0 = 90 + rng.random() * 160
        blubb = np.sin(2 * np.pi * (f0 * tt + 300 * tt * tt)) * np.exp(-tt * 40)
        blubbern[start:start + l] += blubb * (0.2 + rng.random() * 0.5)
    zischen = bp(rauschen(s), 1500, 5000, 2) * langsam(s, 2, 0.8) * 0.06
    return norm(hp(schleife(tief + blubbern * 0.6 + zischen, 1.0), 55, 3))


def main():
    print("Erzeuge Sounds:")
    schreiben("tornado", tornado())
    schreiben("erdbeben", erdbeben())
    schreiben("tsunami", tsunami())
    schreiben("vulkan_ausbruch", vulkan_ausbruch())
    schreiben("vulkan_grollen", vulkan_grollen())


if __name__ == "__main__":
    main()
