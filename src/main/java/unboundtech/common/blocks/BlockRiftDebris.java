package unboundtech.common.blocks;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import unboundtech.common.rift.RiftWear;

/** Щебень, мох и иней на полу; обрывки проводов, корни и сосульки под потолком. */
public class BlockRiftDebris extends BlockRift {

    public static final PropertyEnum<RiftWear> WEAR = PropertyEnum.create("wear", RiftWear.class,
            RiftWear.COLLAPSED, RiftWear.OVERGROWN, RiftWear.FROZEN);

    private final boolean hanging;

    public BlockRiftDebris(boolean hanging) {
        super(SoundType.PLANT);
        this.hanging = hanging;
        this.shaped(0, hanging ? 16 : 1);
        this.setHardness(0.1F);
        this.setResistance(0.5F);
        this.setHarvestLevel("pickaxe", 0);
        this.setDefaultState(this.blockState.getBaseState().withProperty(WEAR, RiftWear.COLLAPSED));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, WEAR);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(WEAR, RiftWear.byIndex(1 + meta % 3));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(WEAR).ordinal() - 1;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return NULL_AABB;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public net.minecraft.block.state.BlockFaceShape getBlockFaceShape(
            IBlockAccess world, IBlockState state, BlockPos pos, net.minecraft.util.EnumFacing face) {
        return net.minecraft.block.state.BlockFaceShape.UNDEFINED;
    }

    @Override
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public net.minecraft.util.BlockRenderLayer getRenderLayer() {
        return net.minecraft.util.BlockRenderLayer.CUTOUT;
    }

    @Override
    public boolean isPassable(IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
        return true;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        BlockPos hold = this.hanging ? pos.up() : pos.down();
        if (from.equals(hold) && world.getBlockState(hold).getMaterial().isReplaceable()) {
            world.setBlockToAir(pos);
        }
    }
}
