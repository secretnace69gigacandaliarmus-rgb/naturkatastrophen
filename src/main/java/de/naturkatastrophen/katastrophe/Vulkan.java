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
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.util.math.ChunkPos;

/**
 * Schichtvulkan: Ein unregelmaessiger Kegel mit Erosionsrinnen, alten Lavastroemen und Lavasee
 * schiebt sich aus dem Boden. Nach dem Grollen folgt ein explosiver Ausbruch mit Aschesaeule,
 * vulkanischen Blitzen, Lavafontaene, Lavabomben, Glutlawinen, Ascheregen und Lavastroemen.
 * Danach erstarrt die Lava zu gluehendem Gestein, das langsam abkuehlt.
 */
public class Vulkan extends Katastrophe {
    private enum Phase { AUFBAU, GROLLEN, AUSBRUCH, ABKUEHLEN }

    private static final class Glutlawine {
        double x, z, dx, dz, weg;
        final double maxWeg;

        Glutlawine(double x, double z, double dx, double dz, double maxWeg) {
            this.x = x; this.z = z; this.dx = dx; this.dz = dz; this.maxWeg = maxWeg;
        }
    }

    private final BlockPos basis;
    private final int radius;
    private final int hoehe;
    private final int kraterRadius;
    private final int kraterBoden;
    private final boolean bauen;
    private final double[] formPhasen = new double[5];
    private final double[] randPhasen = new double[5];
    private final double[] rinnenPhasen = new double[3];

    private final List<BlockPos> bauListe = new ArrayList<>();
    private int bauIndex;
    private final List<Double> lavaRichtungen = new ArrayList<>();
    private final List<Glutlawine> lawinen = new ArrayList<>();

    private Phase phase;
    private int phasenStart;
    private final int ausbruchDauer;
    private int naechsterKnall, naechsterBlitz, naechsterStrom, naechsteLawine;
    private int lavastroeme;
    private int kuehlSchicht;
    private final long samen;
    private final double[] lavaFront = new double[2];
    private int[][] obenKarte = new int[0][0];
    private int kartenRadius;
    private final List<ChunkPos> tickets = new ArrayList<>();
    private boolean geplant;

    public Vulkan(ServerWorld world, BlockPos basis) {
        super(world);
        this.basis = basis;
        // breiter Schichtvulkan: Fuss etwa dreimal so breit wie hoch
        this.radius = 54 + random.nextInt(12);
        this.hoehe = 42 + random.nextInt(13);
        this.kraterRadius = 5 + random.nextInt(2);
        this.samen = random.nextLong();
        this.kraterBoden = basis.getY() + hoehe - 5;
        this.ausbruchDauer = 900 + random.nextInt(500);   // 45 bis 70 Sekunden
        this.bauen = zerstoerungAn();
        for (int i = 0; i < 5; i++) {
            formPhasen[i] = random.nextDouble() * Math.PI * 2;
            randPhasen[i] = random.nextDouble() * Math.PI * 2;
        }
        for (int i = 0; i < 3; i++) rinnenPhasen[i] = random.nextDouble() * Math.PI * 2;

        if (bauen) {
            // Gebiet geladen halten, damit der ganze Berg entstehen kann
            int cr = (int) Math.ceil(radius * 1.25 / 16.0) + 1;
            for (int cx = -cr; cx <= cr; cx++) for (int cz = -cr; cz <= cr; cz++) {
                ChunkPos cp = new ChunkPos((basis.getX() >> 4) + cx, (basis.getZ() >> 4) + cz);
                world.getChunkManager().addTicket(ChunkTicketType.FORCED, cp, 0, cp);
                tickets.add(cp);
            }
            planeLavaRichtungen();
            phase = Phase.AUFBAU;
        } else {
            phase = Phase.GROLLEN;
            phasenStart = 1;
        }
    }

    // ================================================================== Form

    /** Oberkante des Vulkans relativ zur Mitte, oder Integer.MIN_VALUE ausserhalb. */
    private int kegelHoehe(int dx, int dz) {
        double d = Math.sqrt(dx * dx + dz * dz);
        double w = Math.atan2(dz, dx);
        double fuss = radius * (1 + 0.18 * Fx.winkelRauschen(w, formPhasen));
        if (d > fuss) return Integer.MIN_VALUE;
        double krater = kraterRadius * (1 + 0.2 * Fx.winkelRauschen(w, randPhasen));
        if (d <= krater) return kraterBoden;

        double t = (d - krater) / (fuss - krater);                     // 0 am Kraterrand, 1 am Fuss
        double h = hoehe * Math.pow(1 - t, 1.7);                         // konkaves Profil
        h += 1.6 * Fx.winkelRauschen(w, randPhasen) * Math.pow(1 - t, 4); // zackiger Rand
        double rinne = Math.max(0, Math.cos(7 * w + 1.5 * Fx.winkelRauschen(w, rinnenPhasen)));
        h -= 3.0 * Math.pow(rinne, 12) * Math.sin(Math.PI * t);         // Erosionsrinnen
        h += (Fx.rauschen2d(dx, dz, 7.0, samen) - 0.5) * 2.0 * (0.3 + t) + (streuung(dx, dz) - 0.5) * 0.6;
        return basis.getY() + (int) Math.round(h);
    }

    private static double streuung(int x, int z) {
        long h = x * 73856093L ^ z * 19349663L;
        h = (h ^ (h >>> 13)) * 0x5bd1e995L;
        return ((h ^ (h >>> 15)) & 0xffff) / 65535.0;
    }

    private void planeBau() {
        int r = (int) Math.ceil(radius * 1.2);
        kartenRadius = r;
        obenKarte = new int[r * 2 + 1][r * 2 + 1];
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                obenKarte[dx + r][dz + r] = Integer.MIN_VALUE;
                int kegel = kegelHoehe(dx, dz);
                if (kegel == Integer.MIN_VALUE) continue;
                int x = basis.getX() + dx, z = basis.getZ() + dz;
                if (!Fx.geladen(world, x, z)) continue;
                int start = world.getTopY(Heightmap.Type.OCEAN_FLOOR, x, z);
                // Am Fuss folgt der Hang dem Gelaende, weiter oben der festen Kegelform: keine Steilwand am Rand
                int rel = kegel - basis.getY();
                double t = MathHelper.clamp(rel / (hoehe * 0.4), 0, 1);
                double mischung = t * t * (3 - 2 * t);
                int oben = (int) Math.round(MathHelper.lerp(mischung, start - 1 + rel, kegel));
                obenKarte[dx + r][dz + r] = oben;
                for (int y = start; y <= oben; y++) bauListe.add(new BlockPos(x, y, z));
            }
        }
        // Schicht fuer Schicht von unten nach oben, innerhalb einer Schicht zufaellig
        Collections.shuffle(bauListe, new java.util.Random(random.nextLong()));
        bauListe.sort(Comparator.comparingInt(BlockPos::getY));
    }

    private int oberflaeche(int dx, int dz) {
        int r = kartenRadius;
        if (Math.abs(dx) > r || Math.abs(dz) > r) return Integer.MIN_VALUE;
        return obenKarte[dx + r][dz + r];
    }

    /** Lava laeuft dort ueber, wo der Kraterrand am niedrigsten ist. */
    private void planeLavaRichtungen() {
        double tiefsterW = 0, zweiterW = Math.PI;
        int tiefster = Integer.MAX_VALUE, zweiter = Integer.MAX_VALUE;
        for (int i = 0; i < 72; i++) {
            double w = i / 72.0 * Math.PI * 2;
            int dx = (int) Math.round(Math.cos(w) * (kraterRadius + 1.5));
            int dz = (int) Math.round(Math.sin(w) * (kraterRadius + 1.5));
            int h = kegelHoehe(dx, dz);
            if (h < tiefster) {
                if (Math.abs(Math.atan2(Math.sin(w - tiefsterW), Math.cos(w - tiefsterW))) > 1.0) {
                    zweiter = tiefster;
                    zweiterW = tiefsterW;
                }
                tiefster = h;
                tiefsterW = w;
            } else if (h < zweiter && Math.abs(Math.atan2(Math.sin(w - tiefsterW), Math.cos(w - tiefsterW))) > 1.0) {
                zweiter = h;
                zweiterW = w;
            }
        }
        lavaRichtungen.add(tiefsterW);
        lavaRichtungen.add(zweiterW);
    }

    private BlockState gestein(BlockPos p) {
        int dx = p.getX() - basis.getX(), dz = p.getZ() - basis.getZ();
        int oben = oberflaeche(dx, dz);
        if (p.getY() < oben - 1) return ModBloecke.VULKANGESTEIN.getDefaultState();

        double d = Math.sqrt(dx * dx + dz * dz);
        double t = d / radius;
        double w = Math.atan2(dz, dx);
        double fleck = Fx.rauschen2d(p.getX(), p.getZ(), 9.0, samen + 1);
        double fein = Fx.rauschen2d(p.getX(), p.getZ(), 3.0, samen + 2);
        double wert = fleck * 0.75 + fein * 0.25;

        // Kraterinnenseite: frisch, teils gluehend
        if (d < kraterRadius + 0.5) {
            return (fein > 0.6 ? ModBloecke.GLUEHENDES_LAVAGESTEIN : ModBloecke.LAVAGESTEIN).getDefaultState();
        }
        // alte, erstarrte Lavastroeme als dunkle Baender den Hang hinab
        double strom = Math.cos(9 * w + 2.5 * Fx.winkelRauschen(w, rinnenPhasen) + fleck * 1.2);
        if (strom > 0.78 && t > 0.08 && t < 0.85) return ModBloecke.LAVAGESTEIN.getDefaultState();

        Block b;
        if (t < 0.35) {
            b = wert < 0.62 ? ModBloecke.VULKANGESTEIN : wert < 0.82 ? ModBloecke.LAVAGESTEIN : Blocks.TUFF;
        } else if (t < 0.7) {
            b = wert < 0.45 ? ModBloecke.VULKANGESTEIN : wert < 0.68 ? ModBloecke.VULKANASCHE_BLOCK
                    : wert < 0.9 ? Blocks.TUFF : ModBloecke.BIMSSTEIN;
        } else {
            b = wert < 0.5 ? ModBloecke.VULKANASCHE_BLOCK : wert < 0.75 ? Blocks.TUFF
                    : wert < 0.9 ? ModBloecke.VULKANGESTEIN : Blocks.COARSE_DIRT;
        }
        return b.getDefaultState();
    }

    // ================================================================== Ablauf

    private double kx() { return basis.getX() + 0.5; }
    private double kz() { return basis.getZ() + 0.5; }
    private double ky() { return bauen ? kraterBoden + 1.5 : basis.getY() + 0.5; }
    private Vec3d krater() { return new Vec3d(kx(), ky(), kz()); }

    @Override
    protected void tickIntern() {
        lawinenBewegen();
        if (alter == 1) voegelFliehen(krater(), 5);
        if (alter % 100 == 0) tiereFliehen(krater(), radius * 3);
        int t = alter - phasenStart;
        switch (phase) {
            case AUFBAU -> aufbauen();
            case GROLLEN -> grollen(t);
            case AUSBRUCH -> ausbrechen(t);
            case ABKUEHLEN -> abkuehlen(t);
        }
    }

    private void naechstePhase(Phase neu) {
        phase = neu;
        phasenStart = alter + 1;
    }

    private void aufbauen() {
        if (!geplant) {
            boolean alle = true;
            for (ChunkPos cp : tickets) if (!world.getChunkManager().isChunkLoaded(cp.x, cp.z)) alle = false;
            if (!alle && alter < 240) return;
            planeBau();
            geplant = true;
        }
        for (int i = 0; i < 520 && bauIndex < bauListe.size(); i++) {
            BlockPos p = bauListe.get(bauIndex++);
            BlockState alt = world.getBlockState(p);
            if (world.getBlockEntity(p) != null || alt.getHardness(world, p) < 0) continue;
            world.setBlockState(p, gestein(p), Block.NOTIFY_LISTENERS);
        }
        double fortschritt = bauIndex / (double) Math.max(1, bauListe.size());
        Fx.wackeln(world, krater(), radius * 4, 0.35f, ModNetz.ART_ERDBEBEN);
        if (alter % 2 == 0) {
            // Staub am Fuss, Dampf oben
            double w = random.nextDouble() * Math.PI * 2;
            double fx = kx() + Math.cos(w) * radius, fz = kz() + Math.sin(w) * radius;
            Fx.partikelGenau(world, ModPartikel.STAUB, fx, basis.getY() + 1, fz,
                    Math.cos(w) * 0.08, 0.04, Math.sin(w) * 0.08);
            Fx.partikelGenau(world, ModPartikel.DAMPF, kx() + random.nextGaussian() * 3,
                    basis.getY() + hoehe * fortschritt + 1, kz() + random.nextGaussian() * 3, 0, 0.08, 0);
        }
        if (alter % 140 == 1) Fx.ton(world, kx(), basis.getY(), kz(), ModSounds.VULKAN_GROLLEN, 8f, 0.8f);
        if (bauIndex >= bauListe.size()) {
            lavaseeFuellen();
            naechstePhase(Phase.GROLLEN);
        }
    }

    private void lavaseeFuellen() {
        for (int dx = -kraterRadius - 2; dx <= kraterRadius + 2; dx++) {
            for (int dz = -kraterRadius - 2; dz <= kraterRadius + 2; dz++) {
                if (kegelHoehe(dx, dz) != kraterBoden) continue;
                BlockPos p = new BlockPos(basis.getX() + dx, kraterBoden + 1, basis.getZ() + dz);
                if (world.isAir(p)) world.setBlockState(p, Blocks.LAVA.getDefaultState());
            }
        }
    }

    private void grollen(int t) {
        Fx.partikelGenau(world, ModPartikel.DAMPF, kx() + random.nextGaussian() * 1.5, ky(),
                kz() + random.nextGaussian() * 1.5, random.nextGaussian() * 0.02, 0.18 + random.nextDouble() * 0.1,
                random.nextGaussian() * 0.02);
        if (t % 4 == 0) fumarole();
        if (t % 2 == 0) Fx.wackeln(world, krater(), radius * 5, 0.3f, ModNetz.ART_ERDBEBEN);
        if (t % 140 == 0) Fx.ton(world, kx(), ky(), kz(), ModSounds.VULKAN_GROLLEN, 10f, 0.9f);
        if (t > 130) {
            naechstePhase(Phase.AUSBRUCH);
            naechsterKnall = 0;
            naechsterBlitz = 60;
            naechsterStrom = 160;
            naechsteLawine = 240 + random.nextInt(120);
        }
    }

    /** Dampf steigt aus Spalten an den Flanken. */
    private void fumarole() {
        double w = random.nextDouble() * Math.PI * 2;
        double d = kraterRadius + random.nextDouble() * radius * 0.6;
        int x = MathHelper.floor(kx() + Math.cos(w) * d), z = MathHelper.floor(kz() + Math.sin(w) * d);
        if (!Fx.geladen(world, x, z)) return;
        Fx.partikelGenau(world, ModPartikel.DAMPF, x + 0.5, Fx.bodenY(world, x, z) + 0.2, z + 0.5, 0, 0.07, 0);
    }

    private void ausbrechen(int t) {
        double kx = kx(), ky = ky(), kz = kz();

        // Aschesaeule: steigt hoch auf und breitet sich oben schirmfoermig aus
        for (int i = 0; i < 7; i++) {
            Fx.partikelGenau(world, ModPartikel.ASCHEWOLKE,
                    kx + random.nextGaussian() * kraterRadius * 0.4, ky + 1 + random.nextDouble() * 2,
                    kz + random.nextGaussian() * kraterRadius * 0.4,
                    random.nextGaussian() * 0.05, 0.85 + random.nextDouble() * 0.6, random.nextGaussian() * 0.05);
        }
        // Lavafontaene
        for (int i = 0; i < 6; i++) {
            Fx.partikelGenau(world, ModPartikel.GLUT, kx + random.nextGaussian() * 1.2, ky + 0.5,
                    kz + random.nextGaussian() * 1.2, random.nextGaussian() * 0.12, 0.6 + random.nextDouble() * 0.8,
                    random.nextGaussian() * 0.12);
        }
        if (random.nextInt(6) == 0) bomben(1, 1.0);
        if (t >= naechsterKnall) knall(t == 0);
        if (t >= naechsterBlitz) {
            blitz();
            naechsterBlitz = t + 50 + random.nextInt(140);
        }
        if (bauen && t >= naechsterStrom) {
            lavastrom();
            naechsterStrom = t + 18 + random.nextInt(10);
        }
        if (t >= naechsteLawine) {
            lawineStarten();
            naechsteLawine = t + 280 + random.nextInt(300);
        }
        if (bauen) ascheRegen();
        ascheflocken();
        if (t % 2 == 0) Fx.wackeln(world, krater(), radius * 5, 0.18f, ModNetz.ART_SONSTIGES);
        if (t % 140 == 0) Fx.ton(world, kx, ky, kz, ModSounds.VULKAN_GROLLEN, 12f, 0.9f);

        // Aschewolke verdunkelt den Himmel weit und breit
        wetter(WetterTyp.ASCHE, kx, kz, radius * 2.4f);
        if (wetter != null) {
            wetter.setzen(kx + 25, kz, MathHelper.clamp(t / 300f, 0f, 1f));
            wetter.wind(0.12, 0);
        }
        if (t == 0) Fx.warnung(world, krater(), 400, Typ.VULKAN.warnung, Typ.VULKAN.rat);
        if (t > ausbruchDauer) naechstePhase(Phase.ABKUEHLEN);
    }

    private void knall(boolean erster) {
        double kx = kx(), ky = ky(), kz = kz();
        Fx.ton(world, kx, ky, kz, ModSounds.VULKAN_AUSBRUCH, 14f, 0.85f + random.nextFloat() * 0.25f);
        int wolken = erster ? 40 : 20;
        for (int i = 0; i < wolken; i++) {
            double w = random.nextDouble() * Math.PI * 2;
            double v = 0.15 + random.nextDouble() * 0.35;
            Fx.partikelGenau(world, ModPartikel.ASCHEWOLKE, kx, ky + 1, kz,
                    Math.cos(w) * v, 0.25 + random.nextDouble() * 0.45, Math.sin(w) * v);
        }
        Fx.partikel(world, ModPartikel.GLUT, kx, ky + 1, kz, erster ? 120 : 60, 1.5, 0.5, 1.5, 0.6);
        bomben(erster ? 30 : 10 + random.nextInt(10), erster ? 1.35 : 1.1);
        Fx.wackeln(world, krater(), radius * 6, erster ? 1.0f : 0.75f, ModNetz.ART_SONSTIGES);

        // Druckwelle
        double r = erster ? 32 : 18;
        Box box = new Box(kx - r, ky - r, kz - r, kx + r, ky + r, kz + r);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator() && !(e instanceof LavabombeEntity))) {
            Vec3d weg = e.getPos().subtract(kx, ky - 4, kz);
            double d = weg.length();
            if (d < 0.1 || d > r) continue;
            Vec3d stoss = weg.normalize().multiply((1 - d / r) * 1.2);
            schubsen(e, stoss.x, Math.abs(stoss.y) * 0.5 + 0.2 * (1 - d / r), stoss.z);
        }
        naechsterKnall = (alter - phasenStart) + 120 + random.nextInt(180);
    }

    private void bomben(int anzahl, double tempo) {
        for (int i = 0; i < anzahl; i++) {
            LavabombeEntity b = ModEntities.LAVABOMBE.create(world);
            if (b == null) return;
            b.setPosition(kx() + random.nextGaussian(), ky() + 1, kz() + random.nextGaussian());
            double w = random.nextDouble() * Math.PI * 2;
            double h = (0.12 + random.nextDouble() * 0.38) * tempo;
            b.setVelocity(Math.cos(w) * h, (1.0 + random.nextDouble() * 0.75) * tempo, Math.sin(w) * h);
            b.setGroesse(0.35f + random.nextFloat() * 0.8f);
            b.setZerstoerung(bauen);
            world.spawnEntity(b);
        }
    }

    /** Vulkanische Blitze in der Aschewolke. */
    private void blitz() {
        LightningEntity blitz = EntityType.LIGHTNING_BOLT.create(world);
        if (blitz == null) return;
        blitz.refreshPositionAfterTeleport(kx() + random.nextGaussian() * 6, ky() + 2, kz() + random.nextGaussian() * 6);
        blitz.setCosmetic(true);
        world.spawnEntity(blitz);
    }

    /**
     * Lavafluesse: in der Ueberlaufrinne wandert die Lavafront stetig den Hang hinab und sucht sich
     * dabei die tiefste Stelle (wie ein echter Lavastrom in einer Rinne).
     */
    private void lavastrom() {
        for (int i = 0; i < lavaRichtungen.size(); i++) {
            if (i > 0 && random.nextBoolean()) continue; // der zweite Strom ist schwaecher
            double d = kraterRadius + 1.5 + lavaFront[i];
            if (d > radius * 0.8) continue;
            lavaFront[i] += 3.0 + random.nextDouble();
            double w = lavaRichtungen.get(i) + Math.sin(d * 0.15 + i * 2) * 0.06;
            int bx = MathHelper.floor(kx() + Math.cos(w) * d), bz = MathHelper.floor(kz() + Math.sin(w) * d);
            // tiefste Stelle quer zur Fliessrichtung suchen
            int bestX = bx, bestZ = bz, bestY = Integer.MAX_VALUE;
            for (int o = -2; o <= 2; o++) {
                int x = bx + (int) Math.round(-Math.sin(w) * o), z = bz + (int) Math.round(Math.cos(w) * o);
                if (!Fx.geladen(world, x, z)) continue;
                int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                if (y < bestY) {
                    bestY = y;
                    bestX = x;
                    bestZ = z;
                }
            }
            if (bestY == Integer.MAX_VALUE) continue;
            BlockPos p = new BlockPos(bestX, bestY, bestZ);
            if (world.isAir(p)) {
                world.setBlockState(p, Blocks.LAVA.getDefaultState());
                lavastroeme++;
                if (random.nextInt(3) == 0) {
                    Fx.partikelGenau(world, ModPartikel.DAMPF, bestX + 0.5, bestY + 1, bestZ + 0.5, 0, 0.08, 0);
                }
            }
        }
    }

    // ---------------- Glutlawinen (pyroklastische Stroeme) ----------------

    private void lawineStarten() {
        double w = random.nextDouble() * Math.PI * 2;
        double d = kraterRadius + 1;
        lawinen.add(new Glutlawine(kx() + Math.cos(w) * d, kz() + Math.sin(w) * d, Math.cos(w), Math.sin(w),
                radius * 2.3));
        Fx.ton(world, kx(), ky(), kz(), ModSounds.VULKAN_AUSBRUCH, 8f, 0.6f);
    }

    private void lawinenBewegen() {
        Iterator<Glutlawine> it = lawinen.iterator();
        while (it.hasNext()) {
            Glutlawine l = it.next();
            double tempo = 0.55;
            double wackel = random.nextGaussian() * 0.04;
            double ndx = l.dx - l.dz * wackel, ndz = l.dz + l.dx * wackel;
            double len = Math.sqrt(ndx * ndx + ndz * ndz);
            l.dx = ndx / len;
            l.dz = ndz / len;
            l.x += l.dx * tempo;
            l.z += l.dz * tempo;
            l.weg += tempo;
            int bx = MathHelper.floor(l.x), bz = MathHelper.floor(l.z);
            if (l.weg > l.maxWeg || !Fx.geladen(world, bx, bz)) {
                it.remove();
                continue;
            }
            int by = Fx.bodenY(world, bx, bz);
            double breite = 2 + l.weg * 0.12;
            for (int i = 0; i < 3; i++) {
                Fx.partikelGenau(world, ModPartikel.ASCHEWOLKE,
                        l.x + random.nextGaussian() * breite, by + random.nextDouble() * 2, l.z + random.nextGaussian() * breite,
                        l.dx * 0.25 + random.nextGaussian() * 0.04, 0.02 + random.nextDouble() * 0.05,
                        l.dz * 0.25 + random.nextGaussian() * 0.04);
            }
            Fx.partikel(world, ModPartikel.GLUT, l.x, by + 0.5, l.z, 3, breite * 0.6, 0.3, breite * 0.6, 0.05);

            double r = breite + 2;
            Box box = new Box(l.x - r, by - 3, l.z - r, l.x + r, by + 6, l.z + r);
            for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
                e.setOnFireFor(6);
                if (alter % 10 == 0) e.damage(world.getDamageSources().inFire(), 4.0f);
                schubsen(e, l.dx * 0.15, 0.02, l.dz * 0.15);
            }
            if (bauen) lawinenSchaden(l, breite, by);
        }
    }

    private void lawinenSchaden(Glutlawine l, double breite, int by) {
        for (int i = 0; i < 3; i++) {
            int x = MathHelper.floor(l.x + random.nextGaussian() * breite);
            int z = MathHelper.floor(l.z + random.nextGaussian() * breite);
            if (!Fx.geladen(world, x, z)) continue;
            BlockPos oben = new BlockPos(x, world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z), z);
            BlockState drunter = world.getBlockState(oben.down());
            if (drunter.isIn(BlockTags.LEAVES) || drunter.isIn(BlockTags.LOGS) || drunter.isReplaceable()) {
                if (world.isAir(oben)) world.setBlockState(oben, AbstractFireBlock.getState(world, oben));
            } else if (drunter.isOf(Blocks.GRASS_BLOCK) && random.nextInt(3) == 0) {
                world.setBlockState(oben.down(), Blocks.COARSE_DIRT.getDefaultState());
            }
            if (random.nextInt(4) == 0) ascheAblagern(x, z);
        }
    }

    // ---------------- Asche ----------------

    private void ascheRegen() {
        double maxR = radius * 2.6;
        for (int i = 0; i < 28; i++) {
            double d = kraterRadius + maxR * Math.pow(random.nextDouble(), 1.3);
            double w = random.nextDouble() * Math.PI * 2;
            // der Wind treibt die Asche nach Osten
            int x = MathHelper.floor(kx() + Math.cos(w) * d + d * 0.25);
            int z = MathHelper.floor(kz() + Math.sin(w) * d);
            ascheAblagern(x, z);
        }
    }

    private void ascheAblagern(int x, int z) {
        if (!Fx.geladen(world, x, z)) return;
        BlockPos p = new BlockPos(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z), z);
        BlockState hier = world.getBlockState(p);
        BlockState unten = world.getBlockState(p.down());
        if (hier.isOf(ModBloecke.VULKANASCHE)) {
            schichtErhoehen(p, hier);
        } else if (unten.isOf(ModBloecke.VULKANASCHE)) {
            schichtErhoehen(p.down(), unten);
        } else if ((hier.isAir() || (hier.isReplaceable() && hier.getFluidState().isEmpty()))
                && ModBloecke.VULKANASCHE.getDefaultState().canPlaceAt(world, p)) {
            if (!hier.isAir()) world.breakBlock(p, false);
            world.setBlockState(p, ModBloecke.VULKANASCHE.getDefaultState());
        }
    }

    private void schichtErhoehen(BlockPos p, BlockState s) {
        int schichten = s.get(SnowBlock.LAYERS);
        if (schichten < 8) world.setBlockState(p, s.with(SnowBlock.LAYERS, schichten + 1));
    }

    private void ascheflocken() {
        double maxR = radius * 3.0;
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            double dx = spieler.getX() - kx(), dz = spieler.getZ() - kz();
            if (dx * dx + dz * dz > maxR * maxR) continue;
            Fx.partikel(world, ModPartikel.ASCHEFLOCKE, spieler.getX(), spieler.getY() + 10, spieler.getZ(),
                    6, 14, 4, 14, 0.0);
        }
    }

    // ---------------- Abkuehlen ----------------

    private void abkuehlen(int t) {
        if (wetter != null) wetter.staerke = Math.max(0f, 1f - t / 500f);
        if (t < 300 && random.nextInt(1 + t / 30) == 0) {
            Fx.partikelGenau(world, ModPartikel.ASCHEWOLKE, kx() + random.nextGaussian() * 2, ky() + 1,
                    kz() + random.nextGaussian() * 2, 0, 0.3 + random.nextDouble() * 0.2, 0);
        }
        if (random.nextInt(3) == 0) fumarole();

        boolean fertig = true;
        if (bauen) {
            int y = basis.getY() - 4 + kuehlSchicht;
            if (y <= kraterBoden + 8) {
                fertig = false;
                kuehlSchicht++;
                lavaErstarren(y);
            }
        }
        if (fertig && t > 300) stoppen();
    }

    /** Ausgetretene Lava (nicht der Kratersee) erstarrt zu gluehendem Lavagestein. */
    private void lavaErstarren(int y) {
        int r = (int) (radius * 1.3) + 8;
        BlockState glut = ModBloecke.GLUEHENDES_LAVAGESTEIN.getDefaultState();
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz <= (kraterRadius + 1) * (kraterRadius + 1)) continue;
                int x = basis.getX() + dx, z = basis.getZ() + dz;
                if (!Fx.geladen(world, x, z)) continue;
                p.set(x, y, z);
                if (world.getFluidState(p).isIn(FluidTags.LAVA)) {
                    world.setBlockState(p, glut, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                    if (random.nextInt(25) == 0) {
                        Fx.partikelGenau(world, ModPartikel.DAMPF, x + 0.5, y + 1.1, z + 0.5, 0, 0.06, 0);
                    }
                }
            }
        }
    }

    @Override
    public void stoppen() {
        for (ChunkPos cp : tickets) world.getChunkManager().removeTicket(ChunkTicketType.FORCED, cp, 0, cp);
        tickets.clear();
        super.stoppen();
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
