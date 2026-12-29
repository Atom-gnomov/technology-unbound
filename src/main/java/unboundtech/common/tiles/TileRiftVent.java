package unboundtech.common.tiles;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import unboundtech.common.blocks.BlockRiftFacing;
import unboundtech.common.entities.RiftFolk;

/** Паровое сопло: шипит секунду, потом бьёт струёй. Такт считает по времени мира. */
public class TileRiftVent extends TileEntity implements ITickable {

    private static final int CYCLE = 100;
    private static final int HISS = 20;
    private static final int JET = 30;
    private static final int BURN_EVERY = 10;
    private static final int REACH = 3;
    private static final float DAMAGE = 3.0F;
    private static final double HEARD = 16.0;
    private static final DamageSource STEAM =
            new DamageSource("unboundtech.steam").setDamageBypassesArmor();

    @Override
    public void update() {
        long turn = this.pos.getX() * 31L + this.pos.getZ() * 17L + this.pos.getY() * 7L;
        int at = (int) Math.floorMod(this.world.getTotalWorldTime() + turn, (long) CYCLE);
        if (at >= HISS + JET) {
            return;
        }
        IBlockState state = this.world.getBlockState(this.pos);
        if (!(state.getBlock() instanceof BlockRiftFacing)) {
            return;
        }
        EnumFacing way = state.getValue(BlockRiftFacing.FACING);
        if (this.world.isRemote) {
            this.steam(way, at < HISS);
            return;
        }
        if (at == 0 || at == HISS) {
            if (this.world.isAnyPlayerWithinRangeAt(this.pos.getX(), this.pos.getY(), this.pos.getZ(),
                    HEARD)) {
                this.world.playSound(null, this.pos, at == 0 ? SoundEvents.BLOCK_LAVA_EXTINGUISH
                        : SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS,
                        at == 0 ? 0.3F : 1.0F, at == 0 ? 1.9F : 0.6F);
            }
        }
        if (at >= HISS && (at - HISS) % BURN_EVERY == 0) {
            int reach = this.reach(way);
            if (reach > 0) {
                AxisAlignedBB jet = new AxisAlignedBB(this.pos.offset(way))
                        .union(new AxisAlignedBB(this.pos.offset(way, reach))).shrink(0.1);
                for (EntityLivingBase body : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                        jet, body -> !RiftFolk.is(body))) {
                    body.attackEntityFrom(STEAM, DAMAGE);
                }
            }
        }
    }

    /** Сколько блоков перед соплом свободно. */
    private int reach(EnumFacing way) {
        for (int i = 1; i <= REACH; i++) {
            BlockPos next = this.pos.offset(way, i);
            if (this.world.getBlockState(next).isSideSolid(this.world, next, way.getOpposite())) {
                return i - 1;
            }
        }
        return REACH;
    }

    private void steam(EnumFacing way, boolean hiss) {
        for (int i = 0; i < (hiss ? 1 : 4); i++) {
            double speed = hiss ? 0.04 : 0.32 + this.world.rand.nextDouble() * 0.12;
            this.world.spawnParticle(hiss ? EnumParticleTypes.SMOKE_NORMAL : EnumParticleTypes.CLOUD,
                    this.pos.getX() + 0.5 + way.getXOffset() * 0.56 + this.spread(way.getZOffset()),
                    this.pos.getY() + 0.5 + this.spread(1),
                    this.pos.getZ() + 0.5 + way.getZOffset() * 0.56 + this.spread(way.getXOffset()),
                    way.getXOffset() * speed, 0.005, way.getZOffset() * speed);
        }
    }

    private double spread(int across) {
        return across == 0 ? 0.0 : (this.world.rand.nextDouble() - 0.5) * 0.4;
    }
}
