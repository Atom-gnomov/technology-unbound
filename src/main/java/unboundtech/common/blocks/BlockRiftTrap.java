package unboundtech.common.blocks;

import java.util.function.Supplier;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Паровое сопло и пресс: блок стоит на месте, действует его тайл. */
public class BlockRiftTrap extends BlockRiftFacing {

    private final Supplier<TileEntity> tile;

    public BlockRiftTrap(Supplier<TileEntity> tile) {
        super(SoundType.METAL);
        this.tile = tile;
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return this.tile.get();
    }

    @Override
    public boolean eventReceived(IBlockState state, World world, BlockPos pos, int id, int param) {
        TileEntity tile = world.getTileEntity(pos);
        return tile != null && tile.receiveClientEvent(id, param);
    }
}
