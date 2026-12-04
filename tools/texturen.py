"""Erzeugt alle Texturen der Mod prozedural (keine Minecraft-Vorlagen).

Aufruf (im Projektordner):  python3 tools/texturen.py
Benoetigt: numpy, pillow
"""
import json
import os

import numpy as np
from PIL import Image

ASSETS = "src/main/resources/assets/naturkatastrophen"
TEX = os.path.join(ASSETS, "textures")
rng = np.random.default_rng(20261204)


# ------------------------------------------------------------------ Hilfen

def rauschen(w, h, beta=1.2, aniso=(1.0, 1.0)):
    """Kachelbares 1/f-Rauschen (wie Wolken/Gestein), Werte 0..1."""
    weiss = rng.standard_normal((h, w))
    fy = np.fft.fftfreq(h)[:, None] * aniso[1]
    fx = np.fft.fftfreq(w)[None, :] * aniso[0]
    r = np.sqrt(fx ** 2 + fy ** 2)
    r[0, 0] = 1.0
    filt = r ** (-beta)
    filt[0, 0] = 0.0
    n = np.real(np.fft.ifft2(np.fft.fft2(weiss) * filt))
    return (n - n.min()) / (n.max() - n.min())


def smoothstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def speichern(pfad, rgba):
    os.makedirs(os.path.dirname(pfad), exist_ok=True)
    arr = np.clip(rgba * 255 + 0.5, 0, 255).astype(np.uint8)
    Image.fromarray(arr, "RGBA").save(pfad)


def rgb(farbe_hell, farbe_dunkel, t):
    """Mischt zwei Farben (0..255) nach t (0..1) -> HxWx3 in 0..1."""
    a = np.array(farbe_dunkel, dtype=float) / 255
    b = np.array(farbe_hell, dtype=float) / 255
    return a + (b - a) * t[..., None]


def mit_alpha(farbe, alpha=None):
    h, w = farbe.shape[:2]
    a = np.ones((h, w)) if alpha is None else alpha
    return np.dstack([farbe, a])


def quantisieren(x, stufen=7):
    return np.round(x * stufen) / stufen


def voronoi_kanten(w, h, punkte):
    """Abstand zur naechsten Zellgrenze (kachelbar)."""
    ys, xs = np.mgrid[0:h, 0:w] + 0.5
    d = []
    for px, py in punkte:
        dx = np.abs(xs - px); dx = np.minimum(dx, w - dx)
        dy = np.abs(ys - py); dy = np.minimum(dy, h - dy)
        d.append(np.sqrt(dx * dx + dy * dy))
    d = np.sort(np.stack(d), axis=0)
    return d[1] - d[0]


def poren(img, anzahl, dunkel, hell=None):
    h, w = img.shape[:2]
    for _ in range(anzahl):
        x, y = rng.integers(0, w), rng.integers(0, h)
        img[y, x, :3] = dunkel
        if rng.random() < 0.5:
            img[y, (x + 1) % w, :3] = dunkel * 1.15
        if hell is not None:
            img[(y - 1) % h, (x - 1) % w, :3] = np.minimum(1, img[(y - 1) % h, (x - 1) % w, :3] * hell)
    return img


# ------------------------------------------------------------------ Bloecke (16x16)

def vulkangestein():
    n = 0.65 * rauschen(16, 16, 1.6) + 0.35 * rng.random((16, 16))
    farbe = rgb((78, 72, 76), (30, 27, 31), quantisieren(n, 6))
    img = mit_alpha(farbe)
    return poren(img, 11, np.array([0.06, 0.055, 0.06]), hell=1.25)


def bimsstein():
    n = 0.6 * rauschen(16, 16, 1.4) + 0.4 * rng.random((16, 16))
    farbe = rgb((214, 206, 188), (160, 150, 132), quantisieren(n, 6))
    img = mit_alpha(farbe)
    return poren(img, 22, np.array([0.45, 0.42, 0.37]))


def vulkanasche():
    n = 0.5 * rauschen(16, 16, 1.0) + 0.5 * rng.random((16, 16))
    farbe = rgb((150, 148, 150), (96, 94, 98), quantisieren(n, 8))
    return mit_alpha(farbe)


_lava_punkte = [(rng.random() * 16, rng.random() * 16) for _ in range(7)]
_lava_kante = voronoi_kanten(16, 16, _lava_punkte)
_lava_kruste = 0.6 * rauschen(16, 16, 1.5) + 0.4 * rng.random((16, 16))


def lavagestein_kalt():
    farbe = rgb((70, 62, 60), (28, 25, 26), quantisieren(_lava_kruste, 6))
    riss = _lava_kante < 0.55
    farbe[riss] = np.array([62, 30, 22]) / 255 * (0.8 + 0.4 * rng.random((riss.sum(), 1)))
    return mit_alpha(farbe)


def lavagestein_gluehend(frames=8):
    """Animiert: Risse gluehen pulsierend."""
    phase = rauschen(16, 16, 2.0) * np.pi * 2
    bilder = []
    for f in range(frames):
        puls = 0.72 + 0.28 * np.sin(f / frames * np.pi * 2 + phase)
        farbe = rgb((58, 44, 40), (22, 18, 18), quantisieren(_lava_kruste, 6))
        glut = smoothstep(0.75, 0.05, _lava_kante) ** 1.8 * puls
        heiss = np.array([255, 236, 140]) / 255
        warm = np.array([245, 120, 24]) / 255
        rot = np.array([150, 32, 10]) / 255
        g = glut[..., None]
        lava = np.where(g > 0.6, warm + (heiss - warm) * ((g - 0.6) / 0.4),
                        rot + (warm - rot) * (g / 0.6))
        farbe = np.where(g > 0.18, lava, farbe)
        bilder.append(mit_alpha(farbe))
    return np.concatenate(bilder, axis=0)


# ------------------------------------------------------------------ Partikel

def wolke(groesse=64):
    """Weiche, bauschige Wolke (graustufig, wird im Spiel eingefaerbt)."""
    ys, xs = np.mgrid[0:groesse, 0:groesse] + 0.5
    c = groesse / 2
    radial = np.clip(1 - ((xs - c) ** 2 + (ys - c) ** 2) / (c * c), 0, 1)
    n = rauschen(groesse, groesse, 1.5)
    form = radial * 0.9 + (n - 0.5) * 0.7
    # sehr weicher Rand, damit grosse Partikel keine Treppenkanten zeigen
    alpha = smoothstep(0.0, 0.7, form) ** 1.6 * 0.95 * smoothstep(0.0, 0.35, radial)
    # Licht von oben links: bauschiger Look
    licht = np.roll(np.roll(n, 2, 0), 2, 1)
    hell = 0.62 + 0.38 * smoothstep(0.2, 0.9, 0.5 * licht + 0.5 * (1 - ys / groesse))
    return np.dstack([hell, hell, hell, alpha])


def glut():
    ys, xs = np.mgrid[0:8, 0:8] + 0.5
    d = np.sqrt((xs - 4) ** 2 + (ys - 4) ** 2)
    a = np.exp(-(d / 1.7) ** 2)
    hell = 0.85 + 0.15 * np.exp(-(d / 1.0) ** 2)
    return np.dstack([hell, hell, hell, np.clip(a * 1.3, 0, 1)])


def flocke():
    img = np.zeros((8, 8, 4))
    x, y = 3, 3
    for _ in range(rng.integers(3, 6)):
        img[y, x] = [1, 1, 1, 1]
        x = int(np.clip(x + rng.integers(-1, 2), 1, 6))
        y = int(np.clip(y + rng.integers(-1, 2), 1, 6))
    hell = 0.75 + 0.25 * rng.random((8, 8))
    img[..., :3] *= hell[..., None]
    return img


def gischt(groesse=16):
    """Spruehende Wassertropfen mit Nebelhauch."""
    img = np.zeros((groesse, groesse, 4))
    ys, xs = np.mgrid[0:groesse, 0:groesse] + 0.5
    c = groesse / 2
    nebel = np.clip(1 - np.sqrt((xs - c) ** 2 + (ys - c) ** 2) / c, 0, 1) ** 1.5 * 0.35
    img[..., 3] = nebel
    img[..., :3] = 1
    for _ in range(9):
        x, y = rng.integers(2, groesse - 2), rng.integers(2, groesse - 2)
        img[y, x] = [1, 1, 1, 1]
        if rng.random() < 0.5:
            img[y + 1, x] = [0.85, 0.9, 1, 0.8]
    return img


# ------------------------------------------------------------------ Entity

def tornado_textur(w=128, h=256):
    """Kachelbare, waagerecht verwirbelte Wolkentextur fuer den Trichter."""
    n1 = rauschen(w, h, 1.4, aniso=(0.25, 1.0))   # in Drehrichtung gestreckt
    n2 = rauschen(w, h, 1.1)
    n = 0.7 * n1 + 0.3 * n2
    alpha = 0.6 + 0.4 * smoothstep(0.25, 0.75, n)
    hell = 0.55 + 0.45 * smoothstep(0.1, 0.95, 0.6 * n2 + 0.4 * n1)
    return np.dstack([hell, hell, hell, alpha])


def wolkendecke(w=128, h=128):
    n = rauschen(w, h, 1.5)
    alpha = 0.55 + 0.45 * smoothstep(0.2, 0.8, n)
    hell = 0.5 + 0.5 * n
    return np.dstack([hell, hell, hell, alpha])


def icon():
    ys, xs = np.mgrid[0:128, 0:128] / 128.0
    himmel = rgb((92, 96, 108), (28, 30, 38), 1 - ys)
    img = mit_alpha(himmel)
    n = rauschen(128, 128, 1.4)
    # Trichter
    for y in range(10, 120):
        t = (y - 10) / 110
        breite = 34 * (1 - t) ** 1.6 + 4
        mitte = 64 + 6 * np.sin(t * 5)
        for x in range(128):
            d = abs(x - mitte) / breite
            if d < 1:
                g = 0.35 + 0.35 * n[y, x] + 0.2 * (1 - d)
                a = smoothstep(1.0, 0.7, d)
                img[y, x, :3] = img[y, x, :3] * (1 - a) + g * a
    # Lava-Boden
    boden = ys > 0.86
    glut_n = rauschen(128, 128, 1.2)
    img[boden, :3] = rgb((250, 140, 30), (60, 20, 10), glut_n)[boden]
    return img


# ------------------------------------------------------------------ Schreiben

def main():
    b = os.path.join(TEX, "block")
    speichern(os.path.join(b, "vulkangestein.png"), vulkangestein())
    speichern(os.path.join(b, "bimsstein.png"), bimsstein())
    speichern(os.path.join(b, "vulkanasche.png"), vulkanasche())
    speichern(os.path.join(b, "lavagestein.png"), lavagestein_kalt())
    speichern(os.path.join(b, "gluehendes_lavagestein.png"), lavagestein_gluehend())
    with open(os.path.join(b, "gluehendes_lavagestein.png.mcmeta"), "w") as f:
        json.dump({"animation": {"frametime": 5, "interpolate": True}}, f, indent=2)

    p = os.path.join(TEX, "particle")
    for i in range(4):
        speichern(os.path.join(p, f"wolke_{i}.png"), wolke(64))
    for i in range(3):
        speichern(os.path.join(p, f"flocke_{i}.png"), flocke())
        speichern(os.path.join(p, f"gischt_{i}.png"), gischt())
    speichern(os.path.join(p, "glut.png"), glut())

    e = os.path.join(TEX, "entity")
    speichern(os.path.join(e, "tornado.png"), tornado_textur())
    speichern(os.path.join(e, "wolkendecke.png"), wolkendecke())

    speichern(os.path.join(ASSETS, "icon.png"), icon())
    print("Texturen erzeugt.")


if __name__ == "__main__":
    main()
