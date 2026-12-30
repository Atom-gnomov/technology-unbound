package unboundtech.common.entities;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityMoveHelper;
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
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import unboundtech.common.UTBlocks;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.compat.ic2.IC2Handles;

/**
 * Таумонавт (`docs/design/rift_halls.md` §5): страж верхнего яруса в водолазном
 * шлеме. Спереди его почти не пробить, зато поворачивается он медленно, а на
 * спине у него стеклянный бак с флюксом.
 */
public class EntityThaumonaut extends EntityCreature implements IMob {

    public static final byte STAND = 0;
    public static final byte HUNT = 1;
    public static final byte HARPOON = 2;
    public static final byte ANCHOR = 3;
    public static final byte BURST = 4;

    /** Тик броска, удара и прорыва бака от начала действия; их знает и клиент. */
    public static final int THROW = 20;
    public static final int STRIKE = 16;
    public static final int STRIKE_END = 30;
    public static final int BURST_TICKS = 40;
    public static final double BURST_RANGE = 4.0;

    private static final float FRONT = 0.3F;
    private static final float TANK = 1.5F;
    private static final float ANCHOR_DAMAGE = 9.0F;
    private static final float BURST_DAMAGE = 6.0F;
    private static final double STRIKE_RANGE = 3.5;
    private static final double THROW_FROM = 4.0;
    private static final double THROW_TO = 14.0;
    private static final int THROW_EVERY = 90;
    private static final int STRIKE_EVERY = 22;
    private static final int GIVE_UP = 70;
    private static final int LEAVE = 200;
    /** Градусов за тик: быстрее он не поворачивается. */
    private static final float TURN = 4.0F;
    /** За сколько блоков от зала он ещё гонится. */
    private static final double LEASH = 6.0;
    private static final double LOOSE = 16.0;

    private static final DataParameter<Byte> ACTION =
            EntityDataManager.createKey(EntityThaumonaut.class, DataSerializers.BYTE);
    /** Бак пуст: защиты спереди больше нет. */
    private static final DataParameter<Boolean> SPENT =
            EntityDataManager.createKey(EntityThaumonaut.class, DataSerializers.BOOLEAN);

    private final BossInfoServer bar = new BossInfoServer(
            new TextComponentTranslation("entity.unboundtech.thaumonaut.name"),
            BossInfo.Color.PURPLE, BossInfo.Overlay.PROGRESS);
    /** Плита в середине его зала; {@code null}, если его вызвали не в Разломе. */
    @Nullable
    private BlockPos hall;
    public int actionTicks;
    /** Что было перед этим: по нему клиент рисует волну прорвавшегося бака. */
    public byte lastAction;
    private byte shown;
    private int harpoonIn = 40;
    private int strikeIn;
    private int alone;
    @Nullable
    private EntityHarpoon harpoon;

    public EntityThaumonaut(World world) {
        super(world);
        this.setSize(1.0F, 2.6F);
        this.experienceValue = 40;
        this.stepHeight = 1.0F;
        this.moveHelper = new Heavy();
        this.enablePersistence();
        this.ignoreFrustumCheck = true;   // полоса на полу видна, даже если сам он за спиной
    }

    /** Идёт, только когда уже повернулся к цели. */
    private final class Heavy extends EntityMoveHelper {

        Heavy() {
            super(EntityThaumonaut.this);
        }

        @Override
        public void onUpdateMoveHelper() {
            float before = this.entity.rotationYaw;
            super.onUpdateMoveHelper();
            float want = this.entity.rotationYaw;
            this.entity.rotationYaw = this.limitAngle(before, want, TURN);
            if (Math.abs(MathHelper.wrapDegrees(want - this.entity.rotationYaw)) > 35.0F) {
                this.entity.setAIMoveSpeed(0.0F);
            }
        }
    }

    /** Ставит стража в зал верхнего яруса. */
    public void guard(BlockPos hall) {
        this.hall = hall;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(ACTION, STAND);
        this.dataManager.register(SPENT, false);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(140.0);
        this.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(10.0);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.24);
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(24.0);
        this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
    }

    public byte action() {
        return this.dataManager.get(ACTION);
    }

    public boolean spent() {
        return this.dataManager.get(SPENT);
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

    // ================= кого он видит =================

    /** Зал внутри стен: 11×9 и шесть блоков в высоту. */
    private AxisAlignedBB room() {
        return new AxisAlignedBB(this.hall.add(-5, 1, -4), this.hall.add(6, 7, 5));
    }

    private static boolean within(AxisAlignedBB box, Entity entity) {
        return box.contains(new Vec3d(entity.posX, entity.posY + 0.1, entity.posZ));
    }

    private boolean reachable(Entity entity) {
        if (this.hall == null) {
            return entity.getDistance(this) < LOOSE;
        }
        return within(this.room(), entity) || within(this.room().grow(LEASH, 0.0, LEASH), entity)
                && this.canEntityBeSeen(entity);
    }

    private List<EntityPlayer> foes() {
        return this.world.getEntitiesWithinAABB(EntityPlayer.class,
                this.getEntityBoundingBox().grow(20.0, 8.0, 20.0), player -> player.isEntityAlive()
                        && !player.isSpectator() && !player.isCreative() && this.reachable(player));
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

    // ================= бой =================

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        this.actionTicks++;
        boolean peaceful = this.world.getDifficulty() == EnumDifficulty.PEACEFUL;
        List<EntityPlayer> foes = peaceful ? java.util.Collections.emptyList() : this.foes();
        this.show(foes);
        this.bar.setPercent(this.getHealth() / this.getMaxHealth());
        this.harpoonIn--;
        this.strikeIn--;
        EntityPlayer foe = this.nearest(foes);
        this.setAttackTarget(foe);
        switch (this.action()) {
            case HARPOON:
                this.harpoon(foe);
                break;
            case ANCHOR:
                this.anchor(foe);
                break;
            case BURST:
                this.burst();
                break;
            default:
                this.hunt(foe);
        }
    }

    private void hunt(@Nullable EntityPlayer foe) {
        if (foe == null) {
            this.rest();
            return;
        }
        this.alone = 0;
        if (this.action() == STAND) {
            this.begin(HUNT);
            this.playSound(UTSounds.colossusBreath, 0.8F, 1.5F);
        }
        if (!this.spent() && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            this.begin(BURST);
            this.playSound(SoundEvents.BLOCK_LAVA_EXTINGUISH, 1.4F, 1.6F);
            return;
        }
        double far = this.getDistance(foe);
        this.getLookHelper().setLookPositionWithEntity(foe, TURN, 20.0F);
        if (far <= STRIKE_RANGE - 0.6) {
            this.stop();
            if (this.turnTo(foe) < 30.0F && this.strikeIn <= 0) {
                this.begin(ANCHOR);
                this.playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.0F, 0.5F);
            }
            return;
        }
        if (this.harpoonIn <= 0 && far > THROW_FROM && far < THROW_TO && this.canEntityBeSeen(foe)) {
            this.stop();
            if (this.turnTo(foe) < 20.0F) {
                this.begin(HARPOON);
                this.playSound(SoundEvents.BLOCK_PISTON_CONTRACT, 1.0F, 0.6F);
            }
            return;
        }
        if (this.ticksExisted % 5 == 0 || this.getNavigator().noPath()) {
            this.getNavigator().tryMoveToEntityLiving(foe, 1.0);
        }
    }

    /** Никого нет: возвращается на своё место и, постояв, чинится. */
    private void rest() {
        this.alone++;
        if (this.hall != null && this.getDistanceSqToCenter(this.hall.up()) > 2.5) {
            if (this.ticksExisted % 10 == 0) {
                this.getNavigator().tryMoveToXYZ(this.hall.getX() + 0.5, this.hall.getY() + 1,
                        this.hall.getZ() + 0.5, 0.8);
            }
        } else if (this.action() != STAND) {
            this.stop();
            this.begin(STAND);
        }
        if (this.alone > LEAVE && this.alone % 10 == 0) {
            if (this.hall != null && !within(this.room(), this)) {   // провалился или заблудился
                if (this.world.getBlockState(this.hall).getCollisionBoundingBox(this.world,
                        this.hall) == null) {   // пол выбили: кладёт плиту на место
                    this.world.setBlockState(this.hall, this.world.getBlockState(this.hall.north(3)).getBlock()
                            == UTBlocks.riftTile ? this.world.getBlockState(this.hall.north(3))
                            : UTBlocks.riftTile.getDefaultState());
                }
                this.setPositionAndUpdate(this.hall.getX() + 0.5, this.hall.getY() + 1,
                        this.hall.getZ() + 0.5);
            }
            this.heal(2.0F);
        }
    }

    /** Поворачивается к цели и говорит, сколько градусов осталось. */
    private float turnTo(Entity target) {
        float want = (float) Math.toDegrees(MathHelper.atan2(target.posZ - this.posZ,
                target.posX - this.posX)) - 90.0F;
        float left = MathHelper.wrapDegrees(want - this.rotationYaw);
        this.face(this.rotationYaw + MathHelper.clamp(left, -TURN, TURN));
        return Math.abs(left);
    }

    private void face(float yaw) {
        this.rotationYaw = this.rotationYawHead = this.renderYawOffset = yaw;
    }

    private void stop() {
        this.getNavigator().clearPath();
        this.motionX = this.motionZ = 0.0;
        this.setMoveForward(0.0F);
        this.setAIMoveSpeed(0.0F);
    }

    private void harpoon(@Nullable EntityPlayer foe) {
        this.stop();
        if (this.actionTicks < THROW) {
            if (foe != null && this.actionTicks < THROW - 6) {
                this.turnTo(foe);
            }
            return;
        }
        if (this.actionTicks == THROW) {
            Vec3d from = this.hand();
            Vec3d aim = foe == null ? this.getLookVec() : SparkArc.middle(foe).subtract(from);
            // Целится туда, куда смотрит: сбоку и сзади гарпун никого не достанет.
            Vec3d level = Vec3d.fromPitchYaw(0.0F, this.rotationYaw);
            double flat = Math.max(0.1, Math.sqrt(aim.x * aim.x + aim.z * aim.z));
            this.harpoon = new EntityHarpoon(this.world, this, from,
                    new Vec3d(level.x, aim.y / flat, level.z).normalize());
            this.world.spawnEntity(this.harpoon);
            this.playSound(SoundEvents.ENTITY_ARROW_SHOOT, 1.2F, 0.5F);
            return;
        }
        if (this.harpoon == null || this.harpoon.isDead || this.actionTicks > GIVE_UP) {
            if (this.harpoon != null) {
                this.harpoon.setDead();
                this.harpoon = null;
            }
            this.harpoonIn = this.spent() ? THROW_EVERY * 3 / 4 : THROW_EVERY;
            this.begin(HUNT);
        }
    }

    /** Откуда вылетает гарпун: дуло под правой рукой. */
    public Vec3d hand() {
        Vec3d right = Vec3d.fromPitchYaw(0.0F, this.rotationYaw + 90.0F);
        Vec3d ahead = Vec3d.fromPitchYaw(0.0F, this.rotationYaw);
        return new Vec3d(this.posX, this.posY + 1.45, this.posZ).add(right.scale(0.55))
                .add(ahead.scale(0.8));
    }

    private void anchor(@Nullable EntityPlayer foe) {
        this.stop();
        if (foe != null && this.actionTicks < STRIKE - 8) {
            this.turnTo(foe);
        }
        if (this.actionTicks == STRIKE) {
            Vec3d ahead = Vec3d.fromPitchYaw(0.0F, this.rotationYaw);
            for (EntityLivingBase body : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                    this.getEntityBoundingBox().grow(STRIKE_RANGE, 0.5, STRIKE_RANGE),
                    next -> !this.isOnSameTeam(next) && next != this)) {
                double dx = body.posX - this.posX;
                double dz = body.posZ - this.posZ;
                double far = Math.sqrt(dx * dx + dz * dz);
                if (far - body.width / 2.0 <= STRIKE_RANGE
                        && (far < 0.6 || (dx * ahead.x + dz * ahead.z) / far > 0.3)
                        && this.canEntityBeSeen(body)
                        && body.attackEntityFrom(DamageSource.causeMobDamage(this), ANCHOR_DAMAGE)) {
                    body.knockBack(this, 1.1F, -dx, -dz);
                }
            }
            this.playSound(SoundEvents.BLOCK_ANVIL_LAND, 0.8F, 0.6F);
        }
        if (this.actionTicks >= STRIKE_END) {
            this.strikeIn = STRIKE_EVERY;
            this.begin(HUNT);
        }
    }

    private void burst() {
        this.stop();
        if (this.actionTicks % 8 == 0) {
            this.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.7F,
                    1.0F + 0.9F * this.actionTicks / BURST_TICKS);
        }
        if (this.actionTicks < BURST_TICKS) {
            return;
        }
        for (EntityLivingBase body : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                this.getEntityBoundingBox().grow(BURST_RANGE, 1.0, BURST_RANGE),
                next -> !this.isOnSameTeam(next) && next != this)) {
            double dx = body.posX - this.posX;
            double dz = body.posZ - this.posZ;
            if (dx * dx + dz * dz <= BURST_RANGE * BURST_RANGE && this.canEntityBeSeen(body)
                    && body.attackEntityFrom(ColossusFight.discharge(this), BURST_DAMAGE)) {
                body.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 200));
            }
        }
        this.playSound(SoundEvents.BLOCK_GLASS_BREAK, 1.4F, 0.7F);
        this.playSound(UTSounds.colossusBreath, 1.2F, 1.1F);
        this.exhaust();
        this.harpoonIn = 30;
        this.begin(HUNT);
    }

    /** Бак пуст: ходить легче, а поддувать броню больше нечем. */
    private void exhaust() {
        this.dataManager.set(SPENT, true);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.30);
    }

    // ================= урон =================

    /** Косинус угла между лицом стража и тем, откуда бьют. */
    private double from(Vec3d where) {
        Vec3d ahead = Vec3d.fromPitchYaw(0.0F, this.renderYawOffset);
        double dx = where.x - this.posX;
        double dz = where.z - this.posZ;
        double far = Math.sqrt(dx * dx + dz * dz);
        return far < 0.3 ? 0.0 : (dx * ahead.x + dz * ahead.z) / far;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (this.world.isRemote || source == DamageSource.OUT_OF_WORLD || source.isCreativePlayer()) {
            return super.attackEntityFrom(source, amount);
        }
        Entity by = source.getTrueSource();
        if (by != null && this.isOnSameTeam(by)) {
            return false;
        }
        // Кого он не может достать, тот не может достать и его: ни из-под пола, ни через щель.
        if (by != null && this.hall != null && !this.reachable(by)) {
            if (by instanceof EntityPlayer) {
                ((EntityPlayer) by).sendStatusMessage(
                        new TextComponentTranslation("unboundtech.message.halls.outside"), true);
            }
            return false;
        }
        if (by != null) {   // пулю судим по стрелку: это он выбирал, откуда зайти
            double side = this.from(by.getPositionVector());
            if (side > 0.25 && !this.spent()) {
                amount *= FRONT;
                this.playSound(SoundEvents.BLOCK_ANVIL_PLACE, 0.35F, 1.7F);
            } else if (side < -0.5) {
                amount *= TANK;
                this.playSound(SoundEvents.BLOCK_GLASS_HIT, 1.0F, 0.8F);
            }
        }
        return super.attackEntityFrom(source, amount);
    }

    /** Костюм рассчитан на глубину: выбитый из-под ног пол не должен заменять бой. */
    @Override
    public void fall(float distance, float multiplier) {
    }

    @Override
    public void onDeath(DamageSource cause) {
        super.onDeath(cause);
        if (!this.world.isRemote) {
            this.show(java.util.Collections.emptyList());
            this.playSound(UTSounds.colossusSlam, 0.9F, 1.1F);
        }
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int looting) {
        this.entityDropItem(new ItemStack(UTItems.mechanistFuse), 0.5F);
        unboundtech.common.AddonDrops.THAUMONAUT.drop(this, this.rand);
        this.entityDropItem(new ItemStack(UTItems.chargedSpark), 0.5F);
        ItemStack lead = IC2Handles.item("plate", "lead");
        if (!lead.isEmpty()) {
            lead.setCount(2 + this.rand.nextInt(3 + looting));
            this.entityDropItem(lead, 0.5F);
        }
    }

    // ================= полоса здоровья =================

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
        Vec3d back = Vec3d.fromPitchYaw(0.0F, this.renderYawOffset).scale(-0.65);
        if (this.action() == BURST) {
            for (int i = 0; i < 3; i++) {
                this.world.spawnParticle(EnumParticleTypes.SPELL_WITCH,
                        this.posX + back.x + this.rand.nextGaussian() * 0.25,
                        this.posY + 1.5 + this.rand.nextDouble() * 0.6,
                        this.posZ + back.z + this.rand.nextGaussian() * 0.25, 0.0, 0.1, 0.0);
            }
        } else if (this.lastAction == BURST && this.actionTicks < 8) {
            for (int i = 0; i < 14; i++) {
                double turn = this.rand.nextDouble() * Math.PI * 2.0;
                double far = this.rand.nextDouble() * BURST_RANGE;
                this.world.spawnParticle(EnumParticleTypes.SPELL_WITCH,
                        this.posX + Math.cos(turn) * far, this.posY + this.rand.nextDouble() * 1.6,
                        this.posZ + Math.sin(turn) * far, 0.0, 0.05, 0.0);
            }
        } else if (this.spent() && this.rand.nextInt(6) == 0) {
            this.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, this.posX + back.x,
                    this.posY + 1.9, this.posZ + back.z, 0.0, 0.03, 0.0);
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
        return 2.2F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_IRONGOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_IRONGOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block block) {
        this.playSound(SoundEvents.ENTITY_IRONGOLEM_STEP, 0.8F, 0.7F);
    }

    @Override
    protected float getSoundPitch() {
        return 0.7F + this.rand.nextFloat() * 0.15F;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        if (this.hall != null) {
            tag.setLong("Hall", this.hall.toLong());
        }
        tag.setBoolean("Spent", this.spent());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.hall = tag.hasKey("Hall") ? BlockPos.fromLong(tag.getLong("Hall")) : null;
        this.dataManager.set(SPENT, tag.getBoolean("Spent"));
        if (this.hasCustomName()) {
            this.bar.setName(this.getDisplayName());
        }
    }

    /** Лицом к залу, пока его никто не потревожил. */
    public void turn(EnumFacing side) {
        this.face(side.getHorizontalAngle());
    }
}
