package de.naturkatastrophen.wetter;

/** Arten von eigenem Wetter. Die Darstellung steht im Client (WetterOptik). */
public enum WetterTyp {
    GEWITTER,
    SUPERZELLE,
    HURRIKAN,
    HAGEL,
    SCHNEESTURM,
    SANDSTURM,
    RAUCH,
    ASCHE,
    STARKREGEN,
    SAEURE,
    EISREGEN,
    SCHWARM,
    HITZE,
    POLARLICHT,
    BOEENWALZE,
    ALIEN,
    BLUTMOND,
    SONNE,
    ANOMALIE,
    IMPAKT;

    public static WetterTyp von(int i) {
        WetterTyp[] alle = values();
        return alle[Math.max(0, Math.min(alle.length - 1, i))];
    }
}
