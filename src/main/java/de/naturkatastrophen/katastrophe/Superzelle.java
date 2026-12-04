package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.KatastrophenManager;
import de.naturkatastrophen.entity.HagelkornEntity;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Superzellen-Gewitter: gruenlich-dunkler Himmel, rotierende Wolkenbasis, Blitzeinschlaege in Baeume und
 * hohe Punkte, Fallboeen, die alles flachdruecken, Hagelschauer und manchmal ein Tornado.
 */
public class Superzelle extends Katastrophe {
    private double x, z;
    private final double dirX, dirZ;
    private final int dauer;
    private int naechsterBlitz = 220;
    private int naechsteBoee = 500;
    private int hagelBis;
    private boolean tornadoVersucht;

    public Superzelle(ServerWorld world, Vec3d ziel, double winkel) {
        super(world);
        this.dirX = Math.cos(winkel);
        this.dirZ = Math.sin(winkel);
        this.x = ziel.x - dirX * 70;
        this.z = ziel.z - dirZ * 70;
        this.dauer = 3400 + random.nextInt(800);
        wetter(WetterTyp.SUPERZELLE, x, z, 175f);
        world.setWeather(0, dauer + 1200, true, true);
        voegelFliehen(ziel, 4);
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer) {
            stoppen();
            return;
        }
        x += dirX * 0.06;
        z += dirZ * 0.06;
        float s = MathHelper.clamp(alter / 350f, 0, 1) * MathHelper.clamp((dauer - alter) / 400f, 0, 1);
        if (wetter != null) {
            wetter.setzen(x, z, s);
            wetter.wind(dirX * 0.18, dirZ * 0.18);
        }
        if (alter % 200 == 1) world.setWeather(0, 3000, true, true);
        if (alter % 120 == 0) tiereFliehen(new Vec3d(x, 64, z), 120);

        // Boeiger Wind in der ganzen Zelle
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            double dx = spieler.getX() - x, dz = spieler.getZ() - z;
            if (dx * dx + dz * dz > 175 * 175) continue;
            if (world.isSkyVisible(spieler.getBlockPos().up()) && random.nextInt(3) == 0) {
                double b = 0.1 + random.nextDouble() * 0.25 * s;
                Fx.windSchieben(spieler, dirX * b, dirZ * b, 0.05);
            }
        }

        if (s > 0.6f && alter >= naechsterBlitz) {
            blitzeinschlag();
            naechsterBlitz = alter + 25 + random.nextInt(70);
        }
        if (s > 0.7f && alter >= naechsteBoee) {
            fallboee();
            naechsteBoee = alter + 320 + random.nextInt(260);
            if (random.nextInt(2) == 0) hagelBis = alter + 160 + random.nextInt(120);
        }
        if (alter < hagelBis) hagel();

        if (!tornadoVersucht && alter > dauer * 0.42) {
            tornadoVersucht = true;
            ServerPlayerEntity sp = world.getRandomAlivePlayer();
            if (sp != null && random.nextFloat() < 0.45f) {
                double a = Math.atan2(sp.getZ() - z, sp.getX() - x) + Math.PI + random.nextGaussian() * 0.4;
                Vec3d start = sp.getPos().add(Math.cos(a) * 60, 0, Math.sin(a) * 60);
                if (Fx.geladen(world, MathHelper.floor(start.x), MathHelper.floor(start.z))) {
                    int form = random.nextBoolean() ? TornadoEntity.KEGEL : TornadoEntity.KEIL;
                    KatastrophenManager.hinzufuegen(new Tornado(world, start, a + Math.PI, sp.getUuid(), form, 1.0f));
                }
            }
        }
    }

    /** Blitze schlagen bevorzugt in hohe Punkte ein (Baeume, Tuerme). */
    private void blitzeinschlag() {
        ServerPlayerEntity sp = world.getRandomAlivePlayer();
        if (sp == null) return;
        BlockPos beste = null;
        int besteHoehe = Integer.MIN_VALUE;
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = 12 + random.nextDouble() * 70;
            int bx = MathHelper.floor(sp.getX() + Math.cos(a) * d), bz = MathHelper.floor(sp.getZ() + Math.sin(a) * d);
            if (!Fx.geladen(world, bx, bz)) continue;
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
            if (y > besteHoehe) {
                besteHoehe = y;
                beste = new BlockPos(bx, y, bz);
            }
        }
        if (beste == null) return;
        LightningEntity blitz = EntityType.LIGHTNING_BOLT.create(world);
        if (blitz == null) return;
        blitz.refreshPositionAfterTeleport(beste.getX() + 0.5, beste.getY(), beste.getZ() + 0.5);
        blitz.setCosmetic(!zerstoerungAn());
        world.spawnEntity(blitz);
        Fx.ton(world, beste.getX(), beste.getY() + 20, beste.getZ(), ModSounds.DONNER, 8f, 0.9f + random.nextFloat() * 0.2f);
    }

    /** Fallboee: kalte Luft stuerzt herab und breitet sich am Boden explosionsartig aus. */
    private void fallboee() {
        ServerPlayerEntity sp = world.getRandomAlivePlayer();
        if (sp == null) return;
        double a = random.nextDouble() * Math.PI * 2, d = 12 + random.nextDouble() * 30;
        double mx = sp.getX() + Math.cos(a) * d, mz = sp.getZ() + Math.sin(a) * d;
        int by = Fx.bodenY(world, MathHelper.floor(mx), MathHelper.floor(mz));
        Vec3d mitte = new Vec3d(mx, by, mz);
        Fx.ton(world, mx, by + 5, mz, ModSounds.WIND, 10f, 0.7f);
        Fx.wackeln(world, mitte, 60, 0.5f, ModNetz.ART_SONSTIGES);
        for (int i = 0; i < 70; i++) {
            double w = i / 70.0 * Math.PI * 2;
            Fx.partikelGenau(world, ModPartikel.STAUB, mx + Math.cos(w) * 3, by + 0.5, mz + Math.sin(w) * 3,
                    Math.cos(w) * 0.9, 0.04, Math.sin(w) * 0.9);
        }
        double r = 30;
        Box box = new Box(mx - r, by - 6, mz - r, mx + r, by + 20, mz + r);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator() && !(e instanceof TornadoEntity))) {
            Vec3d weg = new Vec3d(e.getX() - mx, 0, e.getZ() - mz);
            double dd = weg.length();
            if (dd > r || dd < 0.1) continue;
            Vec3d st = weg.normalize().multiply(1.3 * (1 - dd / r));
            schubsen(e, st.x, 0.15, st.z);
        }
        if (!zerstoerungAn()) return;
        for (int i = 0; i < 160; i++) {
            double w = random.nextDouble() * Math.PI * 2, rr = Math.sqrt(random.nextDouble()) * r;
            int bx = MathHelper.floor(mx + Math.cos(w) * rr), bz = MathHelper.floor(mz + Math.sin(w) * rr);
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos p = new BlockPos(bx, world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1, bz);
            BlockState st = world.getBlockState(p);
            if (st.isIn(BlockTags.LEAVES) || st.isIn(BlockTags.CROPS) || st.isIn(BlockTags.FLOWERS)
                    || (st.isReplaceable() && !st.isAir() && st.getFluidState().isEmpty())) {
                world.breakBlock(p, false);
            }
        }
    }

    private void hagel() {
        for (ServerPlayerEntity sp : world.getPlayers()) {
            if (sp.squaredDistanceTo(x, sp.getY(), z) > 150 * 150 || random.nextInt(2) == 0) continue;
            int bx = MathHelper.floor(sp.getX() + random.nextGaussian() * 14);
            int bz = MathHelper.floor(sp.getZ() + random.nextGaussian() * 14);
            if (!Fx.geladen(world, bx, bz)) continue;
            HagelkornEntity h = ModEntities.HAGELKORN.create(world);
            if (h == null) continue;
            h.setPosition(bx + 0.5, Math.max(sp.getY() + 28, world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz) + 6), bz + 0.5);
            h.setVelocity(dirX * 0.2, -1.1, dirZ * 0.2);
            h.setGroesse(0.12f + random.nextFloat() * 0.25f);
            h.setZerstoerung(zerstoerungAn());
            world.spawnEntity(h);
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.SUPERZELLE;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x, 64, z);
    }
}
