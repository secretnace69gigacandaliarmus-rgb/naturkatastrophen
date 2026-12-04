package de.naturkatastrophen.entity;

import de.naturkatastrophen.registry.ModPartikel;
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

/**
 * Ein gluehender Meteor, der mit Feuer- und Rauchschweif durch den Himmel rast.
 * Flugbahn und Einschlag steuert {@link de.naturkatastrophen.katastrophe.Meteor}.
 */
public class MeteorEntity extends Entity {
    private static final TrackedData<Float> GROESSE =
            DataTracker.registerData(MeteorEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private int ohneSteuerung;

    public MeteorEntity(EntityType<? extends MeteorEntity> type, World world) {
        super(type, world);
        this.noClip = true;
        this.intersectionChecked = false;
        this.setNoGravity(true);
    }

    public void setGroesse(float g) {
        this.dataTracker.set(GROESSE, g);
    }

    public float getGroesse() {
        return this.dataTracker.get(GROESSE);
    }

    public void lebenszeichen() {
        ohneSteuerung = 0;
    }

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(GROESSE, 1f);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3d v = getVelocity();
        Vec3d alt = getPos();
        setPosition(alt.add(v));
        World world = getWorld();
        if (world.isClient) {
            float g = getGroesse();
            // Feuerschweif und lange Rauchspur entlang der Flugbahn
            for (int i = 0; i < 6; i++) {
                double f = random.nextDouble();
                double x = alt.x + v.x * f + random.nextGaussian() * 0.4 * g;
                double y = alt.y + v.y * f + random.nextGaussian() * 0.4 * g;
                double z = alt.z + v.z * f + random.nextGaussian() * 0.4 * g;
                world.addParticle(ModPartikel.FLAMME, true, x, y, z, -v.x * 0.05, -v.y * 0.05, -v.z * 0.05);
            }
            for (int i = 0; i < 3; i++) {
                double f = random.nextDouble();
                world.addParticle(ModPartikel.RAUCHSAEULE, true, alt.x + v.x * f, alt.y + v.y * f, alt.z + v.z * f,
                        random.nextGaussian() * 0.02, 0.01, random.nextGaussian() * 0.02);
            }
            for (int i = 0; i < 4; i++) {
                world.addParticle(ModPartikel.GLUT, true, getX(), getY(), getZ(),
                        random.nextGaussian() * 0.25 - v.x * 0.1, random.nextGaussian() * 0.25 - v.y * 0.1,
                        random.nextGaussian() * 0.25 - v.z * 0.1);
            }
        } else if (++ohneSteuerung > 40) {
            discard();
        }
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 600 * 600;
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
