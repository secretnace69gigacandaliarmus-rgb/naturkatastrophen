package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.TruemmerEntity;
import de.naturkatastrophen.physik.Kraftfeld;
import de.naturkatastrophen.physik.Kraftfelder;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Bergsturz bzw. Lawine: erst knirscht und rieselt es, dann bricht eine ganze Bergflanke ab. Hunderte
 * Felsbrocken (manche haushoch) springen den Hang hinab, eine riesige Staub- oder Schneewalze rast ins Tal,
 * reisst Baeume mit und lagert unten einen gewaltigen Schuttkegel ab.
 */
public class Bergsturz extends Katastrophe implements Kraftfeld {
    private static final int VORLAUF = 100;

    private final BlockPos abriss;
    private final List<Vec3d> pfad = new ArrayList<>();
    private final boolean lawine;
    private final List<BlockPos> abrissBloecke = new ArrayList<>();
    private final List<TruemmerEntity> brocken = new ArrayList<>();
    private int abrissIndex;
    private double front;
    private double tempo = 0.12;
    private final BlockState[] schutt;
    private int nachlauf;

    public Bergsturz(ServerWorld world, BlockPos abriss) {
        super(world);
        this.abriss = abriss;
        BlockState oben = world.getBlockState(abriss.down());
        this.lawine = oben.isOf(Blocks.SNOW_BLOCK) || oben.isOf(Blocks.SNOW) || oben.isOf(Blocks.POWDER_SNOW)
                || world.getBlockState(abriss).isOf(Blocks.SNOW) || world.getBiome(abriss).value().getTemperature() < 0.15f;
        this.schutt = lawine
                ? new BlockState[]{Blocks.SNOW_BLOCK.getDefaultState(), Blocks.SNOW_BLOCK.getDefaultState(), Blocks.PACKED_ICE.getDefaultState()}
                : new BlockState[]{Blocks.COBBLESTONE.getDefaultState(), Blocks.STONE.getDefaultState(), Blocks.GRAVEL.getDefaultState(),
                Blocks.ANDESITE.getDefaultState(), Blocks.TUFF.getDefaultState()};
        planePfad();
        planeAbriss();
        Kraftfelder.hinzufuegen(this);
    }

    /** Der Weg des steilsten Abstiegs vom Abriss bis in die Ebene. */
    private void planePfad() {
        double x = abriss.getX() + 0.5, z = abriss.getZ() + 0.5;
        pfad.add(new Vec3d(x, abriss.getY(), z));
        double vx = 0, vz = 0;
        for (int i = 0; i < 110; i++) {
            int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
            if (!Fx.geladen(world, bx + 3, bz + 3) || !Fx.geladen(world, bx - 3, bz - 3)) break;
            double gx = Fx.grundY(world, bx + 2, bz) - Fx.grundY(world, bx - 2, bz);
            double gz = Fx.grundY(world, bx, bz + 2) - Fx.grundY(world, bx, bz - 2);
            double len = Math.sqrt(gx * gx + gz * gz);
            if (len > 0.01) {
                vx = vx * 0.6 - gx / len * 0.4;
                vz = vz * 0.6 - gz / len * 0.4;
            }
            double vl = Math.sqrt(vx * vx + vz * vz);
            if (vl < 0.01) break;
            x += vx / vl * 2;
            z += vz / vl * 2;
            double ny = Fx.grundY(world, MathHelper.floor(x), MathHelper.floor(z));
            pfad.add(new Vec3d(x, ny, z));
            if (i > 14 && len < 0.5) break; // flaches Gelaende erreicht
        }
    }

    private void planeAbriss() {
        int r = 16;
        Vec3d d = richtung(0);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                // laenglicher Abriss quer zum Hang, oben breiter
                double laengs = dx * d.x + dz * d.z, quer = -dx * d.z + dz * d.x;
                if (laengs * laengs * 2.2 + quer * quer > r * r) continue;
                int x = abriss.getX() + dx, z = abriss.getZ() + dz;
                if (!Fx.geladen(world, x, z)) continue;
                int top = Fx.grundY(world, x, z);
                double rand = 1 - Math.sqrt(laengs * laengs * 2.2 + quer * quer) / r;
                int dicke = 3 + (int) Math.round(rand * 8) + random.nextInt(2);
                for (int k = 1; k <= dicke; k++) abrissBloecke.add(new BlockPos(x, top - k, z));
            }
        }
        Collections.shuffle(abrissBloecke, new java.util.Random(random.nextLong()));
    }

    @Override
    public String warnTitel() {
        return lawine ? "LAWINE" : getTyp().warnung;
    }

    @Override
    protected void tickIntern() {
        if (pfad.size() < 2) {
            stoppen();
            return;
        }
        Vec3d oben = pfad.get(0);
        // 0) Vorzeichen: Knirschen, Steinschlag, Staub rieselt
        if (alter < VORLAUF) {
            if (alter % 20 == 0) Fx.ton(world, oben.x, oben.y, oben.z, ModSounds.ERDBEBEN, 4f, 0.6f);
            Fx.partikel(world, lawine ? ModPartikel.SCHNEESTAUB : ModPartikel.STAUB, oben.x, oben.y + 1, oben.z, 3, 8, 1, 8, 0.02);
            if (alter % 6 == 0) brocken(oben.add(random.nextGaussian() * 6, 2, random.nextGaussian() * 6), 0.6f + random.nextFloat() * 0.5f, 0.2);
            Fx.wackeln(world, oben, 90, 0.12f, ModNetz.ART_ERDBEBEN);
            return;
        }
        if (alter == VORLAUF) Fx.ton(world, oben.x, oben.y, oben.z, ModSounds.LAWINE, 14f, lawine ? 1.1f : 0.8f);

        // 1) Abriss: die Bergflanke bricht weg, viele Brocken springen los
        if (abrissIndex < abrissBloecke.size()) {
            for (int n = 0; n < 260 && abrissIndex < abrissBloecke.size(); n++) {
                BlockPos p = abrissBloecke.get(abrissIndex++);
                BlockState s = world.getBlockState(p);
                if (!zerstoerungAn() || !Fx.zerstoerbar(world, p, s, 4f)) continue;
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                if (random.nextInt(9) == 0) {
                    float g = random.nextInt(12) == 0 ? 2.2f + random.nextFloat() * 1.3f : 0.7f + random.nextFloat() * 1.0f;
                    brocken(Vec3d.ofCenter(p), g, 0.35);
                }
            }
        }

        // 2) Die Walze rast den Hang hinunter
        if (front < pfad.size() - 1) {
            tempo = Math.min(0.75, tempo + 0.01);
            front += tempo / 2.0;
            int i = Math.min(pfad.size() - 1, (int) front);
            Vec3d p = pfad.get(i);
            Vec3d dir = richtung(i);
            walze(p, dir, i);
            if (alter % 2 == 0) Fx.wackeln(world, p, 130, 0.75f, ModNetz.ART_ERDBEBEN);
            if (alter % 60 == 0) Fx.ton(world, p.x, p.y, p.z, ModSounds.LAWINE, 12f, lawine ? 1.1f : 0.8f);
            if (front >= pfad.size() - 1) ablagern();
            return;
        }
        // 3) Nachlauf: Staub haengt in der Luft, letzte Brocken kommen zur Ruhe
        nachlauf++;
        if (nachlauf % 3 == 0) {
            Vec3d p = pfad.get(random.nextInt(pfad.size()));
            Fx.partikelGenau(world, lawine ? ModPartikel.SCHNEESTAUB : ModPartikel.RAUCHSAEULE, p.x + random.nextGaussian() * 6,
                    p.y + 2 + random.nextDouble() * 6, p.z + random.nextGaussian() * 6, 0, 0.03, 0);
        }
        if (nachlauf > 260) stoppen();
    }

    private void brocken(Vec3d p, float g, double tempoStart) {
        if (brocken.size() > 170) {
            brocken.removeIf(Entity::isRemoved);
            if (brocken.size() > 170) return;
        }
        Vec3d d = richtung(0);
        BlockState s = schutt[random.nextInt(schutt.length)];
        Vec3d v = new Vec3d(d.x * tempoStart + random.nextGaussian() * 0.1, 0.15 + random.nextDouble() * 0.2,
                d.z * tempoStart + random.nextGaussian() * 0.1);
        TruemmerEntity t = TruemmerEntity.erzeugen(world, p, s, v, g);
        if (t != null) {
            t.huepfend().platzChance(0.6f).schaden(1.3f).maxLeben(700);
            brocken.add(t);
        }
    }

    private Vec3d richtung(int i) {
        if (pfad.size() < 2) return new Vec3d(1, 0, 0);
        Vec3d a = pfad.get(Math.min(i, pfad.size() - 2)), b = pfad.get(Math.min(i + 1, pfad.size() - 1));
        Vec3d d = new Vec3d(b.x - a.x, 0, b.z - a.z);
        return d.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : d.normalize();
    }

    private void walze(Vec3d p, Vec3d dir, int i) {
        double breite = 10 + Math.min(18, i * 0.4);
        ParticleEffect wolke = lawine ? ModPartikel.SCHNEESTAUB : ModPartikel.STAUB;
        for (int k = 0; k < 16; k++) {
            Fx.partikelGenau(world, wolke, p.x + random.nextGaussian() * breite * 0.6, p.y + random.nextDouble() * 7,
                    p.z + random.nextGaussian() * breite * 0.6, dir.x * tempo * 0.9 + random.nextGaussian() * 0.05,
                    0.06 + random.nextDouble() * 0.16, dir.z * tempo * 0.9 + random.nextGaussian() * 0.05);
        }
        for (int k = 0; k < 3; k++) {
            Fx.partikelGenau(world, lawine ? ModPartikel.SCHNEESTAUB : ModPartikel.RAUCHSAEULE, p.x + random.nextGaussian() * breite * 0.4,
                    p.y + 3 + random.nextDouble() * 6, p.z + random.nextGaussian() * breite * 0.4, dir.x * tempo * 0.5, 0.12, dir.z * tempo * 0.5);
        }
        Fx.partikel(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, schutt[0]), p.x, p.y + 1, p.z, 40, breite * 0.4, 1.5, breite * 0.4, 0.4);
        if (random.nextInt(2) == 0) {
            brocken(p.add(random.nextGaussian() * breite * 0.3, 1.5, random.nextGaussian() * breite * 0.3),
                    0.6f + random.nextFloat() * (random.nextInt(8) == 0 ? 2.2f : 0.9f), tempo * 1.4);
        }

        Box box = new Box(p.x - breite, p.y - 4, p.z - breite, p.x + breite, p.y + 10, p.z + breite);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator() && !(e instanceof TruemmerEntity))) {
            schubsen(e, dir.x * 0.32, 0.1, dir.z * 0.32);
            if (e instanceof LivingEntity && alter % 8 == 0) e.damage(world.getDamageSources().fallingBlock(e), 4f);
        }
        if (!zerstoerungAn()) return;
        // Baeume werden umgerissen und mitgeschleppt, Pflanzen und Zaeune zermalmt
        for (int k = 0; k < 10; k++) {
            int bx = MathHelper.floor(p.x + random.nextGaussian() * breite * 0.5);
            int bz = MathHelper.floor(p.z + random.nextGaussian() * breite * 0.5);
            if (!Fx.geladen(world, bx, bz)) continue;
            int g = Fx.grundY(world, bx, bz);
            for (int y = g; y < g + 12; y++) {
                BlockPos q = new BlockPos(bx, y, bz);
                BlockState s = world.getBlockState(q);
                if (s.isAir()) continue;
                if (!Fx.zerstoerbar(world, q, s, 3f)) continue;
                world.setBlockState(q, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                if (s.isIn(BlockTags.LOGS) && random.nextInt(2) == 0) {
                    TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(q),
                            s, new Vec3d(dir.x * tempo, 0.3, dir.z * tempo), 1f);
                    if (t != null) t.huepfend().platzChance(0.5f);
                }
            }
        }
    }

    /** Unten lagert sich ein gewaltiger Schuttkegel ab. */
    private void ablagern() {
        if (!zerstoerungAn()) return;
        int start = Math.max(0, pfad.size() - 14);
        for (int i = start; i < pfad.size(); i++) {
            Vec3d p = pfad.get(i);
            double anteil = (i - start + 1) / (double) (pfad.size() - start);
            int r = (int) (5 + anteil * 9);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > r) continue;
                    int x = MathHelper.floor(p.x) + dx, z = MathHelper.floor(p.z) + dz;
                    if (!Fx.geladen(world, x, z)) continue;
                    int hoch = (int) Math.round((1 - d / r) * (2 + anteil * 4) + random.nextDouble() * 0.8);
                    int g = Fx.grundY(world, x, z);
                    for (int k = 0; k < hoch; k++) {
                        BlockPos q = new BlockPos(x, g + k, z);
                        BlockState s = world.getBlockState(q);
                        if (s.isAir() || s.isReplaceable()) {
                            world.setBlockState(q, schutt[random.nextInt(schutt.length)], Block.NOTIFY_LISTENERS);
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ Kraftfeld: Brocken folgen dem Hang

    @Nullable
    @Override
    public Vec3d beschleunigung(Vec3d pos, Vec3d v) {
        int best = -1;
        double bestD = 26 * 26;
        for (int i = 0; i < pfad.size(); i++) {
            Vec3d p = pfad.get(i);
            double dx = pos.x - p.x, dz = pos.z - p.z;
            double d = dx * dx + dz * dz;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        if (best < 0 || best >= pfad.size() - 2) return null;
        Vec3d d = richtung(best);
        Vec3d p = pfad.get(best);
        double quer = (pos.x - p.x) * -d.z + (pos.z - p.z) * d.x;
        // den Hang hinab und leicht zur Rinne hin
        return new Vec3d(d.x * 0.035 + d.z * quer * 0.002, 0, d.z * 0.035 - d.x * quer * 0.002);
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
    public double daempfung() {
        return 0.99;
    }

    @Override
    public void stoppen() {
        Kraftfelder.entfernen(this);
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.BERGSTURZ;
    }

    @Override
    public Vec3d getPosition() {
        if (pfad.isEmpty()) return Vec3d.ofCenter(abriss);
        return pfad.get(Math.min(pfad.size() - 1, (int) front));
    }
}
