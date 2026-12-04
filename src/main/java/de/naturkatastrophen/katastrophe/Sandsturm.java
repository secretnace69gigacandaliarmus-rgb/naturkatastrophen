package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.BlockState;
import net.minecraft.block.SnowBlock;
import net.minecraft.entity.Entity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Sandsturm (Haboob): eine viele Dutzend Bloecke hohe Staubwand rollt heran und verschluckt alles.
 * Drinnen: Sicht wenige Bloecke, peitschender Sand, Flugsand legt sich ueber das Land.
 */
public class Sandsturm extends Katastrophe {
    private static final float RADIUS = 230f;
    private double x, z;
    private final double dirX, dirZ;
    private final int dauer;
    private boolean gewarnt;

    public Sandsturm(ServerWorld world, Vec3d ziel, double winkel) {
        super(world);
        this.dirX = Math.cos(winkel);
        this.dirZ = Math.sin(winkel);
        // die Wand (Vorderkante der Zelle) beginnt 110 Bloecke vor dem Spieler
        this.x = ziel.x - dirX * (RADIUS + 110);
        this.z = ziel.z - dirZ * (RADIUS + 110);
        this.dauer = (int) ((RADIUS * 2 + 240) / 0.33);
        wetter(WetterTyp.SANDSTURM, x, z, RADIUS).extra = 1f;
        voegelFliehen(ziel, 3);
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer) {
            stoppen();
            return;
        }
        x += dirX * 0.33;
        z += dirZ * 0.33;
        float s = MathHelper.clamp(alter / 120f, 0, 1) * MathHelper.clamp((dauer - alter) / 300f, 0, 1);
        if (wetter != null) {
            wetter.setzen(x, z, s);
            wetter.wind(dirX * 0.5, dirZ * 0.5);
            wetter.extra = 1f;
        }
        if (alter % 100 == 0) tiereFliehen(new Vec3d(x + dirX * RADIUS, 64, z + dirZ * RADIUS), 120);

        for (ServerPlayerEntity sp : world.getPlayers()) {
            float f = wetter != null ? wetter.einfluss(sp.getX(), sp.getZ()) : 0;
            // Kamerazittern, wenn die Wand heranrollt
            double vorne = (sp.getX() - x) * dirX + (sp.getZ() - z) * dirZ;
            if (Math.abs(vorne - RADIUS) < 40 && alter % 2 == 0) {
                Fx.wackeln(world, sp.getPos(), 1, 0.25f, ModNetz.ART_SONSTIGES);
            }
            if (f < 0.05f) continue;
            if (world.isSkyVisible(sp.getBlockPos().up())) Fx.windSchieben(sp, dirX * 0.45 * f, dirZ * 0.45 * f, 0.05);
            if (zerstoerungAn()) {
                int n = Math.round(f * 10);
                for (int i = 0; i < n; i++) flugsand(sp);
            }
            for (int i = 0; i < 2; i++) {
                Fx.partikelGenau(world, ModPartikel.STAUB, sp.getX() - dirX * 15 + random.nextGaussian() * 12,
                        sp.getY() + random.nextDouble() * 4, sp.getZ() - dirZ * 15 + random.nextGaussian() * 12,
                        dirX * 0.9, 0.02, dirZ * 0.9);
            }
        }
        if (alter % 3 == 0) {
            for (ServerPlayerEntity sp : world.getPlayers()) {
                Box box = sp.getBoundingBox().expand(40, 12, 40);
                for (Entity e : world.getOtherEntities(sp, box, e -> !e.isSpectator())) {
                    float f = wetter != null ? wetter.einfluss(e.getX(), e.getZ()) : 0;
                    if (f > 0.1f && world.isSkyVisible(e.getBlockPos().up())) Fx.windSchieben(e, dirX * 0.5 * f, dirZ * 0.5 * f, 0.08);
                }
            }
        }
    }

    private void flugsand(ServerPlayerEntity sp) {
        int bx = MathHelper.floor(sp.getX() + random.nextGaussian() * 28);
        int bz = MathHelper.floor(sp.getZ() + random.nextGaussian() * 28);
        if (!Fx.geladen(world, bx, bz)) return;
        BlockPos p = new BlockPos(bx, world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz), bz);
        BlockState hier = world.getBlockState(p);
        BlockState unten = world.getBlockState(p.down());
        if (hier.isOf(ModBloecke.FLUGSAND)) {
            int l = hier.get(SnowBlock.LAYERS);
            if (l < 5) world.setBlockState(p, hier.with(SnowBlock.LAYERS, l + 1));
        } else if (unten.isOf(ModBloecke.FLUGSAND)) {
            int l = unten.get(SnowBlock.LAYERS);
            if (l < 5) world.setBlockState(p.down(), unten.with(SnowBlock.LAYERS, l + 1));
        } else if ((hier.isAir() || (hier.isReplaceable() && hier.getFluidState().isEmpty()) || hier.isIn(BlockTags.CROPS))
                && ModBloecke.FLUGSAND.getDefaultState().canPlaceAt(world, p)) {
            if (!hier.isAir()) world.breakBlock(p, false);
            world.setBlockState(p, ModBloecke.FLUGSAND.getDefaultState());
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.SANDSTURM;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x + dirX * RADIUS, 64, z + dirZ * RADIUS);
    }
}
