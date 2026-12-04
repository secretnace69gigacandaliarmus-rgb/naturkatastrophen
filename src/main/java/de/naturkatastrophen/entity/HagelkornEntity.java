package de.naturkatastrophen.entity;

import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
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
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Ein grosses Hagelkorn: faellt schnell, verletzt, zerschlaegt Glas, Laub und Pflanzen. */
public class HagelkornEntity extends Entity {
    private static final TrackedData<Float> GROESSE =
            DataTracker.registerData(HagelkornEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private boolean zerstoerung = true;
    private Vec3d letzteGeschwindigkeit = Vec3d.ZERO;

    public HagelkornEntity(EntityType<? extends HagelkornEntity> type, World world) {
        super(type, world);
    }

    public void setGroesse(float g) {
        this.dataTracker.set(GROESSE, g);
    }

    public float getGroesse() {
        return this.dataTracker.get(GROESSE);
    }

    public void setZerstoerung(boolean z) {
        this.zerstoerung = z;
    }

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(GROESSE, 0.3f);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3d v = getVelocity().add(0, -0.08, 0).multiply(0.985);
        letzteGeschwindigkeit = v;
        setVelocity(v);
        move(MovementType.SELF, v);
        if (!getWorld().isClient) {
            if (age > 300 || getY() < getWorld().getBottomY()) discard();
            else if (horizontalCollision || verticalCollision || isTouchingWater()) einschlag((ServerWorld) getWorld());
        }
    }

    private void einschlag(ServerWorld world) {
        float g = getGroesse();
        Vec3d p = getPos();
        Fx.partikel(world, ModPartikel.EISSPLITTER, p.x, p.y + 0.1, p.z, 4 + (int) (g * 12), 0.15, 0.05, 0.15, 0.18);
        Fx.ton(world, p.x, p.y, p.z, SoundEvents.BLOCK_GLASS_BREAK, 0.25f + 0.6f * g, 1.7f - g * 0.6f);

        double r = 0.6 + g;
        Box box = new Box(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r * 2, p.z + r);
        for (Entity e : world.getOtherEntities(this, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
            e.damage(world.getDamageSources().fallingBlock(this), 1.5f + 6f * g);
        }

        if (zerstoerung) {
            Vec3d richtung = letzteGeschwindigkeit.lengthSquared() > 1e-4 ? letzteGeschwindigkeit.normalize() : new Vec3d(0, -1, 0);
            BlockPos ziel = BlockPos.ofFloored(p.add(richtung.multiply(0.8)));
            BlockState s = world.getBlockState(ziel);
            boolean zerbrechlich = s.isIn(BlockTags.IMPERMEABLE) || (s.getBlock() instanceof PaneBlock && !s.isOf(Blocks.IRON_BARS))
                    || s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.CROPS) || s.isIn(BlockTags.FLOWERS)
                    || s.isOf(Blocks.GRASS) || s.isOf(Blocks.TALL_GRASS);
            if (zerbrechlich && (g > 0.35f || random.nextInt(3) == 0)) world.breakBlock(ziel, false);
            BlockPos hier = getBlockPos();
            BlockState h = world.getBlockState(hier);
            if (h.isIn(BlockTags.CROPS) || h.isIn(BlockTags.FLOWERS) || h.isOf(Blocks.GRASS)) world.breakBlock(hier, false);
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
