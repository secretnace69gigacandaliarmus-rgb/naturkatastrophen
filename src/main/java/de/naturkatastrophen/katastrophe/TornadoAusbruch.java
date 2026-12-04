package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.KatastrophenManager;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Tornado-Ausbruch: eine ganze Linie von Superzellen zieht heran und setzt nacheinander vier bis sechs Tornados
 * ab - vom duennen Seil bis zum kilometerbreiten Keil, teils gleichzeitig am Horizont.
 */
public class TornadoAusbruch extends Katastrophe {
    private final Vec3d mitte;
    private final double zug;
    private final int anzahl;
    private final List<Tornado> tornados = new ArrayList<>();
    private int gestartet;

    public TornadoAusbruch(ServerWorld world, Vec3d mitte, double zug) {
        super(world);
        this.mitte = mitte;
        this.zug = zug;
        this.anzahl = 4 + random.nextInt(3);
        wetter(WetterTyp.SUPERZELLE, mitte.x, mitte.z, 420);
    }

    @Override
    protected void tickIntern() {
        float s = MathHelper.clamp(alter / 250f, 0, 1);
        tornados.removeIf(Tornado::istBeendet);
        boolean fertig = gestartet >= anzahl && tornados.isEmpty();
        if (wetter != null) {
            wetter.setzen(mitte.x, mitte.z, fertig ? 0 : s);
            wetter.wind(Math.cos(zug) * 0.2, Math.sin(zug) * 0.2);
        }
        if (fertig || alter > 7000) {
            stoppen();
            return;
        }
        if (gestartet < anzahl && alter >= 200 + gestartet * 260) {
            // Aufsetzpunkt: vor dem Spieler gestaffelt, quer zur Zugbahn verteilt
            double quer = (gestartet - anzahl / 2.0) * 45 + random.nextGaussian() * 15;
            double vor = 90 + random.nextDouble() * 60;
            double bx = mitte.x - Math.cos(zug) * vor - Math.sin(zug) * quer;
            double bz = mitte.z - Math.sin(zug) * vor + Math.cos(zug) * quer;
            if (!Fx.geladen(world, MathHelper.floor(bx), MathHelper.floor(bz))) {
                bx = mitte.x - Math.cos(zug) * 60 - Math.sin(zug) * quer * 0.5;
                bz = mitte.z - Math.sin(zug) * 60 + Math.cos(zug) * quer * 0.5;
            }
            gestartet++;
            if (!Fx.geladen(world, MathHelper.floor(bx), MathHelper.floor(bz))) return;
            int r = random.nextInt(100);
            int form = r < 20 ? TornadoEntity.SEIL : r < 50 ? TornadoEntity.KEGEL : r < 78 ? TornadoEntity.KEIL : TornadoEntity.MEHRFACH;
            float g = form == TornadoEntity.KEIL ? 1.3f + random.nextFloat() * 0.6f : 0.95f + random.nextFloat() * 0.45f;
            Tornado t = new Tornado(world, new Vec3d(bx, mitte.y, bz), zug + random.nextGaussian() * 0.25, null, form, g, false);
            KatastrophenManager.hinzufuegen(t);
            tornados.add(t);
            Fx.warnung(world, mitte, 400, t.warnTitel() + " GESICHTET", "Tornado " + gestartet + " von " + anzahl + "! In den Keller!");
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.TORNADO_AUSBRUCH;
    }

    @Override
    public Vec3d getPosition() {
        return tornados.isEmpty() ? mitte : tornados.get(0).getPosition();
    }
}
