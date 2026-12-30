package unboundtech.common.blocks.wasteland;

import java.util.Random;
import net.minecraft.block.BlockBush;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.EnumPlantType;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.UTBlocks;

/** Сухостой и Светоцвет: стоят на чём угодно твёрдом и сами не размножаются. */
public class BlockWastePlant extends BlockBush {

    private final boolean dry;

    public BlockWastePlant(boolean dry) {
        super(dry ? Material.VINE : Material.PLANTS, dry ? MapColor.SILVER : MapColor.LIME);
        this.dry = dry;
        this.setSoundType(SoundType.PLANT);
        this.setTickRandomly(false);
    }

    /** Светит слабо, а сам в темноте виден издалека. */
    @Override
    @SideOnly(Side.CLIENT)
    public int getPackedLightmapCoords(IBlockState state, IBlockAccess world, BlockPos pos) {
        return world.getCombinedLight(pos, this.dry ? 0 : 13);
    }

    @Override
    protected boolean canSustainBush(IBlockState state) {
        return true;
    }

    @Override
    public boolean canBlockStay(World world, BlockPos pos, IBlockState state) {
        return world.isSideSolid(pos.down(), EnumFacing.UP);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock().isReplaceable(world, pos)
                && world.isSideSolid(pos.down(), EnumFacing.UP);
    }

    @Override
    public boolean isReplaceable(IBlockAccess world, BlockPos pos) {
        return this.dry;
    }

    @Override
    public EnumPlantType getPlantType(IBlockAccess world, BlockPos pos) {
        return EnumPlantType.Cave;
    }

    @Override
    public int quantityDropped(Random random) {
        return this.dry ? random.nextInt(3) : 1;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Item.getItemFromBlock(this.dry ? UTBlocks.ashLayer : this);
    }
}
