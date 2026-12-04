package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Tsunami als geformte Welle aus echten Wasserbloecken: flach auf offener See, baut sich vor der
 * Kueste auf, steile Front mit brechendem Kamm und Gischt, flach auslaufender Ruecken.
 * Das Wasser verschwindet hinter der Welle wieder (Restwasser fliesst von selbst ab).
 */
public class Tsunami extends Katastrophe {
    private static final int FLAGS_SETZEN = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.MOVED;
    /** Entfernen ohne Nachbar-Updates, sonst entstehen neue Wasserquellen und das Land bleibt ueberflutet. */
    private static final int FLAGS_ENTFERNEN = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private static final int START = -96;       // Start weit draussen auf dem Meer
    private static final int ENDE = 70;         // so weit laeuft die Welle ins Land
    private static final int HALBE_BREITE = 60;
    private static final double TEMPO = 0.5;   // Bloecke pro Tick

    /** Wellenprofil von der Front (Index 0) nach hinten, Anteil der vollen Hoehe. */
    private static final double[] PROFIL = {0.55, 0.92, 1.0, 0.97, 0.9, 0.8, 0.68, 0.56, 0.45, 0.35, 0.26, 0.18, 0.11, 0.06};

    private static final class Spalte {
        final int x, z;
        int oben;                                   // erste Hoehe ueber dem Wasser (exklusiv)
        final List<BlockPos> wasser = new ArrayList<>();

        Spalte(int x, int z, int oben) {
            this.x = x;
            this.z = z;
            this.oben = oben;
        }
    }

    private final BlockPos zentrum;
    private final int dirX, dirZ, querX, querZ;
    private final int pegel;
    private final int maxHoehe;
    private final boolean zerstoeren;
    private final double[] frontVersatz = new double[HALBE_BREITE * 2 + 1];
    private final double[] hoehenFaktor = new double[HALBE_BREITE * 2 + 1];
    private final int[] hinten = new int[HALBE_BREITE * 2 + 1];
    private final Map<Long, Spalte> spalten = new HashMap<>();
    private double front = START;
    private int aufgeraeumt = START - 3;
    private int gesetztGesamt;
    private int restEntfernt;

    // Vorher-Zustand: welche Stellen waren Luft, bevor die Welle kam (je Querreihe ein Bitfeld)
    private static final int RAND = 10;
    private final BitSet[] vorher = new BitSet[ENDE + 16 - START];
    private int naechsteAufnahme = START - 2;
    private final int maxVersatz;

    public Tsunami(ServerWorld world, BlockPos zentrum, Direction laufrichtung, int pegel) {
        super(world);
        this.zentrum = zentrum;
        this.dirX = laufrichtung.getOffsetX();
        this.dirZ = laufrichtung.getOffsetZ();
        this.querX = -dirZ;
        this.querZ = dirX;
        this.pegel = pegel;
        this.maxHoehe = 18 + random.nextInt(9);
        this.zerstoeren = zerstoerungAn();

        double p1 = random.nextDouble() * 6.28, p2 = random.nextDouble() * 6.28, p3 = random.nextDouble() * 6.28;
        for (int q = -HALBE_BREITE; q <= HALBE_BREITE; q++) {
            int i = q + HALBE_BREITE;
            double rand = Math.abs(q) / (double) HALBE_BREITE;
            // Front ist nicht gerade: wellig, an den Raendern zurueckhaengend
            frontVersatz[i] = 2.5 * Math.sin(q * 0.11 + p1) + 1.2 * Math.sin(q * 0.29 + p2) - 9.0 * rand * rand;
            hoehenFaktor[i] = (0.85 + 0.15 * Math.sin(q * 0.17 + p3)) * (1 - 0.75 * Math.pow(rand, 3));
            hinten[i] = START - PROFIL.length;
        }
        double m = 0;
        for (double v : frontVersatz) m = Math.max(m, v);
        this.maxVersatz = (int) Math.ceil(m);
    }

    private int hoehenBereich() {
        return maxHoehe + 7;
    }

    /** Merkt sich, welche Stellen einer Querreihe Luft (oder wegspuelbar) sind, bevor die Welle sie erreicht. */
    private void aufnehmen(int s) {
        int idx = s - START + 2;
        if (idx < 0 || idx >= vorher.length || vorher[idx] != null) return;
        BitSet bits = new BitSet();
        BlockPos.Mutable p = new BlockPos.Mutable();
        int breite = HALBE_BREITE + RAND;
        for (int q = -breite; q <= breite; q++) {
            int x = zentrum.getX() + dirX * s + querX * q;
            int z = zentrum.getZ() + dirZ * s + querZ * q;
            if (!Fx.geladen(world, x, z)) continue;
            for (int k = 0; k < hoehenBereich(); k++) {
                p.set(x, pegel - 4 + k, z);
                BlockState st = world.getBlockState(p);
                if (st.isAir() || (zerstoeren && wegspuelbar(p, st))) {
                    bits.set((q + breite) * hoehenBereich() + k);
                }
            }
        }
        vorher[idx] = bits;
    }

    @Override
    protected void tickIntern() {
        front += TEMPO;
        // Querreihen vor der Welle aufnehmen, bevor Wasser hineinkommt
        int bis = Math.min(ENDE + 12, MathHelper.floor(front) + maxVersatz + 3);
        while (naechsteAufnahme <= bis) aufnehmen(naechsteAufnahme++);
        boolean nochAktiv = false;

        for (int q = -HALBE_BREITE; q <= HALBE_BREITE; q++) {
            int i = q + HALBE_BREITE;
            double lokal = front + frontVersatz[i];
            int sFront = MathHelper.floor(lokal);

            // Spalten hinter der Welle abbauen
            while (hinten[i] <= sFront - PROFIL.length) {
                Spalte sp = spalten.remove(schluessel(hinten[i], q));
                if (sp != null) senken(sp, pegel - 4);
                hinten[i]++;
            }
            for (int k = 0; k < PROFIL.length; k++) {
                int s = sFront - k;
                if (s < START || s > ENDE) continue;
                nochAktiv = true;
                int ziel = pegel + (int) Math.round(maxHoehe * hoehenFaktor[i] * PROFIL[k] * entwicklung(s));
                anpassen(s, q, ziel);
            }
            if (sFront - PROFIL.length < ENDE) nochAktiv = true;
        }

        // hinter der Welle verirrtes, fliessendes Wasser entfernen
        int minHinten = Integer.MAX_VALUE;
        for (int h : hinten) minHinten = Math.min(minHinten, h);
        while (aufgeraeumt < minHinten - 3) aufraeumen(++aufgeraeumt);

        if (!nochAktiv && spalten.isEmpty()) {
            schlussreinigung();
            super.stoppen();
            return;
        }
        gischt();
        mitreissen();
        if (alter % 140 == 1) {
            Vec3d f = frontMitte();
            Fx.ton(world, f.x, pegel + 4, f.z, ModSounds.TSUNAMI, 9f, 1.0f);
        }
        if (alter % 2 == 0) Fx.wackeln(world, frontMitte(), 60, 0.45f, ModNetz.ART_SONSTIGES);
        if (alter == 1) voegelFliehen(Vec3d.ofCenter(zentrum), 4);
        if (alter % 80 == 0) tiereFliehen(Vec3d.ofCenter(zentrum), 90);
    }

    /** Auf offener See flach, baut sich vor der Kueste auf, verliert an Land an Kraft. */
    private double entwicklung(int s) {
        if (s < -30) return 0.3 + 0.7 * (s - START) / (double) (-30 - START);
        if (s <= 0) return 1.0;
        return Math.max(0.12, 1.0 - 0.88 * s / (double) ENDE);
    }

    private static long schluessel(int s, int q) {
        return ((long) s << 32) | (q & 0xffffffffL);
    }

    private void anpassen(int s, int q, int ziel) {
        long key = schluessel(s, q);
        Spalte sp = spalten.get(key);
        if (sp == null) {
            if (ziel <= pegel - 4) return;
            int x = zentrum.getX() + dirX * s + querX * q;
            int z = zentrum.getZ() + dirZ * s + querZ * q;
            if (!Fx.geladen(world, x, z)) return;
            sp = new Spalte(x, z, pegel - 4);
            spalten.put(key, sp);
        }
        if (ziel > sp.oben) heben(sp, ziel);
        else if (ziel < sp.oben) senken(sp, ziel);
    }

    private void heben(Spalte sp, int ziel) {
        BlockState wasser = Blocks.WATER.getDefaultState();
        for (int y = sp.oben; y < ziel; y++) {
            BlockPos p = new BlockPos(sp.x, y, sp.z);
            BlockState st = world.getBlockState(p);
            if (!st.isAir() && !(zerstoeren && wegspuelbar(p, st))) continue;
            // ohne Nachbar-Updates ueberfluten, sonst fliesst Wasser los und bildet neue Quellen
            world.setBlockState(p, wasser, FLAGS_SETZEN);
            sp.wasser.add(p);
            gesetztGesamt++;
        }
        sp.oben = ziel;
    }

    private void senken(Spalte sp, int ziel) {
        for (int i = sp.wasser.size() - 1; i >= 0; i--) {
            BlockPos p = sp.wasser.get(i);
            if (p.getY() < ziel) break;
            if (world.getBlockState(p).isOf(Blocks.WATER)) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), FLAGS_ENTFERNEN);
            }
            sp.wasser.remove(i);
        }
        sp.oben = ziel;
    }

    private void schlussreinigung() {
        while (aufgeraeumt < ENDE + 12) aufraeumen(++aufgeraeumt);
        Naturkatastrophen.LOGGER.info("TSUNAMI beendet: {} Wasserbloecke gesetzt, {} verirrte Wasserbloecke entfernt",
                gesetztGesamt, restEntfernt);
    }

    /**
     * Stellt eine Querreihe hinter der Welle wieder her: ueberall, wo vorher Luft war und jetzt Wasser ist
     * (auch neu entstandene Quellen), kommt wieder Luft hin. Natuerliches Wasser bleibt unberuehrt.
     */
    private void aufraeumen(int s) {
        int idx = s - START + 2;
        if (idx < 0 || idx >= vorher.length || vorher[idx] == null) return;
        BitSet bits = vorher[idx];
        BlockPos.Mutable p = new BlockPos.Mutable();
        int breite = HALBE_BREITE + RAND;
        for (int i = bits.nextSetBit(0); i >= 0; i = bits.nextSetBit(i + 1)) {
            int q = i / hoehenBereich() - breite;
            int k = i % hoehenBereich();
            p.set(zentrum.getX() + dirX * s + querX * q, pegel - 4 + k, zentrum.getZ() + dirZ * s + querZ * q);
            if (!Fx.geladen(world, p.getX(), p.getZ())) continue;
            if (world.getBlockState(p).isOf(Blocks.WATER)) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), FLAGS_ENTFERNEN);
                restEntfernt++;
            }
        }
        vorher[idx] = null;
    }

    /** Pflanzen, Laub, Fackeln, Glas, Asche usw. werden weggespuelt, feste Bloecke nicht. */
    private boolean wegspuelbar(BlockPos p, BlockState s) {
        if (!s.getFluidState().isEmpty() || world.getBlockEntity(p) != null) return false;
        if (s.isReplaceable() || s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS)
                || s.isIn(BlockTags.CROPS) || s.isIn(BlockTags.SAPLINGS)) {
            return true;
        }
        float h = s.getHardness(world, p);
        if (h >= 0 && h <= 0.35f) return true;
        // Holzbauten und Baeume haelt eine solche Welle nicht stand
        return h >= 0 && h <= 3f && (s.isIn(BlockTags.PLANKS) || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.WOODEN_FENCES)
                || s.isIn(BlockTags.WOODEN_SLABS) || s.isIn(BlockTags.WOODEN_STAIRS) || s.isIn(BlockTags.WOODEN_DOORS)
                || s.isIn(BlockTags.WOODEN_TRAPDOORS) || s.isIn(BlockTags.WOOL) || s.isIn(BlockTags.FENCE_GATES));
    }

    private Vec3d frontMitte() {
        return new Vec3d(zentrum.getX() + 0.5 + dirX * front, pegel, zentrum.getZ() + 0.5 + dirZ * front);
    }

    private void gischt() {
        for (int n = 0; n < 14; n++) {
            int q = random.nextInt(HALBE_BREITE * 2 + 1) - HALBE_BREITE;
            int i = q + HALBE_BREITE;
            double lokal = front + frontVersatz[i];
            int s = MathHelper.floor(lokal);
            if (s < START || s > ENDE) continue;
            double h = maxHoehe * hoehenFaktor[i] * entwicklung(s);
            double kammAbstand = lokal - 1.2;
            double px = zentrum.getX() + 0.5 + dirX * kammAbstand + querX * q;
            double pz = zentrum.getZ() + 0.5 + dirZ * kammAbstand + querZ * q;
            double kamm = pegel + h + 0.3;

            // brechender Kamm: Tropfen fliegen nach vorne
            Fx.partikel(world, ModPartikel.GISCHT, px, kamm, pz, 8, 0.7, 0.2, 0.7, 0.1);
            Fx.partikelGenau(world, ModPartikel.GISCHT, px, kamm, pz,
                    dirX * 0.35 + random.nextGaussian() * 0.05, 0.15 + random.nextDouble() * 0.1,
                    dirZ * 0.35 + random.nextGaussian() * 0.05);
            // vom Kamm geblasene Gischtwolke (nur ab und zu, sonst verdeckt sie das Wasser)
            if (h > 4 && random.nextInt(3) == 0) {
                Fx.partikelGenau(world, ModPartikel.WASSERNEBEL, px, kamm + 0.5, pz,
                        -dirX * 0.12 + random.nextGaussian() * 0.03, 0.05 + random.nextDouble() * 0.05,
                        -dirZ * 0.12 + random.nextGaussian() * 0.03);
            }
            // Schaum an der Wellenfront unten
            double fx = zentrum.getX() + 0.5 + dirX * (lokal + 0.8) + querX * q;
            double fz = zentrum.getZ() + 0.5 + dirZ * (lokal + 0.8) + querZ * q;
            int boden = Fx.geladen(world, MathHelper.floor(fx), MathHelper.floor(fz))
                    ? Fx.bodenY(world, MathHelper.floor(fx), MathHelper.floor(fz)) : pegel;
            if (boden <= kamm) {
                Fx.partikelGenau(world, ModPartikel.WASSERNEBEL, fx, Math.max(boden, pegel - 1) + 0.6, fz,
                        dirX * 0.2, 0.06, dirZ * 0.2);
            }
        }
    }

    private void mitreissen() {
        double weite = Math.abs(START) + HALBE_BREITE + 12;
        double cx = zentrum.getX() + 0.5, cz = zentrum.getZ() + 0.5;
        Box box = new Box(cx - weite, pegel - 10, cz - weite, cx + weite, pegel + maxHoehe + 6, cz + weite);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator())) {
            double rx = e.getX() - cx, rz = e.getZ() - cz;
            double laengs = rx * dirX + rz * dirZ;
            double quer = rx * querX + rz * querZ;
            if (Math.abs(quer) > HALBE_BREITE + 1) continue;
            int i = MathHelper.clamp((int) Math.round(quer), -HALBE_BREITE, HALBE_BREITE) + HALBE_BREITE;
            double lokal = front + frontVersatz[i];
            if (laengs < lokal - PROFIL.length || laengs > lokal + 1.5) continue;

            double staerke = laengs > lokal - 4 ? 0.28 : 0.14; // an der Front am staerksten
            schubsen(e, dirX * staerke, 0.035, dirZ * staerke);
            Vec3d v = e.getVelocity();
            double horizontal = Math.sqrt(v.x * v.x + v.z * v.z);
            if (horizontal > 1.2) e.setVelocity(v.x * 1.2 / horizontal, v.y, v.z * 1.2 / horizontal);
            if (e instanceof LivingEntity && alter % 20 == 0) {
                e.damage(world.getDamageSources().drown(), 1.5f);
            }
        }
    }

    @Override
    public void stoppen() {
        for (Spalte sp : spalten.values()) senken(sp, pegel - 4);
        spalten.clear();
        schlussreinigung();
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.TSUNAMI;
    }

    @Override
    public Vec3d getPosition() {
        return frontMitte();
    }
}
