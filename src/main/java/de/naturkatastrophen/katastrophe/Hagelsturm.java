package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.HagelkornEntity;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Hagelsturm: gruenlicher Himmel, prasselnder Hagel ueberall, dazwischen golfball- bis faustgrosse
 * Hagelkoerner, die verletzen, Glas zerschlagen und Felder verwuesten. Der Boden wird weiss.
 */
public class Hagelsturm extends Katastrophe {
    private double x, z;
    private final double dirX, dirZ;
    private final int dauer;

    public Hagelsturm(ServerWorld world, Vec3d ziel, double winkel) {
        super(world);
        this.dirX = Math.cos(winkel);
        this.dirZ = Math.sin(winkel);
        this.x = ziel.x - dirX * 90;
        this.z = ziel.z - dirZ * 90;
        this.dauer = 2600 + random.nextInt(800);
        wetter(WetterTyp.HAGEL, x, z, 130f);
        world.setWeather(0, dauer + 600, true, true);
        voegelFliehen(ziel, 3);
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer) {
            stoppen();
            return;
        }
        x += dirX * 0.08;
        z += dirZ * 0.08;
        float s = MathHelper.clamp(alter / 300f, 0, 1) * MathHelper.clamp((dauer - alter) / 300f, 0, 1);
        if (wetter != null) {
            wetter.setzen(x, z, s);
            wetter.wind(dirX * 0.15, dirZ * 0.15);
        }
        if (alter % 200 == 1) world.setWeather(0, 3000, true, true);

        for (ServerPlayerEntity sp : world.getPlayers()) {
            float f = wetter != null ? wetter.einfluss(sp.getX(), sp.getZ()) : 0;
            if (f < 0.05f) continue;
            int koerner = Math.round(f * 3.5f);
            for (int i = 0; i < koerner; i++) korn(sp, f);
            if (zerstoerungAn() && random.nextFloat() < f * 0.8f) bodenWeiss(sp);
            if (alter % 60 == 0) Fx.ton(world, sp.getX(), sp.getY() + 3, sp.getZ(), ModSounds.HAGEL, 0.5f * f, 1.0f);
        }
    }

    private void korn(ServerPlayerEntity sp, float f) {
        int bx = MathHelper.floor(sp.getX() + random.nextGaussian() * 16);
        int bz = MathHelper.floor(sp.getZ() + random.nextGaussian() * 16);
        if (!Fx.geladen(world, bx, bz)) return;
        HagelkornEntity h = ModEntities.HAGELKORN.create(world);
        if (h == null) return;
        int himmel = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
        h.setPosition(bx + random.nextDouble(), Math.max(sp.getY() + 30, himmel + 8), bz + random.nextDouble());
        h.setVelocity(dirX * 0.25 + random.nextGaussian() * 0.03, -1.2, dirZ * 0.25 + random.nextGaussian() * 0.03);
        float r = random.nextFloat();
        h.setGroesse(r < 0.06f * f ? 0.45f + random.nextFloat() * 0.3f : 0.1f + random.nextFloat() * 0.18f);
        h.setZerstoerung(zerstoerungAn());
        world.spawnEntity(h);
    }

    /** Eine duenne, weisse Hageldecke bildet sich. */
    private void bodenWeiss(ServerPlayerEntity sp) {
        int bx = MathHelper.floor(sp.getX() + random.nextGaussian() * 20);
        int bz = MathHelper.floor(sp.getZ() + random.nextGaussian() * 20);
        if (!Fx.geladen(world, bx, bz)) return;
        BlockPos p = new BlockPos(bx, world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz), bz);
        BlockState hier = world.getBlockState(p);
        if (hier.isOf(Blocks.SNOW)) {
            int l = hier.get(SnowBlock.LAYERS);
            if (l < 2) world.setBlockState(p, hier.with(SnowBlock.LAYERS, l + 1));
        } else if ((hier.isAir() || (hier.isReplaceable() && hier.getFluidState().isEmpty()))
                && Blocks.SNOW.getDefaultState().canPlaceAt(world, p)) {
            if (!hier.isAir()) world.breakBlock(p, false);
            world.setBlockState(p, Blocks.SNOW.getDefaultState());
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.HAGELSTURM;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x, 64, z);
    }
}
