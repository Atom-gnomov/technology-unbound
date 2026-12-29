package unboundtech.common.blocks;

import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import unboundtech.common.rift.HallPower;

/** Рубильник щитовой: знак, лампа напряжения и ручка. */
public class BlockRiftBreaker extends BlockRift {

    public static final PropertyInteger SIGN = PropertyInteger.create("sign", 0, 3);
    /** Есть ли напряжение и опущена ли ручка. */
    public static final PropertyBool LIVE = PropertyBool.create("live");
    public static final PropertyBool DOWN = PropertyBool.create("down");

    public BlockRiftBreaker() {
        super(SoundType.METAL);
        this.fixed();
        this.setDefaultState(this.blockState.getBaseState().withProperty(SIGN, 0)
                .withProperty(LIVE, false).withProperty(DOWN, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, SIGN, LIVE, DOWN);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(SIGN, meta & 3).withProperty(LIVE, (meta & 4) != 0)
                .withProperty(DOWN, (meta & 8) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(SIGN) | (state.getValue(LIVE) ? 4 : 0) | (state.getValue(DOWN) ? 8 : 0);
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(LIVE) ? 9 : 0;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand, EnumFacing side,
                                    float hitX, float hitY, float hitZ) {
        if (hand == EnumHand.MAIN_HAND && !world.isRemote) {
            HallPower.flip(world, pos, state, player);
        }
        return true;
    }
}
