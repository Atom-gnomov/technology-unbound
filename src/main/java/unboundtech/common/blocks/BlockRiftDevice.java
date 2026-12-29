package unboundtech.common.blocks;

import net.minecraft.block.SoundType;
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

/**
 * Генератор и ячейка архива (`docs/design/rift_halls.md` §4). Состояние видно по
 * самому блоку, решает о нём {@link HallPower}.
 */
public class BlockRiftDevice extends BlockRiftFacing {

    public static final PropertyInteger STAGE = PropertyInteger.create("stage", 0, 2);

    /** Генератор стоит, ждёт предохранитель, работает. */
    public static final int STOPPED = 0;
    public static final int BLOWN = 1;
    public static final int RUNNING = 2;
    /** Ячейка заперта, отперта, пуста. */
    public static final int LOCKED = 0;
    public static final int READY = 1;
    public static final int EMPTY = 2;

    private final boolean generator;

    public BlockRiftDevice(boolean generator) {
        super(SoundType.METAL);
        this.fixed();
        this.generator = generator;
        this.setDefaultState(this.getDefaultState().withProperty(STAGE, 0));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, STAGE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return super.getStateFromMeta(meta & 3).withProperty(STAGE, Math.min(2, meta >> 2));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return super.getMetaFromState(state) | state.getValue(STAGE) << 2;
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        int stage = state.getValue(STAGE);
        return this.generator ? stage == RUNNING ? 12 : stage == BLOWN ? 4 : 0 : stage == READY ? 9 : 3;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand, EnumFacing side,
                                    float hitX, float hitY, float hitZ) {
        if (hand == EnumHand.MAIN_HAND && !world.isRemote) {
            if (this.generator) {
                HallPower.crank(world, pos, state, player);
            } else {
                HallPower.unlock(world, pos, state, player);
            }
        }
        return true;
    }
}
