package de.naturkatastrophen.entity;

import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Gluehender Gesteinsbrocken, der aus dem Vulkan geschleudert wird. */
public class LavabombeEntity extends Entity {
    private static final TrackedData<Float> GROESSE =
            DataTracker.registerData(LavabombeEntity.class, TrackedDataHandlerRegistry.FLOAT);

    private boolean zerstoerung = true;
    private Vec3d letzteGeschwindigkeit = Vec3d.ZERO;

    public LavabombeEntity(EntityType<? extends LavabombeEntity> type, World world) {
        super(type, world);
    }

    public void setGroesse(float groesse) {
        this.dataTracker.set(GROESSE, groesse);
    }

    public float getGroesse() {
        return this.dataTracker.get(GROESSE);
    }

    public void setZerstoerung(boolean zerstoerung) {
        this.zerstoerung = zerstoerung;
    }

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(GROESSE, 0.6f);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3d v = getVelocity().add(0, -0.05, 0).multiply(0.99);
        letzteGeschwindigkeit = v;
        setVelocity(v);
        move(MovementType.SELF, v);

        World world = getWorld();
        if (world.isClient) {
            // Glutschweif und Rauch
            float g = getGroesse();
            for (int i = 0; i < 2; i++) {
                world.addParticle(ModPartikel.GLUT,
                        getX() + (random.nextDouble() - 0.5) * g, getY() + random.nextDouble() * g,
                        getZ() + (random.nextDouble() - 0.5) * g,
                        v.x * 0.15 + random.nextGaussian() * 0.03, v.y * 0.15 + random.nextGaussian() * 0.03,
                        v.z * 0.15 + random.nextGaussian() * 0.03);
            }
            world.addParticle(ModPartikel.RAUCH, getX(), getY() + g * 0.5, getZ(), 0, 0.02, 0);
        } else {
            if (age > 600 || getY() < world.getBottomY()) {
                discard();
            } else if (horizontalCollision || verticalCollision || isTouchingWater()) {
                einschlag((ServerWorld) world);
            }
        }
    }

    private void einschlag(ServerWorld world) {
        Vec3d p = getPos();
        float g = getGroesse();

        if (isTouchingWater()) {
            Fx.partikel(world, ModPartikel.DAMPF, p.x, p.y + 0.5, p.z, 14, 0.6, 0.4, 0.6, 0.04);
            Fx.ton(world, p.x, p.y, p.z, SoundEvents.BLOCK_FIRE_EXTINGUISH, 1.5f, 0.8f);
            discard();
            return;
        }

        Fx.partikel(world, ModPartikel.GLUT, p.x, p.y + 0.3, p.z, 10 + (int) (24 * g), 0.3, 0.2, 0.3, 0.22);
        Fx.partikel(world, ModPartikel.RAUCH, p.x, p.y + 0.5, p.z, 6, 0.6, 0.3, 0.6, 0.03);
        Fx.partikel(world, ModPartikel.STAUB, p.x, p.y + 0.3, p.z, 4, 0.8, 0.2, 0.8, 0.03);
        Fx.ton(world, p.x, p.y, p.z, SoundEvents.ENTITY_GENERIC_EXPLODE, 0.6f + 1.2f * g, 1.35f);

        double r = 1.5 + 2.0 * g;
        Box box = new Box(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r, p.z + r);
        for (Entity e : world.getOtherEntities(this, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
            e.setOnFireFor(5);
            e.damage(world.getDamageSources().inFire(), 3.0f + 4.0f * g);
        }

        if (zerstoerung) {
            Vec3d richtung = letzteGeschwindigkeit.lengthSquared() > 1e-4 ? letzteGeschwindigkeit.normalize() : new Vec3d(0, -1, 0);
            BlockPos ziel = BlockPos.ofFloored(p.add(richtung.multiply(0.9)));
            BlockState s = world.getBlockState(ziel);
            if (g > 0.75f && random.nextBoolean() && Fx.zerstoerbar(world, ziel, s, 3f)) {
                world.setBlockState(ziel, ModBloecke.GLUEHENDES_LAVAGESTEIN.getDefaultState());
            }
            BlockPos hier = getBlockPos();
            for (int i = 0; i < 3; i++) {
                BlockPos f = hier.add(random.nextInt(3) - 1, random.nextInt(2), random.nextInt(3) - 1);
                BlockPos unter = f.down();
                if (world.isAir(f) && world.getBlockState(unter).isSideSolidFullSquare(world, unter, Direction.UP)) {
                    world.setBlockState(f, AbstractFireBlock.getState(world, f));
                }
            }
        }
        discard();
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
