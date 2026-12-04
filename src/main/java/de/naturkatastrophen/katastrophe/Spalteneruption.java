package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.LavabombeEntity;
import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Spalteneruption (wie auf Island): die Erde reisst auf einer langen Linie auf, Dampf zischt heraus, dann
 * schiessen Lavafontaenen dutzende Meter hoch, ein Lavavorhang entlang des ganzen Risses. Gluehende Brocken
 * fliegen, Lava quillt ueber den Rand, die Umgebung brennt. Am Ende erstarrt alles zu schwarzem Gestein.
 */
public class Spalteneruption extends Katastrophe {
    private static final int RISSE = 140;
    private static final int OEFFNEN = 320;
    private static final int FONTAENEN = 1700;
    private static final int ENDE = 2000;

    private final BlockPos mitte;
    private final double dx, dz;
    private final int laenge;
    private final List<BlockPos> linie = new ArrayList<>();
    private final List<Integer> quellen = new ArrayList<>();

    public Spalteneruption(ServerWorld world, BlockPos mitte, double winkel) {
        super(world);
        this.mitte = mitte;
        this.dx = Math.cos(winkel);
        this.dz = Math.sin(winkel);
        this.laenge = 50 + random.nextInt(30);
        double qx = -dz, qz = dx;
        double schlaengel = random.nextDouble() * 6.28;
        for (int i = -laenge / 2; i <= laenge / 2; i++) {
            double seit = Math.sin(i * 0.09 + schlaengel) * 3;
            int x = MathHelper.floor(mitte.getX() + dx * i + qx * seit);
            int z = MathHelper.floor(mitte.getZ() + dz * i + qz * seit);
            if (!Fx.geladen(world, x, z)) continue;
            linie.add(new BlockPos(x, Fx.grundY(world, x, z), z));
        }
        int n = 5 + random.nextInt(4);
        for (int i = 0; i < n && !linie.isEmpty(); i++) quellen.add(random.nextInt(linie.size()));
        wetter(WetterTyp.RAUCH, mitte.getX(), mitte.getZ(), 140);
    }

    @Override
    protected void tickIntern() {
        if (linie.isEmpty()) {
            stoppen();
            return;
        }
        float s = MathHelper.clamp(alter / 200f, 0, 1) * MathHelper.clamp((ENDE - alter) / 200f, 0, 1);
        if (wetter != null) wetter.setzen(mitte.getX(), mitte.getZ(), s);
        Vec3d m = Vec3d.ofCenter(mitte);
        if (alter % 3 == 0) Fx.wackeln(world, m, 120, alter < OEFFNEN ? 0.5f : 0.3f, ModNetz.ART_ERDBEBEN);
        if (alter % 80 == 0) Fx.ton(world, m.x, m.y, m.z, alter < OEFFNEN ? ModSounds.ERDBEBEN : ModSounds.VULKAN_GROLLEN, 12f, 0.8f);

        if (alter < RISSE) {
            // Risse und Dampf
            BlockPos p = linie.get(random.nextInt(linie.size()));
            Fx.partikelGenau(world, ModPartikel.DAMPF, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0, 0.3, 0);
            if (zerstoerungAn() && random.nextInt(2) == 0) entfernen(p.down());
        } else if (alter < OEFFNEN) {
            oeffnen((alter - RISSE) / (float) (OEFFNEN - RISSE));
        } else if (alter < FONTAENEN) {
            if (alter == OEFFNEN) {
                Fx.ton(world, m.x, m.y, m.z, ModSounds.VULKAN_AUSBRUCH, 25f, 0.9f);
                Fx.warnung(world, m, 200, "LAVAFONTÄNEN", "Weg vom Riss! Glühende Brocken!");
            }
            fontaenen();
        } else if (alter < ENDE) {
            erstarren();
        } else {
            stoppen();
        }
    }

    private void entfernen(BlockPos p) {
        BlockState s = world.getBlockState(p);
        if (!s.isAir() && Fx.zerstoerbar(world, p, s, 4f)) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
    }

    /** Der Graben oeffnet sich: breiter, tiefer, unten Lava. */
    private void oeffnen(float anteil) {
        if (!zerstoerungAn()) return;
        int breite = 1 + (int) (anteil * 2.5f);
        int tiefe = 3 + (int) (anteil * 6);
        for (int n = 0; n < 6; n++) {
            BlockPos p = linie.get(random.nextInt(linie.size()));
            for (int b = -breite; b <= breite; b++) {
                int x = MathHelper.floor(p.getX() - dz * b), z = MathHelper.floor(p.getZ() + dx * b);
                if (!Fx.geladen(world, x, z)) continue;
                int t = tiefe - Math.abs(b) * 2;
                int g = Fx.grundY(world, x, z);
                for (int y = g + 3; y >= g - t; y--) entfernen(new BlockPos(x, y, z));
                BlockPos boden = new BlockPos(x, g - t - 1, z);
                if (Math.abs(b) <= 1 && t > 2) {
                    world.setBlockState(boden, Blocks.LAVA.getDefaultState());
                    world.setBlockState(boden.down(), ModBloecke.GLUEHENDES_LAVAGESTEIN.getDefaultState());
                }
            }
            Fx.partikel(world, ModPartikel.DAMPF, p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 3, 1, 0.5, 1, 0.05);
        }
    }

    private void fontaenen() {
        float kraft = 0.75f + 0.25f * MathHelper.sin(alter * 0.05f);
        for (int q : quellen) {
            BlockPos p = linie.get(q);
            double y = p.getY() - 2;
            for (int i = 0; i < 14; i++) {
                double h = (0.9 + random.nextDouble() * 1.1) * kraft;
                Fx.partikelGenau(world, ModPartikel.LAVATROPFEN, p.getX() + 0.5 + random.nextGaussian() * 0.8, y,
                        p.getZ() + 0.5 + random.nextGaussian() * 0.8, random.nextGaussian() * 0.12, h, random.nextGaussian() * 0.12);
            }
            if (random.nextInt(3) == 0) Fx.partikelGenau(world, ModPartikel.RAUCHSAEULE, p.getX() + 0.5, y + 22 * kraft, p.getZ() + 0.5, 0, 0.12, 0);
            for (int i = 0; i < 3; i++) Fx.partikelGenau(world, ModPartikel.FLAMME, p.getX() + 0.5 + random.nextGaussian(), y + 1 + random.nextDouble() * 6,
                    p.getZ() + 0.5 + random.nextGaussian(), random.nextGaussian() * 0.05, 0.25 + random.nextDouble() * 0.3, random.nextGaussian() * 0.05);
            if (random.nextInt(14) == 0) {
                LavabombeEntity b = ModEntities.LAVABOMBE.create(world);
                if (b != null) {
                    b.setPosition(p.getX() + 0.5, y + 2, p.getZ() + 0.5);
                    double w = random.nextDouble() * Math.PI * 2;
                    b.setVelocity(Math.cos(w) * 0.35, 1.0 + random.nextDouble() * 0.6, Math.sin(w) * 0.35);
                    b.setGroesse(0.4f + random.nextFloat() * 0.6f);
                    b.setZerstoerung(zerstoerungAn());
                    world.spawnEntity(b);
                }
            }
        }
        // Lavavorhang auch zwischen den Quellen
        for (int i = 0; i < 10; i++) {
            BlockPos p = linie.get(random.nextInt(linie.size()));
            Fx.partikelGenau(world, ModPartikel.LAVATROPFEN, p.getX() + 0.5, p.getY() - 1, p.getZ() + 0.5,
                    random.nextGaussian() * 0.05, 0.35 + random.nextDouble() * 0.4 * kraft, random.nextGaussian() * 0.05);
        }
        // Lava quillt ueber den Rand, die Umgebung brennt
        if (zerstoerungAn() && alter % 20 == 0) {
            BlockPos p = linie.get(random.nextInt(linie.size()));
            if (world.isAir(p) && random.nextInt(3) == 0) world.setBlockState(p, Blocks.LAVA.getDefaultState());
            BlockPos f = p.add(random.nextInt(15) - 7, 0, random.nextInt(15) - 7);
            f = new BlockPos(f.getX(), Fx.bodenY(world, f.getX(), f.getZ()), f.getZ());
            if (world.isAir(f)) world.setBlockState(f, AbstractFireBlock.getState(world, f));
        }
        Vec3d m = Vec3d.ofCenter(mitte);
        if (alter % 10 == 0) {
            Box box = new Box(m.x - laenge, m.y - 10, m.z - laenge, m.x + laenge, m.y + 30, m.z + laenge);
            for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity)) {
                for (BlockPos p : linie) {
                    if (e.squaredDistanceTo(Vec3d.ofCenter(p)) < 16) {
                        e.setOnFireFor(6);
                        e.damage(world.getDamageSources().lava(), 4f);
                        break;
                    }
                }
            }
        }
    }

    /** Die Lava erstarrt zu schwarzem, noch gluehendem Gestein. */
    private void erstarren() {
        if (!zerstoerungAn()) return;
        for (int n = 0; n < 30; n++) {
            BlockPos p = linie.get(random.nextInt(linie.size()));
            BlockPos q = p.add(random.nextInt(7) - 3, -random.nextInt(9), random.nextInt(7) - 3);
            BlockState s = world.getBlockState(q);
            if (s.isOf(Blocks.LAVA)) {
                world.setBlockState(q, (random.nextInt(3) == 0 ? ModBloecke.GLUEHENDES_LAVAGESTEIN : ModBloecke.LAVAGESTEIN).getDefaultState());
                Fx.partikel(world, ModPartikel.DAMPF, q.getX() + 0.5, q.getY() + 1, q.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.02);
            }
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.SPALTENERUPTION;
    }

    @Override
    public Vec3d getPosition() {
        return Vec3d.ofCenter(mitte);
    }
}
