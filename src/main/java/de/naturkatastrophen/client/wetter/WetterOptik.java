package de.naturkatastrophen.client.wetter;

import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.sound.SoundEvent;

/** Wie ein Wettertyp aussieht und klingt. */
public record WetterOptik(
        float himmelR, float himmelG, float himmelB,
        float nebelR, float nebelG, float nebelB,
        float dunkel, float nebelEnde, int niederschlag,
        float deckR, float deckG, float deckB, float deckAlpha,
        SoundEvent[] sounds, float[] lautstaerken, float blitze) {

    public static final int KEIN = 0, REGEN = 1, HAGEL = 2, SCHNEE = 3, SAND = 4, ASCHE = 5, SAEURE = 6;

    private static final WetterOptik[] TABELLE = new WetterOptik[WetterTyp.values().length];

    static {
        TABELLE[WetterTyp.GEWITTER.ordinal()] = new WetterOptik(0.36f, 0.38f, 0.42f, 0.42f, 0.44f, 0.47f, 0.5f, 150f, REGEN,
                0.30f, 0.31f, 0.35f, 0.95f, s(ModSounds.WIND, ModSounds.STARKREGEN), v(0.5f, 0.8f), 0.010f);
        TABELLE[WetterTyp.SUPERZELLE.ordinal()] = new WetterOptik(0.30f, 0.37f, 0.35f, 0.36f, 0.42f, 0.40f, 0.55f, 150f, REGEN,
                0.23f, 0.29f, 0.27f, 0.97f, s(ModSounds.WIND, ModSounds.STARKREGEN), v(0.7f, 0.8f), 0.016f);
        TABELLE[WetterTyp.HURRIKAN.ordinal()] = new WetterOptik(0.32f, 0.34f, 0.37f, 0.42f, 0.44f, 0.46f, 0.6f, 70f, REGEN,
                0.26f, 0.27f, 0.30f, 0.98f, s(ModSounds.HURRIKAN, ModSounds.STARKREGEN), v(1.0f, 0.7f), 0.008f);
        TABELLE[WetterTyp.HAGEL.ordinal()] = new WetterOptik(0.36f, 0.44f, 0.42f, 0.46f, 0.53f, 0.51f, 0.5f, 110f, HAGEL,
                0.27f, 0.33f, 0.32f, 0.95f, s(ModSounds.HAGEL, ModSounds.WIND), v(1.0f, 0.4f), 0.010f);
        TABELLE[WetterTyp.SCHNEESTURM.ordinal()] = new WetterOptik(0.78f, 0.81f, 0.86f, 0.86f, 0.89f, 0.93f, 0.35f, 16f, SCHNEE,
                0.70f, 0.72f, 0.76f, 0.9f, s(ModSounds.SCHNEESTURM), v(1.0f), 0f);
        TABELLE[WetterTyp.SANDSTURM.ordinal()] = new WetterOptik(0.74f, 0.53f, 0.30f, 0.68f, 0.48f, 0.28f, 0.45f, 20f, SAND,
                0.6f, 0.43f, 0.25f, 0f, s(ModSounds.SANDSTURM), v(1.0f), 0f);
        TABELLE[WetterTyp.RAUCH.ordinal()] = new WetterOptik(0.66f, 0.50f, 0.38f, 0.56f, 0.48f, 0.41f, 0.35f, 160f, KEIN,
                0.36f, 0.27f, 0.20f, 0.85f, s(), v(), 0f);
        TABELLE[WetterTyp.ASCHE.ordinal()] = new WetterOptik(0.36f, 0.34f, 0.33f, 0.40f, 0.38f, 0.37f, 0.55f, 120f, ASCHE,
                0.19f, 0.18f, 0.18f, 0.97f, s(ModSounds.WIND), v(0.3f), 0.006f);
        TABELLE[WetterTyp.STARKREGEN.ordinal()] = new WetterOptik(0.45f, 0.48f, 0.53f, 0.50f, 0.53f, 0.57f, 0.42f, 80f, REGEN,
                0.42f, 0.44f, 0.48f, 0.92f, s(ModSounds.STARKREGEN, ModSounds.WIND), v(1.0f, 0.3f), 0.004f);
        TABELLE[WetterTyp.SAEURE.ordinal()] = new WetterOptik(0.55f, 0.60f, 0.32f, 0.58f, 0.62f, 0.38f, 0.45f, 130f, SAEURE,
                0.36f, 0.40f, 0.24f, 0.95f, s(ModSounds.STARKREGEN, ModSounds.WIND), v(0.8f, 0.3f), 0.004f);
        TABELLE[WetterTyp.EISREGEN.ordinal()] = new WetterOptik(0.55f, 0.58f, 0.62f, 0.62f, 0.65f, 0.70f, 0.45f, 110f, REGEN,
                0.45f, 0.47f, 0.52f, 0.95f, s(ModSounds.EISREGEN, ModSounds.WIND), v(1.0f, 0.4f), 0f);
        TABELLE[WetterTyp.SCHWARM.ordinal()] = new WetterOptik(0.42f, 0.36f, 0.24f, 0.40f, 0.35f, 0.25f, 0.55f, 70f, KEIN,
                0.3f, 0.25f, 0.15f, 0f, s(ModSounds.HEUSCHRECKEN), v(1.0f), 0f);
        TABELLE[WetterTyp.HITZE.ordinal()] = new WetterOptik(0.95f, 0.88f, 0.62f, 0.96f, 0.90f, 0.70f, 0f, 260f, KEIN,
                0.9f, 0.9f, 0.8f, 0f, s(ModSounds.HITZE), v(0.6f), 0f);
        TABELLE[WetterTyp.POLARLICHT.ordinal()] = new WetterOptik(0.06f, 0.08f, 0.16f, 0.08f, 0.10f, 0.16f, 0.85f, 500f, KEIN,
                0.1f, 0.1f, 0.15f, 0f, s(ModSounds.POLARLICHT), v(0.7f), 0f);
        TABELLE[WetterTyp.BOEENWALZE.ordinal()] = new WetterOptik(0.25f, 0.29f, 0.34f, 0.32f, 0.35f, 0.40f, 0.62f, 90f, REGEN,
                0.20f, 0.23f, 0.28f, 0.97f, s(ModSounds.HURRIKAN, ModSounds.STARKREGEN), v(0.9f, 0.8f), 0.02f);
        TABELLE[WetterTyp.ALIEN.ordinal()] = new WetterOptik(0.30f, 0.40f, 0.36f, 0.42f, 0.50f, 0.46f, 0.35f, 340f, KEIN,
                0.18f, 0.24f, 0.22f, 0.8f, s(ModSounds.UFO), v(0.25f), 0.006f);
        TABELLE[WetterTyp.BLUTMOND.ordinal()] = new WetterOptik(0.48f, 0.10f, 0.07f, 0.36f, 0.10f, 0.08f, 0.45f, 150f, KEIN,
                0.30f, 0.06f, 0.05f, 0.85f, s(ModSounds.WIND), v(0.3f), 0f);
        TABELLE[WetterTyp.SONNE.ordinal()] = new WetterOptik(0.95f, 0.45f, 0.25f, 0.95f, 0.5f, 0.3f, 0f, 500f, KEIN,
                0f, 0f, 0f, 0f, s(), v(), 0f);
        TABELLE[WetterTyp.ANOMALIE.ordinal()] = new WetterOptik(0.36f, 0.22f, 0.48f, 0.30f, 0.20f, 0.40f, 0.45f, 200f, KEIN,
                0.2f, 0.1f, 0.3f, 0f, s(ModSounds.SCHWARZES_LOCH), v(0.4f), 0f);
        TABELLE[WetterTyp.IMPAKT.ordinal()] = new WetterOptik(0.30f, 0.26f, 0.24f, 0.34f, 0.30f, 0.28f, 0.7f, 110f, ASCHE,
                0.17f, 0.15f, 0.14f, 0.97f, s(ModSounds.WIND), v(0.5f), 0.004f);
    }

    /** Optik einer Zelle; manche Typen aendern sich mit dem Verlauf (extra). */
    public static WetterOptik fuer(WetterTyp typ, float extra) {
        if (typ == WetterTyp.SONNE) return sonne(extra);
        if (typ == WetterTyp.IMPAKT && extra > 0.001f) {
            // Anflug des Riesenmeteors: der Himmel gluht orange
            float e = Math.min(1f, extra);
            return new WetterOptik(lerp(e, 0.78f, 1.0f), lerp(e, 0.66f, 0.42f), lerp(e, 0.52f, 0.15f), lerp(e, 0.8f, 0.9f),
                    lerp(e, 0.68f, 0.45f), lerp(e, 0.55f, 0.22f), 0f, 500f, KEIN, 0f, 0f, 0f, 0f, s(ModSounds.WIND), v(0.3f * e), 0f);
        }
        return von(typ);
    }

    private static float lerp(float t, float a, float b) {
        return a + (b - a) * t;
    }

    private static WetterOptik sonne(float e) {
        if (e < 0.45f) {
            // die Sonne blaeht sich auf: erst gleissend weissgelb ...
            float t = e / 0.45f;
            return new WetterOptik(lerp(t, 0.6f, 0.98f), lerp(t, 0.72f, 0.88f), lerp(t, 0.95f, 0.62f), lerp(t, 0.75f, 0.98f),
                    lerp(t, 0.82f, 0.9f), lerp(t, 0.95f, 0.66f), 0f, 500f, KEIN, 0f, 0f, 0f, 0f, s(ModSounds.WIND), v(0.15f * t), 0f);
        }
        if (e < 1) {
            // ... dann orange und tiefrot
            float t = (e - 0.45f) / 0.55f;
            return new WetterOptik(1.0f, lerp(t, 0.88f, 0.38f), lerp(t, 0.62f, 0.18f), lerp(t, 0.98f, 0.95f),
                    lerp(t, 0.9f, 0.42f), lerp(t, 0.66f, 0.2f), 0f, 500f, KEIN, 0f, 0f, 0f, 0f, s(ModSounds.WIND), v(0.15f + 0.15f * t), 0f);
        }
        if (e < 2) {
            float t = e - 1;
            return new WetterOptik(1.0f, lerp(t, 0.85f, 0.4f), lerp(t, 0.7f, 0.15f), 1.0f, lerp(t, 0.8f, 0.4f), lerp(t, 0.6f, 0.15f),
                    lerp(t, 0f, 0.5f), lerp(t, 300f, 150f), KEIN, 0f, 0f, 0f, 0f, s(ModSounds.WIND, ModSounds.FEUER), v(1.0f, 0.7f), 0f);
        }
        if (e < 3) {
            return new WetterOptik(0.13f, 0.03f, 0.04f, 0.12f, 0.04f, 0.04f, 0.9f, 160f, KEIN, 0f, 0f, 0f, 0f,
                    s(ModSounds.WIND), v(0.25f), 0f);
        }
        float t = Math.min(1f, e - 3);
        return new WetterOptik(lerp(t, 0.13f, 0.55f), lerp(t, 0.03f, 0.68f), lerp(t, 0.04f, 0.95f), lerp(t, 0.12f, 0.75f),
                lerp(t, 0.04f, 0.82f), lerp(t, 0.04f, 0.95f), 0.9f * (1 - t), lerp(t, 160f, 500f), KEIN, 0f, 0f, 0f, 0f, s(), v(), 0f);
    }

    private static SoundEvent[] s(SoundEvent... e) {
        return e;
    }

    private static float[] v(float... f) {
        return f;
    }

    public static WetterOptik von(WetterTyp typ) {
        return TABELLE[typ.ordinal()];
    }

    public boolean hatDecke() {
        return deckAlpha > 0.01f;
    }
}
