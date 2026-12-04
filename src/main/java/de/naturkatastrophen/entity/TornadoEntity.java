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
 * Sichtbarer Tornado-Trichter. Die Logik steckt in {@link de.naturkatastrophen.katastrophe.Tornado},
 * dieses Entity sorgt nur dafuer, dass der Client den Trichter zeichnen kann.
 */
public class TornadoEntity extends Entity {
    /** Hoehe des Trichters bis zur Wolkenbasis. */
    public static final float HOEHE = 46f;

    private static final TrackedData<Float> STAERKE =
            DataTracker.registerData(TornadoEntity.class, TrackedDataHandlerRegistry.FLOAT);

    private int ohneSteuerung;
    private float staerkeVorher;
    private float staerkeGlatt;

    public TornadoEntity(EntityType<? extends TornadoEntity> type, World world) {
        super(type, world);
        this.noClip = true;
        this.intersectionChecked = false;
        this.setNoGravity(true);
    }

    // ---------------- gemeinsame Form (Server-Physik und Client-Grafik) ----------------

    /** Radius des Trichters in Hoehe t (0 = Boden, 1 = Wolkenbasis). */
    public static float trichterRadius(float t, float staerke) {
        float unten = 0.7f + 1.8f * staerke;
        float oben = 5.5f + 7.5f * staerke;
        return unten + (oben - unten) * (float) Math.pow(MathHelper.clamp(t, 0f, 1f), 2.4);
    }

    /** Seitliche Auslenkung des Trichters (er schwankt und ist geneigt). */
    public static float versatzX(float t, float zeit) {
        return (float) (Math.sin(zeit * 0.021 + t * 2.6) * 2.4 * t + Math.sin(zeit * 0.053 + t * 6.0) * 0.5 * t);
    }

    public static float versatzZ(float t, float zeit) {
        return (float) (Math.cos(zeit * 0.017 + t * 2.1) * 2.0 * t + Math.cos(zeit * 0.061 + t * 5.3) * 0.5 * t);
    }

    // ---------------- Daten ----------------

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(STAERKE, 0f);
    }

    public void setStaerke(float staerke) {
        this.dataTracker.set(STAERKE, staerke);
    }

    public float getStaerke() {
        return this.dataTracker.get(STAERKE);
    }

    /** Weich interpolierte Staerke fuer die Darstellung. */
    public float getStaerke(float tickDelta) {
        return MathHelper.lerp(tickDelta, staerkeVorher, staerkeGlatt);
    }

    /** Wird von der Katastrophe jeden Tick aufgerufen; ohne Steuerung verschwindet das Entity. */
    public void lebenszeichen() {
        ohneSteuerung = 0;
    }

    @Override
    public void tick() {
        super.tick();
        staerkeVorher = staerkeGlatt;
        staerkeGlatt += (getStaerke() - staerkeGlatt) * 0.1f;
        if (!getWorld().isClient && ++ohneSteuerung > 40) {
            discard();
        }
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
    public boolean canHit() {
        return false;
    }

    @Override
    public boolean isPushable() {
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
