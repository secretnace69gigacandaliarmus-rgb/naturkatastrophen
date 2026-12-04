package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.MeteorEntity;
import de.naturkatastrophen.entity.TruemmerEntity;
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
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * Riesenmeteor: ein kilometergrosser Brocken naehert sich ueber viele Sekunden, der Himmel gluht, die Erde bebt.
 * Beim Einschlag: greller Blitz, ein riesiger Krater, Hunderte gluehende Auswurfbrocken regnen ringsum herab,
 * eine Druckwelle walzt Waelder nieder und setzt alles in Brand, danach verdunkelt ein Impaktwinter den Himmel.
 */
public class Riesenmeteor extends Katastrophe {
    private static final int ANFLUG = 320;
    private static final int WINTER = 3200;

    private final Vec3d ziel;
    private final Vec3d start;
    private final double kraterRadius;
    @Nullable private MeteorEntity meteor;
    private final List<ChunkPos> tickets = new ArrayList<>();
    private int nachEinschlag = -1;
    private double welle;
    private int kraterZeile;
    private final int rr;
    private final List<BlockState> auswurf = new ArrayList<>();

    public Riesenmeteor(ServerWorld world, Vec3d ziel, Vec3d beobachter) {
        super(world);
        this.ziel = ziel;
        this.kraterRadius = 30 + random.nextInt(10);
        this.rr = (int) Math.ceil(kraterRadius * 1.5);
        // er kommt von der dem Beobachter abgewandten Seite schraeg herab, damit man ihn kommen sieht
        Vec3d weg = new Vec3d(ziel.x - beobachter.x, 0, ziel.z - beobachter.z);
        weg = weg.lengthSquared() < 1 ? new Vec3d(1, 0, 0) : weg.normalize();
        Vec3d quer = new Vec3d(-weg.z, 0, weg.x);
        Vec3d herkunft = weg.multiply(0.6).add(quer.multiply(0.8)).normalize();
        this.start = ziel.add(herkunft.multiply(240)).add(0, world.getTopY() - 6 - ziel.y, 0);
        int cr = (rr >> 4) + 2;
        for (int cx = -cr; cx <= cr; cx++) {
            for (int cz = -cr; cz <= cr; cz++) {
                ChunkPos cp = new ChunkPos((MathHelper.floor(ziel.x) >> 4) + cx, (MathHelper.floor(ziel.z) >> 4) + cz);
                world.getChunkManager().addTicket(ChunkTicketType.FORCED, cp, 0, cp);
                tickets.add(cp);
            }
        }
    }

    @Override
    public boolean warntSelbst() {
        return true;
    }

    @Override
    protected void tickIntern() {
        if (alter < ANFLUG) {
            anflug();
            return;
        }
        if (nachEinschlag < 0) einschlag();
        nachEinschlag++;
        if (zerstoerungAn() && kraterZeile <= 2 * rr) kraterGraben(6);
        druckwelle();
        nachwirkungen();
        if (nachEinschlag > WINTER) stoppen();
    }

    // ------------------------------------------------------------ Anflug

    private void anflug() {
        if (alter == 1) {
            Fx.warnung(world, ziel, 700, getTyp().warnung, getTyp().rat);
            voegelFliehen(ziel, 6);
            meteor = ModEntities.METEOR.create(world);
            if (meteor != null) {
                meteor.setPosition(start);
                meteor.setGroesse(5.5f);
                meteor.setVelocity(ziel.subtract(start).multiply(1.0 / ANFLUG));
                world.spawnEntity(meteor);
            }
            wetter(WetterTyp.IMPAKT, ziel.x, ziel.z, 520);
        }
        double anteil = alter / (double) ANFLUG;
        if (meteor != null) {
            meteor.lebenszeichen();
            // beschleunigt zum Ende hin (sieht gewaltiger aus)
            double f = anteil * anteil * (1.6 - 0.6 * anteil);
            meteor.setPosition(start.add(ziel.subtract(start).multiply(f)));
            meteor.setVelocity(ziel.subtract(start).multiply((2 * anteil * 1.6 - 1.8 * anteil * anteil) / ANFLUG));
        }
        if (wetter != null) {
            // der Himmel gluht immer staerker orange (extra = Gluehen fuer die Optik)
            wetter.setzen(ziel.x, ziel.z, (float) Math.min(0.55, anteil * 0.7));
            wetter.extra = (float) anteil;
        }
        if (alter % 30 == 0 && meteor != null) Fx.ton(world, meteor.getX(), meteor.getY(), meteor.getZ(), ModSounds.METEOR_FLUG, 40f, 0.5f);
        if (alter % 3 == 0) Fx.wackeln(world, ziel, 500, (float) (0.15 + 0.6 * anteil * anteil), ModNetz.ART_ERDBEBEN);
        if (alter == ANFLUG - 100) Fx.warnung(world, ziel, 700, "EINSCHLAG IN 5 SEKUNDEN", "Runter! Augen zu!");
        if (alter % 100 == 0) tiereFliehen(ziel, 160);
    }

    // ------------------------------------------------------------ Einschlag

    private void einschlag() {
        if (meteor != null) meteor.discard();
        Fx.blendung(world, ziel, 900, 1f, 0xFFF4D8);
        Fx.ton(world, ziel.x, ziel.y + 10, ziel.z, ModSounds.DRUCKWELLE, 60f, 0.7f);
        Fx.ton(world, ziel.x, ziel.y + 10, ziel.z, ModSounds.METEOR_EINSCHLAG, 50f, 0.5f);
        Fx.wackeln(world, ziel, 700, 1.0f, ModNetz.ART_ERDBEBEN);
        for (int i = 0; i < 160; i++) {
            Fx.partikelGenau(world, ModPartikel.FEUERBALL, ziel.x + random.nextGaussian() * 10, ziel.y + random.nextDouble() * 20,
                    ziel.z + random.nextGaussian() * 10, random.nextGaussian() * 0.6, 0.4 + random.nextDouble() * 1.4, random.nextGaussian() * 0.6);
        }
        Fx.partikel(world, ModPartikel.GLUT, ziel.x, ziel.y + 3, ziel.z, 600, 6, 3, 6, 2.2);

        // alles nahe dem Einschlag wird verdampft
        double r = kraterRadius * 2;
        for (Entity e : world.getOtherEntities(null, new Box(ziel.x - r, ziel.y - r, ziel.z - r, ziel.x + r, ziel.y + r, ziel.z + r),
                e -> !e.isSpectator() && !(e instanceof MeteorEntity))) {
            double d = e.getPos().distanceTo(ziel);
            if (d > r) continue;
            Vec3d weg = e.getPos().subtract(ziel);
            Vec3d st = (weg.lengthSquared() < 0.01 ? new Vec3d(0, 1, 0) : weg.normalize()).multiply(4 * (1 - d / r));
            schubsen(e, st.x, 1.5 * (1 - d / r) + 0.3, st.z);
            if (e instanceof LivingEntity) {
                e.damage(world.getDamageSources().explosion(null, null), (float) (100 * (1 - d / r)) + 6);
                e.setOnFireFor(15);
            }
        }
        auswurfSchleudern(260);
        if (wetter != null) {
            wetter.setzen(ziel.x, ziel.z, 1f);
            wetter.extra = 0;
        }
    }

    /** Hunderte gluehender Brocken fliegen in hohen Boegen davon und regnen ringsum herab. */
    private void auswurfSchleudern(int n) {
        BlockState[] arten = {ModBloecke.METEORITENGESTEIN.getDefaultState(), ModBloecke.GLUEHENDES_LAVAGESTEIN.getDefaultState(),
                ModBloecke.LAVAGESTEIN.getDefaultState(), Blocks.COBBLESTONE.getDefaultState(), Blocks.DIRT.getDefaultState(),
                ModBloecke.VERBRANNTE_ERDE.getDefaultState()};
        for (int i = 0; i < n; i++) {
            double w = random.nextDouble() * Math.PI * 2;
            double steil = 0.6 + random.nextDouble() * 0.6;
            double tempo = 1.0 + random.nextDouble() * 1.6;
            Vec3d v = new Vec3d(Math.cos(w) * Math.cos(steil) * tempo, Math.sin(steil) * tempo, Math.sin(w) * Math.cos(steil) * tempo);
            Vec3d p = ziel.add(Math.cos(w) * kraterRadius * 0.4, 4 + random.nextDouble() * 4, Math.sin(w) * kraterRadius * 0.4);
            BlockState st = arten[random.nextInt(arten.length)];
            TruemmerEntity t = TruemmerEntity.erzeugen(world, p, st, v, 0.8f + random.nextFloat() * 1.8f);
            if (t != null) t.platzChance(zerstoerungAn() ? 0.55f : 0f).schaden(2f).maxLeben(800);
        }
    }

    /** Hebt den Krater Zeile fuer Zeile aus (verteilt auf mehrere Ticks). */
    private void kraterGraben(int zeilen) {
        BlockPos m = BlockPos.ofFloored(ziel);
        double kt = kraterRadius * 0.5;
        for (int n = 0; n < zeilen && kraterZeile <= 2 * rr; n++, kraterZeile++) {
            int dx = kraterZeile - rr;
            for (int dz = -rr; dz <= rr; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > rr) continue;
                int x = m.getX() + dx, z = m.getZ() + dz;
                if (!Fx.geladen(world, x, z)) continue;
                int boden = Fx.grundY(world, x, z);
                double rel = d / kraterRadius;
                if (rel <= 1) {
                    int neu = (int) Math.round(m.getY() - kt * (1 - rel * rel));
                    for (int y = boden + 25; y >= neu; y--) {
                        BlockPos q = new BlockPos(x, y, z);
                        BlockState s = world.getBlockState(q);
                        if (s.isAir() || world.getBlockEntity(q) != null || s.getHardness(world, q) < 0) continue;
                        world.setBlockState(q, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                    BlockPos grund = new BlockPos(x, neu - 1, z);
                    double z2 = random.nextDouble();
                    BlockState aus;
                    if (rel < 0.15) aus = (z2 < 0.5 ? ModBloecke.METEOREISEN : ModBloecke.METEORITENGESTEIN).getDefaultState();
                    else if (rel < 0.55) aus = (z2 < 0.45 ? ModBloecke.GLUEHENDES_LAVAGESTEIN : z2 < 0.7 ? Blocks.MAGMA_BLOCK : ModBloecke.LAVAGESTEIN).getDefaultState();
                    else aus = (z2 < 0.5 ? ModBloecke.VERBRANNTE_ERDE : ModBloecke.LAVAGESTEIN).getDefaultState();
                    if (world.getBlockEntity(grund) == null && world.getBlockState(grund).getHardness(world, grund) >= 0) {
                        world.setBlockState(grund, aus, Block.NOTIFY_LISTENERS);
                    }
                    if (rel < 0.3 && random.nextInt(25) == 0) {
                        world.setBlockState(grund.up(), Blocks.LAVA.getDefaultState(), Block.NOTIFY_LISTENERS);
                    }
                } else {
                    // aufgeworfener Kraterwall
                    double wall = (1 - (rel - 1) / 0.5);
                    int hoch = (int) Math.round(wall * wall * 9 + random.nextDouble());
                    for (int k = 0; k < hoch; k++) {
                        BlockPos q = new BlockPos(x, boden + k, z);
                        if (world.getBlockState(q).isReplaceable()) {
                            world.setBlockState(q, (random.nextInt(3) == 0 ? ModBloecke.VERBRANNTE_ERDE : Blocks.COARSE_DIRT).getDefaultState(),
                                    Block.NOTIFY_LISTENERS);
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ Druckwelle und Feuersturm

    private void druckwelle() {
        if (welle > 280) return;
        double alt = welle;
        welle += nachEinschlag < 20 ? 4.0 : 2.4;
        float staerke = (float) Math.max(0.15, 1 - welle / 300);
        // Staubring an der Front
        int punkte = (int) (welle * 0.7) + 20;
        for (int i = 0; i < punkte; i += 2) {
            double w = random.nextDouble() * Math.PI * 2;
            double x = ziel.x + Math.cos(w) * welle, z = ziel.z + Math.sin(w) * welle;
            int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
            if (!Fx.geladen(world, bx, bz)) continue;
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
            Fx.partikelGenau(world, ModPartikel.STAUB, x, y + 1 + random.nextDouble() * 4, z,
                    Math.cos(w) * 1.3 * staerke, 0.05, Math.sin(w) * 1.3 * staerke);
            if (!zerstoerungAn()) continue;
            // Baeume werden umgeknickt (Laub fliegt weg), Glas zerspringt, Feuer bricht aus
            for (int k = 0; k < 2; k++) {
                double rr2 = alt + random.nextDouble() * (welle - alt);
                double w2 = random.nextDouble() * Math.PI * 2;
                int qx = MathHelper.floor(ziel.x + Math.cos(w2) * rr2), qz = MathHelper.floor(ziel.z + Math.sin(w2) * rr2);
                if (!Fx.geladen(world, qx, qz)) continue;
                BlockPos top = new BlockPos(qx, world.getTopY(Heightmap.Type.WORLD_SURFACE, qx, qz) - 1, qz);
                BlockState s = world.getBlockState(top);
                if (s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS) || s.isReplaceable() || s.isOf(Blocks.GLASS)
                        || s.isOf(Blocks.GLASS_PANE)) {
                    world.breakBlock(top, false);
                } else if (s.isIn(BlockTags.LOGS) && staerke > 0.35f && random.nextInt(2) == 0) {
                    world.setBlockState(top, Blocks.AIR.getDefaultState());
                    TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(top), s,
                            new Vec3d(Math.cos(w2) * 1.2 * staerke, 0.4, Math.sin(w2) * 1.2 * staerke), 1f);
                    if (t != null) t.platzChance(0.5f);
                } else if (rr2 < 140 && random.nextInt(3) == 0 && world.isAir(top.up())
                        && (s.isOf(Blocks.GRASS_BLOCK) || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.PLANKS))) {
                    world.setBlockState(top.up(), AbstractFireBlock.getState(world, top.up()));
                }
                if (rr2 < 120 && s.isOf(Blocks.GRASS_BLOCK) && random.nextInt(2) == 0) {
                    world.setBlockState(top, ModBloecke.VERBRANNTE_ERDE.getDefaultState());
                }
            }
        }
        // Wesen an der Front: umgeworfen, verbrannt
        Box box = new Box(ziel.x - welle, ziel.y - 40, ziel.z - welle, ziel.x + welle, ziel.y + 60, ziel.z + welle);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator() && !(e instanceof TruemmerEntity))) {
            double dx = e.getX() - ziel.x, dz = e.getZ() - ziel.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d < alt || d > welle || d < 1) continue;
            schubsen(e, dx / d * 2.2 * staerke, 0.6 * staerke + 0.2, dz / d * 2.2 * staerke);
            if (e instanceof LivingEntity) {
                e.damage(world.getDamageSources().explosion(null, null), 18 * staerke);
                if (d < 150) e.setOnFireFor(8);
            }
            Fx.wackeln(world, e.getPos(), 10, 1f, ModNetz.ART_SONSTIGES);
        }
        if (nachEinschlag % 10 == 0) Fx.ton(world, ziel.x, ziel.y, ziel.z, ModSounds.LAWINE, 30f, 0.5f);
    }

    /** Pilzwolke, Glut im Krater, fallende Asche. */
    private void nachwirkungen() {
        if (nachEinschlag < 400) {
            for (int i = 0; i < 6; i++) {
                double h = Math.min(130, nachEinschlag * 0.6);
                Fx.partikelGenau(world, ModPartikel.ASCHEWOLKE, ziel.x + random.nextGaussian() * 8, ziel.y + random.nextDouble() * h,
                        ziel.z + random.nextGaussian() * 8, random.nextGaussian() * 0.05, 0.6 + random.nextDouble() * 0.4, random.nextGaussian() * 0.05);
            }
            // Pilzhut
            double hut = Math.min(140, 30 + nachEinschlag * 0.6);
            for (int i = 0; i < 5; i++) {
                double w = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * (20 + nachEinschlag * 0.15);
                Fx.partikelGenau(world, ModPartikel.RAUCHSAEULE, ziel.x + Math.cos(w) * r, ziel.y + hut, ziel.z + Math.sin(w) * r,
                        Math.cos(w) * 0.25, 0.02, Math.sin(w) * 0.25);
            }
            if (random.nextInt(2) == 0) Fx.partikelGenau(world, ModPartikel.FEUERBALL, ziel.x + random.nextGaussian() * 6,
                    ziel.y + 2 + random.nextDouble() * 12, ziel.z + random.nextGaussian() * 6, 0, 0.5, 0);
        }
        if (nachEinschlag % 4 == 0) {
            Fx.partikel(world, ModPartikel.GLUT, ziel.x, ziel.y - kraterRadius * 0.3, ziel.z, 6, kraterRadius * 0.4, 2, kraterRadius * 0.4, 0.4);
        }
        if (wetter != null && nachEinschlag > WINTER - 400) wetter.staerke = Math.max(0, (WINTER - nachEinschlag) / 400f);
        // Asche rieselt auf das Land (Impaktwinter)
        if (zerstoerungAn() && nachEinschlag > 200 && nachEinschlag % 5 == 0) {
            for (var sp : world.getPlayers()) {
                if (sp.squaredDistanceTo(ziel) > 400 * 400) continue;
                for (int i = 0; i < 2; i++) {
                    double x = sp.getX() + random.nextGaussian() * 30, z = sp.getZ() + random.nextGaussian() * 30;
                    BlockPos p = Fx.oberflaeche(world, x, z).up();
                    if (world.isAir(p) && world.getBlockState(p.down()).isSideSolidFullSquare(world, p.down(), net.minecraft.util.math.Direction.UP)) {
                        world.setBlockState(p, ModBloecke.VULKANASCHE.getDefaultState());
                    }
                }
            }
        }
    }

    @Override
    public void stoppen() {
        if (meteor != null) meteor.discard();
        for (ChunkPos cp : tickets) world.getChunkManager().removeTicket(ChunkTicketType.FORCED, cp, 0, cp);
        tickets.clear();
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.RIESENMETEOR;
    }

    @Override
    public Vec3d getPosition() {
        if (nachEinschlag < 0 && meteor != null) return meteor.getPos();
        return ziel;
    }
}
