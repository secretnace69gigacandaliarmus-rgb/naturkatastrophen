package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.KatastrophenManager;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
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
 * Waldbrand: die Feuerfront frisst sich mit dem Wind durch Wald und Wiese, Funkenflug entzuendet neue
 * Brandherde vor der Front, eine riesige Rauchsaeule faerbt den Himmel orange. Zurueck bleiben verkohlte
 * Staemme, verbrannte Erde und Asche. (Kontrolliert: kein unkontrolliertes Vanilla-Feuer.)
 */
public class Waldbrand extends Katastrophe {
    private static final int MAX_BRENNEND = 1400;
    private static final int[][] NACHBARN = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private final BlockPos start;
    private final double windX, windZ;
    private final int maxDauer;
    private final int maxRadius;
    /** brennende Spalten -> Tick, an dem sie ausgebrannt sind */
    private final Map<Long, Integer> brennend = new HashMap<>();
    private final Set<Long> erledigt = new HashSet<>();
    private boolean feuerwirbel;

    public Waldbrand(ServerWorld world, BlockPos start) {
        super(world);
        this.start = start;
        double a = random.nextDouble() * Math.PI * 2;
        this.windX = Math.cos(a);
        this.windZ = Math.sin(a);
        this.maxDauer = 4800 + random.nextInt(1200);
        this.maxRadius = 110;
        for (int i = 0; i < 6; i++) {
            entzuenden(start.getX() + random.nextInt(5) - 2, start.getZ() + random.nextInt(5) - 2);
        }
        wetter(WetterTyp.RAUCH, start.getX(), start.getZ(), 90f);
        voegelFliehen(Vec3d.ofCenter(start), 4);
    }

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    /** Wie gut brennt diese Spalte? 1 = Wald, 0.5 = Wiese, 0 = gar nicht. */
    private float brennbar(int x, int z) {
        if (!Fx.geladen(world, x, z)) return 0;
        int top = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
        BlockPos.Mutable p = new BlockPos.Mutable(x, top, z);
        for (int i = 0; i < 16; i++) {
            BlockState s = world.getBlockState(p);
            if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.PLANKS)) return 1f;
            if (s.isOf(Blocks.GRASS) || s.isOf(Blocks.TALL_GRASS) || s.isOf(Blocks.FERN) || s.isOf(Blocks.LARGE_FERN)
                    || s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.DEAD_BUSH) || s.isOf(Blocks.HAY_BLOCK)) return 0.6f;
            if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.PODZOL)) return 0.25f;
            if (!s.isAir()) return 0;
            p.move(0, -1, 0);
        }
        return 0;
    }

    private void entzuenden(int x, int z) {
        long k = key(x, z);
        if (brennend.containsKey(k) || erledigt.contains(k) || brennend.size() >= MAX_BRENNEND) return;
        if ((x - start.getX()) * (x - start.getX()) + (z - start.getZ()) * (z - start.getZ()) > maxRadius * maxRadius) return;
        float b = brennbar(x, z);
        if (b <= 0) {
            erledigt.add(k);
            return;
        }
        brennend.put(k, alter + (int) (90 + 160 * b + random.nextInt(80)));
    }

    @Override
    protected void tickIntern() {
        if (brennend.isEmpty() || alter > maxDauer) {
            stoppen();
            return;
        }
        List<Long> liste = new ArrayList<>(brennend.keySet());
        double sx = 0, sz = 0;
        for (long k : liste) {
            int x = (int) (k >> 32), z = (int) k;
            sx += x;
            sz += z;
            if ((x * 31 + z * 17 + alter) % 5 == 0) ausbreiten(x, z);
            if (brennend.get(k) <= alter) {
                ausbrennen(x, z);
                brennend.remove(k);
                erledigt.add(k);
            }
        }
        double mx = sx / liste.size(), mz = sz / liste.size();
        if (wetter != null) {
            float r = 70 + (float) Math.min(140, Math.sqrt(liste.size()) * 6);
            wetter.radius = r;
            wetter.setzen(mx + windX * 30, mz + windZ * 30, MathHelper.clamp(liste.size() / 60f, 0.25f, 1f));
            wetter.wind(windX * 0.15, windZ * 0.15);
        }
        effekte(liste);
        if (alter % 120 == 0) tiereFliehen(new Vec3d(mx, 64, mz), 90);

        // Bei grossen Braenden kann sich ein Feuerwirbel bilden
        if (!feuerwirbel && liste.size() > 250 && random.nextInt(700) == 0) {
            long k = liste.get(random.nextInt(liste.size()));
            Vec3d p = new Vec3d((int) (k >> 32) + 0.5, 0, (int) k + 0.5);
            KatastrophenManager.hinzufuegen(new Tornado(world, p, Math.atan2(windZ, windX), null, TornadoEntity.FEUER, 1.0f));
            feuerwirbel = true;
        }
    }

    private void ausbreiten(int x, int z) {
        for (int[] n : NACHBARN) {
            double rlaenge = Math.sqrt(n[0] * n[0] + n[1] * n[1]);
            double mitWind = (n[0] * windX + n[1] * windZ) / rlaenge;
            double chance = 0.22 * (0.35 + 1.4 * Math.max(0, mitWind));
            if (random.nextDouble() < chance) entzuenden(x + n[0], z + n[1]);
        }
        // Funkenflug: Glut fliegt mit dem Wind und entzuendet vor der Front neue Brandherde
        if (random.nextInt(60) == 0) {
            double d = 6 + random.nextDouble() * 18;
            entzuenden(MathHelper.floor(x + windX * d + random.nextGaussian() * 3),
                    MathHelper.floor(z + windZ * d + random.nextGaussian() * 3));
        }
    }

    private void ausbrennen(int x, int z) {
        if (!zerstoerungAn() || !Fx.geladen(world, x, z)) return;
        int top = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1;
        BlockPos.Mutable p = new BlockPos.Mutable(x, top, z);
        for (int i = 0; i < 24; i++) {
            BlockState s = world.getBlockState(p);
            if (s.isIn(BlockTags.LEAVES) || s.isOf(Blocks.GRASS) || s.isOf(Blocks.TALL_GRASS) || s.isOf(Blocks.FERN)
                    || s.isOf(Blocks.LARGE_FERN) || s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.DEAD_BUSH) || s.isIn(BlockTags.FIRE)
                    || s.isOf(Blocks.VINE)) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
            } else if (s.isIn(BlockTags.LOGS)) {
                BlockState kohle = ModBloecke.VERKOHLTER_STAMM.getDefaultState();
                if (s.contains(PillarBlock.AXIS)) kohle = kohle.with(PillarBlock.AXIS, s.get(PillarBlock.AXIS));
                world.setBlockState(p, kohle, 2);
            } else if (s.isIn(BlockTags.PLANKS) && random.nextBoolean()) {
                world.setBlockState(p, ModBloecke.VERKOHLTER_STAMM.getDefaultState(), 2);
            } else if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.PODZOL) || s.isOf(Blocks.DIRT)) {
                world.setBlockState(p, ModBloecke.VERBRANNTE_ERDE.getDefaultState(), 2);
                BlockPos drauf = p.up();
                if (random.nextInt(3) == 0 && world.isAir(drauf)) {
                    world.setBlockState(drauf, ModBloecke.VULKANASCHE.getDefaultState(), 2);
                }
                break;
            } else if (!s.isAir()) {
                break;
            }
            p.move(0, -1, 0);
        }
    }

    private void effekte(List<Long> liste) {
        int sichtbar = 0;
        for (int i = 0; i < 40 && !liste.isEmpty(); i++) {
            long k = liste.get(random.nextInt(liste.size()));
            int x = (int) (k >> 32), z = (int) k;
            if (!Fx.geladen(world, x, z)) continue;
            ServerPlayerEntity nah = null;
            for (ServerPlayerEntity sp : world.getPlayers()) {
                if (sp.squaredDistanceTo(x, sp.getY(), z) < 140 * 140) nah = sp;
            }
            if (nah == null) continue;
            sichtbar++;
            int top = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);
            Fx.partikel(world, ModPartikel.FLAMME, x + 0.5, top - 0.5, z + 0.5, 3, 0.6, 0.8, 0.6, 0.03);
            if (i % 3 == 0) {
                Fx.partikelGenau(world, ModPartikel.RAUCHSAEULE, x + 0.5, top + 2, z + 0.5,
                        windX * 0.06 + random.nextGaussian() * 0.02, 0.25 + random.nextDouble() * 0.2,
                        windZ * 0.06 + random.nextGaussian() * 0.02);
            }
            if (i % 2 == 0) {
                Fx.partikelGenau(world, ModPartikel.GLUT, x + 0.5, top + 1, z + 0.5,
                        windX * 0.3 + random.nextGaussian() * 0.08, 0.3 + random.nextDouble() * 0.3,
                        windZ * 0.3 + random.nextGaussian() * 0.08);
            }
            if (i == 0 && alter % 20 == 0) Fx.ton(world, x, top, z, ModSounds.FEUER, 5f, 0.9f + random.nextFloat() * 0.2f);
            // Wesen im Feuer brennen
            if (i % 4 == 0) {
                Box box = new Box(x - 1.5, top - 12, z - 1.5, x + 2.5, top + 3, z + 2.5);
                for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
                    e.setOnFireFor(6);
                }
            }
        }
        if (sichtbar == 0 && alter % 40 == 0) {
            long k = liste.get(random.nextInt(liste.size()));
            Fx.ton(world, (int) (k >> 32), 70, (int) k, ModSounds.FEUER, 6f, 0.8f);
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.WALDBRAND;
    }

    @Override
    public Vec3d getPosition() {
        if (brennend.isEmpty()) return Vec3d.ofCenter(start);
        long k = brennend.keySet().iterator().next();
        return new Vec3d((int) (k >> 32) + 0.5, start.getY(), (int) k + 0.5);
    }
}
