package unboundtech.common.entities;

import ic2.api.info.Info;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import thaumcraft.common.items.wands.ItemWandCasting;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.rift.Arena;
import unboundtech.common.rift.RiftPlan;
import unboundtech.common.rift.WornPower;
import unboundtech.common.tiles.TileAwakeningPedestal;

/**
 * Катушка энерго-пилона (`flux_colossus.md` §4.1). Живая сущность, а не блок:
 * иначе ни пуля, ни фокус жезла не узнали бы, что по ней можно попасть.
 *
 * <p>Электричество и магия снимают с неё заряд целиком, остальное на десятую
 * часть. Шунт гасит катушку сразу, и дальше она заряжает вещи тех, кто рядом.
 */
public class EntityPylonCore extends EntityLiving {

    /** Кормит Колосса. */
    public static final byte LIVE = 0;
    /** Разряжена: сервитор её починит. */
    public static final byte DRAINED = 1;
    public static final byte SHUNTED = 2;
    /** Колосс вытянул всё: чинить нечего до следующего пробуждения. */
    public static final byte BURNT = 3;

    public static final float CHARGE = 60.0F;
    private static final float PHYSICAL_SHARE = 0.1F;
    /** Выход МФСУ, раз в полсекунды. */
    private static final double SHUNT_EU = 512 * 10;
    private static final double SHUNT_RANGE = 6.0;
    /** Запас, который шунт может раздать до следующего Колосса. */
    private static final double RESERVE = 1_000_000.0;

    private static final DataParameter<Byte> STATE =
            EntityDataManager.createKey(EntityPylonCore.class, DataSerializers.BYTE);
    private static final DataParameter<Float> POWER =
            EntityDataManager.createKey(EntityPylonCore.class, DataSerializers.FLOAT);

    private int index;
    private BlockPos pedestal = BlockPos.ORIGIN;
    private double reserve = RESERVE;

    public EntityPylonCore(World world) {
        super(world);
        this.setSize(0.9F, 0.95F);
        this.isImmuneToFire = true;
        this.setNoGravity(true);
        this.enablePersistence();
    }

    public EntityPylonCore(Arena arena, int index, BlockPos pedestal) {
        this(arena.world);
        this.index = index;
        this.pedestal = pedestal;
        int[] at = RiftPlan.pylon(index);
        Vec3d spot = arena.floor(at[0], at[1]);
        this.setPosition(spot.x, spot.y + RiftPlan.CORE_Y - 1 + 0.02, spot.z);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(STATE, LIVE);
        this.dataManager.register(POWER, CHARGE);
    }

    public int index() {
        return this.index;
    }

    public byte state() {
        return this.dataManager.get(STATE);
    }

    public boolean live() {
        return this.state() == LIVE;
    }

    /** Остаток заряда, 0..1. */
    public float power() {
        return this.dataManager.get(POWER) / CHARGE;
    }

    private void set(byte state, float power) {
        this.dataManager.set(STATE, state);
        this.dataManager.set(POWER, power);
    }

    public void restore() {
        if (this.state() != SHUNTED) {
            this.set(LIVE, CHARGE);
        }
    }

    /** Сервитор закончил ремонт. */
    void repaired() {
        if (this.state() == DRAINED) {
            this.set(LIVE, CHARGE);
            this.playSound(UTSounds.singulatorCharge, 1.0F, 1.3F);
        }
    }

    public void burnOut() {
        if (this.state() != SHUNTED) {
            this.set(BURNT, 0.0F);
        }
    }

    public void releaseShunt() {
        if (this.state() == SHUNTED) {
            this.set(DRAINED, 0.0F);
            Vec3d toCentre = new Vec3d(this.pedestal.getX() + 0.5 - this.posX, 0.0,
                    this.pedestal.getZ() + 0.5 - RiftPlan.PEDESTAL_Z - this.posZ).normalize();
            TileAwakeningPedestal.leave(this.world, new Vec3d(this.posX + toCentre.x * 1.6,
                    this.posY - 0.9, this.posZ + toCentre.z * 1.6),
                    new ItemStack(UTItems.mechanistShunt));
        }
    }

    // ================= урон и шунт =================

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return !(ColossusFight.nibble(this, source, amount) || !this.world.isRemote && this.fight()
                && !new Arena(this.world, this.pedestal).reaches(source))
                && super.attackEntityFrom(source, amount);
    }

    @Override
    protected void damageEntity(DamageSource source, float amount) {
        if (source == DamageSource.OUT_OF_WORLD) {
            this.setDead();   // пьедестал поставит новую
            return;
        }
        if (this.state() != LIVE || !this.fight()) {
            return;
        }
        amount = ForgeHooks.onLivingHurt(this, source, amount);   // отсюда заводится Вис-Кромка
        if (amount <= 0.0F) {
            return;
        }
        float left = this.dataManager.get(POWER)
                - amount * (drains(source) ? 1.0F : PHYSICAL_SHARE);
        if (left > 0.0F) {
            this.dataManager.set(POWER, left);
        } else {
            this.set(DRAINED, 0.0F);
            this.playSound(UTSounds.teslaDischarge, 1.5F, 0.6F);
        }
        this.blame(source.getTrueSource());
    }

    /** Колосс идёт на того, кто возится с его питанием (`dungeon_and_boss.md` §4). */
    private void blame(Entity culprit) {
        if (culprit instanceof EntityPlayer) {
            for (EntityFluxColossus colossus : this.world.getEntitiesWithinAABB(
                    EntityFluxColossus.class, this.getEntityBoundingBox().grow(40.0))) {
                colossus.provoke((EntityPlayer) culprit);
            }
        }
    }

    private boolean fight() {
        return this.world.getTileEntity(this.pedestal) instanceof TileAwakeningPedestal
                && ((TileAwakeningPedestal) this.world.getTileEntity(this.pedestal)).fighting();
    }

    /** Электричество и магия, в том числе из жезла: фокусы бьют обычным уроном игрока. */
    private static boolean drains(DamageSource source) {
        if (source.isMagicDamage() || source == Info.DMG_ELECTRIC
                || source == DamageSource.LIGHTNING_BOLT) {
            return true;
        }
        Entity shot = source.getImmediateSource();
        if (shot instanceof EntityFluxBullet) {
            int type = ((EntityFluxBullet) shot).type();
            return type == EntityFluxBullet.TYPE_VIS || type == EntityFluxBullet.TYPE_SPARK
                    || type == EntityFluxBullet.TYPE_FLUX;
        }
        if (shot instanceof EntityPlayer) {
            ItemStack held = ((EntityPlayer) shot).getHeldItemMainhand();
            return held.getItem() instanceof ItemWandCasting || held.isEmpty()
                    && ((EntityPlayer) shot).getHeldItemOffhand().getItem() instanceof ItemWandCasting;
        }
        if (shot == null || shot instanceof EntityLivingBase) {
            return false;   // големы и звери бьют руками
        }
        String maker = shot.getClass().getName();
        return maker.startsWith("thaumcraft.") || maker.startsWith("ic2.");
    }

    @Override
    protected boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (hand != EnumHand.MAIN_HAND) {
            return false;
        }
        if (held.getItem() == UTItems.mechanistShunt && this.state() != SHUNTED
                && this.state() != BURNT) {
            if (!this.world.isRemote) {
                if (!player.capabilities.isCreativeMode) {
                    held.shrink(1);
                }
                this.set(SHUNTED, 0.0F);
                this.playSound(SoundEvents.BLOCK_ANVIL_LAND, 0.8F, 0.7F);
                this.playSound(UTSounds.teslaDischarge, 1.2F, 0.8F);
                this.blame(player);
            }
            return true;
        }
        if (held.isEmpty() && player.isSneaking() && this.state() == SHUNTED && !this.fight()) {
            if (!this.world.isRemote) {
                this.releaseShunt();
                this.restore();
            }
            return true;
        }
        return false;
    }

    // ================= жизнь =================

    @Override
    public void onLivingUpdate() {
        this.motionX = this.motionY = this.motionZ = 0.0;
        this.rotationYaw = this.renderYawOffset = this.rotationYawHead = 0.0F;
        if (!this.world.isRemote && this.state() == SHUNTED && this.ticksExisted % 10 == 0) {
            for (EntityPlayer player : this.world.getEntitiesWithinAABB(EntityPlayer.class,
                    this.getEntityBoundingBox().grow(SHUNT_RANGE))) {
                double given = WornPower.charge(player, Math.min(SHUNT_EU, this.reserve));
                this.reserve -= given;
                if (given > 0 && this.ticksExisted % 20 == 0) {
                    SparkArc.flash(this, SparkArc.middle(player));
                }
            }
        }
    }

    @Override
    public void knockBack(Entity by, float strength, double x, double z) {
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    protected void collideWithEntity(Entity entity) {
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public boolean isPotionApplicable(net.minecraft.potion.PotionEffect effect) {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BLOCK_ANVIL_HIT;
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Pylon", this.index);
        tag.setByte("State", this.state());
        tag.setFloat("Power", this.dataManager.get(POWER));
        tag.setDouble("Reserve", this.reserve);
        tag.setLong("Pedestal", this.pedestal.toLong());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.index = Math.floorMod(tag.getInteger("Pylon"), 4);
        this.set(tag.getByte("State"), tag.getFloat("Power"));
        this.reserve = tag.getDouble("Reserve");
        this.pedestal = BlockPos.fromLong(tag.getLong("Pedestal"));
    }
}
