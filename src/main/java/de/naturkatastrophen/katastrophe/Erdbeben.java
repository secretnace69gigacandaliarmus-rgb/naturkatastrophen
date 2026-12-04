package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PaneBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Erdbeben mit realistischem Ablauf: Vorbeben, heftiger Hauptstoss, Nachbeben.
 * Entlang einer Verwerfung reisst der Boden auf und eine Seite wird angehoben,
 * Glas zerspringt, Mauerwerk bekommt Risse, lose Bloecke und Hoehlendecken stuerzen ein.
 */
public class Erdbeben extends Katastrophe {
    private static final double RADIUS = 70.0;
    private static final Map<Block, Block> RISSIG = new HashMap<>();

    static {
        RISSIG.put(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);
        RISSIG.put(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS);
        RISSIG.put(Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES);
        RISSIG.put(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
        RISSIG.put(Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS);
        RISSIG.put(Blocks.STONE, Blocks.COBBLESTONE);
        RISSIG.put(Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE);
        RISSIG.put(Blocks.SMOOTH_STONE, Blocks.COBBLESTONE);
    }

    private record Stoss(int start, int dauer, float staerke, boolean haupt) {}

    /** Ein Schritt entlang der Verwerfung: offen = {x, z, tiefe}, heben = {x, z, hub}. */
    private record RissSchritt(List<int[]> offen, List<int[]> heben) {}

    private final BlockPos zentrum;
    private final List<Stoss> stoesse = new ArrayList<>();
    private final int dauer;
    private final List<RissSchritt> verwerfung = new ArrayList<>();
    private int rissIndex;
    private final double[] zitterPhasen = new double[4];

    public Erdbeben(ServerWorld world, BlockPos zentrum) {
        super(world);
        this.zentrum = zentrum;

        // Vorbeben, Hauptstoss, Nachbeben
        int t = 0;
        int vorbeben = 1 + random.nextInt(2);
        for (int i = 0; i < vorbeben; i++) {
            int d = 40 + random.nextInt(30);
            stoesse.add(new Stoss(t, d, 0.18f + random.nextFloat() * 0.15f, false));
            t += d + 30 + random.nextInt(50);
        }
        int hauptDauer = 320 + random.nextInt(120);
        stoesse.add(new Stoss(t, hauptDauer, 1.0f, true));
        t += hauptDauer;
        int nachbeben = 2 + random.nextInt(3);
        for (int i = 0; i < nachbeben; i++) {
            t += 40 + random.nextInt(90);
            int d = 30 + random.nextInt(40);
            stoesse.add(new Stoss(t, d, 0.25f + random.nextFloat() * 0.25f, false));
            t += d;
        }
        this.dauer = t + 20;
        for (int i = 0; i < zitterPhasen.length; i++) zitterPhasen[i] = random.nextDouble() * Math.PI * 2;

        planeVerwerfung(zentrum);
        // ein zweiter, versetzter Bruch
        double a2 = random.nextDouble() * Math.PI * 2;
        planeVerwerfung(zentrum.add((int) (Math.cos(a2) * 25), 0, (int) (Math.sin(a2) * 25)));
    }

    private void planeVerwerfung(BlockPos ursprung) {
        double winkel = random.nextDouble() * Math.PI;
        double nx = -Math.sin(winkel), nz = Math.cos(winkel); // Normale zur Verwerfung
        int seite = random.nextBoolean() ? 1 : -1;            // diese Seite wird angehoben
        int laenge = 34 + random.nextInt(18);

        // beide Richtungen vom Epizentrum aus, abwechselnd, damit der Riss nach aussen waechst
        double[] px = {ursprung.getX() + 0.5, ursprung.getX() + 0.5};
        double[] pz = {ursprung.getZ() + 0.5, ursprung.getZ() + 0.5};
        double[] versatz = {0, 0};
        for (int i = 0; i < laenge; i++) {
            for (int richtung = 0; richtung < 2; richtung++) {
                double sgn = richtung == 0 ? 1 : -1;
                versatz[richtung] = MathHelper.clamp(versatz[richtung] + random.nextGaussian() * 0.35, -3, 3);
                px[richtung] += Math.cos(winkel) * sgn;
                pz[richtung] += Math.sin(winkel) * sgn;
                double fx = px[richtung] + nx * versatz[richtung];
                double fz = pz[richtung] + nz * versatz[richtung];
                double rest = 1.0 - i / (double) laenge;

                int breite = rest > 0.75 ? 4 : rest > 0.5 ? 3 : rest > 0.25 ? 2 : 1;
                if (random.nextInt(4) == 0) breite = Math.max(1, breite - 1);
                List<int[]> offen = new ArrayList<>();
                for (int b = 0; b < breite; b++) {
                    double o = b - (breite - 1) / 2.0;
                    int tiefe = (int) Math.max(3, Math.round(5 + 10 * rest - Math.abs(o) * 2 + random.nextGaussian()));
                    offen.add(new int[]{MathHelper.floor(fx + nx * o), MathHelper.floor(fz + nz * o), tiefe});
                }
                List<int[]> heben = new ArrayList<>();
                if (rest > 0.1) {
                    int hub = rest > 0.55 ? 2 : 1;
                    for (int k = 0; k < 3; k++) {
                        double o = seite * (breite / 2.0 + 0.5 + k);
                        heben.add(new int[]{MathHelper.floor(fx + nx * o), MathHelper.floor(fz + nz * o),
                                k == 2 ? Math.max(1, hub - 1) : hub});
                    }
                }
                verwerfung.add(new RissSchritt(offen, heben));
            }
        }
    }

    /** Aktuelle Staerke 0..1 aus allen Stoessen, mit unruhigem Verlauf. */
    private float intensitaet(int t) {
        float max = 0;
        for (Stoss s : stoesse) {
            int u = t - s.start();
            if (u < 0 || u > s.dauer()) continue;
            float einsatz = Math.min(1f, u / (s.haupt() ? 6f : 15f));
            float p = u / (float) s.dauer();
            float abklingen = p < 0.45f ? 1f : (float) Math.pow((1 - p) / 0.55f, 1.4);
            max = Math.max(max, s.staerke() * einsatz * abklingen);
        }
        double unruhe = 0.78 + 0.22 * Fx.winkelRauschen(t * 0.21, zitterPhasen);
        return MathHelper.clamp((float) (max * unruhe), 0f, 1f);
    }

    private boolean hauptstossAktiv() {
        for (Stoss s : stoesse) {
            if (s.haupt() && alter >= s.start() + 4 && alter <= s.start() + s.dauer() * 0.8) return true;
        }
        return false;
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer) {
            stoppen();
            return;
        }
        float i = intensitaet(alter);
        Vec3d mitte = Vec3d.ofCenter(zentrum);

        if (alter % 2 == 0) Fx.wackeln(world, mitte, 160, Math.min(1f, i * 1.15f), ModNetz.ART_ERDBEBEN);
        if (alter == 5) voegelFliehen(mitte, 4);
        if (alter % 80 == 0) tiereFliehen(mitte, 80);
        wesenSchuetteln(i);
        staub(i);

        if (zerstoerungAn()) {
            if (hauptstossAktiv()) rissOeffnen();
            if (i > 0.35f) gebaeudeschaeden(i);
            if (i > 0.6f) einstuerze(i);
        }
    }

    private void wesenSchuetteln(float i) {
        if (i < 0.1f) return;
        Box box = new Box(zentrum.getX() - RADIUS, zentrum.getY() - 30, zentrum.getZ() - RADIUS,
                zentrum.getX() + RADIUS, zentrum.getY() + 30, zentrum.getZ() + RADIUS);
        for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
            if (!e.isOnGround() || alter % 3 != 0) continue;
            double s = e instanceof PlayerEntity ? 0.08 : 0.2; // Spieler wackeln vor allem ueber die Kamera
            schubsen(e, (random.nextDouble() - 0.5) * s * i, random.nextDouble() * 0.05 * i,
                    (random.nextDouble() - 0.5) * s * i);
        }
    }

    private void staub(float i) {
        int n = (int) (i * 9);
        int r = (int) RADIUS;
        for (int k = 0; k < n; k++) {
            int bx = zentrum.getX() + random.nextInt(r * 2 + 1) - r;
            int bz = zentrum.getZ() + random.nextInt(r * 2 + 1) - r;
            if (!Fx.geladen(world, bx, bz)) continue;
            int by = Fx.grundY(world, bx, bz);
            BlockState s = world.getBlockState(new BlockPos(bx, by - 1, bz));
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            Fx.partikel(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, s),
                    bx + 0.5, by + 0.1, bz + 0.5, 6, 0.8, 0.05, 0.8, 0.15);
            if (random.nextInt(3) == 0) {
                Fx.partikelGenau(world, ModPartikel.STAUB, bx + random.nextDouble(), by + 0.2,
                        bz + random.nextDouble(), random.nextGaussian() * 0.02, 0.02 + random.nextDouble() * 0.03,
                        random.nextGaussian() * 0.02);
            }
        }
        // Staub rieselt in der Naehe von Spielern von Decken
        if (i > 0.3f) {
            for (ServerPlayerEntity spieler : world.getPlayers()) {
                if (spieler.squaredDistanceTo(Vec3d.ofCenter(zentrum)) > 70 * 70 || random.nextFloat() > i * 0.5f) continue;
                BlockPos p = spieler.getBlockPos().add(random.nextInt(9) - 4, 2 + random.nextInt(4), random.nextInt(9) - 4);
                BlockState decke = world.getBlockState(p.up());
                if (world.isAir(p) && !decke.isAir() && decke.getFluidState().isEmpty()) {
                    Fx.partikel(world, new BlockStateParticleEffect(ParticleTypes.FALLING_DUST, decke),
                            p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5, 4, 0.4, 0.0, 0.4, 0.0);
                }
            }
        }
    }

    /** Oeffnet die Verwerfung Schritt fuer Schritt vom Epizentrum nach aussen. */
    private void rissOeffnen() {
        for (int n = 0; n < 3 && rissIndex < verwerfung.size(); n++) {
            RissSchritt s = verwerfung.get(rissIndex++);
            for (int[] o : s.offen()) spalteAufreissen(o[0], o[1], o[2]);
            for (int[] h : s.heben()) {
                for (int k = 0; k < h[2]; k++) anheben(h[0], h[1]);
            }
        }
    }

    private void spalteAufreissen(int x, int z, int tiefe) {
        if (!Fx.geladen(world, x, z)) return;
        int oben = Fx.grundY(world, x, z);
        for (int y = oben - 1; y >= oben - tiefe && y > world.getBottomY() + 2; y--) {
            BlockPos p = new BlockPos(x, y, z);
            if (Fx.zerstoerbar(world, p, world.getBlockState(p), 6f)) world.breakBlock(p, false);
        }
        for (int i = 0; i < 2; i++) {
            Fx.partikelGenau(world, ModPartikel.STAUB, x + random.nextDouble(), oben + 0.2, z + random.nextDouble(),
                    random.nextGaussian() * 0.03, 0.05 + random.nextDouble() * 0.05, random.nextGaussian() * 0.03);
        }
        if (tiefe > 9 && random.nextInt(10) == 0) {
            BlockPos grund = new BlockPos(x, oben - tiefe - 1, z);
            if (Fx.zerstoerbar(world, grund, world.getBlockState(grund), 6f)) {
                world.setBlockState(grund, Blocks.MAGMA_BLOCK.getDefaultState());
            }
        }
    }

    /** Hebt eine Bodensaeule um einen Block an (Gelaendestufe an der Verwerfung). */
    private void anheben(int x, int z) {
        if (!Fx.geladen(world, x, z)) return;
        BlockPos oben = new BlockPos(x, Fx.grundY(world, x, z) - 1, z);
        BlockState s = world.getBlockState(oben);
        if (!s.isFullCube(world, oben) || !Fx.zerstoerbar(world, oben, s, 3f)) return;
        BlockPos neu = oben.up();
        BlockState drauf = world.getBlockState(neu);
        if (!drauf.isAir()) {
            if (drauf.isReplaceable() || Fx.zerstoerbar(world, neu, drauf, 0.1f)) world.breakBlock(neu, false);
            else return;
        }
        BlockState darunter = world.getBlockState(oben.down());
        world.setBlockState(neu, s);
        world.setBlockState(oben, darunter.isFullCube(world, oben.down()) ? darunter : Blocks.DIRT.getDefaultState());
    }

    private void gebaeudeschaeden(float i) {
        int r = (int) RADIUS;
        int versuche = (int) (26 * i);
        for (int k = 0; k < versuche; k++) {
            int bx = zentrum.getX() + random.nextInt(r * 2 + 1) - r;
            int bz = zentrum.getZ() + random.nextInt(r * 2 + 1) - r;
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos p = new BlockPos(bx, zentrum.getY() - 6 + random.nextInt(24), bz);
            BlockState s = world.getBlockState(p);
            boolean glas = s.isIn(BlockTags.IMPERMEABLE)
                    || (s.getBlock() instanceof PaneBlock && !s.isOf(Blocks.IRON_BARS));
            if (glas) {
                world.breakBlock(p, false);
                continue;
            }
            Block rissig = RISSIG.get(s.getBlock());
            if (rissig != null && random.nextFloat() < i) world.setBlockState(p, rissig.getDefaultState());
        }
    }

    /** Lose Bloecke ueber Hohlraeumen (Decken, Ueberhaenge, Mauern) stuerzen ab. */
    private void einstuerze(float i) {
        int versuche = (int) (16 * i);
        for (int k = 0; k < versuche; k++) {
            BlockPos p;
            List<ServerPlayerEntity> spieler = world.getPlayers();
            if (!spieler.isEmpty() && random.nextBoolean()) {
                ServerPlayerEntity sp = spieler.get(random.nextInt(spieler.size()));
                if (sp.squaredDistanceTo(Vec3d.ofCenter(zentrum)) > 60 * 60) continue;
                p = sp.getBlockPos().add(random.nextInt(17) - 8, random.nextInt(10) - 2, random.nextInt(17) - 8);
            } else {
                int r = (int) RADIUS;
                p = zentrum.add(random.nextInt(r * 2 + 1) - r, random.nextInt(24) - 8, random.nextInt(r * 2 + 1) - r);
            }
            if (!Fx.geladen(world, p.getX(), p.getZ())) continue;
            BlockState s = world.getBlockState(p);
            if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.LOGS)) continue;
            if (!world.isAir(p.down()) || !s.isFullCube(world, p) || !Fx.zerstoerbar(world, p, s, 3f)) continue;
            if (s.getHardness(world, p) < 0.5f) continue;
            FallingBlockEntity block = FallingBlockEntity.spawnFromBlock(world, p, s);
            block.setHurtEntities(2.0f, 20);
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.ERDBEBEN;
    }

    @Override
    public Vec3d getPosition() {
        return Vec3d.ofCenter(zentrum);
    }
}
