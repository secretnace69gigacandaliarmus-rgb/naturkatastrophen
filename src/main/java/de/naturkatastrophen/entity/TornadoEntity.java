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
 * dieses Entity sorgt dafuer, dass der Client Form, Groesse und Staerke kennt und ihn zeichnen kann.
 */
public class TornadoEntity extends Entity {
    /** Tornado-Formen. */
    public static final int SEIL = 0, KEGEL = 1, KEIL = 2, MEHRFACH = 3, WASSERHOSE = 4, FEUER = 5, STAUBTEUFEL = 6;
    public static final String[] FORM_NAMEN = {"seil", "kegel", "keil", "mehrfach", "wasserhose", "feuer", "staubteufel"};

    private static final TrackedData<Float> STAERKE =
            DataTracker.registerData(TornadoEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Integer> FORM =
            DataTracker.registerData(TornadoEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> GROESSE =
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

    public static float hoehe(int form) {
        return switch (form) {
            case SEIL -> 96f;
            case KEIL -> 82f;
            case MEHRFACH -> 86f;
            case FEUER -> 44f;
            case WASSERHOSE -> 80f;
            case STAUBTEUFEL -> 34f;
            default -> 88f;
        };
    }

    /** Radius des Trichters in Hoehe t (0 = Boden, 1 = Wolkenbasis). */
    public static float trichterRadius(float t, float staerke, int form, float groesse) {
        float unten, oben, exponent;
        switch (form) {
            case SEIL -> { unten = 0.5f + 0.6f * staerke; oben = 3.5f + 2.5f * staerke; exponent = 3.5f; }
            case KEIL -> { unten = 5f + 10f * staerke; oben = 13f + 11f * staerke; exponent = 1.3f; }
            case MEHRFACH -> { unten = 3.5f + 5f * staerke; oben = 10f + 9f * staerke; exponent = 1.8f; }
            case WASSERHOSE -> { unten = 0.6f + 0.8f * staerke; oben = 3.5f + 3f * staerke; exponent = 3.0f; }
            case FEUER -> { unten = 0.9f + 1.6f * staerke; oben = 4f + 4f * staerke; exponent = 2.0f; }
            case STAUBTEUFEL -> { unten = 0.8f + 1.2f * staerke; oben = 3f + 4f * staerke; exponent = 1.6f; }
            default -> { unten = 0.8f + 2.2f * staerke; oben = 6.5f + 8.5f * staerke; exponent = 2.4f; }
        }
        float tt = MathHelper.clamp(t, 0f, 1f);
        return (unten + (oben - unten) * (float) Math.pow(tt, exponent)) * groesse;
    }

    private static float auslenkung(int form) {
        return switch (form) {
            case SEIL -> 8f;
            case WASSERHOSE -> 4.5f;
            case KEIL -> 1.0f;
            case MEHRFACH -> 1.5f;
            case FEUER -> 2.0f;
            case STAUBTEUFEL -> 3.0f;
            default -> 2.6f;
        };
    }

    /** Seitliche Auslenkung des Trichters (er schwankt, ist geneigt; Seil-Tornados schlaengeln sich). */
    public static float versatzX(float t, float zeit, int form) {
        float a = auslenkung(form);
        double kurve = form == SEIL ? Math.sin(t * 3.4 + zeit * 0.015) * 0.6 : 0;
        return (float) ((Math.sin(zeit * 0.021 + t * 2.6) * t + Math.sin(zeit * 0.053 + t * 6.0) * 0.2 * t + kurve * t) * a);
    }

    public static float versatzZ(float t, float zeit, int form) {
        float a = auslenkung(form);
        double kurve = form == SEIL ? Math.cos(t * 2.7 + zeit * 0.012) * 0.6 : 0;
        return (float) ((Math.cos(zeit * 0.017 + t * 2.1) * 0.85 * t + Math.cos(zeit * 0.061 + t * 5.3) * 0.2 * t + kurve * t) * a);
    }

    // ---------------- Daten ----------------

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(STAERKE, 0f);
        this.dataTracker.startTracking(FORM, KEGEL);
        this.dataTracker.startTracking(GROESSE, 1f);
    }

    public void setStaerke(float staerke) {
        this.dataTracker.set(STAERKE, staerke);
    }

    public float getStaerke() {
        return this.dataTracker.get(STAERKE);
    }

    public void setForm(int form) {
        this.dataTracker.set(FORM, form);
    }

    public int getForm() {
        return this.dataTracker.get(FORM);
    }

    public void setGroesse(float groesse) {
        this.dataTracker.set(GROESSE, groesse);
    }

    public float getGroesse() {
        return this.dataTracker.get(GROESSE);
    }

    /** Weich interpolierte Staerke fuer die Darstellung. */
    public float getStaerke(float tickDelta) {
        return MathHelper.lerp(tickDelta, staerkeVorher, staerkeGlatt);
    }

    public float radius(float t) {
        return trichterRadius(t, getStaerke(1f), getForm(), getGroesse());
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
