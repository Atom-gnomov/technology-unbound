package unboundtech.common.blocks;

import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import unboundtech.common.rift.HallPlan;

/** Схема питания на стене: знаки четырёх рубильников, провод, генератор и затвор. */
public class BlockRiftScheme extends BlockRift {

    public static final PropertyInteger SIGN = PropertyInteger.create("sign", 0, HallPlan.SEAL);

    public BlockRiftScheme() {
        super(SoundType.METAL);
        this.fixed();
        this.glowing(0.4F);
        this.setDefaultState(this.blockState.getBaseState().withProperty(SIGN, 0));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, SIGN);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(SIGN, Math.min(HallPlan.SEAL, meta));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(SIGN);
    }
}
