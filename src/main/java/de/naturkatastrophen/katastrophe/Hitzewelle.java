package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.KatastrophenManager;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeavesBlock;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Hitzewelle: gleissende Sonne, flimmernde Luft. Teiche und Baeche trocknen aus, Gras verdorrt, Laub wird
 * braun, Felder sterben ab, Staubteufel tanzen ueber das Land und trockenes Gras faengt von selbst Feuer.
 * Wer in der prallen Sonne steht, wird schnell muede und durstig.
 */
public class Hitzewelle extends Katastrophe {
    private static final int DAUER = 3600;
    private final Vec3d mitte;

    public Hitzewelle(ServerWorld world, Vec3d mitte) {
        super(world);
        this.mitte = mitte;
        wetter(WetterTyp.HITZE, mitte.x, mitte.z, 320);
    }

    @Override
    protected void tickIntern() {
        float s = MathHelper.clamp(alter / 400f, 0, 1) * MathHelper.clamp((DAUER - alter) / 300f, 0, 1);
        if (wetter != null) {
            wetter.setzen(mitte.x, mitte.z, s);
            wetter.wind(0.02, 0.01);
        }
        if (alter >= DAUER) {
            stoppen();
            return;
        }
        if (s < 0.4f) return;
        for (ServerPlayerEntity sp : spielerNahe(mitte, 340)) {
            boolean sonne = Fx.imFreien(world, sp) && world.isDay() && !sp.isTouchingWater();
            if (sonne && !sp.isCreative() && !sp.isSpectator()) {
                sp.addExhaustion(0.025f * s);
                if (alter % 200 == 0 && !sp.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) {
                    sp.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 140, 0));
                    if (sp.getHungerManager().getFoodLevel() < 4) sp.damage(world.getDamageSources().onFire(), 1f);
                }
            }
            if (alter % 3 == 0) Fx.partikel(world, ModPartikel.DAMPF, sp.getX(), sp.getY() + 0.3, sp.getZ(), 1, 12, 0.2, 12, 0.01);
            if (!zerstoerungAn()) continue;
            for (int i = 0; i < (int) (26 * s); i++) {
                BlockPos p = zufallsOberflaeche(sp.getPos(), 60);
                if (p != null) austrocknen(p);
            }
            // Selbstentzuendung von trockenem Gras und Laub
            if (random.nextInt(140) == 0) {
                for (int i = 0; i < 20; i++) {
                    BlockPos p = zufallsOberflaeche(sp.getPos(), 50);
                    if (p == null) continue;
                    BlockState st = world.getBlockState(p);
                    if ((st.isOf(ModBloecke.VERDORRTES_GRAS) || st.isOf(ModBloecke.VERDORRTES_LAUB)) && world.isAir(p.up())) {
                        world.setBlockState(p.up(), AbstractFireBlock.getState(world, p.up()));
                        break;
                    }
                }
            }
            // Staubteufel
            if (alter % 450 == 120) {
                double a = random.nextDouble() * Math.PI * 2, d = 30 + random.nextDouble() * 30;
                Vec3d start = sp.getPos().add(Math.cos(a) * d, 0, Math.sin(a) * d);
                if (Fx.geladen(world, MathHelper.floor(start.x), MathHelper.floor(start.z))) {
                    KatastrophenManager.hinzufuegen(new Tornado(world, start, a + Math.PI + random.nextGaussian() * 0.6, null,
                            TornadoEntity.STAUBTEUFEL, 0.8f + random.nextFloat() * 0.5f, false));
                }
            }
        }
    }

    private void austrocknen(BlockPos p) {
        BlockState s = world.getBlockState(p);
        if (s.isOf(Blocks.WATER) && s.getFluidState().isStill() && !world.getBiome(p).isIn(BiomeTags.IS_OCEAN)
                && !world.getBiome(p).isIn(BiomeTags.IS_RIVER)) {
            if (random.nextInt(4) == 0) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                Fx.partikel(world, ModPartikel.DAMPF, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0.02);
            }
        } else if (s.isOf(Blocks.GRASS_BLOCK) && random.nextInt(3) == 0) {
            world.setBlockState(p, ModBloecke.VERDORRTES_GRAS.getDefaultState());
        } else if (s.isIn(BlockTags.LEAVES) && !s.isOf(ModBloecke.VERDORRTES_LAUB) && random.nextInt(4) == 0) {
            BlockState tot = ModBloecke.VERDORRTES_LAUB.getDefaultState();
            if (s.contains(LeavesBlock.DISTANCE)) tot = tot.with(LeavesBlock.DISTANCE, s.get(LeavesBlock.DISTANCE));
            if (s.contains(LeavesBlock.PERSISTENT)) tot = tot.with(LeavesBlock.PERSISTENT, s.get(LeavesBlock.PERSISTENT));
            world.setBlockState(p, tot, Block.NOTIFY_LISTENERS);
        } else if (s.isIn(BlockTags.CROPS) || s.isIn(BlockTags.FLOWERS) || s.isOf(Blocks.GRASS) || s.isOf(Blocks.FERN)) {
            world.setBlockState(p, Blocks.DEAD_BUSH.getDefaultState(), Block.NOTIFY_LISTENERS);
        } else if (s.isOf(Blocks.SNOW) || s.isOf(Blocks.ICE)) {
            world.setBlockState(p, Blocks.AIR.getDefaultState());
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.HITZEWELLE;
    }

    @Override
    public Vec3d getPosition() {
        return mitte;
    }
}
