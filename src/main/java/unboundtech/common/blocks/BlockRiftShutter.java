package unboundtech.common.blocks;

import java.util.Random;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/** Затвор перед ареной. Получив питание, уходит в пол ряд за рядом, начиная с верхнего. */
public class BlockRiftShutter extends BlockRift {

    public static final PropertyBool SINKING = PropertyBool.create("sinking");
    private static final int ROW_TICKS = 9;

    public BlockRiftShutter() {
        super(SoundType.METAL);
        this.fixed();
        this.setDefaultState(this.blockState.getBaseState().withProperty(SINKING, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, SINKING);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(SINKING, meta == 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(SINKING) ? 1 : 0;
    }

    /** @param row сколько рядов затвора над этой плитой */
    public void sink(World world, BlockPos pos, int row) {
        world.setBlockState(pos, this.getDefaultState().withProperty(SINKING, true), 2);
        world.scheduleUpdate(pos, this, ROW_TICKS * (row + 2));
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random rand) {
        if (state.getValue(SINKING)) {
            world.setBlockToAir(pos);
            if (world.getBlockState(pos.west()).getBlock() != this) {   // один звук на ряд
                world.playSound(null, pos.add(2, 0, 0), SoundEvents.BLOCK_PISTON_CONTRACT,
                        SoundCategory.BLOCKS, 1.2F, 0.5F);
            }
        }
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand, EnumFacing side,
                                    float hitX, float hitY, float hitZ) {
        if (hand == EnumHand.MAIN_HAND && !world.isRemote) {
            player.sendStatusMessage(new TextComponentTranslation(
                    "unboundtech.message.halls.shutter"), true);
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE,
                    SoundCategory.BLOCKS, 0.6F, 0.5F);
        }
        return true;
    }
}
