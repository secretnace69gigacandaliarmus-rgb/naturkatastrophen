"""Weitere synthetische Sounds fuer Version 3.

Aufruf (im Projektordner):  python3 tools/sounds_v3.py
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import sounds as S  # noqa: E402

SR = S.SR
rng = np.random.default_rng(777)
S.rng = rng


def t_achse(sek):
    return np.arange(int(sek * SR)) / SR


def wind():
    s = 9.0
    boeen = S.langsam(s, 0.6, 0.75)
    rauschen = S.bp(S.rauschen(s), 150, 900, 2) * boeen
    pfeifen = np.zeros(int(s * SR))
    for f0 in (420, 610, 880):
        pfeifen += S.bp(S.rauschen(s), f0 * 0.96, f0 * 1.04, 3) * S.langsam(s, 1.2, 0.9)
    tief = S.lp(S.braun(s), 120, 2) * 1.5 * boeen
    return S.norm(S.hp(S.schleife(rauschen + 0.6 * pfeifen + tief, 1.2), 40, 2), druck=2.5)


def starkregen():
    s = 8.0
    rauschen = S.bp(S.rauschen(s), 400, 9000, 2) * S.langsam(s, 0.8, 0.25)
    tropfen = S.knistern(s, 900, 1500, 8000, 0.004) * 0.8
    tief = S.lp(S.braun(s), 300, 2) * 0.6
    return S.norm(S.schleife(rauschen + tropfen + tief, 1.0), druck=2.0)


def hagel():
    s = 7.0
    n = int(s * SR)
    out = np.zeros(n)
    for _ in range(int(s * 140)):
        l = int(SR * (0.006 + rng.random() * 0.02))
        st = rng.integers(0, n - l - 1)
        f0 = 1800 + rng.random() * 3500
        tt = np.arange(l) / SR
        out[st:st + l] += np.sin(2 * np.pi * f0 * tt) * np.exp(-tt * 250) * (0.2 + rng.random())
    poltern = S.knistern(s, 60, 200, 1200, 0.03) * 0.6
    rauschen = S.bp(S.rauschen(s), 800, 6000, 2) * 0.25
    return S.norm(S.schleife(out + poltern + rauschen, 1.0), druck=2.5)


def schneesturm():
    s = 9.0
    heulen = np.zeros(int(s * SR))
    for f0 in (300, 520, 760, 1100):
        heulen += S.bp(S.rauschen(s), f0 * 0.97, f0 * 1.03, 3) * S.langsam(s, 0.9, 0.95)
    zischen = S.hp(S.rauschen(s), 2500, 2) * S.langsam(s, 1.5, 0.6) * 0.35
    tief = S.lp(S.braun(s), 150, 2) * S.langsam(s, 0.5, 0.6)
    return S.norm(S.hp(S.schleife(heulen + zischen + tief, 1.2), 45, 2), druck=2.5)


def sandsturm():
    s = 9.0
    zischen = S.bp(S.rauschen(s), 1500, 9000, 2) * S.langsam(s, 1.0, 0.5)
    koerner = S.knistern(s, 1500, 3000, 9000, 0.002) * 0.6
    tosen = S.lp(S.braun(s), 220, 2) * 1.3 * S.langsam(s, 0.5, 0.5)
    return S.norm(S.hp(S.schleife(zischen + koerner + tosen, 1.2), 40, 2), druck=2.5)


def feuer():
    s = 8.0
    knacken = S.knistern(s, 70, 600, 6000, 0.01) * 1.2
    knallen = S.knistern(s, 6, 100, 1500, 0.05) * 1.5
    toben = S.bp(S.braun(s), 60, 500, 2) * 2.0 * S.langsam(s, 1.0, 0.5)
    zischen = S.bp(S.rauschen(s), 1200, 5000, 2) * 0.2 * S.langsam(s, 2.0, 0.7)
    return S.norm(S.hp(S.schleife(knacken + knallen + toben + zischen, 1.0), 45, 2), druck=2.5)


def sirene():
    s = 5.0
    t = t_achse(s)
    f = 550 + 330 * (0.5 - 0.5 * np.cos(2 * np.pi * t / s * 2))
    phase = 2 * np.pi * np.cumsum(f) / SR
    ton = np.sin(phase) + 0.35 * np.sin(2 * phase) + 0.15 * np.sin(3 * phase)
    huelle = np.clip(t / 0.3, 0, 1) * np.clip((s - t) / 0.4, 0, 1)
    hall = np.convolve(ton, np.exp(-np.arange(int(0.25 * SR)) / (0.06 * SR)), mode="same") * 0.02
    return S.norm((ton + hall) * huelle, druck=1.5)


def donner():
    s = 6.0
    t = t_achse(s)
    knall = S.hp(S.rauschen(s), 300, 2) * np.exp(-t * 12) * 1.4
    grollen = S.lp(S.braun(s), 250, 2) * np.exp(-t * 0.7) * 4.0 * S.langsam(s, 3.0, 0.7)
    rollen = S.knistern(s, 18, 60, 400, 0.15) * np.exp(-t * 0.5) * 2.0
    return S.norm(S.hp((knall + grollen + rollen) * np.clip(t / 0.005, 0, 1), 35, 2), druck=3.0)


def meteor_flug():
    s = 8.0
    toben = S.bp(S.braun(s), 50, 400, 2) * 2.5
    zischen = S.bp(S.rauschen(s), 700, 4000, 2) * 0.6 * S.langsam(s, 2.0, 0.5)
    knistern = S.knistern(s, 40, 300, 3000, 0.02)
    return S.norm(S.hp(S.schleife(toben + zischen + knistern, 1.0), 35, 2), druck=3.0)


def meteor_einschlag():
    s = 8.0
    t = t_achse(s)
    knall = S.lp(S.rauschen(s), 5000, 2) * np.exp(-t * 9) * 1.2
    druck = S.lp(S.braun(s), 150, 3) * np.exp(-t * 0.45) * 5.0
    mittel = S.bp(S.braun(s), 80, 1200, 2) * np.exp(-t * 0.9) * 3.0
    truemmer = S.knistern(s, 60, 200, 4000, 0.04) * np.exp(-t * 0.35) * 1.2
    return S.norm(S.hp((knall + druck + mittel + truemmer) * np.clip(t / 0.004, 0, 1), 30, 3), druck=3.5)


def lawine():
    s = 8.0
    grollen = S.lp(S.braun(s), 160, 3) * 2.0 * S.langsam(s, 1.0, 0.4)
    poltern = S.knistern(s, 30, 80, 900, 0.12) * 1.5
    zischen = S.bp(S.rauschen(s), 900, 6000, 2) * 0.35 * S.langsam(s, 1.5, 0.5)
    return S.norm(S.hp(S.schleife(grollen + poltern + zischen, 1.0), 40, 3), druck=3.0)


def erdfall():
    s = 6.0
    t = t_achse(s)
    krachen = S.knistern(s, 40, 200, 3000, 0.05) * np.exp(-t * 0.6) * 1.5
    einsturz = S.lp(S.braun(s), 200, 3) * 4.0 * np.clip((t - 0.3) / 0.2, 0, 1) * np.exp(-np.clip(t - 0.5, 0, None) * 0.7)
    riss = S.hp(S.rauschen(s), 1000, 2) * np.exp(-t * 8) * 0.8
    return S.norm(S.hp(krachen + einsturz + riss, 35, 3), druck=3.0)


def hurrikan():
    s = 10.0
    toben = S.bp(S.braun(s), 40, 600, 2) * 2.5 * S.langsam(s, 0.4, 0.5)
    heulen = np.zeros(int(s * SR))
    for f0 in (180, 330, 470):
        heulen += S.bp(S.rauschen(s), f0 * 0.95, f0 * 1.05, 3) * S.langsam(s, 0.7, 0.9) * 0.8
    regen = S.bp(S.rauschen(s), 800, 8000, 2) * 0.4
    return S.norm(S.hp(S.schleife(toben + heulen + regen, 1.5), 35, 2), druck=3.0)


def main():
    print("Erzeuge Sounds v3:")
    for name, f in [("wind", wind), ("starkregen", starkregen), ("hagel", hagel), ("schneesturm", schneesturm),
                    ("sandsturm", sandsturm), ("feuer", feuer), ("sirene", sirene), ("donner", donner),
                    ("meteor_flug", meteor_flug), ("meteor_einschlag", meteor_einschlag), ("lawine", lawine),
                    ("erdfall", erdfall), ("hurrikan", hurrikan)]:
        S.schreiben(name, f())


if __name__ == "__main__":
    main()
