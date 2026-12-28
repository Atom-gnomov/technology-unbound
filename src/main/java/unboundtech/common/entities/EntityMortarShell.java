package unboundtech.common.entities;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import thaumcraft.common.config.ConfigBlocks;
import unboundtech.common.UTBlocks;
import unboundtech.common.tiles.TileMechanistMortar;

/**
 * Снаряд Мортиры Механистов (`mechanist_mortar.md` §4.2, §5): летит по
 * НАВЕСНОЙ дуге и падает сверху — стена от мортиры не защищает, потолок
 * защищает полностью. Урон по площади: 24 в эпицентре × модификатор
 * патрона, линейный спад до 8 на краю радиуса 4. Эффект патрона
 * накрывает весь радиус. БЛОКИ НЕ ЛОМАЕТ — правило всего мода.
 */
public class EntityMortarShell extends EntityThrowable {

    public static final float CORE_DAMAGE = 24.0F;
    public static final float EDGE_DAMAGE = 8.0F;
    public static final double BLAST_RADIUS = 4.0;
    /** Тяжёлая дуга — характер мортиры (§4.2); по ней же мортира считает прицел. */
    public static final float GRAVITY = 0.05F;
    private static final int LIFE_TICKS = 200;

    private int type = EntityFluxBullet.TYPE_INCENDIARY;
    /** Режим мортиры и её хозяин: снаряд авто-режима ранит только врагов. */
    private int mode = TileMechanistMortar.MODE_MANUAL;
    @Nullable
    private UUID owner;

    public EntityMortarShell(World world) {
        super(world);
    }

    public EntityMortarShell(World world, EntityLivingBase thrower, int type) {
        super(world, thrower);
        this.type = type;
    }

    /** Авто-режим: стрелка нет — EntityThrowable(world, null) даёт NPE. */
    public EntityMortarShell(World world, int type, int mode, @Nullable UUID owner) {
        super(world);
        this.type = type;
        this.mode = mode;
        this.owner = owner;
    }

    @Override
    protected float getGravityVelocity() {
        return GRAVITY;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!this.world.isRemote && this.ticksExisted > LIFE_TICKS) {
            this.setDead();
        }
        if (this.world.isRemote) {
            this.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL,
                    this.posX, this.posY, this.posZ, 0, 0.02, 0);
        }
    }

    /** Кого снаряд не ранит: стрелка, а в авто-режиме и всех, кто не враг. */
    private boolean spares(EntityLivingBase target) {
        return target == this.getThrower() || this.mode != TileMechanistMortar.MODE_MANUAL
                && !TileMechanistMortar.isFoe(target, this.mode, this.owner);
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (this.world.isRemote) {
            return;
        }
        if (result.entityHit instanceof EntityLivingBase ? this.spares((EntityLivingBase) result.entityHit)
                : result.entityHit != null && this.mode != TileMechanistMortar.MODE_MANUAL) {
            // Постороннего снаряд пролетает насквозь, но землю под ним заметить обязан.
            Vec3d from = this.getPositionVector();
            result = this.world.rayTraceBlocks(from,
                    from.add(this.motionX, this.motionY, this.motionZ), false, true, false);
            if (result == null) {
                return;
            }
        }
        // onImpact зовут до сдвига снаряда, поэтому переносим его в точку удара.
        // У сущности это её ноги, а на снегу и песке душ они ниже верха блока:
        // взрыв остался бы внутри него и никого не достал.
        Vec3d burst = result.entityHit != null ? result.hitVec.add(0, 0.25, 0)
                : result.hitVec.subtract(new Vec3d(this.motionX, this.motionY, this.motionZ)
                        .normalize().scale(0.1));
        this.setPosition(burst.x, burst.y, burst.z);
        float mult = EntityFluxBullet.damageFactor(this.type);
        AxisAlignedBB zone = this.getEntityBoundingBox().grow(BLAST_RADIUS);
        List<EntityLivingBase> hit = this.world
                .getEntitiesWithinAABB(EntityLivingBase.class, zone);
        for (EntityLivingBase target : hit) {
            if (this.spares(target)) {
                continue;
            }
            double dist = target.getDistance(this.posX, this.posY, this.posZ);
            if (dist > BLAST_RADIUS) {
                continue;
            }
            // §4.2 канона: потолок защищает ПОЛНОСТЬЮ — цель за
            // блоками не получает ничего (вердикт-ревью №3)
            if (this.world.rayTraceBlocks(
                    new Vec3d(this.posX, this.posY, this.posZ),
                    new Vec3d(target.posX,
                            target.posY + target.height / 2.0, target.posZ),
                    false, true, false) != null) {
                continue;
            }
            // §5: линейный спад 24 → 8 от эпицентра к краю
            float damage = (float) (CORE_DAMAGE
                    - (CORE_DAMAGE - EDGE_DAMAGE) * dist / BLAST_RADIUS) * mult;
            if (this.type == EntityFluxBullet.TYPE_VIS) {
                EntityFluxBullet.strikeThroughArmor(this, this.getThrower(), target, damage);
            } else if (target.attackEntityFrom(DamageSource.causeThrownDamage(
                    this, this.getThrower()), damage)
                    && this.type == EntityFluxBullet.TYPE_INCENDIARY) {
                target.setFire(5);
            }
        }
        if (this.type == EntityFluxBullet.TYPE_SPARK) {
            // Взрыв задел всех вблизи, разряд достаёт ещё двоих за его краем.
            SparkArc.strike(this, this.getThrower(), new Vec3d(this.posX, this.posY + 0.5, this.posZ),
                    BLAST_RADIUS + SparkArc.RANGE, next -> hit.contains(next) || this.spares(next),
                    EDGE_DAMAGE, SparkArc.CARTRIDGE_TARGETS);
        }
        // эффекты среды патрона — в точке падения
        BlockPos at = this.getPosition();
        if (this.type == EntityFluxBullet.TYPE_ILLUMINATING
                && this.world.isAirBlock(at)) {
            this.world.setBlockState(at, UTBlocks.photonLight.getDefaultState(), 3);
            this.world.scheduleUpdate(at, UTBlocks.photonLight,
                    EntityFluxBullet.LIGHT_TICKS);
        }
        if (this.type == EntityFluxBullet.TYPE_FLUX) {
            for (BlockPos p : BlockPos.getAllInBoxMutable(
                    at.add(-1, 0, -1), at.add(1, 1, 1))) {
                if (this.world.isAirBlock(p) && this.rand.nextBoolean()) {
                    this.world.setBlockState(p.toImmutable(),
                            ConfigBlocks.blockFluxGas.getStateFromMeta(0), 3);
                }
            }
        }
        // сплеш прилёта (§8 + просьба владельца): взрыв, кольцо дыма по
        // радиусу поражения, цветные искры патрона; блоки целы
        if (this.world instanceof net.minecraft.world.WorldServer) {
            net.minecraft.world.WorldServer ws =
                    (net.minecraft.world.WorldServer) this.world;
            ws.spawnParticle(EnumParticleTypes.EXPLOSION_HUGE,
                    this.posX, this.posY + 0.3, this.posZ, 1,
                    0.0, 0.0, 0.0, 0.0);
            for (int i = 0; i < 14; i++) {
                double a = Math.PI * 2 * i / 14;
                ws.spawnParticle(EnumParticleTypes.SMOKE_LARGE,
                        this.posX + Math.cos(a) * 2.2, this.posY + 0.2,
                        this.posZ + Math.sin(a) * 2.2, 1,
                        Math.cos(a) * 0.1, 0.05, Math.sin(a) * 0.1, 0.02);
            }
            EnumParticleTypes accent = this.type == EntityFluxBullet.TYPE_INCENDIARY
                    ? EnumParticleTypes.LAVA
                    : this.type == EntityFluxBullet.TYPE_ILLUMINATING
                            ? EnumParticleTypes.END_ROD
                            : this.type == EntityFluxBullet.TYPE_BALL
                                    ? EnumParticleTypes.CRIT
                                    : EnumParticleTypes.SPELL_MOB;
            ws.spawnParticle(accent, this.posX, this.posY + 0.5, this.posZ,
                    12, 1.2, 0.4, 1.2, 0.05);
        }
        this.world.playSound(null, this.posX, this.posY, this.posZ,
                unboundtech.common.UTSounds.mortarImpact,
                net.minecraft.util.SoundCategory.BLOCKS, 1.2f, 0.6f);
        this.setDead();
    }

    @Override
    public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("UTType", this.type);
        tag.setInteger("UTMode", this.mode);
        if (this.owner != null) {
            tag.setUniqueId("UTOwner", this.owner);
        }
    }

    @Override
    public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.type = tag.getInteger("UTType");
        this.mode = tag.getInteger("UTMode");
        this.owner = tag.hasUniqueId("UTOwner") ? tag.getUniqueId("UTOwner") : null;
    }
}
