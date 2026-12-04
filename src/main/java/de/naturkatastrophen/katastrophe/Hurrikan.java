package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.KatastrophenManager;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LightningEntity;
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
 * Hurrikan: ein riesiges, sich drehendes Sturmsystem zieht ueber das Land. Aussen Regenbaender,
 * innen die Augenwand mit Orkanboeen, in der Mitte das ruhige, klare Auge. Laub wird abgerissen,
 * Baeume knicken um, Fenster zerbersten, an der Kueste peitscht die Gischt.
 */
public class Hurrikan extends Katastrophe {
    private static final float RADIUS = 300f;
    private static final float RMAX = 62f;   // Radius der staerksten Winde (Augenwand)
    private static final float AUGE = 24f;

    private double x, z;
    private final double dirX, dirZ;
    private final int dauer;
    private boolean tornadoGestartet;

    public Hurrikan(ServerWorld world, Vec3d ziel, double winkel) {
        super(world);
        this.dirX = Math.cos(winkel);
        this.dirZ = Math.sin(winkel);
        this.x = ziel.x - dirX * 260;
        this.z = ziel.z - dirZ * 260;
        this.dauer = 4400 + random.nextInt(800);
        wetter(WetterTyp.HURRIKAN, x, z, RADIUS).extra = AUGE;
        world.setWeather(0, dauer + 1200, true, true);
        voegelFliehen(ziel, 6);
    }

    /** Windvektor (Bloecke/Tick) an einer Stelle: Drehung gegen den Uhrzeigersinn plus Einstroemen. */
    private Vec3d windBei(double px, double pz, float s) {
        double dx = px - x, dz = pz - z;
        double r = Math.sqrt(dx * dx + dz * dz);
        if (r > RADIUS || r < 0.01) return Vec3d.ZERO;
        double v = 0.62 * s * (r < RMAX ? r / RMAX : Math.pow(RMAX / r, 0.6));
        if (r < AUGE) v *= Math.pow(r / AUGE, 2.5);
        v *= Math.min(1, (RADIUS - r) / 60);
        double ux = dx / r, uz = dz / r;
        double tx = uz, tz = -ux;
        return new Vec3d((tx * 0.85 - ux * 0.3) * v, 0, (tz * 0.85 - uz * 0.3) * v);
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer) {
            stoppen();
            return;
        }
        x += dirX * 0.12;
        z += dirZ * 0.12;
        float s = MathHelper.clamp(alter / 400f, 0, 1) * MathHelper.clamp((dauer - alter) / 400f, 0, 1);
        if (wetter != null) {
            wetter.setzen(x, z, s);
            wetter.extra = AUGE;
            wetter.wind(dirX * 0.1, dirZ * 0.1);
        }
        if (alter % 200 == 1) world.setWeather(0, 3000, true, true);

        for (ServerPlayerEntity spieler : world.getPlayers()) {
            double dx = spieler.getX() - x, dz = spieler.getZ() - z;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > RADIUS) continue;
            Vec3d w = windBei(spieler.getX(), spieler.getZ(), s);
            double staerke = w.length();
            double boee = 0.7 + 0.6 * random.nextDouble();
            if (world.isSkyVisible(spieler.getBlockPos().up())) {
                Fx.windSchieben(spieler, w.x * boee, w.z * boee, 0.07);
                if (staerke > 0.42 && alter % 50 == 0) spieler.damage(world.getDamageSources().generic(), 1.0f);
            }
            if (alter % 3 == 0) Fx.wackeln(world, spieler.getPos(), 1, (float) Math.min(0.5, staerke * 0.8), ModNetz.ART_SONSTIGES);
            if (staerke > 0.08) umgebung(spieler, w, staerke);
        }
        // Tiere und lose Gegenstaende werden mitgerissen
        if (alter % 2 == 0) {
            for (ServerPlayerEntity spieler : world.getPlayers()) {
                Box box = spieler.getBoundingBox().expand(48, 16, 48);
                for (Entity e : world.getOtherEntities(spieler, box, e -> !(e instanceof TornadoEntity) && !e.isSpectator())) {
                    if (!world.isSkyVisible(e.getBlockPos().up())) continue;
                    Vec3d w = windBei(e.getX(), e.getZ(), s);
                    Fx.windSchieben(e, w.x * 1.2, w.z * 1.2, e instanceof LivingEntity ? 0.08 : 0.2);
                }
            }
        }
        if (random.nextInt(160) == 0) blitz();
        if (alter % 150 == 0) tiereFliehen(new Vec3d(x, 64, z), 200);

        // In den Regenbaendern bilden sich manchmal Tornados
        if (!tornadoGestartet && s > 0.8f && alter > dauer * 0.35 && random.nextInt(900) == 0) {
            ServerPlayerEntity sp = world.getRandomAlivePlayer();
            if (sp != null && sp.squaredDistanceTo(x, sp.getY(), z) < RADIUS * RADIUS) {
                double a = random.nextDouble() * Math.PI * 2;
                Vec3d start = sp.getPos().add(Math.cos(a) * 70, 0, Math.sin(a) * 70);
                if (Fx.geladen(world, MathHelper.floor(start.x), MathHelper.floor(start.z))) {
                    KatastrophenManager.hinzufuegen(new Tornado(world, start, a + Math.PI, sp.getUuid(),
                            TornadoEntity.SEIL, 0.9f));
                    tornadoGestartet = true;
                }
            }
        }
    }

    private void umgebung(ServerPlayerEntity spieler, Vec3d w, double staerke) {
        // fliegende Truemmer und Gischt
        for (int i = 0; i < 3; i++) {
            double px = spieler.getX() + random.nextGaussian() * 18, pz = spieler.getZ() + random.nextGaussian() * 18;
            int bx = MathHelper.floor(px), bz = MathHelper.floor(pz);
            if (!Fx.geladen(world, bx, bz)) continue;
            int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
            BlockState oben = world.getBlockState(new BlockPos(bx, top - 1, bz));
            if (oben.isOf(Blocks.WATER)) {
                Fx.partikelGenau(world, ModPartikel.WASSERNEBEL, px, top + 0.3, pz, w.x * 1.5, 0.05 + random.nextDouble() * 0.1, w.z * 1.5);
            } else if (random.nextInt(3) == 0) {
                Fx.partikelGenau(world, ModPartikel.TRUEMMER, px, top + 1 + random.nextDouble() * 4, pz, w.x * 2, 0.05, w.z * 2);
            }
        }
        if (!zerstoerungAn() || staerke < 0.2) return;
        int versuche = (int) (staerke * 10);
        for (int i = 0; i < versuche; i++) {
            int bx = MathHelper.floor(spieler.getX() + random.nextGaussian() * 30);
            int bz = MathHelper.floor(spieler.getZ() + random.nextGaussian() * 30);
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos p = new BlockPos(bx, world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1, bz);
            BlockState st = world.getBlockState(p);
            if (st.isIn(BlockTags.LEAVES) || (st.isReplaceable() && st.getFluidState().isEmpty() && !st.isAir())
                    || st.isIn(BlockTags.FLOWERS) || st.isIn(BlockTags.CROPS)) {
                world.breakBlock(p, false);
            } else if (st.getBlock() instanceof PaneBlock || st.isIn(BlockTags.IMPERMEABLE)) {
                if (random.nextInt(4) == 0) world.breakBlock(p, false);
            }
        }
        // Baeume knicken um
        if (staerke > 0.38 && random.nextInt(40) == 0) baumUmknicken(spieler, w);
    }

    private void baumUmknicken(ServerPlayerEntity spieler, Vec3d w) {
        int bx = MathHelper.floor(spieler.getX() + random.nextGaussian() * 25);
        int bz = MathHelper.floor(spieler.getZ() + random.nextGaussian() * 25);
        if (!Fx.geladen(world, bx, bz)) return;
        BlockPos p = new BlockPos(bx, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, bx, bz) - 1, bz);
        if (!world.getBlockState(p).isIn(BlockTags.LOGS)) return;
        int hoehe = 0;
        BlockPos stamm = p;
        while (hoehe < 10 && world.getBlockState(stamm).isIn(BlockTags.LOGS)) {
            stamm = stamm.down();
            hoehe++;
        }
        for (int i = 0; i < hoehe; i++) {
            BlockPos q = p.down(i);
            BlockState st = world.getBlockState(q);
            if (!st.isIn(BlockTags.LOGS)) break;
            FallingBlockEntity f = FallingBlockEntity.spawnFromBlock(world, q, st);
            double hebel = (hoehe - i) / (double) hoehe;
            f.setVelocity(w.x * 2.2 * hebel, 0.15 + 0.15 * hebel, w.z * 2.2 * hebel);
            f.velocityModified = true;
            f.setHurtEntities(2f, 15);
        }
    }

    private void blitz() {
        ServerPlayerEntity sp = world.getRandomAlivePlayer();
        if (sp == null || sp.squaredDistanceTo(x, sp.getY(), z) > RADIUS * RADIUS) return;
        double a = random.nextDouble() * Math.PI * 2, d = 40 + random.nextDouble() * 90;
        int bx = MathHelper.floor(sp.getX() + Math.cos(a) * d), bz = MathHelper.floor(sp.getZ() + Math.sin(a) * d);
        if (!Fx.geladen(world, bx, bz)) return;
        LightningEntity blitz = EntityType.LIGHTNING_BOLT.create(world);
        if (blitz == null) return;
        blitz.refreshPositionAfterTeleport(bx + 0.5, world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz), bz + 0.5);
        blitz.setCosmetic(true);
        world.spawnEntity(blitz);
    }

    @Override
    public Typ getTyp() {
        return Typ.HURRIKAN;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x, 64, z);
    }
}
