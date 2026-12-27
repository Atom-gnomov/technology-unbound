package unboundtech.common.blocks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import unboundtech.common.tiles.TileCartridgeLine;

/**
 * Патронная Линия (`cartridge_line.md`): ПКМ ключом — режим
 * «патроны ↔ лента» (приём Конденсатора: оба ключа зовут setFacing,
 * поворот блока после установки этим потерян — цена решения та же).
 */
public class BlockCartridgeLine extends BlockMachineBase {

    public BlockCartridgeLine() {
        super(TileCartridgeLine.TIER);
    }

    @Override
    protected int activeLightLevel() {
        return 7;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileCartridgeLine();
    }

    @Override
    protected boolean hasModes() {
        return TileCartridgeLine.BELTS;
    }

    @Override
    public boolean setFacing(World world, BlockPos pos, EnumFacing newDirection,
                             EntityPlayer player) {
        TileEntity tile = world.getTileEntity(pos);
        if (!TileCartridgeLine.BELTS) {
            return super.setFacing(world, pos, newDirection, player);
        }
        return tile instanceof TileCartridgeLine && switchMode(world, player, "cartridge_line",
                () -> ((TileCartridgeLine) tile).toggleMode());
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileCartridgeLine) {
            InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(),
                    ((TileCartridgeLine) tile).takeReadyBelt());
        }
        super.breakBlock(world, pos, state);
    }
}
