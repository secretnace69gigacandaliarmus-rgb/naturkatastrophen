package de.naturkatastrophen.entity;

import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * Ein Kugelblitz: eine leuchtende, knisternde Plasmakugel, die ziellos dicht ueber dem Boden schwebt, von
 * Lebewesen angezogen wird, bei Beruehrung einen Schlag austeilt und am Ende verpufft oder explodiert.
 */
public class KugelblitzEntity extends Entity {
    private static final TrackedData<Float> GROESSE = DataTracker.registerData(KugelblitzEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private int maxAlter = 300 + (int) (Math.random() * 300);
    private float schwebe = 1.5f + (float) Math.random() * 3f;

    public KugelblitzEntity(EntityType<? extends KugelblitzEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
    }

    public void setGroesse(float g) {
        dataTracker.set(GROESSE, g);
    }

    public float getGroesse() {
        return dataTracker.get(GROESSE);
    }

    @Override
    protected void initDataTracker() {
        dataTracker.startTracking(GROESSE, 0.6f);
    }

    @Override
    public void tick() {
        super.tick();
        World w = getWorld();
        if (w.isClient) {
            if (random.nextInt(2) == 0) {
                w.addParticle(ModPartikel.FUNKE, true, getX() + random.nextGaussian() * 0.3, getY() + random.nextGaussian() * 0.3,
                        getZ() + random.nextGaussian() * 0.3, random.nextGaussian() * 0.08, random.nextGaussian() * 0.08, random.nextGaussian() * 0.08);
            }
            return;
        }
        ServerWorld world = (ServerWorld) w;
        // ziellos treiben, Hoehe ueber dem Boden halten, zu Lebewesen hingezogen
        Vec3d v = getVelocity().add(random.nextGaussian() * 0.015, random.nextGaussian() * 0.008, random.nextGaussian() * 0.015);
        int boden = world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(getX()), MathHelper.floor(getZ()));
        v = v.add(0, (boden + schwebe - getY()) * 0.004, 0);
        PlayerEntity p = world.getClosestPlayer(getX(), getY(), getZ(), 14, e -> !e.isSpectator());
        if (p != null) v = v.add(p.getPos().add(0, 1, 0).subtract(getPos()).normalize().multiply(0.006));
        double l = v.length();
        if (l > 0.16) v = v.multiply(0.16 / l);
        setVelocity(v.multiply(0.98));
        move(MovementType.SELF, getVelocity());
        if (horizontalCollision) setVelocity(getVelocity().multiply(-0.8, 1, -0.8));

        if (age % 30 == 0) world.playSound(null, getX(), getY(), getZ(), ModSounds.KUGELBLITZ, SoundCategory.WEATHER, 1.5f, 0.8f + random.nextFloat() * 0.4f);
        for (Entity e : world.getOtherEntities(this, getBoundingBox().expand(0.6), e -> e instanceof LivingEntity && !e.isSpectator())) {
            e.damage(world.getDamageSources().lightningBolt(), 6f);
            Vec3d weg = e.getPos().subtract(getPos()).normalize();
            e.addVelocity(weg.x * 0.8, 0.4, weg.z * 0.8);
            e.velocityModified = true;
            world.spawnParticles(ModPartikel.FUNKE, getX(), getY(), getZ(), 30, 0.4, 0.4, 0.4, 0.4);
            if (random.nextBoolean()) {
                ende(world, true);
                return;
            }
        }
        if (age > maxAlter) ende(world, random.nextInt(5) < 2);
    }

    private void ende(ServerWorld world, boolean explodieren) {
        if (explodieren) {
            boolean z = world.getGameRules().getBoolean(ModRegeln.ZERSTOERUNG);
            world.createExplosion(this, getX(), getY(), getZ(), 1.6f + getGroesse(), z, z ? World.ExplosionSourceType.MOB : World.ExplosionSourceType.NONE);
        } else {
            world.playSound(null, getX(), getY(), getZ(), net.minecraft.sound.SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.WEATHER, 1.5f, 1.4f);
        }
        world.spawnParticles(ModPartikel.FUNKE, getX(), getY(), getZ(), 40, 0.3, 0.3, 0.3, 0.5);
        discard();
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 160 * 160;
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
