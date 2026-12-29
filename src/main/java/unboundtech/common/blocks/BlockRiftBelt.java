package unboundtech.common.blocks;

import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

/** Конвейер в полу: везёт всё, что на нём стоит, туда, куда смотрит. */
public class BlockRiftBelt extends BlockRiftFacing {

    /** Чуть ниже полного блока: иначе ваниль не сообщит, что на нём стоят. */
    private static final AxisAlignedBB LOW = new AxisAlignedBB(0, 0, 0, 1, 0.95, 1);
    private static final double PULL = 0.11;
    /** До трения; на деле выходит 0,12 блока за тик, вдвое медленнее шага. */
    private static final double SPEED = 0.22;

    public BlockRiftBelt() {
        super(SoundType.METAL);
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return LOW;
    }

    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, Entity entity) {
        if (!entity.onGround || entity instanceof EntityPlayer
                && ((EntityPlayer) entity).capabilities.isFlying) {
            return;
        }
        EnumFacing way = state.getValue(FACING);
        entity.motionX = pull(entity.motionX, way.getXOffset());
        entity.motionZ = pull(entity.motionZ, way.getZOffset());
    }

    private static double pull(double motion, int way) {
        return way == 0 || motion * way >= SPEED ? motion
                : way * Math.min(SPEED, motion * way + PULL);
    }
}
