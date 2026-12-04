"""Texturen fuer Version 4: Aliens, UFOs, Mutterschiff, Zombies, Hubschrauber, Schwarzes Loch, Tsunami,
Himmelseffekte, neue Bloecke, Nutella und Nutellabrot. Alles prozedural, nichts aus Minecraft.

Aufruf (im Projektordner):  python3 tools/texturen_v4.py
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import texturen as T  # noqa: E402

rng = np.random.default_rng(4004)
T.rng = rng
TEX = T.TEX
ENT = os.path.join(TEX, "entity")


def rauschen(w, h, beta=1.4, aniso=(1.0, 1.0)):
    return T.rauschen(w, h, beta, aniso)


def farbe(*c):
    return np.array(c, dtype=float) / 255.0


def flaechen(u, v, w, h, d):
    """Texturflaechen eines Minecraft-Quaders (x0, y0, x1, y1)."""
    return {
        "oben": (u + d, v, u + d + w, v + d),
        "unten": (u + d + w, v, u + d + 2 * w, v + d),
        "rechts": (u, v + d, u + d, v + d + h),
        "vorne": (u + d, v + d, u + d + w, v + d + h),
        "links": (u + d + w, v + d, u + 2 * d + w, v + d + h),
        "hinten": (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h),
    }


def material(img, rect, basis, streuung=0.12, rausch=None):
    x0, y0, x1, y1 = [int(round(q)) for q in rect]
    h, w = y1 - y0, x1 - x0
    if h <= 0 or w <= 0:
        return
    n = rng.random((h, w)) if rausch is None else rausch[:h, :w]
    f = basis[None, None, :] * (1 - streuung + 2 * streuung * n[..., None])
    img[y0:y1, x0:x1, :3] = np.clip(f, 0, 1)
    img[y0:y1, x0:x1, 3] = 1


def quader_fuellen(img, u, v, w, h, d, basis, streuung=0.12):
    for r in flaechen(u, v, w, h, d).values():
        material(img, r, basis, streuung)


def px(img, x, y, c, a=1.0):
    img[y, x, :3] = c
    img[y, x, 3] = a


# ------------------------------------------------------------------ einfache Hilfstexturen

def weiss():
    return np.ones((16, 16, 4))


def glanz(n=64):
    y, x = np.mgrid[0:n, 0:n]
    r = np.sqrt((x - n / 2 + 0.5) ** 2 + (y - n / 2 + 0.5) ** 2) / (n / 2)
    f = np.exp(-(r / 0.42) ** 2) * np.clip((1 - r) / 0.12, 0, 1)
    f = np.clip(f + 0.35 * np.clip(1 - r / 0.12, 0, 1), 0, 1)
    return np.dstack([f, f, f, f])


def strahl(w=16, h=64):
    y, x = np.mgrid[0:h, 0:w]
    q = np.abs(x - w / 2 + 0.5) / (w / 2)
    f = np.exp(-(q / 0.45) ** 2) * (0.9 + 0.1 * rng.random((h, w)))
    return np.dstack([f, f, f, f])


def traktorstrahl(n=64):
    streifen = rauschen(n, n, 1.6, aniso=(1.0, 0.08))
    f = np.clip(0.45 + 0.9 * (streifen - 0.5) + 0.15 * rng.random((n, n)), 0.15, 1)
    return np.dstack([f, f, f, np.ones((n, n))])


def akkretion(w=256, h=64):
    """Akkretionsscheibe: u rundherum (Schlieren), v von innen (gleissend) nach aussen (dunkelrot)."""
    n = rauschen(w, h, 1.5, aniso=(0.12, 1.0))
    fein = rauschen(w, h, 1.1, aniso=(0.25, 1.0))
    y, x = np.mgrid[0:h, 0:w]
    v = y / (h - 1)
    hitze = np.clip((1 - v) ** 1.6 * (0.6 + 0.8 * n) + 0.25 * fein * (1 - v), 0, 1.2)
    rr = np.clip(0.5 + 0.7 * hitze, 0, 1)
    gg = np.clip(0.12 + 0.85 * hitze ** 1.3, 0, 1)
    bb = np.clip(0.05 + 0.75 * hitze ** 2.5, 0, 1)
    a = np.clip(np.clip(v / 0.04, 0, 1) * (1 - v) ** 0.7 * (0.55 + 0.7 * n), 0, 1)
    return np.dstack([rr, gg, bb, a])


# ------------------------------------------------------------------ UFO und Mutterschiff

def ufo(w=64, h=32):
    img = np.zeros((h, w, 4))
    y, x = np.mgrid[0:h, 0:w]
    n = rauschen(w, h, 1.6)
    basis = 0.62 + 0.22 * n
    band = (y // 4)
    ton = np.choose(np.clip(band, 0, 7), [0.45, 0.55, 0.62, 0.7, 0.9, 0.78, 0.72, 0.6])
    f = basis * ton
    img[..., 0] = f * 0.95
    img[..., 1] = f * 0.98
    img[..., 2] = f * 1.05
    # Plattenfugen rundherum und zwischen den Ringen
    img[(x % 8) == 0, :3] *= 0.55
    img[(y % 4) == 0, :3] *= 0.6
    # Nieten
    nieten = ((x % 8) == 4) & ((y % 4) == 2)
    img[nieten, :3] = np.clip(img[nieten, :3] * 1.4, 0, 1)
    # Fensterreihe oben (leuchtend cyan)
    fenster = (y >= 25) & (y <= 26) & ((x % 8) >= 2) & ((x % 8) <= 5)
    img[fenster, :3] = [0.45, 0.95, 0.9]
    # gruene Antriebsplatten unten
    platten = (y >= 5) & (y <= 6) & ((x % 16) >= 3) & ((x % 16) <= 12)
    img[platten, :3] = [0.25, 0.75, 0.45]
    img[..., 3] = 1
    return np.clip(img, 0, 1)


def ufo_kuppel(n=32):
    y, x = np.mgrid[0:n, 0:n]
    glanz_ = np.clip(1 - np.abs((x - y * 0.6) % 16 - 4) / 2.5, 0, 1) * (y > 8)
    f = 0.55 + 0.45 * glanz_
    a = 0.45 + 0.5 * glanz_
    return np.dstack([f * 0.7, f, f * 0.85, a])


def mutterschiff(w=128, h=64):
    img = np.zeros((h, w, 4))
    y, x = np.mgrid[0:h, 0:w]
    n = rauschen(w, h, 1.4)
    f = 0.32 + 0.18 * n
    # Panzerplatten unterschiedlicher Helligkeit
    for _ in range(260):
        pw, ph = rng.integers(3, 14), rng.integers(2, 6)
        px0, py0 = rng.integers(0, w), rng.integers(0, h)
        xs = (np.arange(px0, px0 + pw)) % w
        ys = np.clip(np.arange(py0, py0 + ph), 0, h - 1)
        f[np.ix_(ys, xs)] *= 0.75 + 0.5 * rng.random()
    img[..., 0] = f * 0.92
    img[..., 1] = f * 0.95
    img[..., 2] = f * 1.05
    # Graeben und Fugen
    img[(x % 16) == 0, :3] *= 0.4
    seg = h / 14.0
    for i in range(1, 14):
        img[int(i * seg), :, :3] *= 0.45
    # Fensterreihen an den oberen Stufen (warmes Licht)
    for zeile in (int(8.3 * seg), int(9.4 * seg), int(10.5 * seg), int(11.6 * seg)):
        an = rng.random(w) < 0.55
        for xx in range(w):
            if an[xx] and (xx % 3) != 0:
                img[zeile, xx, :3] = [1.0, 0.86, 0.55] if rng.random() < 0.8 else [0.5, 1.0, 0.8]
    # Lichtpunkte an der Unterseite
    for _ in range(90):
        xx, yy = rng.integers(0, w), rng.integers(0, int(5 * seg))
        img[yy, xx, :3] = [0.4, 1.0, 0.7]
    img[..., 3] = 1
    return np.clip(img, 0, 1)


# ------------------------------------------------------------------ Alien

HAUT_ALIEN = farbe(150, 168, 146)


def alien():
    img = np.zeros((64, 64, 4))
    # Kopf und Schaedelwoelbung: blasse, gruenlich-graue Haut mit Flecken
    for u, v, w, h, d in ((0, 0, 9, 10, 9), (36, 0, 7, 4, 7)):
        for name, r in flaechen(u, v, w, h, d).items():
            material(img, r, HAUT_ALIEN * (1.05 if name == "oben" else 1.0), 0.1)
    # Adern / Flecken
    for _ in range(40):
        x, y = rng.integers(0, 64), rng.integers(0, 19)
        if img[y, x, 3] > 0:
            img[y, x, :3] *= 0.85
    # Gesicht (vorne: x 9..17, y 9..18): riesige schwarze Mandelaugen
    schwarz = farbe(8, 10, 12)
    for (x, y) in [(10, 12), (11, 12), (10, 13), (11, 13), (12, 13), (11, 14), (12, 14), (12, 15),
                   (16, 12), (15, 12), (16, 13), (15, 13), (14, 13), (15, 14), (14, 14), (14, 15)]:
        px(img, x, y, schwarz)
    px(img, 10, 12, farbe(70, 90, 95))
    px(img, 16, 12, farbe(70, 90, 95))
    # Nasenschlitze und Mund
    px(img, 13, 15, HAUT_ALIEN * 0.7)
    px(img, 13, 17, farbe(60, 60, 64))
    px(img, 12, 17, HAUT_ALIEN * 0.75)
    px(img, 14, 17, HAUT_ALIEN * 0.75)
    # Wangen leicht dunkler
    for x in (10, 16):
        for y in (15, 16):
            img[y, x, :3] *= 0.88
    # Hals
    quader_fuellen(img, 40, 20, 2, 2, 2, HAUT_ALIEN * 0.9, 0.08)
    # Anzug: silbrig mit gruenem Emblem und Naehten
    anzug = farbe(120, 128, 138)
    for name, r in flaechen(0, 20, 6, 12, 3).items():
        material(img, r, anzug, 0.08)
    x0, y0 = 3, 23  # Vorderseite Rumpf 6x12
    for (x, y) in [(5, 25), (6, 25), (4, 26), (7, 26), (5, 27), (6, 27), (5, 26), (6, 26)]:
        px(img, x, y, farbe(60, 230, 120))
    for x in range(x0, x0 + 6):
        img[y0 + 8, x, :3] = farbe(70, 74, 82)  # Guertel
    # duenne Arme (Haut) und Beine (Anzug), dunkle Haende/Fuesse
    for name, r in flaechen(18, 20, 2, 15, 2).items():
        material(img, r, HAUT_ALIEN * 0.95, 0.08)
    for xx in range(18, 26):
        for yy in (35, 36):
            img[yy, xx, :3] = HAUT_ALIEN * 0.7
    for name, r in flaechen(26, 20, 2, 12, 2).items():
        material(img, r, anzug * 0.9, 0.08)
    for xx in range(26, 34):
        img[33, xx, :3] = farbe(40, 42, 48)
    return np.clip(img, 0, 1)


def alien_augen():
    img = np.zeros((64, 64, 4))
    img[..., 3] = 1
    for (x, y), f in [((11, 13), 0.9), ((12, 14), 0.7), ((15, 13), 0.9), ((14, 14), 0.7),
                      ((10, 13), 0.4), ((16, 13), 0.4)]:
        img[y, x, :3] = np.array([0.2, 1.0, 0.55]) * f
    for (x, y) in [(5, 25), (6, 25), (4, 26), (7, 26), (5, 27), (6, 27), (5, 26), (6, 26)]:
        img[y, x, :3] = [0.15, 0.7, 0.35]
    return img


# ------------------------------------------------------------------ Zombies (Menschenlayout 64x64)

ZHAUT = farbe(112, 128, 92)


def zombie_basis(hemd, hose, kopf_hut=None):
    img = np.zeros((64, 64, 4))
    for name, r in flaechen(0, 0, 8, 8, 8).items():
        material(img, r, ZHAUT * (0.92 if name == "oben" else 1.0), 0.14)
    # Gesicht: tiefliegende, rot gluehende Augen, aufgerissener Mund
    for x in (9, 10, 13, 14):
        img[11, x, :3] = ZHAUT * 0.55
    for x, c in ((9, farbe(40, 20, 20)), (10, farbe(220, 40, 30)), (13, farbe(220, 40, 30)), (14, farbe(40, 20, 20))):
        img[12, x, :3] = c
    img[13, 11, :3] = ZHAUT * 0.6
    img[13, 12, :3] = ZHAUT * 0.6
    for x in range(10, 14):
        img[14, x, :3] = farbe(50, 25, 25)
    img[15, 10, :3] = farbe(200, 190, 160)
    img[15, 12, :3] = farbe(200, 190, 160)
    img[15, 11, :3] = farbe(50, 25, 25)
    img[15, 13, :3] = farbe(50, 25, 25)
    # Wunden / Faulstellen
    for _ in range(10):
        x, y = rng.integers(0, 32), rng.integers(8, 16)
        img[y, x, :3] = farbe(90, 60, 50) if rng.random() < 0.5 else ZHAUT * 0.7
    # Rumpf, Arme (Aermel oben, Haut unten), Beine
    for name, r in flaechen(16, 16, 8, 12, 4).items():
        material(img, r, hemd, 0.12)
    for name, r in flaechen(40, 16, 4, 12, 4).items():
        material(img, r, hemd, 0.12)
    for xx in range(40, 56):
        for yy in range(25, 32):
            img[yy, xx, :3] = ZHAUT * (0.9 + 0.2 * rng.random())
    for name, r in flaechen(0, 16, 4, 12, 4).items():
        material(img, r, hose, 0.12)
    for xx in range(0, 16):
        for yy in (30, 31):
            img[yy, xx, :3] = farbe(45, 38, 32)
    # Risse in der Kleidung
    for _ in range(14):
        x, y = rng.integers(16, 56), rng.integers(20, 32)
        if img[y, x, 3] > 0:
            img[y, x, :3] = ZHAUT * 0.8
    if kopf_hut is not None:
        kopf_hut(img)
    return np.clip(img, 0, 1)


def hut(img, oben, rand, extra=None):
    """Kopfschicht (uv 32,0): obere Haelfte des Kopfes als Helm."""
    f = flaechen(32, 0, 8, 8, 8)
    material(img, f["oben"], oben, 0.08)
    for name in ("vorne", "rechts", "links", "hinten"):
        x0, y0, x1, y1 = f[name]
        material(img, (x0, y0, x1, y0 + 3), oben, 0.08)
        img[y0 + 3, x0:x1, :3] = rand
        img[y0 + 3, x0:x1, 3] = 1
    if extra:
        extra(img, f)


def zombie_graeber():
    def helm(img):
        def lampe(img, f):
            x0, y0, _, _ = f["vorne"]
            for x in (x0 + 3, x0 + 4):
                for y in (y0 + 1, y0 + 2):
                    img[y, x, :3] = [1.0, 0.97, 0.75]
        hut(img, farbe(222, 180, 40), farbe(160, 120, 20), lampe)
    img = zombie_basis(farbe(92, 70, 48), farbe(70, 60, 50), helm)
    # Hosentraeger
    for y in range(20, 32):
        img[y, 21, :3] = farbe(60, 45, 30)
        img[y, 26, :3] = farbe(60, 45, 30)
    return img


def zombie_baumeister():
    img = zombie_basis(farbe(235, 120, 20), farbe(50, 70, 120),
                       lambda i: hut(i, farbe(235, 235, 230), farbe(170, 170, 165)))
    # reflektierende Streifen auf der Warnweste
    for x in range(16, 40):
        for y in (24, 27):
            img[y, x, :3] = farbe(225, 225, 210)
    return img


def zombie_sprengmeister():
    def brille(img, f):
        x0, y0, x1, _ = f["vorne"]
        for x in range(x0, x1):
            img[y0 + 4, x, :3] = farbe(40, 40, 40)
            img[y0 + 4, x, 3] = 1
        for x in (x0 + 1, x0 + 2, x0 + 5, x0 + 6):
            img[y0 + 4, x, :3] = farbe(230, 120, 40)
    img = zombie_basis(farbe(40, 40, 44), farbe(35, 35, 38), lambda i: hut(i, farbe(45, 45, 48), farbe(30, 30, 30), brille))
    # Patronengurt mit Dynamitstangen quer ueber der Brust
    for i in range(8):
        x, y = 20 + i, 20 + i
        if y < 32:
            img[y, x, :3] = farbe(90, 60, 30)
            if i % 2 == 0:
                img[y - 1, x, :3] = farbe(200, 30, 25)
    # rote Warnstreifen an den Armen
    for x in range(40, 56):
        img[22, x, :3] = farbe(200, 30, 25)
    return img


def zombie_springer():
    img = zombie_basis(farbe(190, 30, 35), farbe(30, 30, 35),
                       lambda i: None)
    # Stirnband
    for x in range(0, 32):
        img[9, x, :3] = farbe(240, 240, 240)
    # Rueckennummer 7
    x0, y0 = 32, 20
    for (x, y) in [(34, 22), (35, 22), (36, 22), (37, 22), (37, 23), (36, 24), (36, 25), (35, 26), (35, 27)]:
        img[y, x, :3] = farbe(240, 240, 240)
    # kurze Hose -> Haut an den Unterschenkeln
    for xx in range(0, 16):
        for yy in range(25, 30):
            img[yy, xx, :3] = ZHAUT * (0.9 + 0.2 * rng.random())
    return img


# ------------------------------------------------------------------ Hubschrauber (128x64)

def zombie_hubschrauber():
    img = np.zeros((64, 128, 4))
    oliv = farbe(84, 92, 58)
    n = rauschen(128, 64, 1.5)
    # alles zuerst oliv mit Rost und Schmutz
    for u, v, w, h, d in ((0, 0, 12, 12, 22), (0, 34, 4, 4, 26), (100, 0, 1, 9, 5)):
        for name, r in flaechen(u, v, w, h, d).items():
            material(img, r, oliv * (0.85 if name == "unten" else 1.0), 0.1)
    rost = (n > 0.72) & (img[..., 3] > 0)
    img[rost, :3] = img[rost, :3] * 0.6 + farbe(120, 60, 30) * 0.4
    # Kanzel: dunkles Glas mit Spiegelung
    for name, r in flaechen(68, 0, 10, 10, 6).items():
        material(img, r, farbe(40, 60, 75), 0.08)
    for k in range(6):
        img[6 + k, 74 + k, :3] = farbe(140, 170, 185)
        img[6 + k, 76 + k, :3] = farbe(100, 130, 150)
    # Mast, Kufen, Streben, Rotorblatt-Feld
    quader_fuellen(img, 112, 0, 3, 3, 3, farbe(70, 70, 72), 0.1)
    quader_fuellen(img, 60, 34, 1, 1, 26, farbe(45, 45, 48), 0.1)
    quader_fuellen(img, 112, 8, 1, 4, 1, farbe(50, 50, 52), 0.1)
    material(img, (116, 8, 128, 14), farbe(38, 38, 40), 0.08)
    # Seiten des Rumpfs: Biohazard-Zeichen und offene Tuer mit Fenster
    for x0 in (0, 34):
        cx, cy = x0 + 11, 28
        for a in range(3):
            w = a * 2 * np.pi / 3 - np.pi / 2
            for rr in (1.5, 2.2, 2.9):
                x, y = int(round(cx + np.cos(w) * rr)), int(round(cy + np.sin(w) * rr))
                img[y, x, :3] = farbe(120, 230, 60)
        img[cy, cx, :3] = farbe(120, 230, 60)
        for x in range(x0 + 3, x0 + 7):
            for y in range(24, 28):
                img[y, x, :3] = farbe(35, 50, 60)
        # Blutspritzer
        for _ in range(6):
            x, y = rng.integers(x0, x0 + 22), rng.integers(22, 34)
            img[y, x, :3] = farbe(110, 20, 20)
    # Warnstreifen an der Finne
    for y in range(5, 14):
        for x in range(100, 112):
            if ((x + y) // 2) % 2 == 0:
                img[y, x, :3] = farbe(200, 170, 30)
    # Kennung am Heck
    for x in range(4, 22):
        img[61, x, :3] = farbe(200, 200, 190)
    img[..., 3] = np.where(img[..., 3] > 0, 1, 0)
    return np.clip(img, 0, 1)


# ------------------------------------------------------------------ Tsunami

def tsunami_wasser(w=256, h=256):
    lang = rauschen(w, h, 1.6, aniso=(1.0, 0.25))
    fein = rauschen(w, h, 1.0)
    f = np.clip(0.78 + 0.28 * (lang - 0.5) + 0.12 * (fein - 0.5), 0.55, 1)
    return np.dstack([f, f, f, np.ones((h, w))])


def tsunami_schaum(n=256):
    """Gischt und Schaumstreifen: grosse Flecken, dazu Schlieren, die die Wellenfront hinunterlaufen (v)."""
    grob = rauschen(n, n, 1.8)
    streifen = rauschen(n, n, 1.4, aniso=(1.0, 0.18))
    fein = rauschen(n, n, 0.8)
    a = np.clip((grob - 0.42) * 2.4 + (streifen - 0.5) * 1.6 + 0.35 * (fein - 0.5), 0, 1)
    a = a ** 1.2
    f = 0.9 + 0.1 * fein
    return np.dstack([f, f, f, a])


# ------------------------------------------------------------------ Himmel

def polarlicht(w=64, h=128):
    strahlen = rauschen(w, h, 1.5, aniso=(1.0, 0.06))
    y, x = np.mgrid[0:h, 0:w]
    t = 1 - y / (h - 1)  # 0 unten, 1 oben
    kante = np.exp(-(t / 0.08)) * 0.6
    profil = np.clip(t / 0.03, 0, 1) * (1 - t) ** 1.3 + kante
    i = np.clip(profil * (0.35 + 1.1 * strahlen ** 1.5), 0, 1)
    rr = np.clip(0.25 + 0.6 * t ** 1.5, 0, 1)
    gg = np.clip(1.0 - 0.75 * t ** 1.2, 0, 1)
    bb = np.clip(0.5 + 0.45 * t, 0, 1)
    return np.dstack([rr, gg, bb, i])


def blutmond(n=64):
    y, x = np.mgrid[0:n, 0:n]
    r = np.sqrt((x - n / 2 + 0.5) ** 2 + (y - n / 2 + 0.5) ** 2) / (n / 2)
    maria = rauschen(n, n, 1.8)
    f = 0.65 + 0.35 * maria
    rand = np.clip((1 - r) / 0.06, 0, 1)
    rand_dunkel = 0.75 + 0.25 * np.sqrt(np.clip(1 - r * r, 0, 1))
    return np.dstack([np.clip(0.85 * f * rand_dunkel, 0, 1), 0.22 * f * rand_dunkel, 0.12 * f * rand_dunkel, rand])


def sonnenscheibe(n=128):
    y, x = np.mgrid[0:n, 0:n]
    r = np.sqrt((x - n / 2 + 0.5) ** 2 + (y - n / 2 + 0.5) ** 2) / (n / 2)
    f = np.clip((0.82 - r) / 0.18, 0, 1) ** 0.8
    return np.dstack([f, f, f, f])


def supernova(n=128):
    y, x = np.mgrid[0:n, 0:n]
    dx, dy = x - n / 2 + 0.5, y - n / 2 + 0.5
    r = np.sqrt(dx ** 2 + dy ** 2) / (n / 2)
    w = np.arctan2(dy, dx)
    fasern = rauschen(n, n, 1.2)
    schale = np.exp(-((r - 0.6) / 0.16) ** 2) * (0.5 + 0.9 * fasern)
    innen = np.exp(-(r / 0.35) ** 2) * 0.35 * (0.6 + 0.6 * fasern)
    strahlen = (0.5 + 0.5 * np.sin(w * 9 + fasern * 4)) * np.exp(-((r - 0.75) / 0.2) ** 2) * 0.4
    rr = np.clip(schale * 1.1 + strahlen + innen * 0.6, 0, 1)
    gg = np.clip(schale * 0.45 + innen * 0.5 + strahlen * 0.4, 0, 1)
    bb = np.clip(schale * 0.3 + innen * 1.1, 0, 1)
    a = np.clip((schale + innen + strahlen) * np.clip((1 - r) / 0.15, 0, 1), 0, 1)
    return np.dstack([rr, gg, bb, a])


# ------------------------------------------------------------------ Bloecke

def alienlegierung():
    n = rauschen(16, 16, 1.4)
    f = T.rgb((72, 86, 92), (36, 42, 48), T.quantisieren(n, 6))
    img = T.mit_alpha(f)
    # Leiterbahnen
    for (x0, y0, x1, y1) in [(2, 3, 9, 3), (9, 3, 9, 8), (9, 8, 14, 8), (4, 11, 4, 14), (4, 11, 11, 11), (13, 0, 13, 5)]:
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                img[y, x, :3] = [0.3, 0.95, 0.55]
    for (x, y) in [(2, 3), (14, 8), (11, 11), (13, 5)]:
        img[y, x, :3] = [0.8, 1.0, 0.85]
    img[0, :, :3] *= 0.6
    img[:, 0, :3] *= 0.6
    return img


def faulgeroell():
    punkte = rng.random((9, 2)) * 16
    kanten = T.voronoi_kanten(16, 16, punkte)
    n = rng.random((16, 16))
    f = T.rgb((108, 112, 78), (54, 58, 40), T.quantisieren(0.5 * n + 0.5 * np.clip(kanten / 4, 0, 1), 6))
    f[kanten < 0.9] *= 0.45
    img = T.mit_alpha(f)
    for _ in range(8):
        x, y = rng.integers(0, 16, 2)
        img[y, x, :3] = [0.45, 0.28, 0.22]
    return img


def glatteis():
    n = rauschen(16, 16, 1.2)
    f = np.dstack([0.78 + 0.1 * n, 0.88 + 0.08 * n, 0.98 + 0.02 * n])
    a = 0.42 + 0.15 * n
    img = np.dstack([f, a])
    x, y = 2, 5
    for _ in range(14):
        img[y % 16, x % 16] = [0.97, 0.99, 1.0, 0.85]
        x += rng.integers(0, 2)
        y += rng.integers(-1, 2)
    return img


def eiszapfen():
    img = np.zeros((16, 16, 4))
    for cx, laenge, breite in ((4, 13, 2.2), (9, 16, 3.0), (13, 9, 1.8)):
        for y in range(laenge):
            b = breite * (1 - y / laenge)
            for x in range(16):
                d = abs(x + 0.5 - cx)
                if d < b + 0.2:
                    hell = 0.8 + 0.2 * (x < cx)
                    img[y, x] = [0.72 * hell, 0.86 * hell, 1.0 * hell, 0.75]
        img[0, max(0, int(cx - breite)):int(cx + breite) + 1] = [0.9, 0.96, 1.0, 0.9]
    return img


def verdorrtes_gras_oben():
    n = 0.5 * rng.random((16, 16)) + 0.5 * rauschen(16, 16, 1.2)
    f = T.rgb((196, 168, 96), (128, 98, 52), T.quantisieren(n, 6))
    return T.mit_alpha(f)


def verdorrte_erde():
    n = 0.5 * rng.random((16, 16)) + 0.5 * rauschen(16, 16, 1.4)
    f = T.rgb((142, 104, 70), (88, 60, 40), T.quantisieren(n, 6))
    for _ in range(3):
        x, y = rng.integers(0, 16, 2)
        for _ in range(6):
            f[y % 16, x % 16] *= 0.6
            x += rng.integers(-1, 2)
            y += 1
    return T.mit_alpha(f)


def verdorrtes_gras_seite():
    img = verdorrte_erde()
    oben = verdorrtes_gras_oben()
    for x in range(16):
        tiefe = 3 + rng.integers(0, 3)
        img[:tiefe, x] = oben[:tiefe, x]
    return img


def verdorrtes_laub():
    n = rng.random((16, 16))
    f = T.rgb((178, 118, 52), (96, 62, 30), T.quantisieren(0.5 * n + 0.5 * rauschen(16, 16, 1.0), 6))
    a = (rng.random((16, 16)) > 0.22).astype(float)
    return np.dstack([f, a])


# ------------------------------------------------------------------ Items und Effekt

def nutella():
    img = np.zeros((16, 16, 4))
    braun = farbe(74, 40, 20)
    for y in range(5, 15):
        for x in range(3, 13):
            if (y == 14 and x in (3, 12)):
                continue
            img[y, x] = [*braun * (0.85 + 0.25 * (x < 6)), 1]
    # Glaskanten und Glanz
    for y in range(5, 15):
        img[y, 3, :3] = farbe(110, 70, 40)
        img[y, 12, :3] = farbe(50, 26, 14)
        if 6 <= y <= 12:
            img[y, 4, :3] = farbe(140, 96, 64)
    for x in range(4, 12):
        img[14, x, :3] = farbe(44, 22, 10)
    # Deckel (weiss mit Riffeln)
    for y in range(2, 5):
        for x in range(3, 13):
            g = 0.95 if y == 2 else 0.85 if y == 3 else 0.72
            if x % 2 == 0 and y == 3:
                g *= 0.92
            img[y, x] = [g, g, g * 0.98, 1]
    img[2, 3, 3] = 0
    img[2, 12, 3] = 0
    # Etikett (creme) mit Haselnuss
    for y in range(8, 12):
        for x in range(4, 12):
            img[y, x, :3] = farbe(242, 230, 200)
    for x in range(4, 12):
        img[8, x, :3] = farbe(190, 50, 40)
    nuss = farbe(150, 92, 44)
    kappe = farbe(98, 64, 32)
    for (x, y) in [(7, 10), (8, 10), (7, 11), (8, 11)]:
        img[y, x, :3] = nuss
    for (x, y) in [(6, 9), (7, 9), (8, 9), (9, 9)]:
        img[y, x, :3] = kappe
    img[10, 7, :3] = farbe(200, 140, 80)
    img[11, 5, :3] = farbe(120, 80, 40)
    img[11, 10, :3] = farbe(120, 80, 40)
    return img


def nutellabrot():
    img = np.zeros((16, 16, 4))
    kruste = farbe(176, 112, 52)
    krume = farbe(236, 206, 150)
    creme = farbe(86, 46, 22)
    # Brotscheibe mit rundem Kopf
    form = [(4, 11), (3, 12), (2, 13), (2, 13), (2, 13)] + [(2, 13)] * 9 + [(2, 13)]
    for y in range(1, 16):
        x0, x1 = form[y - 1]
        for x in range(x0, x1 + 1):
            img[y, x] = [*krume, 1]
        img[y, x0, :3] = kruste
        img[y, x1, :3] = kruste * 0.85
    for x in range(4, 12):
        img[1, x, :3] = kruste
    for x in range(2, 14):
        img[15, x, :3] = kruste * 0.8
    # Schoko-Haselnuss-Aufstrich
    for y in range(3, 14):
        x0, x1 = form[y - 1]
        for x in range(x0 + 1, x1):
            if (y == 3 and x in (x0 + 1, x1 - 1)) or (y == 13 and (x + y) % 3 == 0):
                continue
            img[y, x, :3] = creme * (0.9 + 0.2 * rng.random())
    # Glanz und Tropfen
    for (x, y) in [(5, 5), (6, 5), (5, 6), (9, 9), (10, 9)]:
        img[y, x, :3] = farbe(150, 96, 60)
    img[14, 6, :3] = creme
    img[14, 6, 3] = 1
    img[15, 6, :3] = creme * 0.9
    return img


def vorahnung():
    img = np.zeros((18, 18, 4))
    cx, cy, r = 9, 8, 6.5
    for y in range(18):
        for x in range(18):
            d = np.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d < r:
                w = np.arctan2(y + 0.5 - cy, x + 0.5 - cx)
                wirbel = 0.5 + 0.5 * np.sin(w * 2 + d * 0.9)
                t = d / r
                c = farbe(120, 70, 190) * (1 - t * 0.5) + farbe(230, 170, 70) * wirbel * (1 - t) * 0.6
                img[y, x] = [*np.clip(c, 0, 1), 1]
                if d > r - 1:
                    img[y, x, :3] *= 0.6
    img[4, 6, :3] = [1, 1, 1]
    img[5, 6, :3] = [0.9, 0.85, 1]
    img[4, 7, :3] = [0.9, 0.85, 1]
    for y, (x0, x1) in zip(range(14, 18), [(6, 12), (5, 13), (5, 13), (4, 14)]):
        for x in range(x0, x1):
            img[y, x] = [*farbe(200, 150, 50) * (0.8 + 0.2 * (y == 14)), 1]
    return img


# ------------------------------------------------------------------ Partikel

def heuschrecke(fluegel):
    img = np.zeros((8, 8, 4))
    koerper = farbe(110, 92, 40)
    for (x, y) in [(2, 5), (3, 4), (4, 3), (5, 2), (3, 5), (4, 4)]:
        img[y, x] = [*koerper, 1]
    img[2, 6] = [*farbe(60, 50, 20), 1]
    if fluegel:
        for (x, y) in [(2, 2), (3, 2), (3, 3), (5, 5), (5, 4), (6, 5)]:
            img[y, x] = [0.75, 0.72, 0.6, 0.6]
    else:
        for (x, y) in [(1, 4), (2, 3), (6, 4), (5, 3)]:
            img[y, x] = [0.75, 0.72, 0.6, 0.5]
    img[6, 1] = [*farbe(80, 66, 30), 1]
    return img


def funke():
    img = np.zeros((8, 8, 4))
    for i in range(8):
        a = max(0, 1 - abs(i - 3.5) / 3.5)
        img[3, i] = img[4, i] = [1, 1, 1, a]
        img[i, 3] = img[i, 4] = [1, 1, 1, a]
    img[3:5, 3:5] = [1, 1, 1, 1]
    return img


def punkt():
    y, x = np.mgrid[0:8, 0:8] + 0.5
    d = np.sqrt((x - 4) ** 2 + (y - 4) ** 2)
    a = np.clip(1.2 - d / 3.2, 0, 1) ** 1.5
    return np.dstack([np.ones((8, 8)), np.ones((8, 8)), np.ones((8, 8)), a])


def main():
    b = os.path.join(TEX, "block")
    for name, f in [("alienlegierung", alienlegierung), ("faulgeroell", faulgeroell), ("glatteis", glatteis),
                    ("eiszapfen", eiszapfen), ("verdorrtes_gras_oben", verdorrtes_gras_oben),
                    ("verdorrtes_gras_seite", verdorrtes_gras_seite), ("verdorrte_erde", verdorrte_erde),
                    ("verdorrtes_laub", verdorrtes_laub)]:
        T.speichern(os.path.join(b, name + ".png"), f())
    for name, f in [("weiss", weiss), ("glanz", glanz), ("strahl", strahl), ("traktorstrahl", traktorstrahl),
                    ("akkretion", akkretion), ("ufo", ufo), ("ufo_kuppel", ufo_kuppel), ("mutterschiff", mutterschiff),
                    ("alien", alien), ("alien_augen", alien_augen), ("zombie_graeber", zombie_graeber),
                    ("zombie_baumeister", zombie_baumeister), ("zombie_sprengmeister", zombie_sprengmeister),
                    ("zombie_springer", zombie_springer), ("zombie_hubschrauber", zombie_hubschrauber),
                    ("tsunami_wasser", tsunami_wasser), ("tsunami_schaum", tsunami_schaum)]:
        T.speichern(os.path.join(ENT, name + ".png"), f())
    u = os.path.join(TEX, "umwelt")
    for name, f in [("polarlicht", polarlicht), ("blutmond", blutmond), ("supernova", supernova),
                    ("sonnenscheibe", sonnenscheibe)]:
        T.speichern(os.path.join(u, name + ".png"), f())
    # weiche (lineare) Filterung fuer grosse, glatte Flaechen
    import json
    for pfad in [os.path.join(ENT, n + ".png") for n in ("glanz", "akkretion", "tsunami_wasser", "tsunami_schaum",
                                                          "traktorstrahl", "strahl")] + \
                [os.path.join(u, n + ".png") for n in ("polarlicht", "blutmond", "supernova", "sonnenscheibe")]:
        with open(pfad + ".mcmeta", "w") as f:
            json.dump({"texture": {"blur": True}}, f)
    T.speichern(os.path.join(TEX, "item", "nutella.png"), nutella())
    T.speichern(os.path.join(TEX, "item", "nutellabrot.png"), nutellabrot())
    T.speichern(os.path.join(TEX, "mob_effect", "vorahnung.png"), vorahnung())
    p = os.path.join(TEX, "particle")
    T.speichern(os.path.join(p, "heuschrecke_0.png"), heuschrecke(True))
    T.speichern(os.path.join(p, "heuschrecke_1.png"), heuschrecke(False))
    T.speichern(os.path.join(p, "funke.png"), funke())
    T.speichern(os.path.join(p, "punkt.png"), punkt())
    print("Texturen v4 erzeugt.")


if __name__ == "__main__":
    main()
