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
import net.minecraft.world.World;

/** Ein Schwarzes Loch (Ereignishorizont, Akkretionsscheibe). Gesteuert von der Katastrophe SchwarzesLoch. */
public class SchwarzesLochEntity extends Entity {
    private static final TrackedData<Float> RADIUS = DataTracker.registerData(SchwarzesLochEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private int ohneSteuerung;

    public SchwarzesLochEntity(EntityType<? extends SchwarzesLochEntity> type, World world) {
        super(type, world);
        this.noClip = true;
        this.setNoGravity(true);
    }

    public void setRadius(float r) {
        dataTracker.set(RADIUS, r);
    }

    public float getRadius() {
        return dataTracker.get(RADIUS);
    }

    public void lebenszeichen() {
        ohneSteuerung = 0;
    }

    @Override
    public void tick() {
        super.tick();
        World w = getWorld();
        if (w.isClient) {
            // Materie spiralt hinein
            float r = getRadius();
            if (r > 0.2f) {
                for (int i = 0; i < 6; i++) {
                    double a = random.nextDouble() * Math.PI * 2, d = r * (3 + random.nextDouble() * 6);
                    double x = getX() + Math.cos(a) * d, z = getZ() + Math.sin(a) * d;
                    double y = getY() + random.nextGaussian() * r * 0.3;
                    double t = 0.25 + 0.1 * random.nextDouble();
                    w.addParticle(random.nextInt(3) == 0 ? ModPartikel.FUNKE : ModPartikel.GLUT, true, x, y, z,
                            (-Math.sin(a) * t - Math.cos(a) * 0.12) * (r / 3), 0, (Math.cos(a) * t - Math.sin(a) * 0.12) * (r / 3));
                }
            }
        } else if (++ohneSteuerung > 40) {
            discard();
        }
    }

    @Override
    protected void initDataTracker() {
        dataTracker.startTracking(RADIUS, 0.2f);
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
