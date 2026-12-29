package unboundtech.common.tiles;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import unboundtech.common.UTSounds;
import unboundtech.common.entities.RiftFolk;

/** Пресс под потолком: заметив кого-то внизу, скрежещет и падает на пол. */
public class TileRiftPress extends TileEntity implements ITickable {

    private static final int LOOK_EVERY = 3;
    private static final int WARN = 16;
    private static final int FALL = 4;
    private static final int HOLD = 12;
    private static final int RISE = 34;
    private static final int LONGEST = 6;
    private static final float DAMAGE = 8.0F;
    /** Толщина головки: на столько она не доходит до пола. */
    public static final float HEAD = 0.5F;
    private static final DamageSource PRESS = new DamageSource("unboundtech.press");
    private static final int DROP = 1;

    /** Тик падения или −1, если пресс наверху. */
    private int ticks = -1;
    /** Сколько блоков до пола. */
    private int depth;

    @Override
    public void update() {
        if (this.ticks >= 0) {
            this.ticks++;
            if (!this.world.isRemote && this.ticks == WARN + FALL) {
                this.slam();
            }
            if (this.ticks > WARN + FALL + HOLD + RISE) {
                this.ticks = -1;
            }
        } else if (!this.world.isRemote
                && (this.world.getTotalWorldTime() + this.pos.getX()) % LOOK_EVERY == 0
                && this.world.isAnyPlayerWithinRangeAt(this.pos.getX(), this.pos.getY(),
                        this.pos.getZ(), 12.0)) {
            this.depth = this.depth();
            if (this.depth > 1 && !this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                    this.below(), TileRiftPress::prey).isEmpty()) {
                this.world.addBlockEvent(this.pos, this.getBlockType(), DROP, this.depth);
                this.world.playSound(null, this.pos.down(), SoundEvents.BLOCK_IRON_DOOR_CLOSE,
                        SoundCategory.BLOCKS, 1.0F, 0.5F);
            }
        }
    }

    private static boolean prey(EntityLivingBase body) {
        return body.isEntityAlive() && !RiftFolk.is(body) && !(body instanceof EntityPlayer
                && (((EntityPlayer) body).isSpectator() || ((EntityPlayer) body).isCreative()));
    }

    private int depth() {
        int depth = 0;
        while (depth < LONGEST) {
            BlockPos next = this.pos.down(depth + 1);
            IBlockState state = this.world.getBlockState(next);
            if (state.isSideSolid(this.world, next, EnumFacing.UP)) {
                break;
            }
            depth++;
        }
        return depth;
    }

    private AxisAlignedBB below() {
        return new AxisAlignedBB(this.pos.down(this.depth), this.pos.add(1, 0, 1)).shrink(0.05);
    }

    private void slam() {
        for (EntityLivingBase body : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                this.below(), body -> !RiftFolk.is(body))) {
            body.attackEntityFrom(PRESS, DAMAGE);
        }
        this.world.playSound(null, this.pos.down(this.depth), UTSounds.colossusSlam,
                SoundCategory.BLOCKS, 0.6F, 1.7F);
    }

    @Override
    public boolean receiveClientEvent(int id, int value) {
        if (id == DROP) {
            this.ticks = 0;
            this.depth = value;
            return true;
        }
        return false;
    }

    /** Насколько головка опустилась, в блоках. */
    public float drop(float partial) {
        if (this.ticks < 0) {
            return 0.0F;
        }
        float at = this.ticks + partial;
        float full = this.depth - HEAD;
        if (at < WARN) {   // дрожит и чуть подаётся вниз
            return 0.12F * Math.min(1.0F, at / 6.0F) + 0.02F * (float) Math.sin(at * 2.6F);
        }
        if (at < WARN + FALL) {
            float part = (at - WARN) / FALL;
            return 0.12F + (full - 0.12F) * part * part;
        }
        float up = (at - WARN - FALL - HOLD) / RISE;
        return full * (1.0F - Math.max(0.0F, Math.min(1.0F, up)));
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        return new AxisAlignedBB(this.pos.down(LONGEST), this.pos.add(1, 1, 1));
    }
}
