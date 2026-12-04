package de.naturkatastrophen.wetter;

import net.minecraft.server.world.ServerWorld;

/**
 * Ein Gebiet mit eigenem Wetter (Mittelpunkt, Radius, Staerke, Wind). Katastrophen erzeugen und bewegen
 * solche Zellen; der Server schickt sie an die Clients, die daraus Himmel, Nebel, Wolken, Niederschlag und
 * Geraeusche machen.
 */
public class Wetterzelle {
    private static int naechsteId = 1;

    public final int id = naechsteId++;
    public final ServerWorld world;
    public final WetterTyp typ;
    public double x, z;
    public float radius;
    public float staerke;
    /** Wind in Bloecken pro Tick. */
    public float windX, windZ;
    /** Zusatzwert je Typ (Hurrikan: Radius des Auges). */
    public float extra;
    boolean entfernt;

    Wetterzelle(ServerWorld world, WetterTyp typ, double x, double z, float radius) {
        this.world = world;
        this.typ = typ;
        this.x = x;
        this.z = z;
        this.radius = radius;
    }

    public void setzen(double x, double z, float staerke) {
        this.x = x;
        this.z = z;
        this.staerke = staerke;
    }

    public void wind(double wx, double wz) {
        this.windX = (float) wx;
        this.windZ = (float) wz;
    }

    /** Einfluss (0..1) an einer Stelle: innen voll, am Rand weich auslaufend. */
    public float einfluss(double px, double pz) {
        double dx = px - x, dz = pz - z;
        double d = Math.sqrt(dx * dx + dz * dz);
        double rand = Math.max(1, radius * 0.3);
        double f = Math.max(0, Math.min(1, (radius - d) / rand));
        return (float) (f * staerke);
    }
}
