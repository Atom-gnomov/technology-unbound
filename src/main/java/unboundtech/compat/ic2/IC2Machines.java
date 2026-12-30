package unboundtech.compat.ic2;

import ic2.core.block.TileEntityBlock;
import ic2.core.block.generator.tileentity.TileEntityGenerator;
import ic2.core.block.heatgenerator.tileentity.TileEntitySolidHeatGenerator;
import ic2.core.block.machine.tileentity.TileEntityIronFurnace;
import ic2.core.item.block.ItemBlockTileEntity;
import ic2.core.ref.TeBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import unboundtech.UTLog;

/** Ставит машины IC2 в мир: своего состояния блока у них нет, нужен ещё и тайл. */
public final class IC2Machines {

    private IC2Machines() {
    }

    /** Стоит ли здесь машина IC2. */
    public static boolean stands(World world, BlockPos pos) {
        return world.isBlockLoaded(pos) && world.getTileEntity(pos) instanceof TileEntityBlock;
    }

    /**
     * Горит ли здесь топливо, которого в печи хватило бы на столько тиков.
     * Генераторы IC2 делят это число на четыре, железная печь берёт целиком.
     */
    public static boolean burns(TileEntity tile, int time) {
        if (tile instanceof TileEntityGenerator) {
            return ((TileEntityGenerator) tile).totalFuel == time / 4 && ((TileEntityGenerator) tile).isConverting();
        }
        if (tile instanceof TileEntitySolidHeatGenerator) {
            return ((TileEntitySolidHeatGenerator) tile).itemFuelTime == time / 4
                    && ((TileEntitySolidHeatGenerator) tile).isConverting();
        }
        return tile instanceof TileEntityIronFurnace && ((TileEntityIronFurnace) tile).totalFuel == time
                && ((TileEntityIronFurnace) tile).fuel > 0;
    }

    /** Пустая машина лицом в эту сторону; если такой в IC2 нет, место останется пустым. */
    public static void place(World world, BlockPos pos, EnumFacing side, String name) {
        ItemStack stack = IC2Handles.item("te", name);
        if (stack.isEmpty()) {
            return;
        }
        try {
            TileEntityBlock machine = TileEntityBlock.instantiate(
                    TeBlock.valueOf(name).getTeClass());
            // Без игрока IC2 поворачивает машину лицом от указанной стороны.
            ItemBlockTileEntity.placeTeBlock(stack, null, world, pos, side.getOpposite(), machine);
        } catch (RuntimeException | LinkageError e) {
            UTLog.warn("IC2 machine {} not placed: {}", name, e.toString());
        }
    }
}
