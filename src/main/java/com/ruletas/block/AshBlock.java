package com.ruletas.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Capa fina de ceniza (la marca que deja el sacrificado). Se va deshaciendo sola: con los "random ticks" avanza una etapa
 * más o menos cada día de Minecraft (24000 ticks) y a la quinta desaparece. Se puede pisar y reemplazar.
 */
public class AshBlock extends Block {
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 4);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

    public AshBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(AGE);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    public boolean isRandomlyTicking(BlockState s) { return true; }

    @Override
    public void randomTick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        // con randomTickSpeed 3 cada bloque recibe ~17 ticks por día: 1/18 de probabilidad = una etapa por día de media
        if (r.nextInt(18) != 0) return;
        int age = s.getValue(AGE);
        if (age >= 4) l.removeBlock(p, false);
        else l.setBlock(p, s.setValue(AGE, age + 1), 2);
    }

    @Override
    public boolean canSurvive(BlockState s, LevelReader l, BlockPos p) {
        return Block.canSupportCenter(l, p.below(), Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        return !s.canSurvive(l, p) ? Blocks.AIR.defaultBlockState() : super.updateShape(s, d, n, l, p, np);
    }
}
