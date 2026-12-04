package de.naturkatastrophen.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** Ein Eiszapfen, der von Dachkanten und Aesten haengt. */
public class EiszapfenBlock extends Block {
    private static final VoxelShape FORM = Block.createCuboidShape(5, 2, 5, 11, 16, 11);

    public EiszapfenBlock(Settings settings) {
        super(settings);
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return FORM;
    }
}
