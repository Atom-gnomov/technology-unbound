package unboundtech.common.blocks.wasteland;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import unboundtech.UnboundTech;
import unboundtech.common.radiation.RadRules;
import unboundtech.common.radiation.Radiation;

/** Заражённая вода: стоит лужей, не течёт и не размножается. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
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

    /** Бутылка смотрит только на материал и набрала бы здесь чистой воды. */
    @SubscribeEvent
    public static void onBottle(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().getItem() != Items.GLASS_BOTTLE) {
            return;
        }
        EntityPlayer player = event.getEntityPlayer();
        Vec3d eye = player.getPositionEyes(1.0F);
        RayTraceResult hit = event.getWorld().rayTraceBlocks(eye, eye.add(player.getLookVec().scale(5.0)), true);
        if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK
                && event.getWorld().getBlockState(hit.getBlockPos()).getBlock() instanceof BlockContaminatedWater) {
            event.setCanceled(true);
        }
    }

    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity body) {
        if (!world.isRemote && body instanceof EntityLivingBase && body.ticksExisted % 20 == 0) {
            Radiation.expose((EntityLivingBase) body, RadRules.CRUST_DOSE, RadRules.CRUST_CAP);
        }
    }
}
