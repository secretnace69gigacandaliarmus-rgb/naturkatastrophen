package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.TruemmerEntity;
import de.naturkatastrophen.entity.TsunamiEntity;
import de.naturkatastrophen.physik.Kraftfeld;
import de.naturkatastrophen.physik.Kraftfelder;
import de.naturkatastrophen.registry.ModEntities;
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
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Tsunami: Die eigentliche Welle ist eine glatte, brechende Wasserwand mit Schaumkrone, die der Client
 * zeichnet (TsunamiEntity/TsunamiRenderer). Der Server bewegt die Front, reisst an ihr alles Leichte weg
 * (Holzbauten, Baeume, Pflanzen) und ueberflutet dahinter das Land mit echtem Wasser, in dem die Truemmer
 * treiben. Danach laeuft das Wasser wieder ab und das Land wird wiederhergestellt.
 */
public class Tsunami extends Katastrophe implements Kraftfeld {
    private static final int FLAGS_SETZEN = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.MOVED;
    /** Entfernen ohne Nachbar-Updates, sonst entstehen neue Wasserquellen und das Land bleibt ueberflutet. */
    private static final int FLAGS_ENTFERNEN = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

    private static final int START = TsunamiEntity.START;
    private static final int ENDE = TsunamiEntity.ENDE;
    private static final int HALBE_BREITE = TsunamiEntity.HALBE_BREITE;

    /** Ueberflutung hinter der Wasserwand (Anteil der Wellenhoehe), Index 0 = Front. */
    private static final double[] FLUT = new double[38];

    static {
        for (int k = 0; k < FLUT.length; k++) FLUT[k] = k < 3 ? 0 : 0.36 * (1 - 0.55 * (k - 3) / (FLUT.length - 3.0));
    }

    private static final class Spalte {
        final int x, z;
        int oben;
        final List<BlockPos> wasser = new ArrayList<>();

        Spalte(int x, int z, int oben) {
            this.x = x;
            this.z = z;
            this.oben = oben;
        }
    }

    private final BlockPos zentrum;
    private final int richtungsIndex;
    private final int dirX, dirZ, querX, querZ;
    private final int pegel;
    private final int maxHoehe;
    private final int saat;
    private final boolean zerstoeren;
    private final double[] frontVersatz = new double[HALBE_BREITE * 2 + 1];
    private final double[] hoehenFaktor = new double[HALBE_BREITE * 2 + 1];
    private final int[] hinten = new int[HALBE_BREITE * 2 + 1];
    private final Map<Long, Spalte> spalten = new HashMap<>();
    private double front = START;
    private int aufgeraeumt = START - 3;
    private int gesetztGesamt;
    private int restEntfernt;
    private int treibgut;
    @Nullable private TsunamiEntity entity;

    // Vorher-Zustand: welche Stellen waren Luft, bevor die Welle kam (je Querreihe ein Bitfeld)
    private static final int RAND = 10;
    private final BitSet[] vorher = new BitSet[ENDE + 50 - START];
    private int naechsteAufnahme = START - 2;
    private final int maxVersatz;

    public Tsunami(ServerWorld world, BlockPos zentrum, Direction laufrichtung, int pegel) {
        super(world);
        this.zentrum = zentrum;
        this.dirX = laufrichtung.getOffsetX();
        this.dirZ = laufrichtung.getOffsetZ();
        this.richtungsIndex = dirX == 1 ? 0 : dirZ == 1 ? 1 : dirX == -1 ? 2 : 3;
        this.querX = -dirZ;
        this.querZ = dirX;
        this.pegel = pegel;
        this.maxHoehe = 22 + random.nextInt(10);
        this.saat = random.nextInt(100000);
        this.zerstoeren = zerstoerungAn();
        for (int q = -HALBE_BREITE; q <= HALBE_BREITE; q++) {
            int i = q + HALBE_BREITE;
            frontVersatz[i] = TsunamiEntity.versatz(q, saat);
            hoehenFaktor[i] = TsunamiEntity.hoehenFaktor(q, saat);
            hinten[i] = START - FLUT.length;
        }
        double m = 0;
        for (double v : frontVersatz) m = Math.max(m, v);
        this.maxVersatz = (int) Math.ceil(m);

        entity = ModEntities.TSUNAMI.create(world);
        if (entity != null) {
            entity.setPosition(zentrum.getX() + 0.5, pegel, zentrum.getZ() + 0.5);
            entity.setzen((float) front, maxHoehe, richtungsIndex, pegel, saat);
            world.spawnEntity(entity);
        }
        Kraftfelder.hinzufuegen(this);
    }

    private int hoehenBereich() {
        return maxHoehe + 7;
    }

    /** Breite der Wasserwand vor der Front (Lippe und Fuss) in Bloecken. */
    private double vorlauf(double h) {
        return Math.max(6, h * 0.9) * 0.3;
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
        front += TsunamiEntity.TEMPO;
        if (entity != null) {
            entity.setFront((float) front);
            entity.lebenszeichen();
        }
        int bis = Math.min(ENDE + 40, MathHelper.floor(front) + maxVersatz + 12);
        while (naechsteAufnahme <= bis) aufnehmen(naechsteAufnahme++);
        boolean nochAktiv = false;

        for (int q = -HALBE_BREITE; q <= HALBE_BREITE; q++) {
            int i = q + HALBE_BREITE;
            double lokal = front + frontVersatz[i];
            int sFront = MathHelper.floor(lokal);

            while (hinten[i] <= sFront - FLUT.length) {
                Spalte sp = spalten.remove(schluessel(hinten[i], q));
                if (sp != null) senken(sp, pegel - 4);
                hinten[i]++;
            }
            for (int k = 0; k < FLUT.length; k++) {
                int s = sFront - k;
                if (s < START || s > ENDE) continue;
                nochAktiv = true;
                int ziel = pegel + (int) Math.round(maxHoehe * hoehenFaktor[i] * FLUT[k] * TsunamiEntity.entwicklung(s));
                anpassen(s, q, ziel);
            }
            if (sFront - FLUT.length < ENDE) nochAktiv = true;
            if (zerstoeren && q % 2 == 0 && lokal > -6 && lokal < ENDE + 8) wegreissen(q, lokal);
        }

        int minHinten = Integer.MAX_VALUE;
        for (int h : hinten) minHinten = Math.min(minHinten, h);
        while (aufgeraeumt < minHinten - 3) aufraeumen(++aufgeraeumt);

        if (!nochAktiv && spalten.isEmpty()) {
            schlussreinigung();
            stoppen();
            return;
        }
        gischt();
        mitreissen();
        if (alter % 120 == 1) {
            Vec3d f = frontMitte();
            Fx.ton(world, f.x, pegel + 6, f.z, ModSounds.TSUNAMI, 12f, 0.9f);
        }
        if (alter % 2 == 0) Fx.wackeln(world, frontMitte(), 80, 0.55f, ModNetz.ART_SONSTIGES);
        if (alter == 1) voegelFliehen(Vec3d.ofCenter(zentrum), 5);
        if (alter % 80 == 0) tiereFliehen(Vec3d.ofCenter(zentrum), 110);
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

    /** An der Wasserwand: Holzbauten, Baeume, Pflanzen werden weggerissen und treiben mit. */
    private void wegreissen(int q, double lokal) {
        int i = q + HALBE_BREITE;
        double h = maxHoehe * hoehenFaktor[i] * TsunamiEntity.entwicklung(lokal);
        if (h < 2.5) return;
        int s = MathHelper.floor(lokal + vorlauf(h) * 0.6);
        int x = zentrum.getX() + dirX * s + querX * q;
        int z = zentrum.getZ() + dirZ * s + querZ * q;
        if (!Fx.geladen(world, x, z)) return;
        int bis = pegel + (int) Math.ceil(h);
        for (int y = pegel - 2; y <= bis; y++) {
            BlockPos p = new BlockPos(x, y, z);
            BlockState st = world.getBlockState(p);
            if (st.isAir() || !wegspuelbar(p, st)) continue;
            world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            boolean holz = st.isIn(BlockTags.LOGS) || st.isIn(BlockTags.PLANKS) || st.isIn(BlockTags.WOODEN_SLABS)
                    || st.isIn(BlockTags.WOODEN_STAIRS) || st.isIn(BlockTags.WOODEN_FENCES);
            if (holz && treibgut < 140 && random.nextInt(2) == 0) {
                TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(p), st,
                        new Vec3d(dirX * 0.5, 0.2, dirZ * 0.5), 1f);
                if (t != null) {
                    t.platzChance(0.55f).schaden(0.8f).maxLeben(1400);
                    treibgut++;
                }
            }
        }
    }

    private void schlussreinigung() {
        while (aufgeraeumt < ENDE + 40) aufraeumen(++aufgeraeumt);
        Naturkatastrophen.LOGGER.info("TSUNAMI beendet: {} Wasserbloecke gesetzt, {} verirrte Wasserbloecke entfernt",
                gesetztGesamt, restEntfernt);
    }

    /** Stellt eine Querreihe hinter der Welle wieder her: wo vorher Luft war und jetzt Wasser ist, kommt Luft hin. */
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

    /** Pflanzen, Laub, Fackeln, Glas, Asche, Holzbauten werden weggespuelt, Stein nicht. */
    private boolean wegspuelbar(BlockPos p, BlockState s) {
        if (!s.getFluidState().isEmpty() || world.getBlockEntity(p) != null) return false;
        if (s.isReplaceable() || s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS)
                || s.isIn(BlockTags.CROPS) || s.isIn(BlockTags.SAPLINGS)) {
            return true;
        }
        float h = s.getHardness(world, p);
        if (h >= 0 && h <= 0.35f) return true;
        return h >= 0 && h <= 3f && (s.isIn(BlockTags.PLANKS) || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.WOODEN_FENCES)
                || s.isIn(BlockTags.WOODEN_SLABS) || s.isIn(BlockTags.WOODEN_STAIRS) || s.isIn(BlockTags.WOODEN_DOORS)
                || s.isIn(BlockTags.WOODEN_TRAPDOORS) || s.isIn(BlockTags.WOOL) || s.isIn(BlockTags.FENCE_GATES));
    }

    private Vec3d frontMitte() {
        return new Vec3d(zentrum.getX() + 0.5 + dirX * front, pegel, zentrum.getZ() + 0.5 + dirZ * front);
    }

    /** Gischt an der brechenden Lippe, Nebel ueber dem Kamm, Schaum am Fuss. */
    private void gischt() {
        for (int n = 0; n < 18; n++) {
            int q = random.nextInt(HALBE_BREITE * 2 + 1) - HALBE_BREITE;
            int i = q + HALBE_BREITE;
            double lokal = front + frontVersatz[i];
            if (lokal < START + 20 || lokal > ENDE + 4) continue;
            double h = maxHoehe * hoehenFaktor[i] * TsunamiEntity.entwicklung(lokal);
            if (h < 3) continue;
            double lippe = lokal + vorlauf(h) * 1.1;
            double px = zentrum.getX() + 0.5 + dirX * lippe + querX * q;
            double pz = zentrum.getZ() + 0.5 + dirZ * lippe + querZ * q;
            double kamm = pegel + h * 0.85;
            Fx.partikelGenau(world, ModPartikel.GISCHT, px, kamm, pz,
                    dirX * 0.45 + random.nextGaussian() * 0.06, 0.2 + random.nextDouble() * 0.15,
                    dirZ * 0.45 + random.nextGaussian() * 0.06);
            if (random.nextInt(3) == 0) {
                double cx = zentrum.getX() + 0.5 + dirX * lokal + querX * q;
                double cz = zentrum.getZ() + 0.5 + dirZ * lokal + querZ * q;
                Fx.partikelGenau(world, ModPartikel.WASSERNEBEL, cx, pegel + h + 0.8, cz,
                        -dirX * 0.15 + random.nextGaussian() * 0.03, 0.06 + random.nextDouble() * 0.06,
                        -dirZ * 0.15 + random.nextGaussian() * 0.03);
            }
            if (lokal > -4) {
                double fx = zentrum.getX() + 0.5 + dirX * (lokal + vorlauf(h)) + querX * q;
                double fz = zentrum.getZ() + 0.5 + dirZ * (lokal + vorlauf(h)) + querZ * q;
                int boden = Fx.geladen(world, MathHelper.floor(fx), MathHelper.floor(fz))
                        ? Fx.bodenY(world, MathHelper.floor(fx), MathHelper.floor(fz)) : pegel;
                Fx.partikelGenau(world, ModPartikel.WASSERNEBEL, fx, Math.max(boden, pegel) + 0.8, fz, dirX * 0.3, 0.08, dirZ * 0.3);
            }
        }
    }

    private void mitreissen() {
        double weite = Math.abs(START) + HALBE_BREITE + 12;
        double cx = zentrum.getX() + 0.5, cz = zentrum.getZ() + 0.5;
        Box box = new Box(cx - weite, pegel - 10, cz - weite, cx + weite, pegel + maxHoehe + 6, cz + weite);
        for (Entity e : world.getOtherEntities(entity, box, e -> !e.isSpectator() && !(e instanceof TruemmerEntity))) {
            double rx = e.getX() - cx, rz = e.getZ() - cz;
            double laengs = rx * dirX + rz * dirZ;
            double quer = rx * querX + rz * querZ;
            if (Math.abs(quer) > HALBE_BREITE + 1) continue;
            int i = MathHelper.clamp((int) Math.round(quer), -HALBE_BREITE, HALBE_BREITE) + HALBE_BREITE;
            double lokal = front + frontVersatz[i];
            double h = maxHoehe * hoehenFaktor[i] * TsunamiEntity.entwicklung(lokal);
            if (laengs < lokal - FLUT.length || laengs > lokal + vorlauf(h) + 1.5) continue;
            if (e.getY() > pegel + h + 2) continue;
            boolean wand = laengs > lokal - 4;
            double staerke = wand ? 0.32 : 0.14;
            schubsen(e, dirX * staerke, wand ? 0.09 : 0.035, dirZ * staerke);
            Vec3d v = e.getVelocity();
            double horizontal = Math.sqrt(v.x * v.x + v.z * v.z);
            if (horizontal > 1.3) e.setVelocity(v.x * 1.3 / horizontal, v.y, v.z * 1.3 / horizontal);
            if (e instanceof LivingEntity && alter % 20 == 0) {
                e.damage(world.getDamageSources().drown(), wand ? 4f : 1.5f);
            }
        }
    }

    // ------------------------------------------------------------ Kraftfeld: Treibgut in der Flut

    @Nullable
    @Override
    public Vec3d beschleunigung(Vec3d pos, Vec3d v) {
        double cx = zentrum.getX() + 0.5, cz = zentrum.getZ() + 0.5;
        double rx = pos.x - cx, rz = pos.z - cz;
        double laengs = rx * dirX + rz * dirZ;
        double quer = rx * querX + rz * querZ;
        if (Math.abs(quer) > HALBE_BREITE) return null;
        int i = MathHelper.clamp((int) Math.round(quer), -HALBE_BREITE, HALBE_BREITE) + HALBE_BREITE;
        double lokal = front + frontVersatz[i];
        int k = MathHelper.floor(lokal - laengs);
        if (k < -2 || k >= FLUT.length) return null;
        double h = maxHoehe * hoehenFaktor[i] * TsunamiEntity.entwicklung(laengs);
        double flut = k < 3 ? h * 0.7 : h * FLUT[k];
        double oberflaeche = pegel + flut;
        if (pos.y > oberflaeche + 3) return null;
        double tempo = k < 3 ? TsunamiEntity.TEMPO * 1.15 : TsunamiEntity.TEMPO * 0.7;
        // treiben: mit der Stroemung und auf der Wasseroberflaeche schwimmend
        double ax = (dirX * tempo - v.x) * 0.12, az = (dirZ * tempo - v.z) * 0.12;
        double ay = (oberflaeche - pos.y) * 0.04 - v.y * 0.15 + 0.05;
        return new Vec3d(ax, ay, az);
    }

    @Override
    public World welt() {
        return world;
    }

    @Override
    public boolean aktiv() {
        return !istBeendet();
    }

    @Override
    public void stoppen() {
        for (Spalte sp : spalten.values()) senken(sp, pegel - 4);
        spalten.clear();
        if (!istBeendet()) schlussreinigung();
        if (entity != null) entity.discard();
        Kraftfelder.entfernen(this);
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
