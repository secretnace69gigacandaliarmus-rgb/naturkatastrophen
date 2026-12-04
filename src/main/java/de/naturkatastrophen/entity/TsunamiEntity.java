package de.naturkatastrophen.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * Traeger der Tsunami-Welle: der Server bewegt die Front, der Client zeichnet daraus eine glatte, brechende
 * Wasserwand (TsunamiRenderer). Form der Front (Versatz, Hoehe je Querposition) ist fuer beide Seiten gleich.
 */
public class TsunamiEntity extends Entity {
    public static final int START = -110;     // Start weit draussen auf dem Meer
    public static final int ENDE = 80;        // so weit laeuft die Welle ins Land
    public static final int HALBE_BREITE = 64;
    public static final double TEMPO = 0.5;   // Bloecke pro Tick

    private static final TrackedData<Float> FRONT = DataTracker.registerData(TsunamiEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> HOEHE = DataTracker.registerData(TsunamiEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> RICHTUNG = DataTracker.registerData(TsunamiEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> PEGEL = DataTracker.registerData(TsunamiEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> SAAT = DataTracker.registerData(TsunamiEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private int ohneSteuerung;

    public TsunamiEntity(EntityType<? extends TsunamiEntity> type, World world) {
        super(type, world);
        this.noClip = true;
        this.setNoGravity(true);
    }

    // ---------------- gemeinsame Form ----------------

    private static double phase(int saat, int k) {
        return MathHelper.fractionalPart(saat * 0.6180339887 * (k + 1) + k * 0.31) * Math.PI * 2;
    }

    /** Die Front ist nicht gerade: wellig, an den Raendern zurueckhaengend. */
    public static double versatz(int q, int saat) {
        double rand = Math.abs(q) / (double) HALBE_BREITE;
        return 2.5 * Math.sin(q * 0.11 + phase(saat, 0)) + 1.2 * Math.sin(q * 0.29 + phase(saat, 1)) - 9.0 * rand * rand;
    }

    /** Hoehe je Querposition (0..1), zu den Raendern hin flach auslaufend. */
    public static double hoehenFaktor(int q, int saat) {
        double rand = Math.abs(q) / (double) HALBE_BREITE;
        double kante = MathHelper.clamp((1 - rand) / 0.2, 0, 1);
        kante = kante * kante * (3 - 2 * kante);
        return (0.85 + 0.15 * Math.sin(q * 0.17 + phase(saat, 2))) * (1 - 0.6 * Math.pow(rand, 3)) * kante;
    }

    /** Auf offener See flach, baut sich vor der Kueste auf, verliert an Land an Kraft. */
    public static double entwicklung(double s) {
        if (s < -35) return 0.3 + 0.7 * (s - START) / (-35.0 - START);
        if (s <= 0) return 1.0;
        return Math.max(0.12, 1.0 - 0.88 * s / ENDE);
    }

    public static int dirX(int r) {
        return r == 0 ? 1 : r == 2 ? -1 : 0;
    }

    public static int dirZ(int r) {
        return r == 1 ? 1 : r == 3 ? -1 : 0;
    }

    // ---------------- Daten ----------------

    public void setzen(float front, int hoehe, int richtung, int pegel, int saat) {
        dataTracker.set(FRONT, front);
        dataTracker.set(HOEHE, hoehe);
        dataTracker.set(RICHTUNG, richtung);
        dataTracker.set(PEGEL, pegel);
        dataTracker.set(SAAT, saat);
    }

    public void setFront(float f) {
        dataTracker.set(FRONT, f);
    }

    public float getFront() {
        return dataTracker.get(FRONT);
    }

    public int getHoehe() {
        return dataTracker.get(HOEHE);
    }

    public int getRichtung() {
        return dataTracker.get(RICHTUNG);
    }

    public int getPegel() {
        return dataTracker.get(PEGEL);
    }

    public int getSaat() {
        return dataTracker.get(SAAT);
    }

    public void lebenszeichen() {
        ohneSteuerung = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && ++ohneSteuerung > 40) discard();
    }

    @Override
    protected void initDataTracker() {
        dataTracker.startTracking(FRONT, (float) START);
        dataTracker.startTracking(HOEHE, 20);
        dataTracker.startTracking(RICHTUNG, 0);
        dataTracker.startTracking(PEGEL, 63);
        dataTracker.startTracking(SAAT, 0);
    }

    @Override
    public boolean shouldRender(double distance) {
        return true;
    }

    @Override
    public boolean shouldSave() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {}

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {}

    @Override
    public Packet<ClientPlayPacketListener> createSpawnPacket() {
        return new EntitySpawnS2CPacket(this);
    }
}
