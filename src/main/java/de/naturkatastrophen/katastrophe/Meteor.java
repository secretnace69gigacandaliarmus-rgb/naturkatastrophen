package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.MeteorEntity;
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
import net.minecraft.block.PaneBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Meteoriteneinschlag: ein gluehender Brocken mit Feuer- und Rauchschweif rast aus dem All heran,
 * Ueberschallknall, greller Blitz, Druckwelle, Pilzwolke, ein Krater mit Wall, Auswurfmaterial und
 * gluehendem Gestein, im Zentrum der Meteorit. Als Schauer: mehrere kleinere Einschlaege.
 */
public class Meteor extends Katastrophe {
    private static final class Flug {
        final Vec3d ziel;
        final float groesse;
        final int start;
        MeteorEntity entity;
        boolean fertig;

        Flug(Vec3d ziel, float groesse, int start) {
            this.ziel = ziel;
            this.groesse = groesse;
            this.start = start;
        }
    }

    /** Aus welcher Richtung (waagerecht) ein Meteor mit dieser Startzeit kommt. */
    public static Vec3d richtung(int start) {
        return new Vec3d(Math.cos(start * 1.3 + 0.7), 0, Math.sin(start * 1.3 + 0.7));
    }

    /** Zeit zwischen Warnung und Eintritt des grossen Meteors. */
    public static final int VORLAUF = 60;
    private final List<Flug> fluege = new ArrayList<>();
    private final Vec3d mitte;
    private int nachglut;

    public Meteor(ServerWorld world, Vec3d ziel, boolean schauer) {
        super(world);
        this.mitte = ziel;
        if (schauer) {
            // ein richtiger Schauer: 20 bis 35 Meteore, mal einzeln, mal in Salven
            int n = 20 + random.nextInt(16);
            int t = 20;
            for (int i = 0; i < n; i++) {
                Vec3d z = ziel.add(random.nextGaussian() * 60, 0, random.nextGaussian() * 60);
                fluege.add(new Flug(z, 0.25f + random.nextFloat() * 0.4f, t));
                t += random.nextInt(4) == 0 ? 2 + random.nextInt(6) : 12 + random.nextInt(28);
            }
            Fx.warnung(world, ziel, 300, "METEORITENSCHAUER", "Dutzende Einschläge! In Deckung!");
        } else {
            // ein grosser Meteor: erst ist er ein heller, wachsender Punkt am Himmel, dann rast er herab
            fluege.add(new Flug(ziel, 0.85f + random.nextFloat() * 0.4f, VORLAUF));
            Fx.warnung(world, ziel, 300, Typ.METEOR.warnung, Typ.METEOR.rat);
        }
        voegelFliehen(ziel, 3);
    }

    @Override
    protected void tickIntern() {
        boolean alleFertig = true;
        for (Flug f : fluege) {
            if (f.fertig) continue;
            alleFertig = false;
            if (alter < f.start) continue;
            fliegen(f);
        }
        if (alleFertig) {
            if (++nachglut > 400) stoppen();
            else if (wetter != null) wetter.staerke = Math.max(0, 1 - nachglut / 400f);
        }
    }

    private void fliegen(Flug f) {
        int t = alter - f.start;
        int flugDauer = 130;
        int x = MathHelper.floor(f.ziel.x), z = MathHelper.floor(f.ziel.z);
        if (!Fx.geladen(world, x, z)) {
            f.fertig = true;
            return;
        }
        double bodenY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
        Vec3d ziel = new Vec3d(f.ziel.x, bodenY, f.ziel.z);
        // Startpunkt hoch oben und seitlich (bleibt in Sichtweite)
        Vec3d richtung = richtung(f.start);
        Vec3d start = ziel.add(richtung.multiply(-150)).add(0, Math.min(300, world.getTopY() - 10) - bodenY, 0);
        if (t == 0) {
            f.entity = ModEntities.METEOR.create(world);
            if (f.entity != null) {
                f.entity.setPosition(start);
                f.entity.setGroesse(f.groesse);
                f.entity.setVelocity(ziel.subtract(start).multiply(1.0 / flugDauer));
                world.spawnEntity(f.entity);
            }
        }
        if (f.entity != null) {
            f.entity.lebenszeichen();
            double anteil = Math.min(1.0, (t + 1) / (double) flugDauer);
            f.entity.setPosition(start.add(ziel.subtract(start).multiply(anteil)));
            if (t % 25 == 0) Fx.ton(world, f.entity.getX(), f.entity.getY(), f.entity.getZ(), ModSounds.METEOR_FLUG, 16f * f.groesse, 1.0f);
        }
        if (t == flugDauer - 25) Fx.wackeln(world, ziel, 200, 0.3f * f.groesse, ModNetz.ART_SONSTIGES);
        if (t >= flugDauer) {
            if (f.entity != null) f.entity.discard();
            einschlag(ziel, f.groesse);
            f.fertig = true;
        }
    }

    private void einschlag(Vec3d p, float g) {
        double kr = 4 + g * 12;        // Kraterradius
        double kt = kr * 0.45;         // Kratertiefe
        BlockPos mittelpunkt = BlockPos.ofFloored(p);

        // Blitz, Knall, Wackeln
        LightningEntity blitz = EntityType.LIGHTNING_BOLT.create(world);
        if (blitz != null) {
            blitz.refreshPositionAfterTeleport(p.x, p.y, p.z);
            blitz.setCosmetic(true);
            world.spawnEntity(blitz);
        }
        Fx.ton(world, p.x, p.y + 5, p.z, ModSounds.METEOR_EINSCHLAG, 6f + 18f * g, 0.9f + (1 - g) * 0.3f);
        Fx.wackeln(world, p, 120 + 200 * g, Math.min(1f, 0.5f + g), ModNetz.ART_SONSTIGES);

        // Feuerball, Pilzwolke, Druckwelle
        Fx.partikel(world, ModPartikel.FLAMME, p.x, p.y + 2, p.z, (int) (80 * g) + 20, kr * 0.4, 2, kr * 0.4, 0.25);
        Fx.partikel(world, ModPartikel.GLUT, p.x, p.y + 1, p.z, (int) (300 * g) + 40, 1, 1, 1, 1.1);
        for (int i = 0; i < (int) (50 * g) + 10; i++) {
            Fx.partikelGenau(world, ModPartikel.ASCHEWOLKE, p.x + random.nextGaussian() * kr * 0.3, p.y + 2,
                    p.z + random.nextGaussian() * kr * 0.3, random.nextGaussian() * 0.06, 0.6 + random.nextDouble() * 0.6 * g,
                    random.nextGaussian() * 0.06);
        }
        int ring = (int) (120 * g) + 30;
        for (int i = 0; i < ring; i++) {
            double w = i / (double) ring * Math.PI * 2;
            Fx.partikelGenau(world, ModPartikel.STAUB, p.x + Math.cos(w) * kr, p.y + 0.5, p.z + Math.sin(w) * kr,
                    Math.cos(w) * (0.9 + g), 0.03, Math.sin(w) * (0.9 + g));
        }
        if (g > 0.6f) {
            wetter(WetterTyp.ASCHE, p.x, p.z, 90 + 120 * g);
            if (wetter != null) wetter.setzen(p.x, p.z, 1f);
        }

        // Wesen: toedlich nah, weiter weg Druckwelle
        double r = kr * 3;
        Box box = new Box(p.x - r, p.y - r, p.z - r, p.x + r, p.y + r, p.z + r);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator() && !(e instanceof MeteorEntity))) {
            Vec3d weg = e.getPos().subtract(p);
            double d = weg.length();
            if (d > r) continue;
            double f = 1 - d / r;
            Vec3d st = (d < 0.1 ? new Vec3d(0, 1, 0) : weg.normalize()).multiply(2.5 * f);
            schubsen(e, st.x, 0.4 * f + 0.2, st.z);
            if (e instanceof LivingEntity) {
                e.damage(world.getDamageSources().explosion(null, null), (float) (40 * f * g));
                e.setOnFireFor((int) (10 * f) + 1);
            }
        }
        if (zerstoerungAn()) krater(mittelpunkt, kr, kt, g);
    }

    private void krater(BlockPos m, double kr, double kt, float g) {
        int rr = (int) Math.ceil(kr * 1.45);
        List<BlockState> auswurf = new ArrayList<>();
        for (int dx = -rr; dx <= rr; dx++) {
            for (int dz = -rr; dz <= rr; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > rr) continue;
                int x = m.getX() + dx, z = m.getZ() + dz;
                if (!Fx.geladen(world, x, z)) continue;
                int boden = Fx.grundY(world, x, z);
                double rel = d / kr;
                if (rel <= 1) {
                    // Schuessel ausheben
                    int neu = (int) Math.round(m.getY() - kt * (1 - rel * rel));
                    for (int y = boden + 10; y >= neu; y--) {
                        BlockPos q = new BlockPos(x, y, z);
                        BlockState s = world.getBlockState(q);
                        if (s.isAir() || world.getBlockEntity(q) != null || s.getHardness(world, q) < 0) continue;
                        if (auswurf.size() < 400 && !s.isReplaceable() && s.getFluidState().isEmpty()) auswurf.add(s);
                        world.setBlockState(q, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                    // Auskleidung: geschmolzen, im Zentrum der Meteorit
                    BlockPos grund = new BlockPos(x, neu - 1, z);
                    BlockState auskleidung;
                    double z2 = random.nextDouble();
                    if (rel < 0.18) auskleidung = (z2 < 0.5 ? ModBloecke.METEORITENGESTEIN : ModBloecke.GLUEHENDES_LAVAGESTEIN).getDefaultState();
                    else if (rel < 0.6) auskleidung = (z2 < 0.4 ? ModBloecke.GLUEHENDES_LAVAGESTEIN : z2 < 0.7 ? ModBloecke.LAVAGESTEIN : ModBloecke.METEORITENGESTEIN).getDefaultState();
                    else auskleidung = (z2 < 0.6 ? ModBloecke.VERBRANNTE_ERDE : ModBloecke.LAVAGESTEIN).getDefaultState();
                    if (world.getBlockEntity(grund) == null && world.getBlockState(grund).getHardness(world, grund) >= 0) {
                        world.setBlockState(grund, auskleidung, Block.NOTIFY_LISTENERS);
                    }
                } else {
                    // Kraterwall aus Auswurf
                    double wall = (1 - Math.abs(rel - 1.15) / 0.3) * kt * 0.55;
                    int hoch = (int) Math.round(wall + random.nextDouble() * 0.7);
                    for (int k = 0; k < hoch; k++) {
                        BlockPos q = new BlockPos(x, boden + k, z);
                        BlockState s = world.getBlockState(q);
                        if (s.isAir() || s.isReplaceable()) {
                            world.setBlockState(q, (random.nextInt(4) == 0 ? ModBloecke.VERBRANNTE_ERDE : Blocks.COARSE_DIRT).getDefaultState(), Block.NOTIFY_LISTENERS);
                        }
                    }
                    BlockPos oben = new BlockPos(x, boden + Math.max(0, hoch), z);
                    BlockState unter = world.getBlockState(oben.down());
                    if (unter.isOf(Blocks.GRASS_BLOCK)) world.setBlockState(oben.down(), ModBloecke.VERBRANNTE_ERDE.getDefaultState());
                }
            }
        }
        // Meteorit im Zentrum
        int y = (int) Math.round(m.getY() - kt) - 1;
        for (BlockPos q : BlockPos.iterate(m.getX() - 1, y - 1, m.getZ() - 1, m.getX() + 1, y + (g > 0.7f ? 1 : 0), m.getZ() + 1)) {
            if (random.nextInt(4) > 0) world.setBlockState(q.toImmutable(), ModBloecke.METEORITENGESTEIN.getDefaultState());
        }
        world.setBlockState(new BlockPos(m.getX(), y, m.getZ()), ModBloecke.METEOREISEN.getDefaultState());

        // Auswurf fliegt sichtbar heraus
        for (int i = 0; i < Math.min(auswurf.size(), (int) (90 * g) + 10); i++) {
            double w = random.nextDouble() * Math.PI * 2;
            BlockPos q = m.up(2).add((int) (Math.cos(w) * 2), 0, (int) (Math.sin(w) * 2));
            if (!world.isAir(q)) continue;
            FallingBlockEntity f = FallingBlockEntity.spawnFromBlock(world, q, auswurf.get(random.nextInt(auswurf.size())));
            double v = 0.6 + random.nextDouble() * 1.2 * g;
            f.setVelocity(Math.cos(w) * v, 0.6 + random.nextDouble() * 0.9, Math.sin(w) * v);
            f.velocityModified = true;
            f.setHurtEntities(3f, 30);
        }
        // Druckwelle: Glas birst, Laub wird abgerissen, Braende
        int weit = (int) (kr * 4);
        for (int i = 0; i < 500 * g; i++) {
            double w = random.nextDouble() * Math.PI * 2, d = kr + random.nextDouble() * weit;
            int x = MathHelper.floor(m.getX() + Math.cos(w) * d), z = MathHelper.floor(m.getZ() + Math.sin(w) * d);
            if (!Fx.geladen(world, x, z)) continue;
            BlockPos q = new BlockPos(x, world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1, z);
            BlockState s = world.getBlockState(q);
            if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.IMPERMEABLE) || s.getBlock() instanceof PaneBlock
                    || (s.isReplaceable() && !s.isAir() && s.getFluidState().isEmpty())) {
                world.breakBlock(q, false);
            } else if (d < kr * 2.2 && random.nextInt(3) == 0 && world.isAir(q.up())
                    && world.getBlockState(q).isSideSolidFullSquare(world, q, Direction.UP)) {
                world.setBlockState(q.up(), AbstractFireBlock.getState(world, q.up()));
            }
        }
    }

    @Override
    public boolean warntSelbst() {
        return true;
    }

    @Override
    public Typ getTyp() {
        return Typ.METEOR;
    }

    @Override
    public Vec3d getPosition() {
        // waehrend des Fluges: der erste Meteor, der noch unterwegs ist (fuer Kamera und /katastrophe liste)
        for (Flug f : fluege) {
            if (!f.fertig && f.entity != null && !f.entity.isRemoved()) return f.entity.getPos();
        }
        return mitte;
    }
}
