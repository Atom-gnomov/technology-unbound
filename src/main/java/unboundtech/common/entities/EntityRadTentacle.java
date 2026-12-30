package unboundtech.common.entities;

import com.google.common.base.Optional;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.common.config.Config;
import thaumcraft.common.lib.world.ThaumcraftWorldGenerator;
import unboundtech.common.UTSounds;
import unboundtech.common.radiation.Mutation;
import unboundtech.common.radiation.RadStorm;
import unboundtech.common.radiation.RadTier;
import unboundtech.common.radiation.Radiation;
import unboundtech.common.radiation.TentacleLoot;
import unboundtech.common.radiation.TentacleRules;
import unboundtech.common.radiation.RadLore;
import unboundtech.common.radiation.Weariness;

/** Рад-Щупальце: вырастает на месте перебитой волны и с места не сходит (`docs/design/radiation.md` §5). */
public class EntityRadTentacle extends EntityLiving implements IMob {

    public static final int REST = 0;
    public static final int SPIT = 1;
    public static final int WHIP = 2;

    private static final DataParameter<Integer> TIER =
            EntityDataManager.createKey(EntityRadTentacle.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> TIRED =
            EntityDataManager.createKey(EntityRadTentacle.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> MOVE =
            EntityDataManager.createKey(EntityRadTentacle.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> TAINTED =
            EntityDataManager.createKey(EntityRadTentacle.class, DataSerializers.BOOLEAN);
    /** Уже выросло: после перезахода второй раз из земли не лезет. */
    private static final DataParameter<Boolean> GROWN =
            EntityDataManager.createKey(EntityRadTentacle.class, DataSerializers.BOOLEAN);
    private static final DataParameter<Boolean> SINKING =
            EntityDataManager.createKey(EntityRadTentacle.class, DataSerializers.BOOLEAN);

    /** По нему клиент узнаёт, чья это полоска, когда щупалец рядом два. */
    private static final DataParameter<Optional<UUID>> BAR =
            EntityDataManager.createKey(EntityRadTentacle.class, DataSerializers.OPTIONAL_UNIQUE_ID);

    private final BossInfoServer bar = new BossInfoServer(this.getDisplayName(), BossInfo.Color.GREEN,
            BossInfo.Overlay.PROGRESS);
    private final Set<UUID> hunters = new HashSet<>();
    private boolean planted;
    private boolean called;
    private int age;
    private int lonely;
    private int sunk;
    private int moveTicks;
    private int spitWait = TentacleRules.SPIT_EVERY / 2;
    private int whipWait = TentacleRules.WHIP_EVERY / 4;

    /** Только у клиента: когда начался приём и когда оно начало оседать. */
    public int moveStart;
    public int sinkStart;

    public EntityRadTentacle(World world) {
        super(world);
        this.setSize(1.2F, 3.3F);
        this.enablePersistence();
        this.dataManager.set(BAR, Optional.of(this.bar.getUniqueId()));
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(TIER, 1);
        this.dataManager.register(TIRED, 0);
        this.dataManager.register(MOVE, REST);
        this.dataManager.register(TAINTED, false);
        this.dataManager.register(GROWN, false);
        this.dataManager.register(SINKING, false);
        this.dataManager.register(BAR, Optional.absent());
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(60.0);
        this.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(4.0);
        this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
    }

    // ---------------------------------------------------------------- кто оно

    public int tier() {
        return this.dataManager.get(TIER);
    }

    /** Сколько таких сегодня уже убил тот, для кого оно выросло. */
    public int tired() {
        return this.dataManager.get(TIRED);
    }

    public boolean tainted() {
        return this.dataManager.get(TAINTED);
    }

    public int move() {
        return this.dataManager.get(MOVE);
    }

    public boolean grown() {
        return this.dataManager.get(GROWN);
    }

    public boolean sinking() {
        return this.dataManager.get(SINKING);
    }

    public boolean owns(BossInfo info) {
        return info.getUniqueId().equals(this.dataManager.get(BAR).orNull());
    }

    /** Место уже должно быть назначено: от биома зависит, искажено ли оно. */
    public void plant(int tier) {
        this.planted = true;
        EntityPlayer near = this.nearest(TentacleRules.CREDIT);
        boolean tainted = this.world.getBiome(new BlockPos(this)) == ThaumcraftWorldGenerator.biomeTaint;
        int tired = near == null ? 0 : Math.min(3, Weariness.today(near));
        this.dataManager.set(TIER, MathHelper.clamp(tier, 1, 5));
        this.dataManager.set(TIRED, tired);
        this.dataManager.set(TAINTED, tainted);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH)
                .setBaseValue(TentacleRules.health(this.tier(), tired, tainted));
        this.setHealth(this.getMaxHealth());
        if (tainted) {
            this.bar.setColor(BossInfo.Color.PURPLE);
        }
        this.bar.setName(this.getDisplayName());
    }

    @Nullable
    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData data) {
        this.dataManager.set(TIER, RadTier.near(this.world, new BlockPos(this)));
        return super.onInitialSpawn(difficulty, data);
    }

    @Override
    public String getName() {
        return this.hasCustomName() || !this.tainted() ? super.getName()
                : net.minecraft.util.text.translation.I18n.translateToLocal(
                        "entity.unboundtech.rad_tentacle.tainted.name");
    }

    /** Имя переводит клиент: у сервера своего языка нет. */
    @Override
    public ITextComponent getDisplayName() {
        if (this.hasCustomName()) {
            return super.getDisplayName();
        }
        return new TextComponentTranslation(this.dataManager != null && this.tainted()
                ? "entity.unboundtech.rad_tentacle.tainted.name" : "entity.unboundtech.rad_tentacle.name");
    }

    // ---------------------------------------------------------------- жизнь

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (this.world.isRemote) {
            this.dust();
            return;
        }
        if (this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            this.setDead();
            return;
        }
        if (!this.planted) {
            this.plant(this.tier());
        }
        if (this.age == 0 && !this.grown()) {
            this.playSound(UTSounds.tentacleGrow, 2.0F, 1.0F);
        }
        if (++this.age >= TentacleRules.GROW && !this.grown()) {
            this.dataManager.set(GROWN, true);
        }
        this.bar.setPercent(this.getHealth() / this.getMaxHealth());
        if (this.getHealth() <= 0.0F) {
            return;
        }
        this.lonely = RadStorm.active(this.world) || unboundtech.common.radiation.Wastes.at(this) ? 0 : this.lonely + 1;
        if (this.lonely > TentacleRules.LINGER && !this.sinking()) {
            this.dataManager.set(SINKING, true);
            this.playSound(UTSounds.tentacleGrow, 1.5F, 0.8F);
        }
        if (this.sinking() && ++this.sunk >= TentacleRules.GROW) {
            this.setDead();   // добычи нет: никто его не убил
        }
    }

    private void dust() {
        boolean moving = !this.grown() || this.sinking() || this.getHealth() <= 0.0F;
        if (moving) {
            int under = net.minecraft.block.Block.getStateId(this.world.getBlockState(new BlockPos(this).down()));
            for (int i = 0; i < 4 && under != 0; i++) {
                double angle = this.rand.nextDouble() * Math.PI * 2.0;
                this.world.spawnParticle(EnumParticleTypes.BLOCK_CRACK, this.posX + Math.cos(angle) * 0.9,
                        this.posY + 0.1, this.posZ + Math.sin(angle) * 0.9, Math.cos(angle) * 0.1, 0.25,
                        Math.sin(angle) * 0.1, under);
            }
        }
        if (this.getHealth() <= 0.0F) {
            this.world.spawnParticle(EnumParticleTypes.SMOKE_LARGE, this.posX + this.rand.nextGaussian() * 0.4,
                    this.posY + this.rand.nextDouble() * 2.6, this.posZ + this.rand.nextGaussian() * 0.4, 0.0, 0.02, 0.0);
        } else if (TentacleRules.aura(this.tier()) && this.grown() && this.ticksExisted % 3 == 0) {
            double angle = this.rand.nextDouble() * Math.PI * 2.0;
            double far = Math.sqrt(this.rand.nextDouble()) * TentacleRules.AURA_RANGE;
            this.world.spawnParticle(EnumParticleTypes.REDSTONE, this.posX + Math.cos(angle) * far,
                    this.posY + 0.1 + this.rand.nextDouble(), this.posZ + Math.sin(angle) * far, 0.35, 0.85, 0.12);
        }
    }

    @Override
    protected void updateAITasks() {
        if (!this.grown() || this.sinking()) {
            return;
        }
        if (this.age % 20 == 0 && TentacleRules.aura(this.tier())) {
            for (EntityLivingBase body : this.around(TentacleRules.AURA_RANGE)) {
                Radiation.expose(body, TentacleRules.AURA_DOSE, TentacleRules.SPIT_DOSE);
            }
        }
        if (!this.called && this.getHealth() <= this.getMaxHealth() / 2.0F) {
            this.called = true;
            this.playSound(UTSounds.tentacleGrow, 1.2F, 1.4F);
            RadStorm.sprout((WorldServer) this.world, new BlockPos(this), 2);
        }
        EntityLivingBase foe = this.foe();
        if (foe != null) {
            this.getLookHelper().setLookPositionWithEntity(foe, 10.0F, 10.0F);
        }
        this.spitWait--;
        this.whipWait--;
        if (this.move() != REST) {
            this.moveTicks++;
            if (this.moveTicks == TentacleRules.WINDUP) {
                this.strike(foe);
            } else if (this.moveTicks >= TentacleRules.ACT) {
                this.dataManager.set(MOVE, REST);
            }
            return;
        }
        if (this.whipWait <= 0 && !this.around(TentacleRules.WHIP_RANGE).isEmpty()) {
            this.whipWait = TentacleRules.WHIP_EVERY;
            this.begin(WHIP);
            this.playSound(UTSounds.tentacleWhip, 1.4F, 0.95F + this.rand.nextFloat() * 0.1F);
        } else if (this.spitWait <= 0 && foe != null) {
            this.spitWait = TentacleRules.SPIT_EVERY;
            this.begin(SPIT);
        }
    }

    private void begin(int move) {
        this.moveTicks = 0;
        this.dataManager.set(MOVE, move);
    }

    private void strike(@Nullable EntityLivingBase foe) {
        if (this.move() == SPIT) {
            if (foe != null) {
                Vec3d ahead = Vec3d.fromPitchYaw(0.0F, this.rotationYawHead).scale(0.9);
                this.world.spawnEntity(new EntityRadSpit(this.world, this,
                        new Vec3d(this.posX + ahead.x, this.posY + 2.9, this.posZ + ahead.z),
                        new Vec3d(foe.posX, foe.posY + foe.height * 0.5, foe.posZ)));
                this.playSound(UTSounds.tentacleSpit, 1.2F, 0.9F + this.rand.nextFloat() * 0.2F);
            }
            return;
        }
        for (EntityLivingBase body : this.around(TentacleRules.WHIP_RANGE)) {
            if (body.attackEntityFrom(DamageSource.causeMobDamage(this), TentacleRules.WHIP_DAMAGE)) {
                body.knockBack(this, 1.2F, this.posX - body.posX, this.posZ - body.posZ);
            }
        }
    }

    /** Все, кого оно достаёт, кроме своих. Сквозь стену не бьёт. */
    private Set<EntityLivingBase> around(double range) {
        Set<EntityLivingBase> found = new HashSet<>();
        for (EntityLivingBase body : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                this.getEntityBoundingBox().grow(range, 1.0, range))) {
            double dx = body.posX - this.posX;
            double dz = body.posZ - this.posZ;
            if (dx * dx + dz * dz <= range * range && this.prey(body)) {
                found.add(body);
            }
        }
        return found;
    }

    private boolean prey(EntityLivingBase body) {
        return body.isEntityAlive() && !(body instanceof EntityRadTentacle) && !(body instanceof EntityArmorStand)
                && !Mutation.is(body) && this.canEntityBeSeen(body)
                && !(body instanceof EntityPlayer && (((EntityPlayer) body).isSpectator()
                        || ((EntityPlayer) body).isCreative()));
    }

    /** В кого плевать: ближайший игрок, а без игроков тот, кто ударил последним. */
    @Nullable
    private EntityLivingBase foe() {
        EntityLivingBase best = null;
        double near = TentacleRules.SPIT_RANGE * TentacleRules.SPIT_RANGE;
        for (EntityPlayer player : this.world.playerEntities) {
            double far = player.getDistanceSq(this);
            if (far <= near && this.prey(player)) {
                near = far;
                best = player;
            }
        }
        EntityLivingBase rough = this.getRevengeTarget();
        return best == null && rough != null && rough.getDistanceSq(this) <= near && this.prey(rough) ? rough : best;
    }

    @Nullable
    private EntityPlayer nearest(double range) {
        EntityPlayer best = null;
        double near = range * range;
        for (EntityPlayer player : this.world.playerEntities) {
            double far = player.getDistanceSq(this);
            if (far <= near && !player.isSpectator()) {
                near = far;
                best = player;
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- урон и смерть

    @Override
    public boolean isEntityInvulnerable(DamageSource source) {
        return source == DamageSource.IN_WALL || source == DamageSource.DROWN || source == DamageSource.FALL
                || Radiation.by(source) || super.isEntityInvulnerable(source);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        Entity from = source.getTrueSource();
        if (this.sinking() || from != null && Mutation.is(from)) {
            return false;   // шальная стрела своего скелета не в счёт
        }
        if (!this.world.isRemote && from instanceof EntityPlayer && this.hunters.add(from.getUniqueID())) {
            // до удара, чтобы очки показывали ту долю, которая и выпадет
            this.dataManager.set(TIRED, Math.max(this.tired(), Math.min(3, Weariness.today((EntityPlayer) from))));
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        return effect.getPotion() != MobEffects.POISON && effect.getPotion() != Config.potionFluxTaint
                && effect.getPotion() != ic2.api.info.Info.POTION_RADIATION && super.isPotionApplicable(effect);
    }

    /** Добыча одна на всех, а в счёт идёт каждому, кто бил. */
    @Override
    public void onDeath(DamageSource cause) {
        if (this.dead || this.world.isRemote) {
            super.onDeath(cause);
            return;
        }
        Entity killer = cause.getTrueSource();
        if (killer instanceof EntityPlayer) {
            this.hunters.add(killer.getUniqueID());
        }
        Set<EntityPlayer> credited = new HashSet<>();
        for (EntityPlayer player : this.world.playerEntities) {
            if (this.hunters.contains(player.getUniqueID())
                    && player.getDistanceSq(this) <= TentacleRules.APART * TentacleRules.APART) {
                credited.add(player);
            }
        }
        if (credited.isEmpty()) {
            EntityPlayer near = this.nearest(TentacleRules.CREDIT);
            if (near != null) {
                credited.add(near);
            }
        }
        int killed = this.tired();   // турелью усталость земли не обойти
        for (EntityPlayer player : credited) {
            killed = Math.max(killed, Weariness.today(player));
        }
        this.dataManager.set(TIRED, Math.min(3, killed));
        this.experienceValue = TentacleRules.experience(this.tier(), killed);
        super.onDeath(cause);
        if (!this.dead) {
            return;   // чужой мод отменил смерть
        }
        for (EntityPlayer player : credited) {
            Weariness.add(player);
            RadLore.tentacle(player);
            if (TentacleRules.share(killed) <= 0.0F) {
                TextComponentTranslation line = new TextComponentTranslation("unboundtech.tentacle.barren");
                line.getStyle().setColor(TextFormatting.YELLOW);
                player.sendMessage(line);
            }
        }
        RadStorm.of(this.world).uprooted((WorldServer) this.world, this.getUniqueID());
    }

    @Override
    protected void dropLoot(boolean wasRecentlyHit, int looting, DamageSource source) {
        // из лавы и от чужой пушки добыча та же, поэтому ни «недавний удар», ни «Добыча» не важны
        for (ItemStack stack : TentacleLoot.roll(TentacleRules.lootTier(this.tier(), this.tainted()),
                TentacleRules.share(this.tired()), this.rand)) {
            this.entityDropItem(stack, 0.5F);
        }
    }

    @Override
    protected void onDeathUpdate() {
        this.deathTime++;
        if (this.deathTime < TentacleRules.GROW) {
            return;
        }
        if (!this.world.isRemote) {
            boolean paid = this.recentlyHit > 0 || !this.hunters.isEmpty();
            for (int left = paid && this.world.getGameRules().getBoolean("doMobLoot")
                    ? this.experienceValue : 0; left > 0;) {
                int orb = EntityXPOrb.getXPSplit(left);
                left -= orb;
                this.world.spawnEntity(new EntityXPOrb(this.world, this.posX, this.posY + 0.3, this.posZ, orb));
            }
        }
        this.setDead();
    }

    // ---------------------------------------------------------------- вросло

    @Override
    public void move(MoverType type, double x, double y, double z) {
        super.move(type, 0.0, Math.min(0.0, y), 0.0);
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        this.rotationYaw = this.renderYawOffset = 0.0F;
        this.motionX = this.motionZ = 0.0;
    }

    @Override
    protected float updateDistance(float yaw, float distance) {
        return distance;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    protected boolean canBeRidden(Entity other) {
        return false;
    }

    @Override
    public boolean canBeLeashedTo(EntityPlayer player) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public float getEyeHeight() {
        return 2.8F;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        return this.getEntityBoundingBox().grow(3.0, 1.0, 3.0);
    }

    // ---------------------------------------------------------------- полоска, звук, память

    @Override
    public void addTrackingPlayer(EntityPlayerMP player) {
        super.addTrackingPlayer(player);
        this.bar.addPlayer(player);
    }

    @Override
    public void removeTrackingPlayer(EntityPlayerMP player) {
        super.removeTrackingPlayer(player);
        this.bar.removePlayer(player);
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (MOVE.equals(key)) {
            this.moveStart = this.ticksExisted;
        } else if (SINKING.equals(key)) {
            this.sinkStart = this.ticksExisted;
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return UTSounds.tentacleHurt;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return UTSounds.tentacleDeath;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Tier", this.tier());
        tag.setInteger("Tired", this.tired());
        tag.setBoolean("Tainted", this.tainted());
        tag.setBoolean("Planted", this.planted);
        tag.setBoolean("Called", this.called);
        tag.setInteger("Age", this.age);
        tag.setInteger("Lonely", this.lonely);
        tag.setInteger("Worth", this.experienceValue);
        NBTTagList list = new NBTTagList();
        for (UUID id : this.hunters) {
            NBTTagCompound one = new NBTTagCompound();
            one.setUniqueId("Id", id);
            list.appendTag(one);
        }
        tag.setTag("Hunters", list);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.dataManager.set(TIER, MathHelper.clamp(tag.getInteger("Tier"), 1, 5));
        this.dataManager.set(TIRED, tag.getInteger("Tired"));
        this.dataManager.set(TAINTED, tag.getBoolean("Tainted"));
        this.planted = tag.getBoolean("Planted");
        this.called = tag.getBoolean("Called");
        this.age = tag.getInteger("Age");
        this.lonely = tag.getInteger("Lonely");
        this.experienceValue = tag.getInteger("Worth");
        this.dataManager.set(GROWN, this.age >= TentacleRules.GROW);
        this.bar.setColor(this.tainted() ? BossInfo.Color.PURPLE : BossInfo.Color.GREEN);
        this.bar.setName(this.getDisplayName());
        this.hunters.clear();
        NBTTagList list = tag.getTagList("Hunters", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            this.hunters.add(list.getCompoundTagAt(i).getUniqueId("Id"));
        }
    }
}
