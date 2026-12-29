package unboundtech.common.entities;

import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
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
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import thaumcraft.common.config.ConfigItems;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.blocks.BlockRift;
import unboundtech.common.rift.Arena;
import unboundtech.common.rift.ColossusRules;
import unboundtech.common.tiles.TileAwakeningPedestal;

/**
 * Флюкс-Колосс (`flux_colossus.md`). Своей энергии у него нет: пока цел хоть
 * один пилон, он лечится и гасит часть урона, поэтому бой выигрывают,
 * обесточив арену.
 *
 * <p>Здесь тело: состояния, питание, урон, добыча. Что он делает в бою, решает
 * {@link ColossusFight}, а кто его будит и усыпляет, {@link TileAwakeningPedestal}.
 */
public class EntityFluxColossus extends EntityCreature implements IMob {

    public static final byte ASLEEP = 0;
    public static final byte WAKING = 1;
    public static final byte AWAKE = 2;
    /** Пилонов не осталось: ни щита, ни лечения, но он вдвое быстрее. */
    public static final byte AGONY = 3;

    public static final int WAKE_TICKS = 200;
    public static final int DEATH_TICKS = 100;
    private static final double SPEED = 0.23;
    private static final int GRUDGE = 200;

    private static final DataParameter<Byte> STATE =
            EntityDataManager.createKey(EntityFluxColossus.class, DataSerializers.BYTE);
    private static final DataParameter<Byte> ACTION =
            EntityDataManager.createKey(EntityFluxColossus.class, DataSerializers.BYTE);
    /** Какие пилоны его кормят, по биту на каждый. */
    private static final DataParameter<Byte> FED =
            EntityDataManager.createKey(EntityFluxColossus.class, DataSerializers.BYTE);
    private static final DataParameter<Float> SHIELD =
            EntityDataManager.createKey(EntityFluxColossus.class, DataSerializers.FLOAT);
    /** Куски жил, которые вот-вот ударят, по биту на каждый. */
    private static final DataParameter<Integer> HOT_VEINS =
            EntityDataManager.createKey(EntityFluxColossus.class, DataSerializers.VARINT);
    private static final DataParameter<BlockPos> PEDESTAL =
            EntityDataManager.createKey(EntityFluxColossus.class, DataSerializers.BLOCK_POS);

    /** Имя переводит клиент: сервер знает только английские названия. */
    private final BossInfoServer bar = new BossInfoServer(
            new TextComponentTranslation("entity.unboundtech.flux_colossus.name"),
            BossInfo.Color.PURPLE, BossInfo.Overlay.NOTCHED_10);
    private final ColossusFight fight = new ColossusFight(this);

    /** Счётчики для показа: сколько тиков длится состояние, действие и вспышка жил. */
    public int stateTicks;
    public int actionTicks;
    public int veinTicks;
    /** Жилы, которые только что разрядились. */
    public int spentVeins;

    @Nullable
    private EntityPlayer offender;
    private int grudge;

    public EntityFluxColossus(World world) {
        super(world);
        this.setSize(2.4F, 5.0F);
        this.isImmuneToFire = true;
        this.stepHeight = 1.1F;
        this.experienceValue = 500;
        this.enablePersistence();
        this.bar.setDarkenSky(false);
        this.ignoreFrustumCheck = true;   // он рисует и свет всей арены
    }

    public EntityFluxColossus(Arena arena, BlockPos pedestal) {
        this(arena.world);
        this.dataManager.set(PEDESTAL, pedestal);
        this.lieDown(arena);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(STATE, ASLEEP);
        this.dataManager.register(ACTION, ColossusFight.IDLE);
        this.dataManager.register(FED, (byte) 0);
        this.dataManager.register(SHIELD, 0.0F);
        this.dataManager.register(HOT_VEINS, 0);
        this.dataManager.register(PEDESTAL, BlockPos.ORIGIN);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(ColossusRules.HEALTH);
        this.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(20.0);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(SPEED);
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(48.0);
        this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
    }

    // ================= состояние =================

    public byte state() {
        return this.dataManager.get(STATE);
    }

    public boolean asleep() {
        return this.state() == ASLEEP;
    }

    public boolean inAgony() {
        return this.state() == AGONY;
    }

    public byte action() {
        return this.dataManager.get(ACTION);
    }

    void act(byte action) {
        this.dataManager.set(ACTION, action);
        this.actionTicks = 0;
    }

    public boolean fedBy(int pylon) {
        return (this.dataManager.get(FED) >> pylon & 1) != 0;
    }

    public int livePylons() {
        return Integer.bitCount(this.dataManager.get(FED));
    }

    public float shield() {
        return this.dataManager.get(SHIELD);
    }

    void setShield(float shield) {
        this.dataManager.set(SHIELD, shield);
    }

    public int hotVeins() {
        return this.dataManager.get(HOT_VEINS);
    }

    void heatVeins(int mask) {
        this.dataManager.set(HOT_VEINS, mask);
    }

    public BlockPos pedestal() {
        return this.dataManager.get(PEDESTAL);
    }

    /** Арена на стороне показа: пьедестал к этому времени мог ещё не прийти. */
    public Arena arena() {
        return new Arena(this.world, this.pedestal());
    }

    @Nullable
    private TileAwakeningPedestal keeper() {
        TileEntity tile = this.world.isBlockLoaded(this.pedestal())
                ? this.world.getTileEntity(this.pedestal()) : null;
        return tile instanceof TileAwakeningPedestal ? (TileAwakeningPedestal) tile : null;
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (STATE.equals(key)) {
            this.stateTicks = 0;
        } else if (ACTION.equals(key)) {
            this.actionTicks = 0;
        } else if (HOT_VEINS.equals(key)) {
            this.veinTicks = 0;
        }
    }

    private void enter(byte state) {
        this.dataManager.set(STATE, state);
        this.stateTicks = 0;
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED)
                .setBaseValue(state == AGONY ? SPEED * 2.0 : SPEED);
    }

    public void wake() {
        this.setHealth(this.getMaxHealth());
        this.enter(WAKING);
        this.playSound(UTSounds.colossusWake, 4.0F, 1.0F);
    }

    /** Поражение игрока: возвращается в курган целым. */
    public void sleep() {
        if (this.isEntityAlive()) {
            this.lieDown(this.arena());
            this.setHealth(this.getMaxHealth());
        }
    }

    private void lieDown(Arena arena) {
        Vec3d at = arena.floor(0, 0);
        this.setLocationAndAngles(at.x, at.y, at.z, 0.0F, 0.0F);   // лицом к пьедесталу
        this.renderYawOffset = this.rotationYawHead = 0.0F;
        this.navigator.clearPath();
        this.setShield(0.0F);
        this.heatVeins(0);
        this.act(ColossusFight.IDLE);
        this.dataManager.set(FED, (byte) 0);
        this.fight.reset();
        this.offender = null;
        this.enter(ASLEEP);
        for (EntityPlayerMP player : new java.util.ArrayList<>(this.bar.getPlayers())) {
            this.bar.removePlayer(player);
        }
    }

    /** Этот игрок трогает пилоны: теперь идти к нему. */
    void provoke(EntityPlayer player) {
        this.offender = player;
        this.grudge = GRUDGE;
    }

    @Nullable
    EntityPlayer offender() {
        return this.grudge > 0 ? this.offender : null;
    }

    // ================= каждый тик =================

    @Override
    public void onLivingUpdate() {
        this.stateTicks++;
        this.actionTicks++;
        this.veinTicks++;
        if (this.world.isRemote) {
            this.remember();
        } else if (this.isEntityAlive()) {
            this.stayHome();
        }
        if (this.asleep() || this.state() == WAKING) {
            this.motionX = this.motionZ = 0.0;
            this.rotationYaw = this.renderYawOffset = this.rotationYawHead = 0.0F;
        }
        super.onLivingUpdate();
    }

    /**
     * Из зала его не вынести: дыра в полу, яма или перемещатель возвращают его в
     * середину, а без боя он снова ложится.
     */
    private void stayHome() {
        TileAwakeningPedestal keeper = this.keeper();
        if (keeper == null) {
            return;
        }
        if (!this.asleep() && !keeper.fighting()) {
            this.sleep();
        }
        Arena arena = this.arena();
        boolean lying = this.asleep() || this.state() == WAKING;
        if (lying ? arena.fromCentre(this).length() > 0.05 : !arena.inRotunda(this)) {
            Vec3d home = arena.floor(0, 0);
            this.motionX = this.motionY = this.motionZ = 0.0;
            this.setPositionAndUpdate(home.x, home.y, home.z);
            this.navigator.clearPath();
        }
    }

    /** Для показа: какие жилы ударили последними. */
    private void remember() {
        int hot = this.hotVeins();
        if (hot != 0) {
            this.spentVeins = hot;
        } else if (this.veinTicks > 12) {
            this.spentVeins = 0;
        }
    }

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        if (this.asleep()) {
            this.wakeWithoutArena();
            return;
        }
        Arena arena = this.arena();
        this.watchPylons(arena);
        this.grudge--;
        if (this.state() == WAKING) {
            if (this.stateTicks >= WAKE_TICKS) {
                this.enter(this.livePylons() == 0 ? AGONY : AWAKE);
                this.playSound(UTSounds.colossusRoar, 4.0F, 1.0F);
            }
        } else {
            if (!this.inAgony() && this.livePylons() == 0 && this.keeper() != null) {
                this.lastPylonFell(arena);
            }
            this.recover();
            this.fight.tick(arena);
            if (this.inAgony() && this.ticksExisted % 5 == 0) {
                this.shoveRubble();
            }
        }
        this.showBar(arena);
    }

    /** Вызван командой, арены нет: питать его нечему, и он сразу в последней фазе. */
    private void wakeWithoutArena() {
        if (this.pedestal().equals(BlockPos.ORIGIN)) {
            this.dataManager.set(PEDESTAL, new BlockPos(this).south(
                    unboundtech.common.rift.RiftPlan.PEDESTAL_Z));
        }
        if (this.ticksExisted > 20 && this.world.isBlockLoaded(this.pedestal())
                && this.keeper() == null) {
            this.enter(AGONY);
        }
    }

    private void watchPylons(Arena arena) {
        if (this.inAgony() || this.ticksExisted % 5 != 0) {
            return;
        }
        int fed = 0;
        for (EntityPylonCore core : arena.cores()) {
            if (core != null && core.live()) {
                fed |= 1 << core.index();
            }
        }
        this.dataManager.set(FED, (byte) fed);
    }

    /** Третья фаза необратима: вытянутые досуха катушки сервиторам уже не починить. */
    private void lastPylonFell(Arena arena) {
        this.enter(AGONY);
        this.act(ColossusFight.IDLE);
        this.heatVeins(0);
        this.setShield(0.0F);
        for (EntityPylonCore core : arena.cores()) {
            if (core != null) {
                core.burnOut();
            }
        }
        this.playSound(UTSounds.colossusRoar, 4.0F, 0.8F);
    }

    private void recover() {
        float regen = ColossusRules.regen(this.livePylons());
        if (regen > 0.0F && this.getHealth() < this.getMaxHealth() && this.isEntityAlive()) {
            this.setHealth(this.getHealth() + regen / 20.0F);
        }
        if (this.shield() > 0.0F && this.ticksExisted % 5 == 0) {
            this.setShield(Math.max(0.0F, this.shield() - ColossusRules.SHIELD_DECAY / 4.0F));
        }
    }

    /** Обломки под ногами и вокруг себя он разбрасывает. */
    private void shoveRubble() {
        net.minecraft.util.math.AxisAlignedBB box = this.getEntityBoundingBox().grow(0.4, 0.0, 0.4);
        for (BlockPos at : BlockPos.getAllInBox(new BlockPos(box.minX, box.minY, box.minZ),
                new BlockPos(box.maxX, box.maxY, box.maxZ))) {
            if (at.getY() > this.pedestal().getY() - 1 && this.arena().inRotunda(this)
                    && BlockRift.isRubble(this.world, at) && !this.isWall(at)) {
                this.world.destroyBlock(at, false);
            }
        }
    }

    private boolean isWall(BlockPos at) {
        BlockPos from = at.subtract(this.arena().centre);
        return unboundtech.common.rift.RiftPlan.at(from.getX(), from.getY(), from.getZ())
                == unboundtech.common.rift.RiftPlan.Cell.BRICK;
    }

    private void showBar(Arena arena) {
        this.bar.setPercent(this.getHealth() / this.getMaxHealth());
        if (this.ticksExisted % 20 == 0) {
            java.util.List<EntityPlayer> here = arena.visitors();
            for (EntityPlayer player : here) {
                this.bar.addPlayer((EntityPlayerMP) player);
            }
            for (EntityPlayerMP player : new java.util.ArrayList<>(this.bar.getPlayers())) {
                if (!here.contains(player)) {
                    this.bar.removePlayer(player);
                }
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
        if (this.hasCustomName()) {
            this.bar.setName(this.getDisplayName());
        }
    }

    // ================= урон =================

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (ColossusFight.nibble(this, source, amount)) {
            return false;
        }
        if (!this.world.isRemote && this.keeperKnown() && source != DamageSource.OUT_OF_WORLD) {
            if (!this.world.isBlockLoaded(this.pedestal())) {
                return false;
            }
            if (this.keeper() != null && !this.arena().reaches(source)) {
                if (source.getTrueSource() instanceof EntityPlayer && !this.asleep()) {
                    ((EntityPlayer) source.getTrueSource()).sendStatusMessage(
                            new TextComponentTranslation("unboundtech.message.rift.outside"), true);
                }
                return false;
            }
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public boolean isEntityInvulnerable(DamageSource source) {
        if (source == DamageSource.OUT_OF_WORLD) {
            return false;
        }
        return this.state() == ASLEEP || this.state() == WAKING || super.isEntityInvulnerable(source)
                || source == DamageSource.FALL || source == DamageSource.IN_WALL
                || source == DamageSource.FALLING_BLOCK || source == DamageSource.DROWN
                || source == DamageSource.CRAMMING || source.getTrueSource() instanceof IMob;
    }

    @Override
    protected void damageEntity(DamageSource source, float amount) {
        if (this.isEntityInvulnerable(source)) {
            return;
        }
        if (source == DamageSource.OUT_OF_WORLD) {
            super.damageEntity(source, amount);
            return;
        }
        float hit = ForgeHooks.onLivingHurt(this, source, amount);
        if (hit > 0.0F) {
            hit = this.applyPotionDamageCalculations(source, this.applyArmorCalculations(source, hit));
            float[] took = ColossusRules.take(hit, this.shield(), this.livePylons(),
                    this.getHealth(), this.getMaxHealth());
            if (took[0] != this.shield()) {
                this.setShield(took[0]);
                this.playSound(UTSounds.teslaDischarge, 0.7F, 1.6F);
            }
            float left = ForgeHooks.onLivingDamage(this, source, took[1]);
            if (left > 0.0F) {
                this.getCombatTracker().trackDamage(source, this.getHealth(), left);
                this.setHealth(this.getHealth() - left);
            }
        }
    }

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        return effect.getPotion() != MobEffects.POISON && super.isPotionApplicable(effect);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public void onDeath(DamageSource cause) {
        boolean first = !this.dead;
        super.onDeath(cause);
        if (first && this.dead && !this.world.isRemote) {
            this.act(ColossusFight.IDLE);
            this.playSound(UTSounds.colossusRoar, 4.0F, 0.55F);
            TileAwakeningPedestal keeper = this.keeper();
            if (keeper == null || keeper.fighting()) {
                this.leaveSpoils();   // за убитого во сне награды нет
            }
            if (keeper != null && keeper.fighting()) {
                keeper.won(this);
            }
            for (EntityPlayerMP player : new java.util.ArrayList<>(this.bar.getPlayers())) {
                this.bar.removePlayer(player);
            }
        }
    }

    /** Падает всегда, даже если добил не игрок (`flux_colossus.md` §5, §10). */
    private void leaveSpoils() {
        this.spill(new ItemStack(UTItems.colossusHeart));
        this.spill(new ItemStack(UTItems.archiveKey));
        unboundtech.common.AddonDrops.COLOSSUS.drop(this, this.rand);
        this.spill(new ItemStack(UTItems.chargedSpark, 4 + this.rand.nextInt(5)));
        this.spill(new ItemStack(ConfigItems.itemResource, 2 + this.rand.nextInt(3), 9));
        for (int left = this.experienceValue; left > 0; ) {
            int part = EntityXPOrb.getXPSplit(left);
            left -= part;
            this.world.spawnEntity(new EntityXPOrb(this.world, this.posX, this.posY + 1.0,
                    this.posZ, part));
        }
    }

    private void spill(ItemStack stack) {
        EntityItem item = this.entityDropItem(stack, 2.0F);
        if (item != null) {
            item.motionX = this.rand.nextGaussian() * 0.08;
            item.motionZ = this.rand.nextGaussian() * 0.08;
            item.motionY = 0.3;
        }
    }

    @Override
    protected void dropLoot(boolean wasRecentlyHit, int looting, DamageSource source) {
        // вся добыча уже на полу
    }

    @Override
    protected void onDeathUpdate() {
        this.deathTime++;
        if (!this.world.isRemote) {
            WorldServer at = (WorldServer) this.world;
            if (this.deathTime % 8 == 0 && this.deathTime < DEATH_TICKS - 10) {
                SparkArc.flash(this, this.getPositionVector().add(this.rand.nextGaussian() * 4.0,
                        0.0, this.rand.nextGaussian() * 4.0));
                this.playSound(UTSounds.teslaDischarge, 1.0F, 0.7F + this.rand.nextFloat() * 0.5F);
            }
            if (this.deathTime >= DEATH_TICKS) {
                at.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, this.posX, this.posY + 1.0,
                        this.posZ, 12, 1.5, 0.6, 1.5, 0.0);
                this.playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 2.0F, 0.6F);
                this.setDead();
            }
        }
    }

    // ================= повадки =================

    @Override
    public boolean isNonBoss() {
        return false;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    protected boolean canBeRidden(Entity entity) {
        return false;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    protected void collideWithEntity(Entity entity) {
    }

    @Override
    public void fall(float distance, float multiplier) {
    }

    @Override
    public float getEyeHeight() {
        return this.asleep() ? 2.2F : 4.2F;
    }

    @Override
    public int getHorizontalFaceSpeed() {
        return 12;   // такая махина не вертится на месте
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return this.asleep() ? null : UTSounds.colossusBreath;
    }

    @Override
    public int getTalkInterval() {
        return this.inAgony() ? 60 : 110;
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
        this.playSound(SoundEvents.ENTITY_IRONGOLEM_STEP, 1.5F, 0.55F);
    }

    @Override
    protected float getSoundVolume() {
        return 2.0F;
    }

    @Override
    protected float getSoundPitch() {
        return 0.6F + this.rand.nextFloat() * 0.1F;
    }

    // ================= хранение =================

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setLong("Pedestal", this.pedestal().toLong());
        // Таумометр читает только труп (§9): по этой метке его узнают аспекты скана.
        tag.setFloat("Shield", this.shield());
        tag.setByte("Corpse", (byte) (this.getHealth() <= 0.0F ? 1 : 0));
    }

    /** Бой выгрузки не переживает: Колосс загружается спящим, и пьедестал это заметит. */
    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (this.ticksExisted > 0) {
            return;   // данные поправили на ходу, бой продолжается
        }
        this.dataManager.set(PEDESTAL, BlockPos.fromLong(tag.getLong("Pedestal")));
        this.dataManager.set(STATE, ASLEEP);
    }

    private boolean keeperKnown() {
        return !this.pedestal().equals(BlockPos.ORIGIN);
    }
}
