package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Heuschreckenplage: eine schwarze, summende Wolke aus Milliarden Insekten zieht ueber das Land und frisst
 * alles kahl - Felder, Wiesen, Blumen, ganze Baumkronen. Wer mittendrin steht, wird zerstochen.
 */
public class Heuschrecken extends Katastrophe {
    private static final float RADIUS = 48;
    private static final double TEMPO = 0.14;
    private double x, z;
    private final double vx, vz;
    private final int dauer;

    public Heuschrecken(ServerWorld world, Vec3d spieler, double winkel) {
        super(world);
        this.vx = -Math.cos(winkel) * TEMPO;
        this.vz = -Math.sin(winkel) * TEMPO;
        // kommt aus Richtung "winkel" auf den Spieler zu und zieht ueber ihn hinweg
        this.x = spieler.x + Math.cos(winkel) * 120;
        this.z = spieler.z + Math.sin(winkel) * 120;
        this.dauer = (int) (240 / TEMPO);
        wetter(WetterTyp.SCHWARM, x, z, RADIUS);
    }

    @Override
    protected void tickIntern() {
        // der Schwarm schlingert
        double w = Math.sin(alter * 0.01) * 0.5;
        x += vx * Math.cos(w) - vz * Math.sin(w);
        z += vz * Math.cos(w) + vx * Math.sin(w);
        float s = MathHelper.clamp(alter / 200f, 0, 1) * MathHelper.clamp((dauer - alter) / 200f, 0, 1);
        if (wetter != null) {
            wetter.setzen(x, z, s);
            wetter.wind(vx * 3, vz * 3);
        }
        if (alter >= dauer || !Fx.geladen(world, MathHelper.floor(x), MathHelper.floor(z)) && alter > 600) {
            stoppen();
            return;
        }
        Vec3d m = new Vec3d(x, world.getSeaLevel(), z);
        if (alter % 50 == 0) Fx.ton(world, x, Fx.bodenY(world, MathHelper.floor(x), MathHelper.floor(z)) + 4, z, ModSounds.HEUSCHRECKEN, 6f, 1f);
        if (zerstoerungAn() && s > 0.3f) {
            for (int i = 0; i < 45; i++) {
                BlockPos p = zufallsOberflaeche(m, RADIUS * 0.9);
                if (p != null) fressen(p);
            }
        }
        if (alter % 20 == 0) {
            Box box = new Box(x - RADIUS, world.getBottomY(), z - RADIUS, x + RADIUS, world.getTopY(), z + RADIUS);
            for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
                double dx = e.getX() - x, dz = e.getZ() - z;
                if (dx * dx + dz * dz > RADIUS * RADIUS || !Fx.imFreien(world, e)) continue;
                e.damage(world.getDamageSources().generic(), 1f);
            }
            tiereFliehen(m, RADIUS + 20);
        }
    }

    private void fressen(BlockPos p) {
        BlockState s = world.getBlockState(p);
        boolean gefressen = true;
        if (s.isIn(BlockTags.CROPS) || s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.GRASS) || s.isOf(Blocks.TALL_GRASS)
                || s.isOf(Blocks.FERN) || s.isOf(Blocks.LARGE_FERN) || s.isIn(BlockTags.SAPLINGS) || s.isOf(Blocks.SWEET_BERRY_BUSH)
                || s.isOf(Blocks.SUGAR_CANE) || s.isOf(Blocks.HAY_BLOCK) || s.isOf(Blocks.MELON) || s.isOf(Blocks.PUMPKIN)) {
            world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        } else if (s.isIn(BlockTags.LEAVES)) {
            if (random.nextInt(2) == 0) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            else gefressen = false;
        } else if (s.isOf(Blocks.GRASS_BLOCK) && random.nextInt(4) == 0) {
            world.setBlockState(p, Blocks.DIRT.getDefaultState());
        } else {
            gefressen = false;
        }
        if (gefressen) {
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5,
                    4, 0.3, 0.2, 0.3, 0.05);
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.HEUSCHRECKEN;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x, Fx.bodenY(world, MathHelper.floor(x), MathHelper.floor(z)), z);
    }
}
