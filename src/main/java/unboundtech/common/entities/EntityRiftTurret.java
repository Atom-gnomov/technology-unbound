package unboundtech.common.entities;

import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import unboundtech.common.UTSounds;
import unboundtech.compat.ic2.IC2Handles;

/** Дефектная Турель (`dungeon_and_boss.md` §7а.3): стоит на месте и видит только перед собой. */
public class EntityRiftTurret extends EntityLiving implements IMob {

    public static final double RANGE = 10.0;
    private static final float HALF_CONE = 30.0F;
    private static final float DAMAGE = 6.0F;
    private static final int EVERY = 40;
    private static final int AIM = 10;

    private static final DataParameter<Float> BASE =
            EntityDataManager.createKey(EntityRiftTurret.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> AIMING =
            EntityDataManager.createKey(EntityRiftTurret.class, DataSerializers.BOOLEAN);

    private int wait = EVERY;

    public EntityRiftTurret(World world) {
        super(world);
        this.setSize(0.8F, 1.05F);
        this.experienceValue = 5;
        this.enablePersistence();
    }

    public void turn(EnumFacing side) {
        this.dataManager.set(BASE, side.getHorizontalAngle());
        this.rotationYaw = this.rotationYawHead = this.renderYawOffset = side.getHorizontalAngle();
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(BASE, 0.0F);
        this.dataManager.register(AIMING, false);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0);
        this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
    }

    /** Куда смотрит основание; голова отворачивается от него не дальше конуса. */
    public float base() {
        return this.dataManager.get(BASE);
    }

    public boolean aiming() {
        return this.dataManager.get(AIMING);
    }

    @Override
    protected void updateAITasks() {
        EntityPlayer foe = this.world.getDifficulty() == EnumDifficulty.PEACEFUL ? null : this.foe();
        this.wait--;
        if (foe == null) {
            this.dataManager.set(AIMING, false);
            // На шаг больше: иначе первый выстрел вышел бы без красной линзы.
            this.wait = Math.max(this.wait, AIM + 1);
            this.look(this.base() + 24.0F * MathHelper.sin(this.ticksExisted * 0.05F), 0.0F, 2.0F);
            return;
        }
        Vec3d to = SparkArc.middle(foe).subtract(this.lens());
        this.look(yaw(to), (float) -Math.toDegrees(Math.atan2(to.y,
                Math.sqrt(to.x * to.x + to.z * to.z))), 9.0F);
        if (this.wait == AIM) {
            this.dataManager.set(AIMING, true);
            this.playSound(UTSounds.singulatorCharge, 0.35F, 1.9F);
        } else if (this.wait <= 0) {
            this.wait = EVERY;
            this.dataManager.set(AIMING, false);
            if (foe.attackEntityFrom(ColossusFight.discharge(this), DAMAGE)) {
                SparkArc.flash(this.world, this.lens(), SparkArc.middle(foe));
            }
            this.playSound(UTSounds.teslaDischarge, 0.8F, 1.5F);
        }
    }

    private Vec3d lens() {
        return new Vec3d(this.posX, this.posY + 0.8, this.posZ)
                .add(Vec3d.fromPitchYaw(0.0F, this.rotationYawHead).scale(0.45));
    }

    private static float yaw(Vec3d to) {
        return (float) Math.toDegrees(MathHelper.atan2(to.z, to.x)) - 90.0F;
    }

    private void look(float yaw, float pitch, float speed) {
        float turn = MathHelper.clamp(MathHelper.wrapDegrees(yaw - this.rotationYawHead), -speed, speed);
        this.rotationYawHead += turn;
        this.rotationPitch += MathHelper.clamp(pitch - this.rotationPitch, -speed, speed);
    }

    /** Ближайший, кто стоит в конусе перед ней и не за стеной. */
    @Nullable
    private EntityPlayer foe() {
        EntityPlayer best = null;
        double near = RANGE * RANGE;
        for (EntityPlayer player : this.world.getEntitiesWithinAABB(EntityPlayer.class,
                this.getEntityBoundingBox().grow(RANGE, 3.0, RANGE))) {
            Vec3d to = SparkArc.middle(player).subtract(this.lens());
            double far = player.getDistanceSq(this);
            if (player.isEntityAlive() && !player.isSpectator() && !player.isCreative() && far < near
                    && Math.abs(MathHelper.wrapDegrees(yaw(to) - this.base())) <= HALF_CONE
                    && this.canEntityBeSeen(player)) {
                near = far;
                best = player;
            }
        }
        return best;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        this.rotationYaw = this.renderYawOffset = this.base();
        this.motionX = this.motionZ = 0.0;
    }

    @Override
    protected float updateDistance(float yaw, float distance) {
        return distance;   // корпус за головой не поворачивается
    }

    /** Привинчена к полу: толкнуть можно только вниз. */
    @Override
    public void move(MoverType type, double x, double y, double z) {
        super.move(type, 0.0, y, 0.0);
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public boolean isOnSameTeam(Entity other) {
        return RiftFolk.is(other) || super.isOnSameTeam(other);
    }

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        return effect.getPotion() != MobEffects.POISON && super.isPotionApplicable(effect);
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int looting) {
        unboundtech.common.AddonDrops.TURRET.drop(this, this.rand);
        ItemStack circuit = IC2Handles.item("crafting", "circuit");
        if (!circuit.isEmpty() && this.rand.nextInt(3) <= looting) {
            this.entityDropItem(circuit, 0.0F);
        }
    }

    @Override
    public float getEyeHeight() {
        return 0.8F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_ITEM_BREAK;
    }

    @Override
    protected float getSoundVolume() {
        return 0.5F;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setFloat("Base", this.base());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.dataManager.set(BASE, tag.getFloat("Base"));
    }
}
