package de.naturkatastrophen.physik;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Sammlung aller aktiven Kraftfelder (nur auf dem Server). */
public final class Kraftfelder {
    private static final List<Kraftfeld> FELDER = new CopyOnWriteArrayList<>();

    /** Summe aller Felder an einer Stelle. */
    public record Wirkung(Vec3d beschleunigung, boolean imFeld, boolean schwerelos, boolean verschluckt, double daempfung) {
        static final Wirkung KEINE = new Wirkung(Vec3d.ZERO, false, false, false, 0.985);
    }

    private Kraftfelder() {}

    public static void hinzufuegen(Kraftfeld f) {
        if (!FELDER.contains(f)) FELDER.add(f);
    }

    public static void entfernen(Kraftfeld f) {
        FELDER.remove(f);
    }

    public static void alleEntfernen() {
        FELDER.clear();
    }

    public static Wirkung an(World welt, Vec3d pos, Vec3d v) {
        if (FELDER.isEmpty()) return Wirkung.KEINE;
        double ax = 0, ay = 0, az = 0;
        boolean im = false, schwerelos = false;
        double daempfung = 0.985;
        for (Kraftfeld f : FELDER) {
            if (!f.aktiv()) {
                FELDER.remove(f);
                continue;
            }
            if (f.welt() != welt) continue;
            if (f.verschluckt(pos)) return new Wirkung(Vec3d.ZERO, true, true, true, 1);
            Vec3d a = f.beschleunigung(pos, v);
            if (a == null) continue;
            im = true;
            ax += a.x;
            ay += a.y;
            az += a.z;
            schwerelos |= f.schwerelos(pos);
            daempfung = Math.min(daempfung, f.daempfung());
        }
        if (!im) return Wirkung.KEINE;
        return new Wirkung(new Vec3d(ax, ay, az), true, schwerelos, false, daempfung);
    }
}
