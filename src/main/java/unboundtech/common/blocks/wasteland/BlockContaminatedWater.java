package unboundtech.common.blocks.wasteland;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import unboundtech.UnboundTech;
import unboundtech.common.radiation.RadRules;
import unboundtech.common.radiation.Radiation;

/** Заражённая вода: стоит лужей, не течёт и не размножается. */
public class BlockContaminatedWater extends BlockFluidClassic {

    public static final Fluid FLUID = new Fluid("contaminated_water",
            new ResourceLocation(UnboundTech.MODID, "blocks/contaminated_water"),
            new ResourceLocation(UnboundTech.MODID, "blocks/contaminated_water"))
            .setLuminosity(3).setDensity(1100).setViscosity(1500);

    static {
        FluidRegistry.registerFluid(FLUID);
        FluidRegistry.addBucketForFluid(FLUID);
    }

    public BlockContaminatedWater() {
        super(FLUID, Material.WATER);
        this.setQuantaPerBlock(1);
        this.setLightLevel(3.0F / 15.0F);
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
    }

    @Override
    public void neighborChanged(IBlockState state, World world, BlockPos pos, Block block, BlockPos from) {
    }

    @Override
    public void updateTick(World world, BlockPos pos, IBlockState state, Random random) {
    }

    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity body) {
        if (!world.isRemote && body instanceof EntityLivingBase && body.ticksExisted % 20 == 0) {
            Radiation.expose((EntityLivingBase) body, RadRules.CRUST_DOSE, RadRules.CRUST_CAP);
        }
    }
}
