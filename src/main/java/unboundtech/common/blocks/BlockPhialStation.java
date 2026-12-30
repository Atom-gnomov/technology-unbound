package unboundtech.common.blocks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.tiles.TilePhialStation;

/** Фиал-станция: ключ меняет розлив на слив, полный фиал в руке задаёт аспект. */
public class BlockPhialStation extends BlockMachineBase {

    public BlockPhialStation() {
        super(TilePhialStation.TIER);
    }

    @Override
    protected int activeLightLevel() {
        return 5;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TilePhialStation();
    }

    @Override
    protected boolean hasModes() {
        return true;
    }

    @Override
    public boolean setFacing(World world, BlockPos pos, EnumFacing newDirection, EntityPlayer player) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TilePhialStation && switchMode(world, player, "phial_station",
                () -> ((TilePhialStation) tile).toggleMode());
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
                                    EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        Aspect aspect = TilePhialStation.aspectIn(player.getHeldItem(hand));
        TileEntity tile = world.getTileEntity(pos);
        if (aspect == null || player.isSneaking() || !(tile instanceof TilePhialStation)) {
            return super.onBlockActivated(world, pos, state, player, hand, facing, hitX, hitY, hitZ);
        }
        if (!world.isRemote) {
            Aspect chosen = ((TilePhialStation) tile).setFilter(aspect);
            player.sendStatusMessage(chosen == null
                    ? new TextComponentTranslation("unboundtech.message.phial_station.any")
                    : new TextComponentTranslation("unboundtech.message.phial_station.only", chosen.getName()), true);
        }
        return true;
    }
}
