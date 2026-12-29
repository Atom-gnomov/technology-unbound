package unboundtech.common.blocks;

import javax.annotation.Nullable;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import unboundtech.common.tiles.TileAwakeningPedestal;

/** Пьедестал Пробуждения: три Заряженные Искры будят Колосса (`flux_colossus.md` §6). */
public class BlockAwakeningPedestal extends BlockRift implements ITileEntityProvider {

    public BlockAwakeningPedestal() {
        super(SoundType.METAL);
        this.shaped(1, 15).fixed();
        this.setLightLevel(0.4F);
    }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileAwakeningPedestal();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand, EnumFacing side,
                                    float hitX, float hitY, float hitZ) {
        TileEntity tile = world.getTileEntity(pos);
        if (hand == EnumHand.MAIN_HAND && !world.isRemote && tile instanceof TileAwakeningPedestal) {
            ((TileAwakeningPedestal) tile).touch(player);
        }
        return true;
    }
}
