"""Weitere Texturen fuer Version 3 (Wetter, neue Bloecke, neue Partikel). Alles prozedural.

Aufruf (im Projektordner):  python3 tools/texturen_v3.py
"""
import json
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import texturen as T  # noqa: E402

rng = np.random.default_rng(31337)
T.rng = rng
A = T.ASSETS
TEX = T.TEX


def kachel_rauschen(w, h, beta=1.4, aniso=(1.0, 1.0)):
    return T.rauschen(w, h, beta, aniso)


# ------------------------------------------------------------------ Bloecke

def meteoritengestein():
    n = 0.6 * kachel_rauschen(16, 16, 1.6) + 0.4 * rng.random((16, 16))
    farbe = T.rgb((70, 66, 64), (20, 18, 18), T.quantisieren(n, 7))
    img = T.mit_alpha(farbe)
    # metallisch glaenzende Einschluesse
    for _ in range(9):
        x, y = rng.integers(0, 16, 2)
        img[y, x, :3] = np.array([0.72, 0.70, 0.66]) * (0.8 + 0.3 * rng.random())
    # glasige Schmelzkruste
    for _ in range(6):
        x, y = rng.integers(0, 16, 2)
        img[y, x, :3] = np.array([0.10, 0.09, 0.12])
    return img


def meteoreisen():
    ys, xs = np.mgrid[0:16, 0:16]
    muster = (np.sin((xs * 0.9 + ys * 0.5)) + np.sin((xs * -0.4 + ys * 1.1) + 1.3)) * 0.5
    n = 0.5 + 0.25 * muster + 0.25 * rng.random((16, 16))
    farbe = T.rgb((214, 210, 200), (98, 96, 94), T.quantisieren(np.clip(n, 0, 1), 8))
    linien = np.abs(muster) < 0.12
    farbe[linien] = farbe[linien] * 0.65
    return T.mit_alpha(farbe)


def verkohlt_seite():
    ys, xs = np.mgrid[0:16, 0:16]
    n = 0.5 * kachel_rauschen(16, 16, 1.2, aniso=(1.0, 0.25)) + 0.5 * rng.random((16, 16))
    farbe = T.rgb((62, 58, 56), (12, 11, 11), T.quantisieren(n, 6))
    # Risse in der Holzkohle (Quadrate wie bei verkohltem Holz)
    for y in range(0, 16, 4):
        farbe[y, :, :] *= 0.45
    for x0 in (0, 5, 11):
        for y in range(16):
            if (y // 4) % 2 == 0:
                farbe[y, x0, :] *= 0.4
            else:
                farbe[y, (x0 + 3) % 16, :] *= 0.4
    # Aschefleckchen
    for _ in range(10):
        x, y = rng.integers(0, 16, 2)
        farbe[y, x, :] = np.array([0.55, 0.53, 0.5])
    return T.mit_alpha(farbe)


def verkohlt_oben():
    ys, xs = np.mgrid[0:16, 0:16] + 0.5
    d = np.sqrt((xs - 8) ** 2 + (ys - 8) ** 2)
    ringe = 0.5 + 0.5 * np.sin(d * 1.7)
    n = 0.6 * ringe + 0.4 * rng.random((16, 16))
    farbe = T.rgb((70, 64, 58), (15, 13, 12), T.quantisieren(n, 6))
    rand = d > 7.0
    farbe[rand] *= 0.5
    return T.mit_alpha(farbe)


def verbrannte_erde():
    n = 0.55 * kachel_rauschen(16, 16, 1.3) + 0.45 * rng.random((16, 16))
    farbe = T.rgb((74, 60, 48), (22, 18, 15), T.quantisieren(n, 7))
    for _ in range(12):
        x, y = rng.integers(0, 16, 2)
        farbe[y, x, :] = np.array([0.5, 0.49, 0.47]) * (0.8 + 0.3 * rng.random())
    return T.mit_alpha(farbe)


def flugsand():
    n = 0.4 * kachel_rauschen(16, 16, 1.0) + 0.6 * rng.random((16, 16))
    farbe = T.rgb((226, 198, 140), (176, 146, 96), T.quantisieren(n, 8))
    return T.mit_alpha(farbe)


def hageleis():
    n = 0.6 * kachel_rauschen(16, 16, 1.3) + 0.4 * rng.random((16, 16))
    farbe = T.rgb((240, 248, 255), (170, 200, 230), T.quantisieren(n, 7))
    for _ in range(7):
        x, y = rng.integers(0, 16, 2)
        farbe[y, x, :] = np.array([1.0, 1.0, 1.0])
    return T.mit_alpha(farbe)


# ------------------------------------------------------------------ Partikel

def blatt():
    img = np.zeros((8, 8, 4))
    ys, xs = np.mgrid[0:8, 0:8] + 0.5
    # Blattform: Ellipse, schraeg
    a = rng.random() * np.pi
    u = (xs - 4) * np.cos(a) + (ys - 4) * np.sin(a)
    v = -(xs - 4) * np.sin(a) + (ys - 4) * np.cos(a)
    form = (u / 3.4) ** 2 + (v / 1.8) ** 2 < 1
    hell = 0.65 + 0.35 * rng.random((8, 8))
    img[form] = np.dstack([hell * 0.85, hell, hell * 0.7, np.ones((8, 8))])[form]
    return img


def vogel(fluegel_oben):
    img = np.zeros((8, 16, 4))
    k = [0.12, 0.11, 0.12, 1]
    # Koerper
    img[4, 7:9] = k
    img[3, 7:9] = k
    if fluegel_oben:
        pts = [(3, 6), (2, 5), (1, 4), (1, 3), (3, 9), (2, 10), (1, 11), (1, 12)]
    else:
        pts = [(4, 6), (5, 5), (5, 4), (6, 3), (4, 9), (5, 10), (5, 11), (6, 12)]
    for y, x in pts:
        img[y, x] = k
    return img


def eissplitter():
    img = np.zeros((8, 8, 4))
    for _ in range(rng.integers(3, 6)):
        x, y = rng.integers(2, 6, 2)
        img[y, x] = [0.9, 0.96, 1.0, 1.0]
        img[min(7, y + 1), x] = [0.75, 0.85, 1.0, 0.9]
    return img


# ------------------------------------------------------------------ Wetter

def sturmwolken(w=256):
    n1 = kachel_rauschen(w, w, 1.7)
    n2 = kachel_rauschen(w, w, 1.2)
    n = 0.7 * n1 + 0.3 * n2
    alpha = 0.72 + 0.28 * T.smoothstep(0.2, 0.7, n)
    # Wolkenunterseite: dunkle Baeuche mit helleren Raendern
    hell = 0.35 + 0.65 * T.smoothstep(0.0, 1.0, 0.65 * n2 + 0.35 * (1 - n1))
    return np.dstack([hell, hell, hell, alpha])


def niederschlag(art, w=64, h=256):
    img = np.zeros((h, w, 4))
    if art == "regen":
        for _ in range(110):
            x = rng.integers(0, w)
            y = rng.integers(0, h)
            l = rng.integers(10, 26)
            a = 0.35 + 0.5 * rng.random()
            for i in range(l):
                yy = (y + i) % h
                img[yy, x] = [0.75, 0.82, 0.95, a * (0.4 + 0.6 * i / l)]
    elif art == "hagel":
        for _ in range(160):
            x, y = rng.integers(0, w), rng.integers(0, h)
            img[y, x] = [0.95, 0.98, 1, 1]
            img[(y + 1) % h, x] = [0.85, 0.92, 1, 0.9]
            if rng.random() < 0.4:
                img[y, (x + 1) % w] = [0.9, 0.95, 1, 0.9]
                img[(y + 1) % h, (x + 1) % w] = [0.8, 0.88, 1, 0.8]
    elif art == "schnee":
        for _ in range(260):
            x, y = rng.integers(0, w), rng.integers(0, h)
            img[y, x] = [1, 1, 1, 0.95]
            if rng.random() < 0.5:
                img[y, (x + 1) % w] = [0.95, 0.97, 1, 0.8]
                img[(y + 1) % h, x] = [0.95, 0.97, 1, 0.8]
    elif art == "sand":
        for _ in range(500):
            x, y = rng.integers(0, w), rng.integers(0, h)
            l = rng.integers(1, 5)
            c = np.array([0.85, 0.72, 0.5]) * (0.75 + 0.35 * rng.random())
            for i in range(l):
                img[y, (x + i) % w] = [c[0], c[1], c[2], 0.75]
        nebel = kachel_rauschen(w, h, 1.2)
        img[..., 3] = np.maximum(img[..., 3], 0.18 * nebel)
        m = img[..., 3] > 0
        img[..., 0][~m], img[..., 1][~m], img[..., 2][~m] = 0.8, 0.66, 0.45
    elif art == "asche":
        for _ in range(220):
            x, y = rng.integers(0, w), rng.integers(0, h)
            g = 0.25 + 0.15 * rng.random()
            img[y, x] = [g, g, g, 0.95]
            if rng.random() < 0.4:
                img[(y + 1) % h, x] = [g, g, g, 0.8]
    return img


def staubwand(w=256, h=256):
    n1 = kachel_rauschen(w, h, 1.6)
    n2 = kachel_rauschen(w, h, 1.1, aniso=(0.5, 1.0))
    n = 0.65 * n1 + 0.35 * n2
    alpha = 0.75 + 0.25 * T.smoothstep(0.2, 0.7, n)
    hell = 0.55 + 0.45 * T.smoothstep(0.1, 0.95, n1)
    return np.dstack([hell * 0.98, hell * 0.78, hell * 0.52, alpha])


def feuer(w=128, h=256):
    n1 = kachel_rauschen(w, h, 1.5, aniso=(1.0, 0.35))
    n2 = kachel_rauschen(w, h, 1.0)
    n = 0.7 * n1 + 0.3 * n2
    heiss = T.smoothstep(0.35, 0.95, n)
    r = 0.9 + 0.1 * heiss
    g = 0.25 + 0.65 * heiss
    b = 0.05 + 0.45 * heiss ** 3
    alpha = 0.35 + 0.65 * T.smoothstep(0.25, 0.7, n)
    return np.dstack([r, g, b, alpha])


def meteor_glut(n=64):
    """Leuchtender Feuerball um den Meteor: weisser Kern, gelb, orange, aussen durchsichtig."""
    y, x = np.mgrid[0:n, 0:n]
    r = np.sqrt((x - n / 2 + 0.5) ** 2 + (y - n / 2 + 0.5) ** 2) / (n / 2)
    kern = np.clip(1 - r / 0.35, 0, 1) ** 1.5
    hof = np.exp(-(r / 0.55) ** 2)
    rr = np.clip(0.9 * hof + kern, 0, 1)
    gg = np.clip(0.55 * hof + 0.9 * kern, 0, 1)
    bb = np.clip(0.18 * hof + 0.8 * kern ** 2, 0, 1)
    a = np.clip(hof * 1.1, 0, 1) * np.clip((1 - r) / 0.15, 0, 1)
    return np.dstack([rr, gg, bb, a])


def meteor_schweif(w=64, h=256):
    """Feuerschweif: quer ein weiches Profil, laengs vom Kopf (oben) zum Ende verblassend, mit Flammenzungen."""
    n = kachel_rauschen(w, h, 1.3, aniso=(1.0, 0.3))
    y, x = np.mgrid[0:h, 0:w]
    q = np.abs(x - w / 2 + 0.5) / (w / 2)
    t = y / (h - 1)
    breite = 0.35 + 0.65 * (1 - t) ** 0.5
    profil = np.exp(-(q / (0.55 * breite)) ** 2)
    hitze = np.clip(profil * (1 - t) ** 1.2 * (0.75 + 0.5 * n), 0, 1)
    rr = np.clip(0.55 + 0.6 * hitze, 0, 1)
    gg = np.clip(0.18 + 0.85 * hitze ** 1.3, 0, 1)
    bb = np.clip(0.05 + 0.7 * hitze ** 3, 0, 1)
    a = np.clip(profil * (1 - t) ** 0.8 * (0.6 + 0.6 * n), 0, 1)
    return np.dstack([rr, gg, bb, a])


def regenvorhang(w=64, h=256):
    """Ferner Regenschauer: grauer Schleier mit senkrechten Schlieren (kachelbar)."""
    n1 = kachel_rauschen(w, h, 1.2, aniso=(1.0, 0.12))
    n2 = kachel_rauschen(w, h, 1.6)
    schlieren = T.smoothstep(0.35, 0.9, n1)
    alpha = np.clip(0.38 + 0.5 * schlieren + 0.15 * (n2 - 0.5), 0, 1)
    hell = 0.82 + 0.18 * schlieren
    return np.dstack([hell, hell * 1.01, hell * 1.03, alpha])


def main():
    b = os.path.join(TEX, "block")
    T.speichern(os.path.join(b, "meteoritengestein.png"), meteoritengestein())
    T.speichern(os.path.join(b, "meteoreisen.png"), meteoreisen())
    T.speichern(os.path.join(b, "verkohlter_stamm.png"), verkohlt_seite())
    T.speichern(os.path.join(b, "verkohlter_stamm_oben.png"), verkohlt_oben())
    T.speichern(os.path.join(b, "verbrannte_erde.png"), verbrannte_erde())
    T.speichern(os.path.join(b, "flugsand.png"), flugsand())
    T.speichern(os.path.join(b, "hageleis.png"), hageleis())

    p = os.path.join(TEX, "particle")
    for i in range(4):
        T.speichern(os.path.join(p, f"blatt_{i}.png"), blatt())
    T.speichern(os.path.join(p, "vogel_0.png"), vogel(True))
    T.speichern(os.path.join(p, "vogel_1.png"), vogel(False))
    for i in range(2):
        T.speichern(os.path.join(p, f"eissplitter_{i}.png"), eissplitter())

    u = os.path.join(TEX, "umwelt")
    T.speichern(os.path.join(u, "sturmwolken.png"), sturmwolken())
    for art in ["regen", "hagel", "schnee", "sand", "asche"]:
        T.speichern(os.path.join(u, f"{art}.png"), niederschlag(art))
    T.speichern(os.path.join(u, "staubwand.png"), staubwand())
    T.speichern(os.path.join(TEX, "entity", "feuer.png"), feuer())
    T.speichern(os.path.join(TEX, "entity", "meteor_glut.png"), meteor_glut())
    T.speichern(os.path.join(TEX, "umwelt", "regenvorhang.png"), regenvorhang())
    T.speichern(os.path.join(TEX, "entity", "meteor_schweif.png"), meteor_schweif())
    print("Texturen v3 erzeugt.")


if __name__ == "__main__":
    main()
