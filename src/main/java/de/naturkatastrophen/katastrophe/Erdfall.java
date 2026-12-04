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
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Erdfall: erst knackt und reisst der Boden ringfoermig, dann bricht er schlagartig ein und ein
 * tiefer Schlund mit steilen Waenden tut sich auf. Liegt der Grund unter dem Grundwasser, laeuft er voll.
 */
public class Erdfall extends Katastrophe {
    private final BlockPos mitte;
    private final int radius;
    private final int tiefe;
    private final double[] randPhasen = new double[4];
    private final List<BlockPos> loch = new ArrayList<>();
    private int lochIndex;
    private static final int RISS_PHASE = 140;

    public Erdfall(ServerWorld world, BlockPos mitte) {
        super(world);
        this.mitte = mitte;
        this.radius = 7 + random.nextInt(7);
        this.tiefe = 26 + random.nextInt(22);
        for (int i = 0; i < 4; i++) randPhasen[i] = random.nextDouble() * Math.PI * 2;
    }

    private double randBei(double w, int y) {
        double tiefenAnteil = (mitte.getY() - y) / (double) tiefe;
        // glockenfoermig: unten etwas weiter
        return radius * (1 + 0.18 * Fx.winkelRauschen(w, randPhasen)) * (1 + 0.15 * Math.sin(tiefenAnteil * Math.PI));
    }

    @Override
    protected void tickIntern() {
        if (alter < RISS_PHASE) {
            risse();
            return;
        }
        if (alter == RISS_PHASE) einsturzVorbereiten();
        einstuerzen();
        if (lochIndex >= loch.size() && alter > RISS_PHASE + 60) {
            abschluss();
            stoppen();
        }
    }

    private void risse() {
        if (alter % 3 == 0) {
            double w = random.nextDouble() * Math.PI * 2;
            int x = MathHelper.floor(mitte.getX() + Math.cos(w) * randBei(w, mitte.getY()));
            int z = MathHelper.floor(mitte.getZ() + Math.sin(w) * randBei(w, mitte.getY()));
            if (Fx.geladen(world, x, z)) {
                int y = Fx.grundY(world, x, z);
                BlockPos p = new BlockPos(x, y - 1, z);
                BlockState s = world.getBlockState(p);
                if (zerstoerungAn() && Fx.zerstoerbar(world, p, s, 3f) && random.nextInt(3) == 0) world.breakBlock(p, false);
                Fx.partikelGenau(world, ModPartikel.STAUB, x + 0.5, y + 0.2, z + 0.5, 0, 0.04, 0);
            }
        }
        if (alter % 20 == 0) {
            Fx.ton(world, mitte.getX(), mitte.getY(), mitte.getZ(), ModSounds.ERDBEBEN, 2f, 1.4f);
            Fx.wackeln(world, Vec3d.ofCenter(mitte), 50, 0.25f, ModNetz.ART_ERDBEBEN);
        }
    }

    private void einsturzVorbereiten() {
        Fx.ton(world, mitte.getX(), mitte.getY(), mitte.getZ(), ModSounds.ERDFALL, 6f, 1.0f);
        Fx.wackeln(world, Vec3d.ofCenter(mitte), 80, 0.9f, ModNetz.ART_ERDBEBEN);
        if (!zerstoerungAn()) return;
        int boden = Math.max(world.getBottomY() + 6, mitte.getY() - tiefe);
        int r = (int) Math.ceil(radius * 1.5);
        for (int y = mitte.getY() + 3; y >= boden; y--) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > randBei(Math.atan2(dz, dx), y)) continue;
                    loch.add(mitte.add(dx, y - mitte.getY(), dz));
                }
            }
        }
        // Oberste Schicht bricht als sichtbare Truemmer ein
        for (BlockPos p : loch) {
            if (p.getY() < mitte.getY() - 1 || random.nextInt(3) > 0) continue;
            BlockState s = world.getBlockState(p);
            if (Fx.zerstoerbar(world, p, s, 10f) && s.isFullCube(world, p)) {
                FallingBlockEntity f = FallingBlockEntity.spawnFromBlock(world, p, s);
                f.setVelocity(random.nextGaussian() * 0.05, -0.3, random.nextGaussian() * 0.05);
                f.dropItem = false;
                f.setHurtEntities(3f, 30);
            }
        }
    }

    private void einstuerzen() {
        BlockState luft = Blocks.AIR.getDefaultState();
        int n = 0;
        while (lochIndex < loch.size() && n < 4500) {
            BlockPos p = loch.get(lochIndex++);
            BlockState s = world.getBlockState(p);
            if (s.isAir() || world.getBlockEntity(p) != null || s.getHardness(world, p) < 0) continue;
            if (!s.getFluidState().isEmpty()) continue;
            world.setBlockState(p, luft, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
            n++;
        }
        for (int i = 0; i < 12; i++) {
            double w = random.nextDouble() * Math.PI * 2, rr = random.nextDouble() * radius;
            Fx.partikelGenau(world, ModPartikel.STAUB, mitte.getX() + Math.cos(w) * rr, mitte.getY() + random.nextDouble() * 2,
                    mitte.getZ() + Math.sin(w) * rr, random.nextGaussian() * 0.06, 0.12 + random.nextDouble() * 0.2, random.nextGaussian() * 0.06);
        }
        BlockState rand = world.getBlockState(mitte.down(2).east(radius + 1));
        if (!rand.isAir()) {
            Fx.partikel(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, rand), mitte.getX(), mitte.getY() - 4, mitte.getZ(),
                    30, radius * 0.6, 4, radius * 0.6, 0.2);
        }
    }

    private void abschluss() {
        if (!zerstoerungAn()) return;
        int boden = Math.max(world.getBottomY() + 6, mitte.getY() - tiefe);
        // Geroell am Grund
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                int hoch = 1 + random.nextInt(3);
                for (int k = 0; k < hoch; k++) {
                    BlockPos p = new BlockPos(mitte.getX() + dx, boden + k, mitte.getZ() + dz);
                    if (world.isAir(p)) world.setBlockState(p, (random.nextBoolean() ? Blocks.GRAVEL : Blocks.COBBLESTONE).getDefaultState(), 2);
                }
            }
        }
        // Grundwasser: liegt der Grund tief, laeuft der Schlund teilweise voll
        int grundwasser = world.getSeaLevel() - 6;
        if (boden < grundwasser) {
            for (int y = boden + 2; y <= Math.min(grundwasser, boden + 10); y++) {
                for (int dx = -radius * 2; dx <= radius * 2; dx++) {
                    for (int dz = -radius * 2; dz <= radius * 2; dz++) {
                        BlockPos p = new BlockPos(mitte.getX() + dx, y, mitte.getZ() + dz);
                        if ((dx * dx + dz * dz) <= radius * radius * 2.4 && world.isAir(p)) world.setBlockState(p, Blocks.WATER.getDefaultState(), 2);
                    }
                }
            }
        }
        // Raender: Nachbarn benachrichtigen, damit Sand nachrutscht und Wasser hineinlaeuft
        for (int i = 0; i < 400; i++) {
            double w = random.nextDouble() * Math.PI * 2;
            int y = mitte.getY() - random.nextInt(tiefe);
            double r = randBei(w, y) + 0.8;
            BlockPos p = BlockPos.ofFloored(mitte.getX() + Math.cos(w) * r, y, mitte.getZ() + Math.sin(w) * r);
            world.updateNeighbors(p, Blocks.AIR);
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.ERDFALL;
    }

    @Override
    public Vec3d getPosition() {
        return Vec3d.ofCenter(mitte);
    }
}
