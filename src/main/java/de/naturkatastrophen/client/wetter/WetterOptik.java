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

    public static final int KEIN = 0, REGEN = 1, HAGEL = 2, SCHNEE = 3, SAND = 4, ASCHE = 5;

    private static final WetterOptik[] TABELLE = new WetterOptik[WetterTyp.values().length];

    static {
        TABELLE[WetterTyp.GEWITTER.ordinal()] = new WetterOptik(0.34f, 0.36f, 0.41f, 0.38f, 0.40f, 0.44f, 0.55f, 120f, REGEN,
                0.30f, 0.31f, 0.35f, 0.95f, s(ModSounds.WIND, ModSounds.STARKREGEN), v(0.5f, 0.8f), 0.010f);
        TABELLE[WetterTyp.SUPERZELLE.ordinal()] = new WetterOptik(0.27f, 0.36f, 0.33f, 0.30f, 0.38f, 0.35f, 0.68f, 100f, REGEN,
                0.23f, 0.29f, 0.27f, 0.97f, s(ModSounds.WIND, ModSounds.STARKREGEN), v(0.7f, 0.8f), 0.016f);
        TABELLE[WetterTyp.HURRIKAN.ordinal()] = new WetterOptik(0.30f, 0.32f, 0.36f, 0.40f, 0.42f, 0.45f, 0.72f, 42f, REGEN,
                0.26f, 0.27f, 0.30f, 0.98f, s(ModSounds.HURRIKAN, ModSounds.STARKREGEN), v(1.0f, 0.7f), 0.008f);
        TABELLE[WetterTyp.HAGEL.ordinal()] = new WetterOptik(0.33f, 0.42f, 0.40f, 0.42f, 0.50f, 0.48f, 0.58f, 75f, HAGEL,
                0.27f, 0.33f, 0.32f, 0.95f, s(ModSounds.HAGEL, ModSounds.WIND), v(1.0f, 0.4f), 0.010f);
        TABELLE[WetterTyp.SCHNEESTURM.ordinal()] = new WetterOptik(0.78f, 0.81f, 0.86f, 0.86f, 0.89f, 0.93f, 0.35f, 16f, SCHNEE,
                0.70f, 0.72f, 0.76f, 0.9f, s(ModSounds.SCHNEESTURM), v(1.0f), 0f);
        TABELLE[WetterTyp.SANDSTURM.ordinal()] = new WetterOptik(0.74f, 0.53f, 0.30f, 0.66f, 0.47f, 0.27f, 0.5f, 13f, SAND,
                0.6f, 0.43f, 0.25f, 0f, s(ModSounds.SANDSTURM), v(1.0f), 0f);
        TABELLE[WetterTyp.RAUCH.ordinal()] = new WetterOptik(0.70f, 0.45f, 0.28f, 0.58f, 0.43f, 0.32f, 0.45f, 70f, ASCHE,
                0.36f, 0.27f, 0.20f, 0.85f, s(), v(), 0f);
        TABELLE[WetterTyp.ASCHE.ordinal()] = new WetterOptik(0.30f, 0.28f, 0.27f, 0.32f, 0.30f, 0.29f, 0.78f, 55f, ASCHE,
                0.19f, 0.18f, 0.18f, 0.97f, s(ModSounds.WIND), v(0.3f), 0.006f);
        TABELLE[WetterTyp.STARKREGEN.ordinal()] = new WetterOptik(0.45f, 0.48f, 0.53f, 0.50f, 0.53f, 0.57f, 0.42f, 80f, REGEN,
                0.42f, 0.44f, 0.48f, 0.92f, s(ModSounds.STARKREGEN, ModSounds.WIND), v(1.0f, 0.3f), 0.004f);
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
