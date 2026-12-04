package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import net.minecraft.util.Identifier;

/** Netzwerk-Kanaele zwischen Server und Client. */
public final class ModNetz {
    /** Server -> Client: Kamera wackeln lassen (float Staerke, byte Art). */
    public static final Identifier WACKELN = new Identifier(Naturkatastrophen.MOD_ID, "wackeln");

    /** Server -> Client: alle aktiven Wetterzellen der Welt. */
    public static final Identifier WETTER = new Identifier(Naturkatastrophen.MOD_ID, "wetter");

    /** Art des Wackelns: 0 = Erdbeben (mit Grollen), 1 = sonstiges (ohne Grollen). */
    public static final byte ART_ERDBEBEN = 0;
    public static final byte ART_SONSTIGES = 1;

    private ModNetz() {}
}
