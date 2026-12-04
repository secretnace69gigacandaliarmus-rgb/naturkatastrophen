package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.Oxidizable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Saeureregen: gelbgruener, zischender Regen. Laub stirbt ab und faellt, Gras wird zu Erde, Pflanzen und
 * Felder verdorren, Kupfer oxidiert in Sekunden. Wer im Freien steht, wird veraetzt - der Helm leidet.
 */
public class Saeureregen extends Katastrophe {
    private static final int DAUER = 2600;
    private static final float RADIUS = 150;
    private double x, z;
    private final double vx, vz;

    public Saeureregen(ServerWorld world, Vec3d mitte, double winkel) {
        super(world);
        this.vx = Math.cos(winkel) * 0.05;
        this.vz = Math.sin(winkel) * 0.05;
        this.x = mitte.x - vx * DAUER * 0.4;
        this.z = mitte.z - vz * DAUER * 0.4;
        wetter(WetterTyp.SAEURE, x, z, RADIUS);
    }

    @Override
    protected void tickIntern() {
        x += vx;
        z += vz;
        float s = MathHelper.clamp(alter / 300f, 0, 1) * MathHelper.clamp((DAUER - alter) / 300f, 0, 1);
        if (wetter != null) {
            wetter.setzen(x, z, s);
            wetter.wind(vx * 4, vz * 4);
        }
        if (alter >= DAUER) {
            stoppen();
            return;
        }
        if (s < 0.4f || wetter == null) return;
        for (ServerPlayerEntity sp : spielerNaheFlach(RADIUS + 50)) {
            float f = wetter.einfluss(sp.getX(), sp.getZ());
            if (f < 0.3f) continue;
            if (zerstoerungAn()) {
                for (int i = 0; i < (int) (22 * f); i++) {
                    BlockPos p = zufallsOberflaeche(sp.getPos(), 45);
                    if (p != null) aetzen(p);
                }
            }
        }
        if (alter % 30 == 0) {
            Box box = new Box(x - RADIUS, world.getBottomY(), z - RADIUS, x + RADIUS, world.getTopY(), z + RADIUS);
            for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
                if (wetter.einfluss(e.getX(), e.getZ()) < 0.4f || !Fx.imFreien(world, e)) continue;
                LivingEntity le = (LivingEntity) e;
                le.damage(world.getDamageSources().magic(), 1f);
                le.getEquippedStack(EquipmentSlot.HEAD).damage(2, le, t -> t.sendEquipmentBreakStatus(EquipmentSlot.HEAD));
                if (random.nextInt(4) == 0) le.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 40, 0));
                world.spawnParticles(ParticleTypes.SMOKE, e.getX(), e.getY() + e.getHeight(), e.getZ(), 4, 0.3, 0.1, 0.3, 0.01);
            }
        }
    }

    private java.util.List<ServerPlayerEntity> spielerNaheFlach(double r) {
        return world.getPlayers(sp -> !sp.isSpectator() && (sp.getX() - x) * (sp.getX() - x) + (sp.getZ() - z) * (sp.getZ() - z) < r * r);
    }

    private void aetzen(BlockPos p) {
        BlockState s = world.getBlockState(p);
        if (!world.isSkyVisible(p.up())) return;
        boolean zisch = true;
        if (s.isIn(BlockTags.LEAVES)) {
            if (s.isOf(ModBloecke.VERDORRTES_LAUB) || random.nextInt(3) == 0) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            } else {
                BlockState tot = ModBloecke.VERDORRTES_LAUB.getDefaultState();
                if (s.contains(LeavesBlock.DISTANCE)) tot = tot.with(LeavesBlock.DISTANCE, s.get(LeavesBlock.DISTANCE));
                if (s.contains(LeavesBlock.PERSISTENT)) tot = tot.with(LeavesBlock.PERSISTENT, s.get(LeavesBlock.PERSISTENT));
                world.setBlockState(p, tot, Block.NOTIFY_LISTENERS);
            }
        } else if (s.isOf(Blocks.GRASS_BLOCK)) {
            world.setBlockState(p, (random.nextInt(3) == 0 ? Blocks.COARSE_DIRT : Blocks.DIRT).getDefaultState());
        } else if (s.isIn(BlockTags.CROPS) || s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.GRASS) || s.isOf(Blocks.TALL_GRASS)
                || s.isOf(Blocks.FERN)) {
            world.setBlockState(p, random.nextBoolean() ? Blocks.DEAD_BUSH.getDefaultState() : Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        } else if (Oxidizable.getIncreasedOxidationBlock(s.getBlock()).isPresent()) {
            Block neu = Oxidizable.getIncreasedOxidationBlock(s.getBlock()).get();
            world.setBlockState(p, neu.getStateWithProperties(s));
        } else if (s.isOf(Blocks.SNOW) || s.isOf(Blocks.SNOW_BLOCK)) {
            world.setBlockState(p, Blocks.AIR.getDefaultState());
        } else {
            zisch = false;
        }
        if (zisch) {
            world.spawnParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 3, 0.3, 0.1, 0.3, 0.01);
            if (random.nextInt(6) == 0) world.playSound(null, p, SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.WEATHER, 0.3f, 1.6f);
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.SAEUREREGEN;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x, 70, z);
    }
}
