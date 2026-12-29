package unboundtech.common.entities;

import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Гарпун Таумонавта: летит по прямой, цепляет первого встречного и тащит к хозяину. */
public class EntityHarpoon extends Entity {

    private static final double SPEED = 1.5;
    private static final double BACK = 1.1;
    private static final double RANGE = 14.0;
    private static final double PULL = 0.62;
    private static final double RELEASE = 2.4;
    private static final double CLOSE = 1.6;
    private static final double EASE = 0.25;
    private static final int PULL_TICKS = 24;
    private static final float DAMAGE = 4.0F;

    private static final DataParameter<Integer> OWNER =
            EntityDataManager.createKey(EntityHarpoon.class, DataSerializers.VARINT);

    private Vec3d way = Vec3d.ZERO;
    private double flown;
    private boolean returning;
    @Nullable
    private EntityLivingBase caught;
    private int pulled;

    public EntityHarpoon(World world) {
        super(world);
        this.setSize(0.4F, 0.4F);
        this.noClip = true;
    }

    EntityHarpoon(World world, EntityThaumonaut owner, Vec3d from, Vec3d way) {
        this(world);
        this.dataManager.set(OWNER, owner.getEntityId());
        this.way = way;
        this.setLocationAndAngles(from.x, from.y, from.z,
                (float) Math.toDegrees(MathHelper.atan2(-way.x, way.z)),
                (float) Math.toDegrees(-Math.asin(way.y)));
    }

    @Override
    protected void entityInit() {
        this.dataManager.register(OWNER, 0);
    }

    @Nullable
    public EntityThaumonaut owner() {
        Entity owner = this.world.getEntityByID(this.dataManager.get(OWNER));
        return owner instanceof EntityThaumonaut ? (EntityThaumonaut) owner : null;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (this.world.isRemote) {
            return;
        }
        EntityThaumonaut owner = this.owner();
        if (owner == null || !owner.isEntityAlive()) {
            this.setDead();
        } else if (this.caught != null) {
            this.drag(owner);
        } else if (this.returning) {
            this.goBack(owner);
        } else {
            this.fly(owner);
        }
    }

    private void fly(EntityThaumonaut owner) {
        Vec3d from = this.getPositionVector();
        Vec3d to = from.add(this.way.scale(SPEED));
        RayTraceResult wall = this.world.rayTraceBlocks(from, to, false, true, false);
        if (wall != null) {
            to = wall.hitVec;
        }
        EntityLivingBase hit = null;
        double best = Double.MAX_VALUE;
        for (EntityLivingBase next : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                this.getEntityBoundingBox().expand(this.way.x * SPEED, this.way.y * SPEED,
                        this.way.z * SPEED).grow(0.6), body -> body.isEntityAlive()
                        && !RiftFolk.is(body) && !(body instanceof EntityPlayer
                        && ((EntityPlayer) body).isSpectator()))) {
            RayTraceResult cut = next.getEntityBoundingBox().grow(0.3).calculateIntercept(from, to);
            boolean inside = next.getEntityBoundingBox().grow(0.3).contains(from);
            double far = inside ? 0.0 : cut == null ? Double.MAX_VALUE : cut.hitVec.distanceTo(from);
            if (far < best) {
                best = far;
                hit = next;
            }
        }
        if (hit != null) {
            if (hit.attackEntityFrom(DamageSource.causeIndirectDamage(this, owner), DAMAGE)
                    && hit.isEntityAlive()) {
                this.caught = hit;
                hit.dismountRidingEntity();   // верхом его тянуло бы вхолостую
                this.playSound(SoundEvents.ENTITY_ARROW_HIT_PLAYER, 0.8F, 0.6F);
            } else {   // щит его отбил
                this.returning = true;
            }
            this.playSound(SoundEvents.BLOCK_ANVIL_HIT, 1.0F, 0.8F);
            return;
        }
        this.setPosition(to.x, to.y, to.z);
        this.flown += SPEED;
        if (wall != null || this.flown >= RANGE) {
            this.returning = true;
            if (wall != null) {
                this.playSound(SoundEvents.BLOCK_ANVIL_PLACE, 0.4F, 1.6F);
            }
        }
    }

    private void drag(EntityThaumonaut owner) {
        Vec3d at = SparkArc.middle(this.caught);
        this.setPosition(at.x, at.y, at.z);
        Vec3d home = new Vec3d(owner.posX - this.caught.posX, 0.0, owner.posZ - this.caught.posZ);
        if (!this.caught.isEntityAlive() || home.length() < RELEASE || ++this.pulled > PULL_TICKS
                || !owner.canEntityBeSeen(this.caught)) {
            this.stop();
            this.setDead();
            return;
        }
        // Вплотную тянет слабее, иначе разгон пронесёт пойманного сквозь стража.
        Vec3d pull = home.normalize().scale(Math.min(PULL, (home.length() - CLOSE) * EASE));
        this.caught.motionX = pull.x;
        this.caught.motionZ = pull.z;
        if (this.caught.onGround) {
            this.caught.motionY = 0.12;
        }
        this.caught.velocityChanged = true;
    }

    private void stop() {
        this.caught.motionX = 0.0;
        this.caught.motionZ = 0.0;
        this.caught.velocityChanged = true;
    }

    private void goBack(EntityThaumonaut owner) {
        Vec3d home = owner.hand().subtract(this.getPositionVector());
        if (home.length() < BACK) {
            this.setDead();
            return;
        }
        Vec3d to = this.getPositionVector().add(home.normalize().scale(BACK));
        this.setPosition(to.x, to.y, to.z);
    }

    /** Живёт секунды, поэтому на диск не пишется. */
    @Override
    public boolean writeToNBTOptional(NBTTagCompound tag) {
        return false;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
        this.setDead();
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
    }
}
