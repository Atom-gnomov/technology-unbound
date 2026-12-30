package unboundtech.common.blocks.wasteland;

import java.util.List;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import unboundtech.common.UTItems;
import unboundtech.common.radiation.RadClouds;
import unboundtech.common.radiation.RadRules;

/** Пузырник: лопается от шага, удара и стрелы. Ножницами его срезают целым, крадучись по нему проходят. */
public class BlockBloatcap extends Block {

    private static final AxisAlignedBB BODY = new AxisAlignedBB(0.125, 0.0, 0.125, 0.875, 0.5, 0.875);

    public BlockBloatcap() {
        super(Material.PLANTS, MapColor.GREEN);
        this.setHardness(0.2F);
        this.setSoundType(SoundType.SLIME);
    }

    private static boolean shears(EntityPlayer player) {
        return player.getHeldItemMainhand().getItem() instanceof ItemShears;
    }

    private void burst(World world, BlockPos pos) {
        if (!world.isRemote && world.getBlockState(pos).getBlock() == this) {
            world.setBlockToAir(pos);
            world.playSound(null, pos, SoundEvents.ENTITY_SLIME_ATTACK, SoundCategory.BLOCKS, 1.0F, 0.6F);
            RadClouds.add(world, new Vec3d(pos).add(0.5, 0.0, 0.5), RadRules.CLOUD_RADIUS, RadRules.SPORES);
        }
    }

    @Override
    public void onEntityWalk(World world, BlockPos pos, Entity body) {
        if (body instanceof EntityLivingBase) {
            this.burst(world, pos);
        }
    }

    @Override
    public void onFallenUpon(World world, BlockPos pos, Entity body, float distance) {
        super.onFallenUpon(world, pos, body, distance);
        if (body instanceof EntityLivingBase) {
            this.burst(world, pos);
        }
    }

    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity body) {
        if (body instanceof IProjectile) {
            this.burst(world, pos);
        }
    }

    @Override
    public void onBlockClicked(World world, BlockPos pos, EntityPlayer player) {
        if (!shears(player) && !player.capabilities.isCreativeMode) {
            this.burst(world, pos);
        }
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand,
                                    EnumFacing side, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getHeldItem(hand);
        if (!(held.getItem() instanceof ItemShears)) {
            return false;
        }
        if (!world.isRemote) {
            world.setBlockToAir(pos);
            world.playSound(null, pos, SoundEvents.ENTITY_SHEEP_SHEAR, SoundCategory.BLOCKS, 1.0F, 1.0F);
            held.damageItem(1, player);
            spawnAsEntity(world, pos, new ItemStack(UTItems.sporeSac));
        }
        return true;
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state,
                             @Nullable net.minecraft.tileentity.TileEntity tile, ItemStack tool) {
        if (tool.getItem() instanceof ItemShears) {
            spawnAsEntity(world, pos, new ItemStack(UTItems.sporeSac));
        }
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Items.AIR;
    }

    private boolean stands(World world, BlockPos pos) {
        return world.isSideSolid(pos.down(), EnumFacing.UP);
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && this.stands(world, pos);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!this.stands(world, pos)) {
            this.burst(world, pos);
        }
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return BODY;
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
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) {
        return BlockFaceShape.UNDEFINED;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add("\u00a7a" + I18n.translateToLocal("unboundtech.tooltip.bloatcap"));
    }
}
