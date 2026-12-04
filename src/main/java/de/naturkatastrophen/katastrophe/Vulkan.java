package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Vulkan: waechst aus dem Boden (Kegel mit Lavakrater), grollt und bricht dann aus:
 * Rauchsaeule, Asche, Lavabomben, Explosionen und Lavastroeme.
 * Der Vulkan bleibt danach als Berg in der Welt stehen.
 */
public class Vulkan extends Katastrophe {
    private enum Phase { AUFBAU, GROLLEN, AUSBRUCH }

    private static final int KRATER_RADIUS = 3;

    private final BlockPos basis;
    private final int hoehe;
    private final int radius;
    private final int kraterBoden;
    private final int ausbruchDauer;
    private final boolean bauen;

    private final List<int[]> spalten = new ArrayList<>();
    private int spaltenIndex;
    private Phase phase;
    private int phasenStart;
    private int naechsterKnall;
    private int lavastroeme;
    private final List<Bombe> bomben = new ArrayList<>();

    private static final class Bombe {
        double x, y, z, vx, vy, vz;
        int alter;

        Bombe(double x, double y, double z, double vx, double vy, double vz) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
        }
    }

    public Vulkan(ServerWorld world, BlockPos basis) {
        super(world);
        this.basis = basis;
        this.hoehe = 18 + random.nextInt(9);
        this.radius = 13 + random.nextInt(6);
        this.kraterBoden = basis.getY() + hoehe - 3;
        this.ausbruchDauer = 700 + random.nextInt(400); // 35 bis 55 Sekunden
        this.bauen = zerstoerungAn();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) spalten.add(new int[]{dx, dz});
            }
        }
        // Von aussen nach innen bauen: der Berg "waechst" zur Mitte hin
        spalten.sort(Comparator.comparingInt((int[] c) -> -(c[0] * c[0] + c[1] * c[1])));
        this.phase = bauen ? Phase.AUFBAU : Phase.GROLLEN;
    }

    private double kx() { return basis.getX() + 0.5; }
    private double kz() { return basis.getZ() + 0.5; }
    private double ky() { return bauen ? kraterBoden + 1.5 : basis.getY() + 0.5; }

    @Override
    protected void tickIntern() {
        bombenBewegen();
        switch (phase) {
            case AUFBAU -> aufbauen();
            case GROLLEN -> grollen();
            case AUSBRUCH -> ausbrechen();
        }
    }

    private void naechstePhase(Phase neu) {
        phase = neu;
        phasenStart = alter;
    }

    // ---------------- Aufbau ----------------

    private void aufbauen() {
        for (int i = 0; i < 14 && spaltenIndex < spalten.size(); i++) {
            spalteBauen(spalten.get(spaltenIndex++));
        }
        double fortschritt = spaltenIndex / (double) spalten.size();
        if (alter % 3 == 0) {
            Fx.partikel(world, ParticleTypes.LARGE_SMOKE, kx(), basis.getY() + hoehe * fortschritt, kz(),
                    10, radius * 0.4, 2, radius * 0.4, 0.02);
        }
        if (alter % 20 == 0) Fx.ton(world, kx(), basis.getY(), kz(), SoundEvents.ENTITY_GENERIC_EXPLODE, 2f, 0.4f);
        spielerWackeln(0.3f);
        if (spaltenIndex >= spalten.size()) naechstePhase(Phase.GROLLEN);
    }

    private void spalteBauen(int[] c) {
        int dx = c[0], dz = c[1];
        int x = basis.getX() + dx, z = basis.getZ() + dz;
        if (!Fx.geladen(world, x, z)) return;

        double d = Math.sqrt(dx * dx + dz * dz);
        int oben;
        if (d <= KRATER_RADIUS) {
            oben = kraterBoden;
        } else {
            double t = 1.0 - (d - KRATER_RADIUS) / (radius - KRATER_RADIUS);
            oben = basis.getY() + (int) Math.round(hoehe * Math.pow(t, 1.4) + (random.nextDouble() - 0.5) * 1.6);
            if (d <= KRATER_RADIUS + 2.5) oben = Math.max(oben, kraterBoden + 2); // Kraterrand
        }

        int start = world.getTopY(Heightmap.Type.OCEAN_FLOOR, x, z);
        for (int y = start; y <= oben; y++) {
            BlockPos p = new BlockPos(x, y, z);
            BlockState s = world.getBlockState(p);
            boolean ueberschreibbar = s.isAir() || s.isReplaceable() || !s.getFluidState().isEmpty()
                    || s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.LOGS);
            if (ueberschreibbar && world.getBlockEntity(p) == null) {
                world.setBlockState(p, gestein(y, oben, d), Block.NOTIFY_LISTENERS);
            }
        }
        // Lavasee im Krater
        if (d <= KRATER_RADIUS) {
            BlockPos lava = new BlockPos(x, kraterBoden + 1, z);
            if (world.isAir(lava) || world.getBlockState(lava).isReplaceable()) {
                world.setBlockState(lava, Blocks.LAVA.getDefaultState());
            }
        }
    }

    private BlockState gestein(int y, int oben, double d) {
        int r = random.nextInt(100);
        if (y >= oben - 1 && d < KRATER_RADIUS + 4 && r < 40) return Blocks.MAGMA_BLOCK.getDefaultState();
        if (r < 30) return Blocks.BASALT.getDefaultState();
        if (r < 58) return Blocks.BLACKSTONE.getDefaultState();
        if (r < 72) return Blocks.TUFF.getDefaultState();
        if (r < 86) return Blocks.COBBLED_DEEPSLATE.getDefaultState();
        if (r < 95) return Blocks.SMOOTH_BASALT.getDefaultState();
        return Blocks.MAGMA_BLOCK.getDefaultState();
    }

    // ---------------- Grollen ----------------

    private void grollen() {
        Fx.partikel(world, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, kx(), ky(), kz(), 3, 1.5, 0.5, 1.5, 0.02);
        if (alter % 10 == 0) Fx.ton(world, kx(), ky(), kz(), SoundEvents.BLOCK_LAVA_AMBIENT, 4f, 0.5f);
        if (alter % 25 == 0) Fx.ton(world, kx(), ky(), kz(), SoundEvents.ENTITY_GENERIC_EXPLODE, 3f, 0.3f);
        spielerWackeln(0.5f);
        if (alter - phasenStart > 100) {
            naechstePhase(Phase.AUSBRUCH);
            grosserKnall();
        }
    }

    // ---------------- Ausbruch ----------------

    private void ausbrechen() {
        if (alter - phasenStart > ausbruchDauer) {
            if (bomben.isEmpty()) stoppen();
            return;
        }
        double kx = kx(), ky = ky(), kz = kz();
        Fx.partikel(world, ParticleTypes.LAVA, kx, ky, kz, 6, 1.0, 0.3, 1.0, 0.0);
        Fx.partikel(world, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, kx, ky + 1, kz, 4, 1.5, 1.0, 1.5, 0.03);
        Fx.partikel(world, ParticleTypes.LARGE_SMOKE, kx, ky + 3, kz, 10, 1.5, 3.0, 1.5, 0.08);
        Fx.partikel(world, ParticleTypes.FLAME, kx, ky, kz, 8, 1.2, 0.5, 1.2, 0.08);
        if (alter % 2 == 0) Fx.partikel(world, ParticleTypes.ASH, kx, ky - 5, kz, 40, 30, 10, 30, 0.0);

        if (random.nextInt(4) == 0) bombenWerfen(1);
        if (alter >= naechsterKnall) grosserKnall();

        if (alter % 7 == 0) Fx.ton(world, kx, ky, kz, SoundEvents.BLOCK_LAVA_POP, 3f, 0.6f);
        if (alter % 20 == 0) Fx.ton(world, kx, ky, kz, SoundEvents.BLOCK_LAVA_AMBIENT, 5f, 0.4f);
        spielerWackeln(0.35f);

        if (bauen && alter % 120 == 0 && lavastroeme < 5) lavastrom();
    }

    private void grosserKnall() {
        double kx = kx(), ky = ky(), kz = kz();
        Fx.partikel(world, ParticleTypes.EXPLOSION_EMITTER, kx, ky + 1, kz, 1, 0, 0, 0, 0);
        Fx.partikel(world, ParticleTypes.LAVA, kx, ky, kz, 40, 2, 1, 2, 0);
        Fx.ton(world, kx, ky, kz, SoundEvents.ENTITY_GENERIC_EXPLODE, 8f, 0.5f);
        Fx.ton(world, kx, ky, kz, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 6f, 0.6f);
        bombenWerfen(6 + random.nextInt(6));
        naechsterKnall = alter + 80 + random.nextInt(120);
    }

    private void lavastrom() {
        double a = random.nextDouble() * Math.PI * 2;
        int x = basis.getX() + (int) Math.round(Math.cos(a) * (KRATER_RADIUS + 1.5));
        int z = basis.getZ() + (int) Math.round(Math.sin(a) * (KRATER_RADIUS + 1.5));
        if (!Fx.geladen(world, x, z)) return;
        BlockPos p = new BlockPos(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z), z);
        if (world.isAir(p)) {
            world.setBlockState(p, Blocks.LAVA.getDefaultState()); // fliesst den Hang hinunter
            lavastroeme++;
        }
    }

    // ---------------- Lavabomben ----------------

    private void bombenWerfen(int anzahl) {
        for (int i = 0; i < anzahl; i++) {
            bomben.add(new Bombe(
                    kx() + random.nextGaussian() * 0.8, ky() + 1, kz() + random.nextGaussian() * 0.8,
                    random.nextGaussian() * 0.3, 1.1 + random.nextDouble() * 0.7, random.nextGaussian() * 0.3));
        }
    }

    private void bombenBewegen() {
        Iterator<Bombe> it = bomben.iterator();
        while (it.hasNext()) {
            Bombe b = it.next();
            b.alter++;
            double ax = b.x, ay = b.y, az = b.z;
            b.vy -= 0.05;
            b.vx *= 0.99;
            b.vz *= 0.99;
            b.x += b.vx;
            b.y += b.vy;
            b.z += b.vz;

            Fx.partikel(world, ParticleTypes.FLAME, b.x, b.y, b.z, 2, 0.1, 0.1, 0.1, 0.01);
            Fx.partikel(world, ParticleTypes.LARGE_SMOKE, ax, ay, az, 1, 0.05, 0.05, 0.05, 0.0);
            if (b.alter % 4 == 0) Fx.partikel(world, ParticleTypes.LAVA, b.x, b.y, b.z, 1, 0, 0, 0, 0);

            BlockPos p = BlockPos.ofFloored(b.x, b.y, b.z);
            if (b.alter > 400 || b.y < world.getBottomY() || !Fx.geladen(world, p.getX(), p.getZ())) {
                it.remove();
                continue;
            }
            BlockState s = world.getBlockState(p);
            if (!s.getFluidState().isEmpty() && !s.getFluidState().isIn(FluidTags.LAVA)) {
                // ins Wasser gefallen: zischt und dampft
                Fx.partikel(world, ParticleTypes.CLOUD, b.x, b.y + 0.5, b.z, 12, 0.5, 0.3, 0.5, 0.05);
                Fx.ton(world, b.x, b.y, b.z, SoundEvents.BLOCK_FIRE_EXTINGUISH, 1.5f, 1.0f);
                it.remove();
                continue;
            }
            if (!s.isAir() && !s.isReplaceable()) {
                einschlag(b, p, BlockPos.ofFloored(ax, ay, az));
                it.remove();
            }
        }
    }

    private void einschlag(Bombe b, BlockPos treffer, BlockPos davor) {
        Fx.partikel(world, ParticleTypes.EXPLOSION, b.x, b.y, b.z, 1, 0, 0, 0, 0);
        Fx.partikel(world, ParticleTypes.LAVA, b.x, b.y + 0.5, b.z, 8, 0.5, 0.3, 0.5, 0);
        Fx.ton(world, b.x, b.y, b.z, SoundEvents.ENTITY_GENERIC_EXPLODE, 1.5f, 1.3f);

        Box box = new Box(b.x - 3, b.y - 3, b.z - 3, b.x + 3, b.y + 3, b.z + 3);
        for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
            e.setOnFireFor(5);
            e.damage(world.getDamageSources().inFire(), 4.0f);
        }

        if (zerstoerungAn()) {
            if (Fx.zerstoerbar(world, treffer, world.getBlockState(treffer), 3f)) {
                world.setBlockState(treffer, Blocks.MAGMA_BLOCK.getDefaultState());
            }
            for (int i = 0; i < 4; i++) {
                BlockPos f = davor.add(random.nextInt(3) - 1, random.nextInt(2), random.nextInt(3) - 1);
                BlockPos unter = f.down();
                if (world.isAir(f) && world.getBlockState(unter).isSideSolidFullSquare(world, unter, Direction.UP)) {
                    world.setBlockState(f, AbstractFireBlock.getState(world, f));
                }
            }
        }
    }

    private void spielerWackeln(float staerke) {
        double reichweite = radius + 30;
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            if (spieler.isSpectator() || !spieler.isOnGround()) continue;
            double dx = spieler.getX() - kx(), dz = spieler.getZ() - kz();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > reichweite || alter % 2 != 0) continue;
            double f = staerke * (1 - dist / reichweite);
            schubsen(spieler, (random.nextDouble() - 0.5) * 0.2 * f, random.nextDouble() * 0.06 * f,
                    (random.nextDouble() - 0.5) * 0.2 * f);
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.VULKAN;
    }

    @Override
    public Vec3d getPosition() {
        return Vec3d.ofCenter(basis);
    }
}
