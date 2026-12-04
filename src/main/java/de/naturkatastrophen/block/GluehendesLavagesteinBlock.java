package de.naturkatastrophen.block;

import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModPartikel;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * Frisch erstarrte Lava: glueht, ist heiss und kuehlt mit der Zeit zu normalem Lavagestein ab.
 */
public class GluehendesLavagesteinBlock extends Block {
    public GluehendesLavagesteinBlock(Settings settings) {
        super(settings);
    }

    @Override
    public void onSteppedOn(World world, BlockPos pos, BlockState state, Entity entity) {
        if (!entity.bypassesSteppingEffects() && entity instanceof LivingEntity && !entity.isFireImmune()) {
            entity.damage(world.getDamageSources().hotFloor(), 1.0f);
        }
        super.onSteppedOn(world, pos, state, entity);
    }

    @Override
    public void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        // im Schnitt nach einigen Minuten abgekuehlt
        if (random.nextInt(4) == 0) {
            world.setBlockState(pos, ModBloecke.LAVAGESTEIN.getDefaultState());
        }
    }

    @Override
    public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(6) == 0 && world.getBlockState(pos.up()).isAir()) {
            world.addParticle(ModPartikel.DAMPF, pos.getX() + random.nextDouble(), pos.getY() + 1.05,
                    pos.getZ() + random.nextDouble(), 0, 0.02, 0);
        }
    }
}
