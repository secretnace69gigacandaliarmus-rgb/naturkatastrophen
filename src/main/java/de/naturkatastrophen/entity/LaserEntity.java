package de.naturkatastrophen.entity;

import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModPartikel;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Ein gruener Laserblitz der Aliens: fliegt gerade, verbrennt, was er trifft. */
public class LaserEntity extends ProjectileEntity {
    private float schaden = 5f;

    public LaserEntity(EntityType<? extends LaserEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
    }

    public static LaserEntity schiessen(World world, LivingEntity schuetze, Vec3d von, Vec3d ziel, float tempo, float schaden) {
        LaserEntity l = new LaserEntity(ModEntities.LASER, world);
        l.setOwner(schuetze);
        l.setPosition(von);
        Vec3d d = ziel.subtract(von).normalize();
        l.setVelocity(d.multiply(tempo));
        l.schaden = schaden;
        world.spawnEntity(l);
        return l;
    }

    @Override
    protected void initDataTracker() {}

    @Override
    public void tick() {
        super.tick();
        HitResult treffer = ProjectileUtil.getCollision(this, this::canHit);
        if (treffer.getType() != HitResult.Type.MISS) this.onCollision(treffer);
        if (isRemoved()) return;
        Vec3d v = getVelocity();
        setPosition(getX() + v.x, getY() + v.y, getZ() + v.z);
        World w = getWorld();
        if (w.isClient) {
            w.addParticle(ModPartikel.FUNKE, true, getX(), getY(), getZ(), 0, 0, 0);
        } else if (age > 80) {
            discard();
        }
    }

    @Override
    protected boolean canHit(Entity e) {
        return super.canHit(e) && !(e instanceof AlienEntity) && !(e instanceof UfoEntity);
    }

    @Override
    protected void onEntityHit(EntityHitResult hit) {
        super.onEntityHit(hit);
        Entity ziel = hit.getEntity();
        LivingEntity schuetze = getOwner() instanceof LivingEntity le ? le : null;
        ziel.damage(getDamageSources().mobProjectile(this, schuetze), schaden);
        ziel.setOnFireFor(3);
    }

    @Override
    protected void onBlockHit(BlockHitResult hit) {
        super.onBlockHit(hit);
        World w = getWorld();
        if (w instanceof ServerWorld sw) {
            sw.spawnParticles(ModPartikel.FUNKE, getX(), getY(), getZ(), 8, 0.2, 0.2, 0.2, 0.15);
            BlockPos p = hit.getBlockPos();
            BlockState s = sw.getBlockState(p);
            if (sw.getGameRules().getBoolean(ModRegeln.ZERSTOERUNG) && random.nextInt(4) == 0) {
                BlockPos davor = p.offset(hit.getSide());
                if (sw.isAir(davor) && (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.PLANKS)
                        || s.isIn(BlockTags.WOOL))) {
                    sw.setBlockState(davor, AbstractFireBlock.getState(sw, davor));
                }
            }
        }
    }

    @Override
    protected void onCollision(HitResult hit) {
        super.onCollision(hit);
        if (!getWorld().isClient) discard();
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 160 * 160;
    }
}
