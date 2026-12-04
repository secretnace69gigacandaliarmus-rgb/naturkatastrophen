package de.naturkatastrophen.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.SnowBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

/** Vulkanasche, die sich wie Schnee in Schichten ablagert, aber nicht schmilzt. */
public class AscheSchichtBlock extends SnowBlock {
    public AscheSchichtBlock(Settings settings) {
        super(settings);
    }

    @Override
    public void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        // Asche schmilzt nicht
    }
}
