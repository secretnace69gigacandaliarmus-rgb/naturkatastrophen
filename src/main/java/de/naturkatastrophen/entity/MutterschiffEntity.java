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
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Das riesige Mutterschiff der Aliens. Gesteuert von der AlienInvasion, gezeichnet vom MutterschiffRenderer. */
public class MutterschiffEntity extends Entity {
    private static final TrackedData<Float> STRAHL_X = DataTracker.registerData(MutterschiffEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> STRAHL_Y = DataTracker.registerData(MutterschiffEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> STRAHL_Z = DataTracker.registerData(MutterschiffEntity.class, TrackedDataHandlerRegistry.FLOAT);
    /** 0 = aus, 1 = Beamen (gruen, schmal), 2 = Todesstrahl (weiss-gruen, breit). */
    private static final TrackedData<Integer> STRAHL = DataTracker.registerData(MutterschiffEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private int ohneSteuerung;

    public MutterschiffEntity(EntityType<? extends MutterschiffEntity> type, World world) {
        super(type, world);
        this.noClip = true;
        this.setNoGravity(true);
    }

    public void strahl(int art, Vec3d ziel) {
        dataTracker.set(STRAHL, art);
        dataTracker.set(STRAHL_X, (float) ziel.x);
        dataTracker.set(STRAHL_Y, (float) ziel.y);
        dataTracker.set(STRAHL_Z, (float) ziel.z);
    }

    public void strahlAus() {
        dataTracker.set(STRAHL, 0);
    }

    public int getStrahl() {
        return dataTracker.get(STRAHL);
    }

    public Vec3d getStrahlZiel() {
        return new Vec3d(dataTracker.get(STRAHL_X), dataTracker.get(STRAHL_Y), dataTracker.get(STRAHL_Z));
    }

    public void lebenszeichen() {
        ohneSteuerung = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (!getWorld().isClient && ++ohneSteuerung > 60) discard();
    }

    @Override
    protected void initDataTracker() {
        dataTracker.startTracking(STRAHL, 0);
        dataTracker.startTracking(STRAHL_X, 0f);
        dataTracker.startTracking(STRAHL_Y, 0f);
        dataTracker.startTracking(STRAHL_Z, 0f);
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
