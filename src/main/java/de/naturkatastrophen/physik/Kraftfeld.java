package de.naturkatastrophen.physik;

import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Ein Kraftfeld, das fliegende Truemmer bewegt (Wirbel eines Tornados, Schwerkraft eines Schwarzen Lochs,
 * Auftrieb einer Schwerkraftanomalie ...). Alle Werte in Bloecken pro Tick.
 */
public interface Kraftfeld {
    World welt();

    boolean aktiv();

    /** Beschleunigung an dieser Stelle oder null, wenn das Feld hier nicht wirkt. */
    @Nullable
    Vec3d beschleunigung(Vec3d pos, Vec3d geschwindigkeit);

    /** Das Feld hebt hier die normale Schwerkraft auf (es bestimmt die Bewegung allein). */
    default boolean schwerelos(Vec3d pos) {
        return false;
    }

    /** Das Truemmerteil verschwindet hier (z. B. im Ereignishorizont). */
    default boolean verschluckt(Vec3d pos) {
        return false;
    }

    /** Luftwiderstand im Feld (1 = keiner). */
    default double daempfung() {
        return 0.97;
    }
}
