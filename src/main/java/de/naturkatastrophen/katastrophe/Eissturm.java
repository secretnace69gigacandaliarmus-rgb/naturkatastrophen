package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.TruemmerEntity;
import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Eissturm: unterkuehlter Regen gefriert beim Aufprall. Alles ueberzieht sich mit spiegelglattem Glatteis,
 * Wasser friert zu, an Dachkanten und Aesten wachsen Eiszapfen, die herabstuerzen, und unter der Last der
 * Eispanzer brechen Aeste aus den Baeumen.
 */
public class Eissturm extends Katastrophe {
    private static final int DAUER = 2800;
    private final Vec3d mitte;

    public Eissturm(ServerWorld world, Vec3d mitte) {
        super(world);
        this.mitte = mitte;
        wetter(WetterTyp.EISREGEN, mitte.x, mitte.z, 170);
    }

    @Override
    protected void tickIntern() {
        float s = MathHelper.clamp(alter / 300f, 0, 1) * MathHelper.clamp((DAUER - alter) / 300f, 0, 1);
        if (wetter != null) {
            wetter.setzen(mitte.x, mitte.z, s);
            wetter.wind(0.05, 0.02);
        }
        if (alter >= DAUER) {
            stoppen();
            return;
        }
        if (s < 0.4f) return;
        for (ServerPlayerEntity sp : spielerNahe(mitte, 200)) {
            if (zerstoerungAn()) {
                for (int i = 0; i < (int) (24 * s); i++) {
                    BlockPos p = zufallsOberflaeche(sp.getPos(), 40);
                    if (p != null) vereisen(p);
                }
                if (alter % 30 == 0) eiszapfenFallen(sp);
            }
            // Kaelte im Freien
            if (Fx.imFreien(world, sp) && sp.canFreeze() && !sp.isCreative()) {
                sp.setFrozenTicks(Math.min(sp.getMinFreezeDamageTicks() + 40, sp.getFrozenTicks() + 2));
            }
        }
        if (alter % 40 == 0) {
            Box box = new Box(mitte.x - 170, world.getBottomY(), mitte.z - 170, mitte.x + 170, world.getTopY(), mitte.z + 170);
            for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !(e instanceof ServerPlayerEntity))) {
                if (Fx.imFreien(world, e) && e.canFreeze()) e.setFrozenTicks(Math.min(e.getMinFreezeDamageTicks() + 20, e.getFrozenTicks() + 50));
            }
        }
    }

    private void vereisen(BlockPos p) {
        BlockState s = world.getBlockState(p);
        BlockPos drueber = p.up();
        if (!world.isSkyVisible(drueber)) return;
        if (s.isOf(Blocks.WATER) && s.getFluidState().isStill()) {
            world.setBlockState(p, Blocks.ICE.getDefaultState());
        } else if (s.isIn(BlockTags.LEAVES)) {
            // Eispanzer: Aeste brechen
            if (random.nextInt(10) == 0) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(p), s, new Vec3d(random.nextGaussian() * 0.05, 0, random.nextGaussian() * 0.05), 0.9f);
                if (t != null) t.platzChance(0.25f).schaden(0.6f);
                world.playSound(null, p, SoundEvents.BLOCK_WOOD_BREAK, SoundCategory.BLOCKS, 1.2f, 0.7f);
            } else if (random.nextInt(4) == 0) {
                eiszapfen(p);
            }
        } else if (s.isSideSolidFullSquare(world, p, Direction.UP) && world.isAir(drueber) && random.nextInt(3) == 0) {
            world.setBlockState(drueber, ModBloecke.GLATTEIS.getDefaultState());
        } else if (s.isReplaceable() && !s.isAir() && s.getFluidState().isEmpty() && random.nextInt(4) == 0) {
            world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        }
        if (random.nextInt(3) == 0) eiszapfen(p);
    }

    /** Ein Eiszapfen an der Unterseite des Blocks (Dachkante, Ast), falls dort Luft ist. */
    private void eiszapfen(BlockPos p) {
        for (int i = 0; i < 6; i++) {
            BlockPos q = p.add(random.nextInt(5) - 2, -random.nextInt(4), random.nextInt(5) - 2);
            BlockPos unten = q.down();
            BlockState s = world.getBlockState(q);
            if ((s.isIn(BlockTags.LEAVES) || s.isSideSolidFullSquare(world, q, Direction.DOWN)) && world.isAir(unten)
                    && world.isAir(unten.down())) {
                world.setBlockState(unten, ModBloecke.EISZAPFEN.getDefaultState());
                return;
            }
        }
    }

    /** Eiszapfen ueber dem Spieler loesen sich und stuerzen herab. */
    private void eiszapfenFallen(ServerPlayerEntity sp) {
        BlockPos b = sp.getBlockPos();
        for (int i = 0; i < 30; i++) {
            BlockPos q = b.add(random.nextInt(13) - 6, 2 + random.nextInt(10), random.nextInt(13) - 6);
            if (!world.getBlockState(q).isOf(ModBloecke.EISZAPFEN)) continue;
            world.setBlockState(q, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(q), ModBloecke.EISZAPFEN.getDefaultState(), new Vec3d(0, -0.2, 0), 1f);
            if (t != null) t.platzChance(0f).schaden(2.5f);
            world.playSound(null, q, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.BLOCKS, 0.8f, 1.6f);
            return;
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.EISSTURM;
    }

    @Override
    public Vec3d getPosition() {
        return mitte;
    }
}
