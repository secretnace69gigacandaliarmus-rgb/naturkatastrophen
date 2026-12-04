package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Blizzard: Whiteout (Sicht nur wenige Bloecke), waagerecht peitschender Schnee, Verwehungen,
 * Gewaesser frieren zu, wer draussen bleibt, erfriert (ausser in der Naehe von Feuer).
 */
public class Schneesturm extends Katastrophe {
    private double x, z;
    private final double windX, windZ;
    private final int dauer;

    public Schneesturm(ServerWorld world, Vec3d ziel) {
        super(world);
        double a = random.nextDouble() * Math.PI * 2;
        this.windX = Math.cos(a) * 0.4;
        this.windZ = Math.sin(a) * 0.4;
        this.x = ziel.x - Math.cos(a) * 40;
        this.z = ziel.z - Math.sin(a) * 40;
        this.dauer = 3400 + random.nextInt(1000);
        wetter(WetterTyp.SCHNEESTURM, x, z, 170f);
        if (world.getBiome(BlockPos.ofFloored(ziel)).value().getTemperature() < 0.15f) {
            world.setWeather(0, dauer + 600, true, false);
        }
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer) {
            stoppen();
            return;
        }
        x += windX * 0.1;
        z += windZ * 0.1;
        float s = MathHelper.clamp(alter / 400f, 0, 1) * MathHelper.clamp((dauer - alter) / 400f, 0, 1);
        double boee = 0.75 + 0.5 * Math.sin(alter * 0.05) * Math.sin(alter * 0.013);
        if (wetter != null) {
            wetter.setzen(x, z, s);
            wetter.wind(windX * boee, windZ * boee);
        }

        for (ServerPlayerEntity sp : world.getPlayers()) {
            float f = wetter != null ? wetter.einfluss(sp.getX(), sp.getZ()) : 0;
            if (f < 0.05f) continue;
            boolean draussen = world.isSkyVisible(sp.getBlockPos().up());
            if (draussen) Fx.windSchieben(sp, windX * boee * f, windZ * boee * f, 0.05);
            // Erfrieren, wenn man draussen ist und kein Feuer in der Naehe hat
            if (draussen && !sp.isCreative() && !warm(sp.getBlockPos()) && sp.canFreeze()) {
                int ziel = sp.getMinFreezeDamageTicks() + 20;
                sp.setFrozenTicks(Math.min(ziel, sp.getFrozenTicks() + (f > 0.5f ? 4 : 3)));
            }
            if (zerstoerungAn()) {
                int n = Math.round(f * 12);
                for (int i = 0; i < n; i++) verwehen(sp);
                if (random.nextFloat() < f) zufrieren(sp);
            }
            if (random.nextInt(4) == 0) {
                Fx.partikelGenau(world, ModPartikel.SCHNEESTAUB, sp.getX() - windX * 20 + random.nextGaussian() * 10,
                        sp.getY() + random.nextDouble() * 3, sp.getZ() - windZ * 20 + random.nextGaussian() * 10,
                        windX * 2, 0.02, windZ * 2);
            }
        }
        // Tiere frieren auch
        if (alter % 20 == 0) {
            for (ServerPlayerEntity sp : world.getPlayers()) {
                Box box = sp.getBoundingBox().expand(40, 12, 40);
                for (Entity e : world.getOtherEntities(sp, box, e -> e instanceof LivingEntity l && l.canFreeze())) {
                    if (world.isSkyVisible(e.getBlockPos().up())) {
                        e.setFrozenTicks(Math.min(e.getMinFreezeDamageTicks() + 20, e.getFrozenTicks() + 60));
                    }
                }
            }
        }
    }

    private boolean warm(BlockPos p) {
        for (BlockPos q : BlockPos.iterate(p.add(-3, -1, -3), p.add(3, 2, 3))) {
            BlockState s = world.getBlockState(q);
            if (s.isIn(BlockTags.FIRE) || s.isIn(BlockTags.CAMPFIRES) || s.isOf(Blocks.LAVA) || s.isOf(Blocks.MAGMA_BLOCK)
                    || s.isOf(Blocks.FURNACE) || s.isOf(Blocks.LANTERN)) {
                return true;
            }
        }
        return false;
    }

    /** Schnee haeuft sich an, hinter Hindernissen zu Verwehungen. */
    private void verwehen(ServerPlayerEntity sp) {
        int bx = MathHelper.floor(sp.getX() + random.nextGaussian() * 26);
        int bz = MathHelper.floor(sp.getZ() + random.nextGaussian() * 26);
        if (!Fx.geladen(world, bx, bz)) return;
        BlockPos p = new BlockPos(bx, world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz), bz);
        BlockState hier = world.getBlockState(p);
        BlockState unten = world.getBlockState(p.down());
        if (hier.isOf(Blocks.SNOW)) {
            int l = hier.get(SnowBlock.LAYERS);
            // im Windschatten (Block in Windrichtung davor hoeher) waechst die Verwehung staerker
            BlockPos luv = p.add((int) Math.signum(-windX), 0, (int) Math.signum(-windZ));
            int max = world.getBlockState(luv).isOpaque() ? 7 : 4;
            if (l < max) world.setBlockState(p, hier.with(SnowBlock.LAYERS, l + 1));
        } else if (unten.isOf(Blocks.SNOW)) {
            int l = unten.get(SnowBlock.LAYERS);
            if (l < 7) world.setBlockState(p.down(), unten.with(SnowBlock.LAYERS, l + 1));
        } else if ((hier.isAir() || (hier.isReplaceable() && hier.getFluidState().isEmpty()))
                && Blocks.SNOW.getDefaultState().canPlaceAt(world, p)) {
            if (!hier.isAir()) world.breakBlock(p, false);
            world.setBlockState(p, Blocks.SNOW.getDefaultState());
        }
    }

    private void zufrieren(ServerPlayerEntity sp) {
        int bx = MathHelper.floor(sp.getX() + random.nextGaussian() * 30);
        int bz = MathHelper.floor(sp.getZ() + random.nextGaussian() * 30);
        if (!Fx.geladen(world, bx, bz)) return;
        BlockPos p = new BlockPos(bx, world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz) - 1, bz);
        if (world.getBlockState(p).isOf(Blocks.WATER) && world.getFluidState(p).isStill()) {
            world.setBlockState(p, Blocks.ICE.getDefaultState());
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.SCHNEESTURM;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x, 64, z);
    }
}
