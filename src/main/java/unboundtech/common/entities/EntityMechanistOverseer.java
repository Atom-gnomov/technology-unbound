package unboundtech.common.entities;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import thaumcraft.common.lib.research.ResearchManager;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.rift.DenPlan;
import unboundtech.common.rift.Rift;
import unboundtech.common.rift.RiftMap;
import unboundtech.compat.ic2.IC2Handles;
import unboundtech.research.UTResearch;

/**
 * Сервитор-Надзиратель (`docs/design/rift_kinds.md` §4): хозяин малого Разлома.
 * Спит, пока в зал не войдут, дальше таранит по прямой. Разогнавшись, свернуть
 * он не может, поэтому его выманивают на стену и бьют, пока он оглушён.
 */
public class EntityMechanistOverseer extends EntityCreature implements IMob {

    public static final byte ASLEEP = 0;
    public static final byte HUNT = 1;
    /** Припал к полу: сейчас побежит. */
    public static final byte CROUCH = 2;
    public static final byte CHARGE = 3;
    /** Врезался в стену. */
    public static final byte STUNNED = 4;
    /** Копит разряд. */
    public static final byte PULSE = 5;

    public static final int CROUCH_TICKS = 20;
    /** Направление рывка выбрано: с этого тика от него можно уйти вбок. */
    public static final int AIMED = 13;
    public static final int STUN_TICKS = 60;
    public static final int PULSE_TICKS = 30;
    public static final double PULSE_RANGE = 5.0;

    private static final float BITE = 8.0F;
    private static final float RAM = 12.0F;
    private static final float PULSE_DAMAGE = 10.0F;
    private static final float STUN_WEAKNESS = 1.5F;
    private static final double SPEED = 0.62;
    private static final int CHARGE_TICKS = 34;
    private static final int CHARGE_EVERY = 120;
    private static final int PULSE_EVERY = 160;
    private static final int BITE_EVERY = 24;
    private static final int LEAVE = 200;
    /** Радиус зала и радиус, за который он не заходит. */
    private static final double HALL = 10.2;
    private static final double LEASH = 8.7;
    private static final int LOOSE = 14;

    private static final DataParameter<Byte> ACTION =
            EntityDataManager.createKey(EntityMechanistOverseer.class, DataSerializers.BYTE);
    private static final DataParameter<Float> COURSE =
            EntityDataManager.createKey(EntityMechanistOverseer.class, DataSerializers.FLOAT);

    private final BossInfoServer bar = new BossInfoServer(
            new TextComponentTranslation("entity.unboundtech.mechanist_overseer.name"),
            BossInfo.Color.YELLOW, BossInfo.Overlay.PROGRESS);
    private final Set<Entity> rammed = new HashSet<>();
    /** Плита в центре зала; {@code null}, если его вызвали не в Разломе. */
    @Nullable
    private BlockPos hall;
    /** Сколько длится нынешнее действие; клиент считает сам. */
    public int actionTicks;
    /** Что было перед этим: по нему клиент рисует волну сработавшего разряда. */
    public byte lastAction;
    private byte shown;
    private int charge = 60;
    private int pulse = 60;
    private int bite;
    private int alone;

    public EntityMechanistOverseer(World world) {
        super(world);
        this.setSize(1.9F, 1.9F);
        this.experienceValue = 25;
        this.stepHeight = 1.0F;
        this.enablePersistence();
        this.ignoreFrustumCheck = true;   // полоса на полу видна, даже если сам он за спиной
    }

    /** Ставит Надзирателя в логово малого Разлома. */
    public static void place(World world, Rift rift) {
        EntityMechanistOverseer overseer = new EntityMechanistOverseer(world);
        overseer.hall = rift.origin;
        overseer.toLair();
        world.spawnEntity(overseer);
    }

    private void toLair() {
        this.setLocationAndAngles(this.hall.getX() + 0.5, this.hall.getY() + 1.0,
                this.hall.getZ() + 0.5 + DenPlan.LAIR_Z, 0.0F, 0.0F);
        this.rotationYawHead = this.renderYawOffset = 0.0F;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(ACTION, ASLEEP);
        this.dataManager.register(COURSE, 0.0F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE)
                .setBaseValue(BITE);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(90.0);
        this.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(8.0);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.27);
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24.0);
        this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
    }

    public byte action() {
        return this.dataManager.get(ACTION);
    }

    /** Куда он побежит, в градусах. */
    public float course() {
        return this.dataManager.get(COURSE);
    }

    public boolean raging() {
        return this.getHealth() < this.getMaxHealth() * 0.5F;
    }

    private void begin(byte action) {
        this.dataManager.set(ACTION, action);
        this.actionTicks = 0;
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (ACTION.equals(key) && this.world.isRemote) {
            this.actionTicks = 0;
            this.lastAction = this.shown;
            this.shown = this.action();
        }
    }

    // ================= бой =================

    private double fromCentre(double x, double z) {
        double dx = x - this.hall.getX() - 0.5;
        double dz = z - this.hall.getZ() - 0.5;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Стоит ли кто-то в одном зале с ним. */
    private boolean here(Entity entity) {
        if (this.hall == null) {
            return entity.getDistance(this) < LOOSE;
        }
        return entity.posY > this.hall.getY() && entity.posY < this.hall.getY() + DenPlan.CEILING
                && (this.fromCentre(entity.posX, entity.posZ) < HALL   // углы квадратного зала дальше
                || Math.abs(entity.posX - this.hall.getX() - 0.5) < 9.0
                && Math.abs(entity.posZ - this.hall.getZ() - 0.5) < 9.0);
    }

    private List<EntityPlayer> foes() {
        return this.world.getEntitiesWithinAABB(EntityPlayer.class,
                this.getEntityBoundingBox().grow(24.0, 12.0, 24.0), player -> player.isEntityAlive()
                        && !player.isSpectator() && !player.isCreative() && this.here(player));
    }

    @Nullable
    private EntityPlayer nearest(List<EntityPlayer> foes) {
        EntityPlayer best = null;
        for (EntityPlayer foe : foes) {
            if (best == null || foe.getDistanceSq(this) < best.getDistanceSq(this)) {
                best = foe;
            }
        }
        return best;
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        this.bar.setPercent(this.getHealth() / this.getMaxHealth());
        this.actionTicks++;
        if (this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            this.rest();
            return;
        }
        List<EntityPlayer> foes = this.foes();
        EntityPlayer foe = this.nearest(foes);
        if (this.action() == ASLEEP) {
            if (foe != null && this.ticksExisted % 5 == 0) {
                this.wake(foes);
            }
            return;
        }
        if (this.ticksExisted % 10 == 0) {
            this.show(foes);
        }
        this.alone = foe == null ? this.alone + 1 : 0;
        if (this.alone > LEAVE) {
            this.rest();
            return;
        }
        this.charge--;
        this.pulse--;
        this.bite--;
        switch (this.action()) {
            case CROUCH: this.crouch(foe); break;
            case CHARGE: this.ram(); break;
            case STUNNED:
                this.stop();
                if (this.actionTicks >= STUN_TICKS) {
                    this.charge = CHARGE_EVERY / 2;
                    this.begin(HUNT);
                }
                break;
            case PULSE: this.gather(foes); break;
            default: this.hunt(foe);
        }
    }

    private void wake(List<EntityPlayer> foes) {
        this.charge = 50;
        this.pulse = 60;
        this.alone = 0;
        this.begin(HUNT);
        this.playSound(UTSounds.colossusWake, 1.0F, 1.7F);
        RiftMap.of(this.world).mark(this.rift(), false);
        for (EntityPlayer foe : foes) {
            ResearchManager.addResearch(foe, UTResearch.DUNGEON_MECHANIST_RIFT);
        }
    }

    /** Все ушли: возвращается в логово и чинится. */
    private void rest() {
        if (this.action() == ASLEEP) {
            return;
        }
        this.stop();
        this.setHealth(this.getMaxHealth());
        this.show(java.util.Collections.emptyList());
        if (this.hall != null) {
            this.toLair();
        }
        this.begin(ASLEEP);
    }

    private void hunt(@Nullable EntityPlayer foe) {
        if (foe == null) {
            this.stop();
            return;
        }
        this.getLookHelper().setLookPositionWithEntity(foe, 30.0F, 30.0F);
        double away = this.getDistance(foe);
        if (this.raging() && this.pulse <= 0 && away < PULSE_RANGE + 1.0) {
            this.stop();
            this.begin(PULSE);
            this.playSound(UTSounds.colossusCharge, 1.0F, 1.5F);
            return;
        }
        if (this.charge <= 0 && away > 3.0 && this.onGround && this.getEntitySenses().canSee(foe)) {
            this.stop();
            this.aim(foe);
            this.begin(CROUCH);
            this.playSound(UTSounds.colossusBreath, 1.0F, 1.6F);
            return;
        }
        if (this.hall == null || this.fromCentre(foe.posX, foe.posZ) < LEASH) {
            if (this.actionTicks % 5 == 0) {
                this.getNavigator().tryMoveToEntityLiving(foe, 1.0);
            }
        } else if (this.fromCentre(this.posX, this.posZ) > LEASH - 0.6) {
            this.getNavigator().clearPath();
        } else {
            this.getNavigator().tryMoveToEntityLiving(foe, 1.0);
        }
        double reach = this.width / 2.0 + foe.width / 2.0 + 1.1;
        double dx = foe.posX - this.posX;
        double dz = foe.posZ - this.posZ;
        if (this.bite <= 0 && dx * dx + dz * dz < reach * reach && Math.abs(foe.posY - this.posY) < 2.4) {
            this.bite = BITE_EVERY;
            this.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
            this.attackEntityAsMob(foe);
        }
    }

    private void aim(Entity foe) {
        float yaw = (float) (MathHelper.atan2(foe.posZ - this.posZ, foe.posX - this.posX)
                * 180.0 / Math.PI) - 90.0F;
        this.dataManager.set(COURSE, yaw);
        this.face(yaw);
    }

    private void face(float yaw) {
        this.rotationYaw = this.rotationYawHead = this.renderYawOffset = yaw;
    }

    private void crouch(@Nullable EntityPlayer foe) {
        this.stop();
        if (foe != null && this.actionTicks < AIMED) {
            this.aim(foe);
        }
        this.face(this.course());
        if (this.actionTicks >= CROUCH_TICKS) {
            this.rammed.clear();
            this.begin(CHARGE);
            this.playSound(UTSounds.colossusRoar, 0.9F, 1.8F);
        }
    }

    private void ram() {
        Vec3d way = Vec3d.fromPitchYaw(0.0F, this.course());
        this.face(this.course());
        this.getNavigator().clearPath();
        boolean stuck = this.actionTicks > 2 && this.collidedHorizontally;
        double nextX = this.posX + way.x * SPEED;
        double nextZ = this.posZ + way.z * SPEED;
        // В дверь он не пролезает: ноги шире прохода.
        boolean door = this.hall != null && this.fromCentre(nextX, nextZ) > LEASH
                && this.fromCentre(nextX, nextZ) > this.fromCentre(this.posX, this.posZ);
        for (EntityLivingBase struck : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                this.getEntityBoundingBox().grow(0.35, 0.0, 0.35).offset(way.scale(0.4)))) {
            if (struck != this && !this.isOnSameTeam(struck) && this.rammed.add(struck)
                    && struck.attackEntityFrom(DamageSource.causeMobDamage(this), RAM)) {
                struck.knockBack(this, 1.8F, -way.x, -way.z);
                struck.motionY = Math.max(struck.motionY, 0.42);
                struck.velocityChanged = true;
                this.playSound(UTSounds.colossusSlam, 0.7F, 1.6F);
            }
        }
        if (stuck || door) {
            this.stop();
            if (this.rammed.isEmpty()) {
                this.begin(STUNNED);
                this.playSound(UTSounds.colossusSlam, 1.0F, 1.3F);
                this.playSound(SoundEvents.BLOCK_ANVIL_LAND, 0.6F, 0.7F);
            } else {
                this.finish();
            }
            return;
        }
        if (this.actionTicks >= CHARGE_TICKS) {
            this.finish();
            return;
        }
        this.motionX = way.x * SPEED;
        this.motionZ = way.z * SPEED;
        this.velocityChanged = true;
        if (this.actionTicks % 4 == 0) {
            this.playSound(SoundEvents.ENTITY_IRONGOLEM_STEP, 1.0F, 1.2F);
        }
    }

    private void finish() {
        this.charge = CHARGE_EVERY;
        this.begin(HUNT);
    }

    private void gather(List<EntityPlayer> foes) {
        this.stop();
        if (this.actionTicks < PULSE_TICKS) {
            return;
        }
        for (EntityPlayer foe : foes) {
            double dx = foe.posX - this.posX;
            double dz = foe.posZ - this.posZ;
            if (dx * dx + dz * dz < PULSE_RANGE * PULSE_RANGE) {
                foe.attackEntityFrom(ColossusFight.discharge(this).setDamageBypassesArmor(),
                        EntityMechanistServitor.shock(foe, PULSE_DAMAGE));
                SparkArc.flash(this, SparkArc.middle(foe));
            }
        }
        this.playSound(UTSounds.teslaDischarge, 1.4F, 0.9F);
        this.pulse = PULSE_EVERY;
        this.begin(HUNT);
    }

    private void stop() {
        this.getNavigator().clearPath();
        this.motionX = this.motionZ = 0.0;
        this.setMoveForward(0.0F);
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        float damage = target instanceof EntityLivingBase
                ? EntityMechanistServitor.shock((EntityLivingBase) target, BITE) : BITE;
        boolean hit = target.attackEntityFrom(ColossusFight.discharge(this)
                .setDamageBypassesArmor(), damage);
        if (hit) {
            SparkArc.flash(this, SparkArc.middle(target));
            this.playSound(UTSounds.teslaDischarge, 0.7F, 1.4F);
        }
        return hit;
    }

    // ================= урон =================

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (!this.world.isRemote && this.hall != null && source != DamageSource.OUT_OF_WORLD) {
            Entity by = source.getTrueSource();
            if (by != null && !this.here(by)) {
                if (by instanceof EntityPlayer) {
                    ((EntityPlayer) by).sendStatusMessage(
                            new TextComponentTranslation("unboundtech.message.rift.outside_den"), true);
                }
                return false;
            }
            if (this.action() == ASLEEP && !source.isCreativePlayer()) {   // спящего бить нечестно
                if (by instanceof EntityPlayer
                        && this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
                    ((EntityPlayer) by).sendStatusMessage(
                            new TextComponentTranslation("unboundtech.message.rift.peaceful_den"), true);
                }
                return false;
            }
        }
        return super.attackEntityFrom(source, this.action() == STUNNED ? amount * STUN_WEAKNESS : amount);
    }

    /** Портал его не берёт: в чужом мире у него нет ни зала, ни записи на карте. */
    @Override
    public boolean isNonBoss() {
        return false;
    }

    @Override
    public boolean isEntityInvulnerable(DamageSource source) {
        return super.isEntityInvulnerable(source) || source != DamageSource.OUT_OF_WORLD
                && (source == DamageSource.FALL || source == DamageSource.IN_WALL
                || source == DamageSource.DROWN || source == DamageSource.CRAMMING
                || source.getTrueSource() instanceof IMob);
    }

    @Nullable
    private Rift rift() {
        return this.hall == null ? null : RiftMap.of(this.world).at(this.hall);
    }

    @Override
    public void onDeath(DamageSource cause) {
        super.onDeath(cause);
        if (this.world.isRemote) {
            return;
        }
        this.show(java.util.Collections.emptyList());
        this.playSound(UTSounds.colossusSlam, 1.0F, 0.9F);
        RiftMap.of(this.world).mark(this.rift(), true);
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int looting) {
        this.entityDropItem(new ItemStack(UTItems.chargedSpark), 0.0F);
        this.drop(IC2Handles.item("plate", "copper"), 4 + this.rand.nextInt(5 + looting));
        this.drop(IC2Handles.item("crafting", "advanced_circuit"), 1 + this.rand.nextInt(2));
        unboundtech.common.AddonDrops.OVERSEER.drop(this, this.rand);
    }

    private void drop(ItemStack stack, int count) {
        if (!stack.isEmpty()) {
            stack.setCount(count);
            this.entityDropItem(stack, 0.0F);
        }
    }

    // ================= полоса здоровья =================

    /** Полосу видят только те, кто сейчас в зале. */
    private void show(List<EntityPlayer> foes) {
        for (EntityPlayerMP player : new java.util.ArrayList<>(this.bar.getPlayers())) {
            if (!foes.contains(player)) {
                this.bar.removePlayer(player);
            }
        }
        for (EntityPlayer foe : foes) {
            if (foe instanceof EntityPlayerMP) {
                this.bar.addPlayer((EntityPlayerMP) foe);
            }
        }
    }

    @Override
    public void removeTrackingPlayer(EntityPlayerMP player) {
        super.removeTrackingPlayer(player);
        this.bar.removePlayer(player);
    }

    @Override
    public void setCustomNameTag(String name) {
        super.setCustomNameTag(name);
        this.bar.setName(this.getDisplayName());
    }

    // ================= вид и звук =================

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!this.world.isRemote) {
            return;
        }
        this.actionTicks++;
        byte action = this.action();
        if (action == CROUCH || action == CHARGE) {
            this.rotationYaw = this.rotationYawHead = this.renderYawOffset = this.course();
        }
        if (action == CHARGE) {
            this.smoke(EnumParticleTypes.CLOUD, 1, 0.3);
        } else if (action == STUNNED) {
            this.smoke(EnumParticleTypes.SMOKE_LARGE, 1, 1.5);
            this.smoke(EnumParticleTypes.CRIT_MAGIC, 2, 1.4);
        } else if (this.raging() && action != ASLEEP && this.rand.nextInt(3) == 0) {
            this.smoke(EnumParticleTypes.CRIT_MAGIC, 1, 1.5);
        }
    }

    private void smoke(EnumParticleTypes type, int count, double up) {
        for (int i = 0; i < count; i++) {
            this.world.spawnParticle(type, this.posX + this.rand.nextGaussian() * 0.6,
                    this.posY + up, this.posZ + this.rand.nextGaussian() * 0.6, 0.0, 0.05, 0.0);
        }
    }

    @Override
    public boolean isOnSameTeam(Entity other) {
        return RiftFolk.is(other) || super.isOnSameTeam(other);
    }

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        return effect.getPotion() != MobEffects.POISON && super.isPotionApplicable(effect);
    }

    /** Полтонны латуни плечом не сдвинуть. */
    @Override
    public void applyEntityCollision(Entity entity) {
        if (this.action() != ASLEEP) {
            super.applyEntityCollision(entity);
        }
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
    public float getEyeHeight() {
        return 1.2F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_IRONGOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
        this.playSound(SoundEvents.ENTITY_IRONGOLEM_STEP, 0.5F, 1.4F);
    }

    @Override
    protected float getSoundPitch() {
        return 0.8F + this.rand.nextFloat() * 0.2F;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (this.hall != null) {
            tag.setLong("Hall", this.hall.toLong());
        }
        tag.setBoolean("Awake", this.action() != ASLEEP);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.hall = tag.hasKey("Hall") ? BlockPos.fromLong(tag.getLong("Hall")) : null;
        this.begin(tag.getBoolean("Awake") ? HUNT : ASLEEP);
        if (this.hasCustomName()) {
            this.bar.setName(this.getDisplayName());
        }
    }
}
