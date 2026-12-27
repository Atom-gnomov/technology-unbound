package unboundtech.common.blocks;

import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import unboundtech.common.tiles.TileAethericEngine;

/** Эфирный Двигатель: EU ↔ вис узла, направление меняют кнопкой или ключом. */
public class BlockAethericEngine extends BlockMachineBase {

    /** Берёт ли машина вис из узла; хранит это тайл, здесь только вид лица. */
    public static final PropertyBool DRAWING = PropertyBool.create("drawing");

    public BlockAethericEngine() {
        super(TileAethericEngine.SINK_TIER);
        this.setDefaultState(this.getDefaultState().withProperty(DRAWING, Boolean.FALSE));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, ACTIVE, DRAWING);
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return state.withProperty(DRAWING, tile instanceof TileAethericEngine
                && ((TileAethericEngine) tile).isDrawing());
    }

    @Override
    protected int activeLightLevel() {
        // 7 — как у работающего генератора IC2: канон machine_feedback.md §4
        // задаёт одну светимость всем машинам.
        return 7;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileAethericEngine();
    }

    @Override
    protected boolean hasModes() {
        return true;
    }

    @Override
    public boolean setFacing(World world, BlockPos pos, EnumFacing newDirection,
                             EntityPlayer player) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileAethericEngine && switchMode(world, player, "aetheric_engine",
                () -> ((TileAethericEngine) tile).toggleMode());
    }
}
