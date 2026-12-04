package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.ModRegeln;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

/** Basisklasse: jede Katastrophe wird jeden Server-Tick (20x pro Sekunde) weitergerechnet. */
public abstract class Katastrophe {
    protected final ServerWorld world;
    protected final Random random;
    protected int alter;
    private boolean beendet;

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

    /** Bewegt ein Wesen; bei Spielern wird die neue Geschwindigkeit an den Client geschickt. */
    protected static void schubsen(Entity e, double vx, double vy, double vz) {
        e.addVelocity(vx, vy, vz);
        e.velocityModified = true;
    }
}
