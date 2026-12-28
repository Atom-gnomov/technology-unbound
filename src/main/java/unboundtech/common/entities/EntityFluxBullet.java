package unboundtech.common.entities;

import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import thaumcraft.common.config.ConfigBlocks;
import unboundtech.common.UTBlocks;

/**
 * Снаряд наших стволов (`flux_revolver.md` §4.1, `flux_arquebus.md` §4.1):
 * СУЩНОСТЬ, а не рейтрейс — он летит, его видно, его можно опередить.
 * Время жизни ограничено (§12.3), урон задаёт ствол, патрон умножает и
 * добавляет эффект (`cartridges.md` §4.2). Аркебуза даёт пробитие: до
 * двух целей насквозь, вторая получает половину урона.
 */
public class EntityFluxBullet extends EntityThrowable {

    /** Типы патронов (`cartridges.md` §4.2). */
    public static final int TYPE_INCENDIARY = 0;
    public static final int TYPE_ILLUMINATING = 1;
    public static final int TYPE_VIS = 2;
    public static final int TYPE_FLUX = 3;
    /** Обычный патрон: полный урон ствола, без эффектов. */
    public static final int TYPE_BALL = 4;
    /** Искровой: разряд перескакивает на соседей цели. */
    public static final int TYPE_SPARK = 5;
    public static final int TYPES = 6;

    /** §5 револьвера: базовый урон задаёт ствол, патрон умножает. */
    public static final float BASE_DAMAGE = 6.0F;
    /** §4.2 карточки патронов: свет на 60 секунд. */
    public static final int LIGHT_TICKS = 1200;

    /** Клиенту вид пули нужен для цвета следа. */
    private static final DataParameter<Integer> TYPE =
            EntityDataManager.createKey(EntityFluxBullet.class, DataSerializers.VARINT);

    /** Насколько дуло в стороне от глаз; только для клиента и только для вида. */
    private Vec3d muzzle = Vec3d.ZERO;

    /** Пуля из ленты: эффект копится от попадания к попаданию. */
    private boolean belt;
    private float damage = BASE_DAMAGE;
    private int pierceLeft;
    /**
     * Неуязвимость после частых ударов: половина обычной. При полной ваниль не
     * пускала бы к цели урон от огня и порчи, пока по ней стреляют.
     */
    static final int SHORT_GUARD = 10;

    private int lifeTicks = 40;

    public EntityFluxBullet(World world) {
        super(world);
    }

    public EntityFluxBullet(World world, EntityLivingBase thrower, int type) {
        super(world, thrower);
        this.dataManager.set(TYPE, type);
        // Иначе ваниль на первом тике пропускает первого попавшегося рядом, и
        // выстрел в упор пролетает мимо врага в самого стрелка.
        this.ignoreEntity = thrower;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(TYPE, TYPE_INCENDIARY);
    }

    /** §4.2: осветительный бьёт вполсилы, остальные полным уроном ствола. */
    public static float damageFactor(int type) {
        return type == TYPE_ILLUMINATING ? 0.5F : 1.0F;
    }

    public int type() {
        return this.dataManager.get(TYPE);
    }

    /** Аркебуза (§4.1): свой урон, пробитие 2 целей, дальний полёт. */
    public EntityFluxBullet withGunProfile(float baseDamage, int pierce, int life) {
        this.damage = baseDamage;
        this.pierceLeft = pierce;
        this.lifeTicks = life;
        return this;
    }

    public EntityFluxBullet fromBelt() {
        this.belt = true;
        return this;
    }

    /** Пуля летит от глаз, а видно её должно быть от дула: сдвиг тает за первые блоки пути. */
    public Vec3d muzzleShift(float partialTicks) {
        double flown = (this.ticksExisted - 1 + partialTicks) / 5.0;
        return this.muzzle.scale(Math.max(0.0, 1.0 - flown));
    }

    private void findMuzzle() {
        EntityPlayer shooter = this.world.getClosestPlayerToEntity(this, 2.0);
        if (shooter != null) {
            Vec3d right = Vec3d.fromPitchYaw(0.0F, shooter.rotationYaw + 90.0F);
            double side = shooter.getPrimaryHand() == EnumHandSide.RIGHT ? 0.35 : -0.35;
            this.muzzle = right.scale(side).add(0.0, -0.2, 0.0);
        }
    }

    @Override
    public void onUpdate() {
        if (this.world.isRemote && this.ticksExisted <= 1) {
            this.findMuzzle();
        }
        super.onUpdate();
        if (!this.world.isRemote && this.ticksExisted > this.lifeTicks) {
            this.setDead();
        }
        if (!this.world.isRemote && this.belt && !this.isDead
                && this.type() == TYPE_ILLUMINATING && this.ticksExisted % 2 == 0) {
            BeltFire.lightPath(this.world, new BlockPos(this));
        }
        if (this.world.isRemote && this.ticksExisted > 1) {
            Vec3d shift = this.muzzleShift(0.0F);
            this.world.spawnParticle(this.type() == TYPE_INCENDIARY
                            ? EnumParticleTypes.FLAME
                            : this.type() == TYPE_FLUX
                                    ? EnumParticleTypes.SPELL_MOB
                                    : this.type() == TYPE_BALL
                                            ? EnumParticleTypes.CRIT
                                            : this.type() == TYPE_SPARK
                                            ? EnumParticleTypes.CRIT_MAGIC
                                            : EnumParticleTypes.END_ROD,
                    this.posX + shift.x, this.posY + shift.y, this.posZ + shift.z, 0, 0, 0);
        }
    }

    @Override
    protected float getGravityVelocity() {
        return 0.001F;   // алхимический снаряд летит настильно
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (this.world.isRemote) {
            return;
        }
        float mult = damageFactor(this.type());
        Entity hit = result.entityHit;
        if (hit != null) {
            this.strike(hit, this.damage * mult);
            // §4.1 аркебузы: пробитие — летим дальше, вторая цель ×0.5
            if (this.pierceLeft > 0) {
                this.pierceLeft--;
                this.damage *= 0.5F;
                return;   // не умираем, снаряд идёт насквозь
            }
        }
        if (this.belt) {
            // Лента своё уже сделала: облако растёт на цели, свет стоит вдоль полёта.
            if (this.type() == TYPE_ILLUMINATING) {
                BeltFire.lightPath(this.world, hit != null ? hit.getPosition()
                        : result.getBlockPos().offset(result.sideHit));
            }
            this.setDead();
            return;
        }
        if (this.type() == TYPE_ILLUMINATING) {
            // §4.2: блок света на 60 сек в точке попадания
            BlockPos at = hit != null ? hit.getPosition()
                    : result.getBlockPos().offset(result.sideHit);
            if (this.world.isAirBlock(at)) {
                this.world.setBlockState(at,
                        UTBlocks.photonLight.getDefaultState(), 3);
                this.world.scheduleUpdate(at, UTBlocks.photonLight, LIGHT_TICKS);
            }
        }
        if (this.type() == TYPE_FLUX) {
            // §4.2: облако флюкс-газа радиусом 2 — родные блоки ТК, они
            // «бьют и своих» своей же механикой и сами рассеиваются
            BlockPos center = hit != null ? hit.getPosition()
                    : result.getBlockPos().offset(result.sideHit);
            for (BlockPos at : BlockPos.getAllInBoxMutable(
                    center.add(-1, 0, -1), center.add(1, 1, 1))) {
                if (this.world.isAirBlock(at) && this.rand.nextBoolean()) {
                    this.world.setBlockState(at.toImmutable(),
                            ConfigBlocks.blockFluxGas.getStateFromMeta(0), 3);
                }
            }
        }
        this.setDead();
    }

    /**
     * §4.2: половина урона обычная, половина мимо брони. Удара два, и без
     * сброса неуязвимости второй пропадал: цель ещё не оправилась от первого.
     */
    static boolean strikeThroughArmor(Entity shot, @Nullable EntityLivingBase shooter,
                                   Entity target, float amount) {
        boolean hurt = target.attackEntityFrom(
                DamageSource.causeThrownDamage(shot, shooter), amount * 0.5F);
        Entity body = body(target);
        int guard = body.hurtResistantTime;
        body.hurtResistantTime = 0;
        if (target.attackEntityFrom(DamageSource.causeThrownDamage(shot, shooter)
                .setDamageBypassesArmor(), amount * 0.5F)) {
            return true;
        }
        body.hurtResistantTime = guard;   // удар запрещён, защита цели остаётся
        return hurt;
    }

    /** У дракона бьют часть тела, а неуязвимость считает он сам. */
    static Entity body(Entity target) {
        return target instanceof MultiPartEntityPart
                && ((MultiPartEntityPart) target).parent instanceof Entity
                ? (Entity) ((MultiPartEntityPart) target).parent : target;
    }

    /** Урон с эффектом патрона; вис-патрон половину бьёт сквозь броню. */
    private void strike(Entity target, float amount) {
        if (this.belt) {
            BeltFire.strike(this, this.getThrower(), target, amount);
        } else if (this.type() == TYPE_VIS) {
            strikeThroughArmor(this, this.getThrower(), target, amount);
        } else if (target.attackEntityFrom(DamageSource.causeThrownDamage(
                this, this.getThrower()), amount) && this.type() == TYPE_INCENDIARY) {
            target.setFire(5);   // §4.2: поджиг 5 сек
        }
        if (!this.belt && this.type() == TYPE_SPARK) {
            Entity body = body(target);
            SparkArc.strike(this, this.getThrower(), SparkArc.middle(body), SparkArc.RANGE,
                    next -> next == body, amount * SparkArc.SHARE, SparkArc.CARTRIDGE_TARGETS);
        }
    }

    @Override
    public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("UTType", this.type());
        tag.setBoolean("UTBelt", this.belt);
        tag.setFloat("UTDamage", this.damage);
        tag.setInteger("UTPierce", this.pierceLeft);
        tag.setInteger("UTLife", this.lifeTicks);
    }

    @Override
    public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.dataManager.set(TYPE, tag.getInteger("UTType"));
        this.belt = tag.getBoolean("UTBelt");
        this.damage = tag.hasKey("UTDamage") ? tag.getFloat("UTDamage") : BASE_DAMAGE;
        this.pierceLeft = tag.getInteger("UTPierce");
        this.lifeTicks = tag.hasKey("UTLife") ? tag.getInteger("UTLife") : 40;
    }
}
