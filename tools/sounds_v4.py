"""Synthetische Sounds fuer Version 4 (Aliens, Zombies, Schwarzes Loch, Sonne ...).

Aufruf (im Projektordner):  python3 tools/sounds_v4.py
"""
import os
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(__file__))
import sounds as S  # noqa: E402

SR = S.SR
rng = np.random.default_rng(4040)
S.rng = rng


def t_achse(sek):
    return np.arange(int(sek * SR)) / SR


def sinus(f, t):
    """Sinus mit zeitabhaengiger Frequenz (Array oder Zahl)."""
    f = np.broadcast_to(np.asarray(f, dtype=float), t.shape)
    return np.sin(2 * np.pi * np.cumsum(f) / SR)


def ufo():
    s = 6.0
    t = t_achse(s)
    vibrato = 1 + 0.06 * np.sin(2 * np.pi * 5.5 * t)
    kreischen = sinus(620 * vibrato * (1 + 0.15 * np.sin(2 * np.pi * 0.5 * t)), t) * 0.5
    brummen = sinus(55, t) + 0.5 * sinus(110.7, t) + 0.3 * sinus(166, t)
    pulsieren = 0.6 + 0.4 * np.sin(2 * np.pi * 3 * t)
    luft = S.bp(S.rauschen(s), 200, 1200) * 0.3
    return S.norm(S.schleife(kreischen * 0.6 + brummen * pulsieren + luft, 1.0), druck=2.0)


def laser():
    s = 0.7
    t = t_achse(s)
    f = 2400 * np.exp(-t * 7) + 180
    ton = sinus(f, t) + 0.4 * np.sign(sinus(f * 0.5, t))
    zisch = S.hp(S.rauschen(s), 3000) * 0.25
    huelle = np.clip(t / 0.004, 0, 1) * np.exp(-t * 6)
    return S.norm((ton + zisch) * huelle, druck=2.0)


def mutterschiff():
    s = 10.0
    t = t_achse(s)
    drohnen = sum(sinus(f, t) * a for f, a in [(32, 1.0), (32.6, 0.8), (48.3, 0.5), (64.2, 0.4), (97, 0.2)])
    metall = S.bp(S.rauschen(s), 330, 345, 4) * 3 + S.bp(S.rauschen(s), 512, 520, 4) * 2
    grollen = S.lp(S.braun(s), 90, 3) * 1.5 * S.langsam(s, 0.3, 0.5)
    return S.norm(S.hp(S.schleife(drohnen + metall * S.langsam(s, 0.5, 0.7) + grollen, 1.5), 20, 2), druck=2.5)


def hubschrauber():
    s = 4.0
    t = t_achse(s)
    takt = 17.0
    schlag = (0.5 + 0.5 * np.cos(2 * np.pi * takt * t)) ** 6
    wummern = S.lp(S.braun(s), 260, 2) * schlag * 4
    klatschen = S.bp(S.rauschen(s), 300, 2500) * schlag * 0.8
    turbine = sinus(1850 + 30 * np.sin(2 * np.pi * 0.3 * t), t) * 0.06 + S.bp(S.rauschen(s), 3000, 6000) * 0.1
    heck = S.bp(S.rauschen(s), 600, 1500) * (0.5 + 0.5 * np.cos(2 * np.pi * 61 * t)) ** 4 * 0.4
    return S.norm(S.hp(S.schleife(wummern + klatschen + turbine + heck, 0.5), 30, 2), druck=2.5)


def schwarzes_loch():
    s = 8.0
    t = t_achse(s)
    tief = S.lp(S.braun(s), 70, 3) * 3
    sog = S.bp(S.rauschen(s), 150, 2500) * (0.4 + 0.6 * S.langsam(s, 0.6, 0.8))
    ton = sinus(40 + 6 * np.sin(2 * np.pi * 0.25 * t), t) * 0.8 + sinus(81, t) * 0.3
    knistern = S.knistern(s, 30, 1500, 7000, 0.01) * 0.5
    return S.norm(S.hp(S.schleife(tief + sog + ton + knistern, 1.5), 18, 2), druck=3.0)


def kugelblitz():
    s = 3.0
    t = t_achse(s)
    summen = np.sign(sinus(100, t)) * 0.15 + sinus(200, t) * 0.2
    knistern = S.knistern(s, 120, 1200, 9000, 0.006) * 1.5
    zischen = S.bp(S.rauschen(s), 2000, 8000) * 0.3 * S.langsam(s, 4, 0.8)
    return S.norm(S.schleife(summen + knistern + zischen, 0.5), druck=2.5)


def heuschrecken():
    s = 6.0
    t = t_achse(s)
    out = np.zeros(len(t))
    for _ in range(40):
        f = rng.uniform(170, 520)
        mod = (0.5 + 0.5 * np.sin(2 * np.pi * rng.uniform(25, 60) * t + rng.uniform(0, 6))) ** 2
        out += S.bp(S.rauschen(s), f * 0.85, f * 1.15) * mod * S.langsam(s, rng.uniform(0.5, 2), 0.7)
    knistern = S.knistern(s, 200, 2500, 9000, 0.004) * 0.6
    return S.norm(S.schleife(out + knistern, 1.0), druck=2.5)


def sonnenexplosion():
    s = 12.0
    t = t_achse(s)
    anschwellen = S.bp(S.rauschen(s), 60, 3000) * np.clip(t / 2.0, 0, 1) ** 2 * (t < 2.0) * 2
    knall = S.lp(S.rauschen(s), 6000) * np.exp(-np.clip(t - 2.0, 0, None) * 5) * (t >= 2.0) * 2
    druck = S.lp(S.braun(s), 120, 3) * np.exp(-np.clip(t - 2.0, 0, None) * 0.3) * (t >= 2.0) * 6
    brausen = S.bp(S.braun(s), 80, 1500) * np.exp(-np.clip(t - 2.0, 0, None) * 0.25) * (t >= 2.0) * 3
    return S.norm(S.hp(anschwellen + knall + druck + brausen, 22, 3), druck=3.5)


def druckwelle():
    s = 5.0
    t = t_achse(s)
    knall = S.lp(S.rauschen(s), 7000) * np.exp(-t * 12) * 1.5
    wumm = S.lp(S.braun(s), 100, 3) * np.exp(-t * 0.8) * 6
    fauchen = S.bp(S.rauschen(s), 300, 4000) * np.exp(-t * 1.2) * np.clip(t / 0.08, 0, 1) * 1.2
    return S.norm(S.hp((knall + wumm + fauchen) * np.clip(t / 0.003, 0, 1), 25, 3), druck=3.5)


def eisregen():
    s = 8.0
    ticken = S.knistern(s, 1800, 2500, 11000, 0.0025) * 1.6
    klirren = S.knistern(s, 60, 4000, 9000, 0.03) * 0.5
    rauschen = S.bp(S.rauschen(s), 500, 7000) * 0.3 * S.langsam(s, 0.7, 0.3)
    return S.norm(S.schleife(ticken + klirren + rauschen, 1.0), druck=2.2)


def polarlicht():
    s = 12.0
    t = t_achse(s)
    akkord = np.zeros(len(t))
    for f in (220, 277.2, 329.6, 440, 554.4):
        akkord += sinus(f * (1 + 0.003 * np.sin(2 * np.pi * rng.uniform(0.05, 0.2) * t)), t) * S.langsam(s, 0.3, 0.8)
    knistern = S.knistern(s, 15, 3000, 9000, 0.01) * 0.2
    wind = S.bp(S.rauschen(s), 400, 1500) * 0.15
    return S.norm(S.schleife(akkord * 0.4 + knistern + wind, 2.0), druck=1.5)


def horde():
    s = 7.0
    t = t_achse(s)
    out = np.zeros(len(t))
    for _ in range(14):
        start = rng.uniform(0, s - 2.5)
        dauer = rng.uniform(1.2, 2.4)
        maske = np.clip((t - start) / 0.3, 0, 1) * np.clip((start + dauer - t) / 0.5, 0, 1)
        f0 = rng.uniform(70, 130) * (1 - 0.15 * np.clip((t - start) / dauer, 0, 1))
        stimme = np.sign(sinus(f0, t)) * 0.5 + S.rauschen(s) * 0.4
        for formant, b in ((550, 120), (900, 200), (2400, 400)):
            out += S.bp(stimme, formant - b, formant + b) * maske * (0.6 if formant < 1000 else 0.25)
    return S.norm(S.schleife(out, 1.0), druck=2.5)


def hitze():
    s = 6.0
    t = t_achse(s)
    zikaden = np.zeros(len(t))
    for _ in range(8):
        f = rng.uniform(4200, 6500)
        mod = (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * rng.uniform(60, 120) * t))) * S.langsam(s, rng.uniform(0.3, 1), 0.9)
        zikaden += S.bp(S.rauschen(s), f * 0.95, f * 1.05) * mod
    flimmern = S.bp(S.rauschen(s), 100, 400) * 0.15
    return S.norm(S.schleife(zikaden * 0.5 + flimmern, 1.0), druck=2.0)


def main():
    print("Erzeuge Sounds v4:")
    for name, f in [("ufo", ufo), ("laser", laser), ("mutterschiff", mutterschiff), ("hubschrauber", hubschrauber),
                    ("schwarzes_loch", schwarzes_loch), ("kugelblitz", kugelblitz), ("heuschrecken", heuschrecken),
                    ("sonnenexplosion", sonnenexplosion), ("druckwelle", druckwelle), ("eisregen", eisregen),
                    ("polarlicht", polarlicht), ("horde", horde), ("hitze", hitze)]:
        S.schreiben(name, f())


if __name__ == "__main__":
    main()
