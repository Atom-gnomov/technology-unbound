package unboundtech.common.tiles;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import unboundtech.common.blocks.BlockRiftFacing;
import unboundtech.common.radiation.Radiation;

/** Треснувший кожух реактора: облучает тех, кто стоит у него на виду. */
public class TileRiftLeak extends TileEntity implements ITickable {

    private static final int EVERY = 20;
    private static final double REACH = 4.0;
    private static final int DOSE = 60;
    private static final int CAP = 400;

    @Override
    public void update() {
        EnumFacing way = this.world.getBlockState(this.pos).getBlock() instanceof BlockRiftFacing
                ? this.world.getBlockState(this.pos).getValue(BlockRiftFacing.FACING) : EnumFacing.UP;
        Vec3d crack = new Vec3d(this.pos).add(0.5 + way.getXOffset() * 0.6, 0.5 + way.getYOffset() * 0.6,
                0.5 + way.getZOffset() * 0.6);
        if (this.world.isRemote) {
            if (this.world.rand.nextInt(3) == 0) {
                this.world.spawnParticle(EnumParticleTypes.SPELL_MOB,
                        crack.x + (this.world.rand.nextDouble() - 0.5) * 0.6,
                        crack.y + (this.world.rand.nextDouble() - 0.5) * 0.6,
                        crack.z + (this.world.rand.nextDouble() - 0.5) * 0.6, 0.45, 0.9, 0.2);
            }
            return;
        }
        if (this.world.getTotalWorldTime() % EVERY != 0) {
            return;
        }
        for (EntityPlayer player : this.world.getEntitiesWithinAABB(EntityPlayer.class,
                new AxisAlignedBB(this.pos).grow(REACH))) {
            if (player.getDistanceSq(crack.x, crack.y, crack.z) <= REACH * REACH
                    && this.world.rayTraceBlocks(crack, player.getPositionEyes(1.0F), false, true, false)
                    == null) {
                Radiation.expose(player, DOSE, CAP);
            }
        }
    }
}
