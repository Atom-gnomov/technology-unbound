package unboundtech.common.blocks.wasteland;

import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.EnumPlantType;
import net.minecraftforge.common.IPlantable;

/** Пепельная земля. Трава на неё не расползается, но саженец под крышей приживётся. */
public class BlockAshenDirt extends BlockWaste {

    public BlockAshenDirt() {
        super(Material.GROUND, MapColor.GRAY, SoundType.GROUND, "shovel", 0.5F, 0.8F);
    }

    @Override
    public boolean canSustainPlant(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side,
                                   IPlantable plant) {
        return side == EnumFacing.UP && plant.getPlantType(world, pos.up()) == EnumPlantType.Plains;
    }
}
