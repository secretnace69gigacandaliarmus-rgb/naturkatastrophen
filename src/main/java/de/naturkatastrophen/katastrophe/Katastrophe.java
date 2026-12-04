package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterManager;
import de.naturkatastrophen.wetter.WetterTyp;
import de.naturkatastrophen.wetter.Wetterzelle;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.jetbrains.annotations.Nullable;

/** Basisklasse: jede Katastrophe wird jeden Server-Tick (20x pro Sekunde) weitergerechnet. */
public abstract class Katastrophe {
    protected final ServerWorld world;
    protected final Random random;
    protected int alter;
    private boolean beendet;
    @Nullable protected Wetterzelle wetter;

    protected Katastrophe(ServerWorld world) {
        this.world = world;
        this.random = world.getRandom();
    }

    public final void tick() {
        if (beendet) return;
        alter++;
        tickIntern();
    }

    protected abstract void tickIntern();

    public abstract Typ getTyp();

    public abstract Vec3d getPosition();

    public void stoppen() {
        beendet = true;
        WetterManager.entfernen(wetter);
        wetter = null;
    }

    public boolean istBeendet() {
        return beendet;
    }

    public ServerWorld getWorld() {
        return world;
    }

    protected boolean zerstoerungAn() {
        return world.getGameRules().getBoolean(ModRegeln.ZERSTOERUNG);
    }

    /** Erzeugt (einmalig) die Wetterzelle dieser Katastrophe. */
    protected Wetterzelle wetter(WetterTyp typ, double x, double z, float radius) {
        if (wetter == null) wetter = WetterManager.neu(world, typ, x, z, radius);
        return wetter;
    }

    /** Bewegt ein Wesen; bei Spielern wird die neue Geschwindigkeit an den Client geschickt. */
    protected static void schubsen(Entity e, double vx, double vy, double vz) {
        e.addVelocity(vx, vy, vz);
        e.velocityModified = true;
    }

    /** Vorbote: Vogelschwaerme fliegen von der Gefahr weg. */
    protected void voegelFliehen(Vec3d gefahr, int schwaerme) {
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            if (spieler.squaredDistanceTo(gefahr) > 250 * 250) continue;
            for (int s = 0; s < schwaerme; s++) {
                double a = random.nextDouble() * Math.PI * 2;
                double sx = spieler.getX() + Math.cos(a) * (10 + random.nextDouble() * 30);
                double sz = spieler.getZ() + Math.sin(a) * (10 + random.nextDouble() * 30);
                double sy = spieler.getY() + 12 + random.nextDouble() * 15;
                Vec3d weg = new Vec3d(sx - gefahr.x, 0, sz - gefahr.z);
                weg = weg.lengthSquared() < 1 ? new Vec3d(1, 0, 0) : weg.normalize();
                int voegel = 8 + random.nextInt(14);
                for (int i = 0; i < voegel; i++) {
                    Fx.partikelGenau(world, ModPartikel.VOGEL,
                            sx + random.nextGaussian() * 3, sy + random.nextGaussian() * 1.5, sz + random.nextGaussian() * 3,
                            weg.x * 0.45 + random.nextGaussian() * 0.04, 0.03 + random.nextDouble() * 0.04,
                            weg.z * 0.45 + random.nextGaussian() * 0.04);
                }
            }
        }
    }

    /** Vorbote: Tiere in der Naehe laufen panisch davon. */
    protected void tiereFliehen(Vec3d gefahr, double radius) {
        Box box = new Box(gefahr.x - radius, gefahr.y - 30, gefahr.z - radius, gefahr.x + radius, gefahr.y + 30, gefahr.z + radius);
        for (AnimalEntity tier : world.getEntitiesByClass(AnimalEntity.class, box, t -> true)) {
            Vec3d weg = tier.getPos().subtract(gefahr);
            weg = new Vec3d(weg.x, 0, weg.z);
            if (weg.lengthSquared() < 0.01) weg = new Vec3d(1, 0, 0);
            Vec3d ziel = tier.getPos().add(weg.normalize().multiply(24));
            tier.getNavigation().startMovingTo(ziel.x, ziel.y, ziel.z, 1.8);
        }
    }
}
