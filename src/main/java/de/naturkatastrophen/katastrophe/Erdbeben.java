package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Erdbeben: der Boden wackelt, Spieler werden durchgeschuettelt, Risse oeffnen sich,
 * Glas zerspringt und Steinbloecke bekommen Risse.
 */
public class Erdbeben extends Katastrophe {
    private static final double RADIUS = 32.0;
    private static final Map<Block, Block> RISSIG = new HashMap<>();

    static {
        RISSIG.put(Blocks.STONE, Blocks.COBBLESTONE);
        RISSIG.put(Blocks.STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);
        RISSIG.put(Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS);
        RISSIG.put(Blocks.DEEPSLATE_TILES, Blocks.CRACKED_DEEPSLATE_TILES);
        RISSIG.put(Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
        RISSIG.put(Blocks.NETHER_BRICKS, Blocks.CRACKED_NETHER_BRICKS);
        RISSIG.put(Blocks.DEEPSLATE, Blocks.COBBLED_DEEPSLATE);
    }

    private final BlockPos zentrum;
    private final int dauer;
    private final List<BlockPos> risse = new ArrayList<>();
    private int rissIndex;

    public Erdbeben(ServerWorld world, BlockPos zentrum) {
        super(world);
        this.zentrum = zentrum;
        this.dauer = 320 + random.nextInt(200); // 16 bis 26 Sekunden
        planeRisse();
    }

    private void planeRisse() {
        int anzahl = 2 + random.nextInt(2);
        for (int i = 0; i < anzahl; i++) {
            double winkel = random.nextDouble() * Math.PI * 2;
            double px = zentrum.getX() + (random.nextDouble() - 0.5) * 10;
            double pz = zentrum.getZ() + (random.nextDouble() - 0.5) * 10;
            int laenge = 18 + random.nextInt(16);
            for (int s = 0; s < laenge; s++) {
                winkel += random.nextGaussian() * 0.25;
                px += Math.cos(winkel);
                pz += Math.sin(winkel);
                risse.add(new BlockPos(MathHelper.floor(px), 0, MathHelper.floor(pz)));
                if (random.nextInt(3) == 0) { // Riss stellenweise verbreitern
                    risse.add(new BlockPos(MathHelper.floor(px + Math.sin(winkel)), 0,
                            MathHelper.floor(pz - Math.cos(winkel))));
                }
            }
        }
        // Risse oeffnen sich von der Mitte nach aussen
        int cx = zentrum.getX(), cz = zentrum.getZ();
        risse.sort(Comparator.comparingInt(
                p -> (p.getX() - cx) * (p.getX() - cx) + (p.getZ() - cz) * (p.getZ() - cz)));
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer) {
            stoppen();
            return;
        }
        float intensitaet = Math.min(1f, (float) Math.sin(Math.PI * alter / dauer) * 1.4f);

        wackeln(intensitaet);
        staubUndToene(intensitaet);
        if (zerstoerungAn() && intensitaet > 0.35f) {
            rissOeffnen();
            schaeden(intensitaet);
        }
    }

    private void wackeln(float intensitaet) {
        Box box = new Box(zentrum.getX() - RADIUS, zentrum.getY() - 20, zentrum.getZ() - RADIUS,
                zentrum.getX() + RADIUS, zentrum.getY() + 30, zentrum.getZ() + RADIUS);
        for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !e.isSpectator())) {
            double dx = e.getX() - zentrum.getX(), dz = e.getZ() - zentrum.getZ();
            double f = intensitaet * Math.max(0, 1 - Math.sqrt(dx * dx + dz * dz) / (RADIUS + 8));
            if (f <= 0.05) continue;

            if (e.isOnGround() && alter % 2 == 0) {
                schubsen(e, (random.nextDouble() - 0.5) * 0.3 * f, random.nextDouble() * 0.12 * f,
                        (random.nextDouble() - 0.5) * 0.3 * f);
            }
            if (e instanceof ServerPlayerEntity spieler) {
                if (alter % 40 == 0 && f > 0.4) {
                    spieler.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 140, 0, false, false));
                }
                if (alter % 6 == 0) {
                    world.playSound(null, spieler.getX(), spieler.getY() - 2, spieler.getZ(),
                            SoundEvents.BLOCK_GRAVEL_BREAK, SoundCategory.WEATHER, 1.5f * (float) f, 0.5f);
                }
                if (alter % 30 == 0) {
                    world.playSound(null, spieler.getX(), spieler.getY() - 4, spieler.getZ(),
                            SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.WEATHER, 0.8f * (float) f, 0.4f);
                }
            }
            if (f > 0.5 && random.nextInt(200) == 0) {
                e.damage(world.getDamageSources().generic(), 1.0f);
            }
        }
    }

    private void staubUndToene(float intensitaet) {
        int n = 1 + (int) (intensitaet * 8);
        int r = (int) RADIUS;
        for (int i = 0; i < n; i++) {
            int bx = zentrum.getX() + random.nextInt(r * 2 + 1) - r;
            int bz = zentrum.getZ() + random.nextInt(r * 2 + 1) - r;
            if (!Fx.geladen(world, bx, bz)) continue;
            int by = Fx.bodenY(world, bx, bz);
            BlockState s = world.getBlockState(new BlockPos(bx, by - 1, bz));
            if (s.isAir() || !s.getFluidState().isEmpty()) continue;
            Fx.partikel(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, s),
                    bx + 0.5, by + 0.1, bz + 0.5, 10, 0.8, 0.05, 0.8, 0.15);
            if (random.nextInt(3) == 0) {
                Fx.partikel(world, ParticleTypes.POOF, bx + 0.5, by + 0.3, bz + 0.5, 2, 0.5, 0.1, 0.5, 0.02);
            }
        }
    }

    private void rissOeffnen() {
        if (rissIndex >= risse.size() || alter % 2 != 0) return;
        BlockPos spalte = risse.get(rissIndex++);
        int bx = spalte.getX(), bz = spalte.getZ();
        if (!Fx.geladen(world, bx, bz)) return;

        int oben = Fx.bodenY(world, bx, bz);
        int tiefe = 4 + random.nextInt(8);
        for (int by = oben - 1; by >= oben - tiefe && by > world.getBottomY() + 1; by--) {
            BlockPos p = new BlockPos(bx, by, bz);
            if (Fx.zerstoerbar(world, p, world.getBlockState(p), 6f)) {
                world.breakBlock(p, false);
            }
        }
        // Manchmal gluehendes Magma am Grund des Risses
        if (random.nextInt(5) == 0) {
            BlockPos grund = new BlockPos(bx, oben - tiefe - 1, bz);
            if (Fx.zerstoerbar(world, grund, world.getBlockState(grund), 6f)) {
                world.setBlockState(grund, Blocks.MAGMA_BLOCK.getDefaultState());
            }
        }
        Fx.partikel(world, ParticleTypes.LARGE_SMOKE, bx + 0.5, oben, bz + 0.5, 4, 0.3, 0.5, 0.3, 0.03);
    }

    private void schaeden(float intensitaet) {
        int r = (int) RADIUS;

        // Bloecke in Gebaeuden und an der Oberflaeche
        int versuche = (int) (6 * intensitaet);
        for (int i = 0; i < versuche; i++) {
            int bx = zentrum.getX() + random.nextInt(r * 2 + 1) - r;
            int bz = zentrum.getZ() + random.nextInt(r * 2 + 1) - r;
            if (!Fx.geladen(world, bx, bz)) continue;
            int by = zentrum.getY() - 4 + random.nextInt(16);
            BlockPos p = new BlockPos(bx, by, bz);
            BlockState s = world.getBlockState(p);

            boolean glas = s.isIn(BlockTags.IMPERMEABLE)
                    || (s.getBlock() instanceof PaneBlock && !s.isOf(Blocks.IRON_BARS));
            if (glas) {
                world.breakBlock(p, false); // Glas zerspringt
                continue;
            }
            Block rissig = RISSIG.get(s.getBlock());
            if (rissig != null) {
                world.setBlockState(p, rissig.getDefaultState());
            }
        }

        // Boden hebt sich: einzelne Bloecke springen kurz hoch
        if (alter % 2 == 0) {
            int bx = zentrum.getX() + random.nextInt(r * 2 + 1) - r;
            int bz = zentrum.getZ() + random.nextInt(r * 2 + 1) - r;
            if (!Fx.geladen(world, bx, bz)) return;
            BlockPos p = new BlockPos(bx, Fx.bodenY(world, bx, bz) - 1, bz);
            BlockState s = world.getBlockState(p);
            if (world.isAir(p.up()) && s.isFullCube(world, p) && Fx.zerstoerbar(world, p, s, 3f)) {
                FallingBlockEntity block = FallingBlockEntity.spawnFromBlock(world, p, s);
                block.setVelocity(0, 0.25 + random.nextDouble() * 0.2, 0);
                block.velocityModified = true;
            }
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
