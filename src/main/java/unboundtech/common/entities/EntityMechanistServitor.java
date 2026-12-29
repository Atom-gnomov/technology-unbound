package unboundtech.common.entities;

import ic2.api.item.IHazmatLike;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.CombatRules;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.rift.Arena;
import unboundtech.common.rift.WornPower;
import unboundtech.compat.ic2.IC2Handles;

/**
 * Сервитор Механистов (`mechanist_servitor.md`): шестиногий уборщик Разлома.
 * Игрока считает мусором, а разряженный пилон чинит вперёд любой драки.
 */
public class EntityMechanistServitor extends EntityCreature implements IMob {

    /** §5. */
    private static final float DAMAGE = 4.0F;
    private static final double THEFT = 2_000.0;
    private static final int REPAIR_TICKS = 100;
    private static final double REPAIR_REACH = 2.6;
    private static final float LOW = 0.25F;

    /** Катушка, к которой он идёт или которую чинит; 0, если никакая. */
    private static final DataParameter<Integer> PATIENT =
            EntityDataManager.createKey(EntityMechanistServitor.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> WELDING =
            EntityDataManager.createKey(EntityMechanistServitor.class, DataSerializers.BOOLEAN);

    private BlockPos pedestal = BlockPos.ORIGIN;
    @Nullable
    private BlockPos post;
    private int repair;
    /** Роняет ли что-нибудь: иначе Искры добывали бы, раз за разом бросая бой. */
    private boolean stocked = true;

    public EntityMechanistServitor(World world) {
        super(world);
        this.setSize(1.1F, 0.75F);
        this.experienceValue = 5;
        this.stepHeight = 1.0F;
        this.enablePersistence();
    }

    /** Живёт в залах вокруг этого пьедестала и дальше них не гонится. */
    public void settle(BlockPos pedestal) {
        this.pedestal = pedestal;
        this.setHomePosAndDistance(pedestal.add(0, 0, -4), 38);
    }

    /** Сторожит комнату на ярусах и далеко от неё не уходит. */
    public void post(BlockPos post) {
        this.post = post;
        this.setHomePosAndDistance(post, 12);
    }

    public void stock(boolean stocked) {
        this.stocked = stocked;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(PATIENT, 0);
        this.dataManager.register(WELDING, false);
    }

    @Override
    protected void initEntityAI() {
        this.tasks.addTask(1, new Repair());
        this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0, false));
        this.tasks.addTask(3, new EntityAIMoveTowardsRestriction(this, 1.0));
        this.tasks.addTask(4, new EntityAIWanderAvoidWater(this, 0.6));
        this.tasks.addTask(5, new EntityAILookIdle(this));
        this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE)
                .setBaseValue(DAMAGE);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(12.0);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.32);
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(16.0);
    }

    public boolean broken() {
        return this.getHealth() < this.getMaxHealth() * LOW;
    }

    public boolean welding() {
        return this.dataManager.get(WELDING);
    }

    @Nullable
    public Entity patient() {
        int id = this.dataManager.get(PATIENT);
        return id == 0 ? null : this.world.getEntityByID(id);
    }

    private final class Repair extends EntityAIBase {

        private EntityPylonCore core;

        Repair() {
            this.setMutexBits(3);
        }

        @Override
        public boolean shouldExecute() {
            if (EntityMechanistServitor.this.ticksExisted % 10 != 0
                    || EntityMechanistServitor.this.pedestal.equals(BlockPos.ORIGIN)) {
                return false;
            }
            this.core = null;
            for (EntityPylonCore next : new Arena(EntityMechanistServitor.this.world,
                    EntityMechanistServitor.this.pedestal).cores()) {
                if (next != null && next.state() == EntityPylonCore.DRAINED && (this.core == null
                        || EntityMechanistServitor.this.getDistanceSq(next)
                        < EntityMechanistServitor.this.getDistanceSq(this.core))) {
                    this.core = next;
                }
            }
            return this.core != null;
        }

        @Override
        public boolean shouldContinueExecuting() {
            return this.core.isEntityAlive() && this.core.state() == EntityPylonCore.DRAINED;
        }

        @Override
        public void updateTask() {
            EntityMechanistServitor self = EntityMechanistServitor.this;
            self.dataManager.set(PATIENT, this.core.getEntityId());
            double x = this.core.posX - self.posX;
            double z = this.core.posZ - self.posZ;
            boolean close = x * x + z * z < REPAIR_REACH * REPAIR_REACH;
            self.dataManager.set(WELDING, close);
            self.getLookHelper().setLookPositionWithEntity(this.core, 30.0F, 30.0F);
            if (!close) {
                self.getNavigator().tryMoveToXYZ(this.core.posX, this.core.posY - 1.0, this.core.posZ, 1.15);
                return;
            }
            self.getNavigator().clearPath();
            if (self.repair % 10 == 0) {
                self.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.25F, 1.8F);
            }
            if (++self.repair >= REPAIR_TICKS) {
                this.core.repaired();
            }
        }

        @Override
        public void resetTask() {
            EntityMechanistServitor.this.repair = 0;
            EntityMechanistServitor.this.dataManager.set(PATIENT, 0);
            EntityMechanistServitor.this.dataManager.set(WELDING, false);
            EntityMechanistServitor.this.getNavigator().clearPath();
        }
    }

    /** §4.1: ток обходит половину брони, а полный защитный костюм IC2 режет его вдвое. */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = zap(this, target, (float) this.getEntityAttribute(
                SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue(), THEFT);
        if (hit) {
            this.playSound(UTSounds.teslaDischarge, 0.5F, 1.7F);
        }
        return hit;
    }

    /** Удар током с кражей заряда: так бьют и сервитор, и Мастеровой с паяльником. */
    static boolean zap(EntityLivingBase by, Entity target, float damage, double theft) {
        if (target instanceof EntityPlayer
                && WornPower.drain((EntityPlayer) target, theft) > 0.0) {
            damage *= 0.5F;   // остальное он забрал зарядом
        }
        if (target instanceof EntityLivingBase) {
            damage = shock((EntityLivingBase) target, damage);
        }
        boolean hit = target.attackEntityFrom(ColossusFight.discharge(by)
                .setDamageBypassesArmor(), damage);
        if (hit) {
            SparkArc.flash(by, SparkArc.middle(target));
        }
        return hit;
    }

    /** Ток проходит мимо половины брони; полный защитный костюм IC2 режет его вдвое. */
    static float shock(EntityLivingBase target, float damage) {
        int armour = target instanceof EntityPlayer
                ? net.minecraftforge.common.ForgeHooks.getTotalArmorValue((EntityPlayer) target)
                : target.getTotalArmorValue();
        float worn = CombatRules.getDamageAfterAbsorb(damage, armour,
                (float) target.getEntityAttribute(SharedMonsterAttributes.ARMOR_TOUGHNESS)
                        .getAttributeValue());
        float through = (damage + worn) / 2.0F;
        return IHazmatLike.hasCompleteHazmat(target) ? through * 0.5F : through;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (this.world.isRemote && this.broken() && this.rand.nextInt(3) == 0) {
            this.world.spawnParticle(EnumParticleTypes.CRIT_MAGIC,
                    this.posX + this.rand.nextGaussian() * 0.3, this.posY + 0.6,
                    this.posZ + this.rand.nextGaussian() * 0.3, 0.0, 0.1, 0.0);
        }
        if (this.welding()) {
            this.motionX = this.motionZ = 0.0;
        }
    }

    /** §4.1: напоследок разряжается по тем, кто стоит рядом. */
    @Override
    public void onDeath(DamageSource cause) {
        super.onDeath(cause);
        if (!this.world.isRemote) {
            for (EntityPlayer near : this.world.getEntitiesWithinAABB(EntityPlayer.class,
                    this.getEntityBoundingBox().grow(2.0))) {
                near.attackEntityFrom(ColossusFight.discharge(this), 2.0F);
            }
            this.playSound(UTSounds.teslaDischarge, 0.8F, 1.3F);
        }
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int looting) {
        if (!this.stocked) {
            return;
        }
        unboundtech.common.AddonDrops.SERVITOR.drop(this, this.rand);
        ItemStack plate = IC2Handles.item("plate", "copper");
        int count = this.rand.nextInt(3 + looting);
        if (!plate.isEmpty() && count > 0) {
            plate.setCount(count);
            this.entityDropItem(plate, 0.0F);
        }
        if (this.rand.nextInt(20) == 0) {
            this.entityDropItem(new ItemStack(UTItems.chargedSpark), 0.0F);
        }
    }

    /** Свои машины и духи под напряжением его не интересуют, и он их тоже. */
    @Override
    public boolean isOnSameTeam(Entity other) {
        return RiftFolk.is(other) || super.isOnSameTeam(other);
    }

    @Override
    public boolean isPotionApplicable(net.minecraft.potion.PotionEffect effect) {
        return effect.getPotion() != net.minecraft.init.MobEffects.POISON
                && super.isPotionApplicable(effect);
    }

    @Override
    public float getEyeHeight() {
        return 0.5F;
    }

    @Override
    protected boolean canDespawn() {
        return false;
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
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
        this.playSound(SoundEvents.ENTITY_SILVERFISH_STEP, 0.4F, 1.6F);
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    protected float getSoundPitch() {
        return 1.6F + this.rand.nextFloat() * 0.3F;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setLong("Pedestal", this.pedestal.toLong());
        if (this.post != null) {
            tag.setLong("Post", this.post.toLong());
        }
        tag.setInteger("Repair", this.repair);
        tag.setBoolean("Bare", !this.stocked);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("Pedestal") && tag.getLong("Pedestal") != BlockPos.ORIGIN.toLong()) {
            this.settle(BlockPos.fromLong(tag.getLong("Pedestal")));
        }
        if (tag.hasKey("Post")) {
            this.post(BlockPos.fromLong(tag.getLong("Post")));
        }
        this.repair = tag.getInteger("Repair");
        this.stocked = !tag.getBoolean("Bare");
    }
}
