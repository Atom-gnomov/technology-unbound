package unboundtech.common.blocks.wasteland;

import java.util.List;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.UTBlocks;
import unboundtech.common.radiation.RadClouds;
import unboundtech.common.radiation.RadRules;
import unboundtech.common.radiation.Radiation;
import unboundtech.common.radiation.Wastes;

/**
 * Корка у горячих точек. Единственное, от чего не спасает крыша. Расползается только сама Пустошь:
 * выросшее от корня и принесённое игроком дальше не растёт, поэтому биом ею не зарастёт.
 */
public class BlockRadCrust extends Block {

    public static final PropertyBool ROOT = PropertyBool.create("root");
    private static final AxisAlignedBB FLAT = new AxisAlignedBB(0.0, 0.0, 0.0, 1.0, 0.0625, 1.0);
    /** Случайный такт приходит в среднем раз в 68 секунд, рост нужен примерно раз в 5 минут. */
    private static final int LAZY = 4;
    private static final int REACH = 4;
    private static final int CROWD = 9;

    public BlockRadCrust() {
        super(Material.GROUND, MapColor.LIME);
        this.setHardness(0.3F);
        this.setResistance(0.0F);
        this.setLightLevel(4.0F / 15.0F);
        this.setSoundType(SoundType.SLIME);
        this.setHarvestLevel("shovel", 0);
        this.setTickRandomly(true);
        this.setDefaultState(this.blockState.getBaseState().withProperty(ROOT, false));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, ROOT);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(ROOT) ? 1 : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(ROOT, meta == 1);
    }

    @Override
    public int damageDropped(IBlockState state) {
        return 0;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return FLAT;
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
    @SideOnly(Side.CLIENT)
    public net.minecraft.util.BlockRenderLayer getRenderLayer() {
        return net.minecraft.util.BlockRenderLayer.CUTOUT;
    }

    /** Светит слабо, а сам в темноте виден издалека. */
    @Override
    @SideOnly(Side.CLIENT)
    public int getPackedLightmapCoords(IBlockState state, IBlockAccess world, BlockPos pos) {
        return world.getCombinedLight(pos, 11);
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing side) {
        return side == EnumFacing.DOWN ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @Override
    public boolean canPlaceBlockAt(World world, BlockPos pos) {
        return super.canPlaceBlockAt(world, pos) && world.isSideSolid(pos.down(), EnumFacing.UP);
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
        if (!world.isRemote && !world.isSideSolid(pos.down(), EnumFacing.UP)) {
            this.dropBlockAsItem(world, pos, state, 0);
            world.setBlockToAir(pos);
        }
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        super.breakBlock(world, pos, state);
        if (world.getBlockState(pos).getBlock() != this) {   // смена вида корки облака не даёт
            RadClouds.add(world, new Vec3d(pos).add(0.5, 0.0, 0.5), RadRules.CRUST_RADIUS, RadRules.CRUST_CLOUD);
        }
    }

    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity body) {
        if (!world.isRemote && body instanceof EntityLivingBase && body.ticksExisted % 20 == 0) {
            Radiation.expose((EntityLivingBase) body, RadRules.CRUST_DOSE, RadRules.CRUST_CAP);
        }
    }

    @Override
    public void randomTick(World world, BlockPos pos, IBlockState state, Random random) {
        if (world.isRemote || !state.getValue(ROOT) || random.nextInt(LAZY) != 0 || !Wastes.at(world, pos)
                || !world.isAreaLoaded(pos, REACH)) {
            return;
        }
        int crowd = 0;
        for (BlockPos at : BlockPos.getAllInBoxMutable(pos.add(-REACH, -2, -REACH), pos.add(REACH, 2, REACH))) {
            crowd += world.getBlockState(at).getBlock() == this ? 1 : 0;
        }
        BlockPos next = pos.add(random.nextInt(REACH * 2 + 1) - REACH, 2, random.nextInt(REACH * 2 + 1) - REACH);
        while (next.getY() > pos.getY() - 2 && world.isAirBlock(next.down())) {
            next = next.down();
        }
        if (crowd < CROWD && Wastes.at(world, next) && world.isAirBlock(next)
                && world.getBlockState(next.down()).getBlock() == UTBlocks.ashenDirt) {
            world.setBlockState(next, this.getDefaultState());
        }
    }

    /** Искры над самой коркой видны всем, а дальность облучения показывают Гогглы. */
    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, Random random) {
        if (random.nextInt(4) == 0) {
            world.spawnParticle(EnumParticleTypes.REDSTONE, pos.getX() + random.nextDouble(), pos.getY() + 0.15,
                    pos.getZ() + random.nextDouble(), 0.4, 1.0, 0.15);
        }
        if (unboundtech.client.RadView.goggles()) {
            for (int i = 0; i < 6; i++) {
                double angle = random.nextDouble() * Math.PI * 2.0;
                world.spawnParticle(EnumParticleTypes.REDSTONE, pos.getX() + 0.5 + Math.cos(angle) * 2.5,
                        pos.getY() + 0.15, pos.getZ() + 0.5 + Math.sin(angle) * 2.5, 0.75, 1.0, 0.2);
            }
        }
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add("\u00a7a" + I18n.translateToLocal("unboundtech.tooltip.rad_crust"));
    }
}
