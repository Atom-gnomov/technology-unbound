package unboundtech.common.tiles;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import thaumcraft.api.TileThaumcraft;

/** Общая база тайлов мода. */
public abstract class TileMachine extends TileThaumcraft {

    /**
     * Модовому тайлу Forge по умолчанию устраивает пересоздание при любой
     * смене состояния блока, а не только самого блока. Машина меняет состояние
     * при каждом включении, и вместе с тайлом пропадали бы заряд и вещи.
     */
    @Override
    public boolean shouldRefresh(World world, BlockPos pos,
                                 IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }
}
