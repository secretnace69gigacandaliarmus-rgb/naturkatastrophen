package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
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

/**
 * Bergsturz bzw. Lawine: ein Stueck Hang loest sich, eine riesige Staub- (oder Schnee-)walze rast den
 * Hang hinab, reisst alles mit und lagert unten einen Schuttkegel ab.
 */
public class Bergsturz extends Katastrophe {
    private final BlockPos abriss;
    private final List<Vec3d> pfad = new ArrayList<>();
    private final boolean lawine;
    private final List<BlockPos> abrissBloecke = new ArrayList<>();
    private int abrissIndex;
    private double front;
    private double tempo = 0.15;
    private final BlockState schutt;

    public Bergsturz(ServerWorld world, BlockPos abriss) {
        super(world);
        this.abriss = abriss;
        BlockState oben = world.getBlockState(abriss.down());
        this.lawine = oben.isOf(Blocks.SNOW_BLOCK) || oben.isOf(Blocks.SNOW) || oben.isOf(Blocks.POWDER_SNOW)
                || world.getBlockState(abriss).isOf(Blocks.SNOW) || world.getBiome(abriss).value().getTemperature() < 0.15f;
        this.schutt = lawine ? Blocks.SNOW_BLOCK.getDefaultState()
                : (oben.isIn(BlockTags.BASE_STONE_OVERWORLD) || oben.isOf(Blocks.COBBLESTONE) ? Blocks.COBBLESTONE.getDefaultState()
                : Blocks.GRAVEL.getDefaultState());
        planePfad();
        planeAbriss();
        Fx.ton(world, abriss.getX(), abriss.getY(), abriss.getZ(), ModSounds.LAWINE, 10f, lawine ? 1.1f : 0.85f);
    }

    /** Der Weg des steilsten Abstiegs vom Abriss bis in die Ebene. */
    private void planePfad() {
        double x = abriss.getX() + 0.5, z = abriss.getZ() + 0.5;
        double y = abriss.getY();
        pfad.add(new Vec3d(x, y, z));
        double vx = 0, vz = 0;
        for (int i = 0; i < 90; i++) {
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
            if (i > 12 && len < 0.6) break; // flaches Gelaende erreicht
            y = ny;
        }
    }

    private void planeAbriss() {
        int r = 11;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dz * dz * 0.6 > r * r) continue;
                int x = abriss.getX() + dx, z = abriss.getZ() + dz;
                if (!Fx.geladen(world, x, z)) continue;
                int top = Fx.grundY(world, x, z);
                int dicke = 4 + random.nextInt(4);
                for (int k = 1; k <= dicke; k++) abrissBloecke.add(new BlockPos(x, top - k, z));
            }
        }
    }

    @Override
    protected void tickIntern() {
        // 1) Abriss: der Hang loest sich
        if (abrissIndex < abrissBloecke.size()) {
            for (int n = 0; n < 140 && abrissIndex < abrissBloecke.size(); n++) {
                BlockPos p = abrissBloecke.get(abrissIndex++);
                BlockState s = world.getBlockState(p);
                if (!zerstoerungAn() || !Fx.zerstoerbar(world, p, s, 4f)) continue;
                if (random.nextInt(6) == 0) {
                    FallingBlockEntity f = FallingBlockEntity.spawnFromBlock(world, p, s);
                    Vec3d dir = richtung(0);
                    f.setVelocity(dir.x * 0.6, 0.2, dir.z * 0.6);
                    f.velocityModified = true;
                    f.setHurtEntities(3f, 30);
                } else {
                    world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
                }
            }
        }
        // 2) Die Walze rast den Hang hinunter
        if (pfad.size() < 2) {
            stoppen();
            return;
        }
        tempo = Math.min(0.62, tempo + 0.008);
        front += tempo / 2.0;
        int i = Math.min(pfad.size() - 1, (int) front);
        Vec3d p = pfad.get(i);
        Vec3d dir = richtung(i);
        walze(p, dir, i);
        if (alter % 2 == 0) Fx.wackeln(world, p, 70, 0.5f, ModNetz.ART_ERDBEBEN);
        if (alter % 70 == 0) Fx.ton(world, p.x, p.y, p.z, ModSounds.LAWINE, 9f, lawine ? 1.1f : 0.85f);
        if (front >= pfad.size() - 1) {
            ablagern();
            stoppen();
        }
    }

    private Vec3d richtung(int i) {
        if (pfad.size() < 2) return new Vec3d(1, 0, 0);
        Vec3d a = pfad.get(Math.min(i, pfad.size() - 2)), b = pfad.get(Math.min(i + 1, pfad.size() - 1));
        Vec3d d = new Vec3d(b.x - a.x, 0, b.z - a.z);
        return d.lengthSquared() < 1e-4 ? new Vec3d(1, 0, 0) : d.normalize();
    }

    private void walze(Vec3d p, Vec3d dir, int i) {
        double breite = 7 + Math.min(14, i * 0.35);
        ParticleEffect wolke = lawine ? ModPartikel.SCHNEESTAUB : ModPartikel.STAUB;
        for (int k = 0; k < 8; k++) {
            Fx.partikelGenau(world, wolke, p.x + random.nextGaussian() * breite * 0.6, p.y + random.nextDouble() * 4,
                    p.z + random.nextGaussian() * breite * 0.6, dir.x * tempo * 0.8 + random.nextGaussian() * 0.05,
                    0.05 + random.nextDouble() * 0.12, dir.z * tempo * 0.8 + random.nextGaussian() * 0.05);
        }
        Fx.partikel(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, schutt), p.x, p.y + 1, p.z, 25, breite * 0.4, 1, breite * 0.4, 0.3);

        Box box = new Box(p.x - breite, p.y - 4, p.z - breite, p.x + breite, p.y + 8, p.z + breite);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator())) {
            schubsen(e, dir.x * 0.25, 0.08, dir.z * 0.25);
            if (e instanceof LivingEntity && alter % 8 == 0) e.damage(world.getDamageSources().fallingBlock(e), 3f);
        }
        if (!zerstoerungAn()) return;
        // Baeume, Pflanzen, Zaeune werden mitgerissen
        for (int k = 0; k < 6; k++) {
            int bx = MathHelper.floor(p.x + random.nextGaussian() * breite * 0.5);
            int bz = MathHelper.floor(p.z + random.nextGaussian() * breite * 0.5);
            if (!Fx.geladen(world, bx, bz)) continue;
            int g = Fx.grundY(world, bx, bz);
            for (int y = g; y < g + 8; y++) {
                BlockPos q = new BlockPos(bx, y, bz);
                BlockState s = world.getBlockState(q);
                if (s.isAir()) continue;
                if (Fx.zerstoerbar(world, q, s, 2.5f)) world.breakBlock(q, false);
            }
        }
        // ein paar Brocken fliegen sichtbar mit
        if (random.nextInt(3) == 0) {
            int bx = MathHelper.floor(p.x + random.nextGaussian() * breite * 0.3);
            int bz = MathHelper.floor(p.z + random.nextGaussian() * breite * 0.3);
            BlockPos q = new BlockPos(bx, Fx.grundY(world, bx, bz) + 1, bz);
            if (world.isAir(q)) {
                FallingBlockEntity f = FallingBlockEntity.spawnFromBlock(world, q, schutt);
                f.setVelocity(dir.x * tempo * 0.9, 0.25, dir.z * tempo * 0.9);
                f.velocityModified = true;
                f.setHurtEntities(2f, 20);
            }
        }
    }

    /** Unten lagert sich ein Schuttkegel ab. */
    private void ablagern() {
        if (!zerstoerungAn()) return;
        int start = Math.max(0, pfad.size() - 10);
        for (int i = start; i < pfad.size(); i++) {
            Vec3d p = pfad.get(i);
            double anteil = (i - start + 1) / (double) (pfad.size() - start);
            int r = (int) (4 + anteil * 6);
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > r) continue;
                    int x = MathHelper.floor(p.x) + dx, z = MathHelper.floor(p.z) + dz;
                    if (!Fx.geladen(world, x, z)) continue;
                    int hoch = (int) Math.round((1 - d / r) * (1.5 + anteil * 2.5) + random.nextDouble() * 0.8);
                    int g = Fx.grundY(world, x, z);
                    for (int k = 0; k < hoch; k++) {
                        BlockPos q = new BlockPos(x, g + k, z);
                        BlockState s = world.getBlockState(q);
                        if (s.isAir() || s.isReplaceable()) world.setBlockState(q, schutt, Block.NOTIFY_LISTENERS);
                    }
                }
            }
        }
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
