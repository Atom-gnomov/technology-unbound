package unboundtech.common.blocks.wasteland;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Пепел: лежит слоями, как снег, но не тает. Огонь рядом с ним гаснет. */
public class BlockAshLayer extends BlockSnow {

    public BlockAshLayer() {
        this.setHardness(0.1F);
        this.setSoundType(SoundType.SAND);
        this.setHarvestLevel("shovel", 0);
        this.setTickRandomly(false);
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Item.getItemFromBlock(this);
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random random) {
        return state.getValue(LAYERS);
    }

    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        return MapColor.STONE;
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        super.onBlockAdded(world, pos, state);
        smother(world, pos);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        super.neighborChanged(state, world, pos, block, from);
        if (world.getBlockState(pos).getBlock() == this) {
            smother(world, pos);
        }
    }

    private static void smother(World world, BlockPos pos) {
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos at = pos.offset(side);
            if (!world.isRemote && world.isBlockLoaded(at) && world.getBlockState(at).getBlock() == Blocks.FIRE) {
                world.playEvent(1009, at, 0);
                world.setBlockToAir(at);
            }
        }
    }

    /** По тонкому слою идут, не замечая его: звук и пыль даёт он, а не земля под ним. */
    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity body) {
        if (world.isRemote && body.onGround && body.motionX * body.motionX + body.motionZ * body.motionZ > 0.002
                && world.rand.nextInt(4) == 0) {
            world.spawnParticle(EnumParticleTypes.BLOCK_DUST, body.posX, body.posY + 0.1, body.posZ,
                    0.0, 0.08, 0.0, Block.getStateId(state));
        }
    }
}
