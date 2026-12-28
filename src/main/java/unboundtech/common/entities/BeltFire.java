package unboundtech.common.entities;

import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAreaEffectCloud;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import thaumcraft.common.config.Config;
import unboundtech.common.UTBlocks;

/**
 * Что делает лента (`cartridges.md` §4.3). Эффект копится по попаданиям в одну
 * цель: пауза дольше {@link #FORGET_TICKS} начинает счёт заново.
 */
final class BeltFire {

    static final int FORGET_TICKS = 60;
    static final int MAX_FIRE_SECONDS = 10;
    static final int PIERCING_HIT = 5;
    private static final int TICKS = 20;

    /** Облако: радиус за попадание, предел и время жизни после последнего. */
    private static final float CLOUD_START = 1.0F;
    private static final float CLOUD_STEP = 0.2F;
    private static final float CLOUD_LIMIT = 4.0F;
    private static final int CLOUD_TICKS = 200;
    /** С такого радиуса облако вредит вдвое быстрее. */
    private static final float CLOUD_THICK = 2.5F;
    private static final int CLOUD_COLOUR = 0x6B7A2E;
    private static final String CLOUD_TAG = "unboundtech.belt_cloud";

    private static final int TRACER_LIGHT_TICKS = 100;
    private static final int TRACER_DARK = 9;

    /** Отдача от очереди не должна уносить цель: слабее обычной в четыре раза. */
    private static final double KNOCKBACK = 0.25;

    private static final Map<Entity, long[]> HITS = new WeakHashMap<>();

    private BeltFire() {
    }

    /** Которое это попадание подряд, считая с единицы. */
    static int count(Entity target, long now) {
        long[] hits = HITS.computeIfAbsent(target, t -> new long[2]);
        hits[0] = now - hits[1] > FORGET_TICKS ? 1 : hits[0] + 1;
        hits[1] = now;
        return (int) hits[0];
    }

    static void strike(EntityFluxBullet shot, @Nullable EntityLivingBase shooter,
                       Entity target, float amount) {
        Entity body = EntityFluxBullet.body(target);
        int hits = count(body, shot.world.getTotalWorldTime());
        double x = body.motionX;
        double y = body.motionY;
        double z = body.motionZ;
        // Пули идут чаще, чем проходит неуязвимость: без сброса пропала бы каждая вторая.
        int guard = body.hurtResistantTime;
        body.hurtResistantTime = 0;
        boolean hurt;
        switch (shot.type()) {
            case EntityFluxBullet.TYPE_VIS:
                if (hits % PIERCING_HIT == 0) {
                    hurt = target.attackEntityFrom(DamageSource.causeThrownDamage(shot, shooter)
                            .setDamageBypassesArmor(), amount);
                } else {
                    hurt = EntityFluxBullet.strikeThroughArmor(shot, shooter, target, amount);
                }
                break;
            case EntityFluxBullet.TYPE_INCENDIARY:
                hurt = target.attackEntityFrom(DamageSource.causeThrownDamage(shot, shooter), amount);
                if (hurt) {
                    burn(target, Math.min(hits, MAX_FIRE_SECONDS));
                }
                break;
            case EntityFluxBullet.TYPE_FLUX:
                hurt = target.attackEntityFrom(DamageSource.causeThrownDamage(shot, shooter), amount);
                if (hurt) {   // где бои запрещены, облака по игроку не будет
                    feedCloud(shot.world, shooter, body, hits);
                }
                break;
            case EntityFluxBullet.TYPE_SPARK:
                hurt = target.attackEntityFrom(DamageSource.causeThrownDamage(shot, shooter), amount);
                SparkArc.strike(shot, shooter, SparkArc.middle(body), SparkArc.RANGE,
                        next -> next == body, amount * SparkArc.SHARE, Integer.MAX_VALUE);
                break;
            default:
                hurt = target.attackEntityFrom(DamageSource.causeThrownDamage(shot, shooter), amount);
        }
        body.hurtResistantTime = hurt ? EntityFluxBullet.SHORT_GUARD : guard;
        body.motionX = x + (body.motionX - x) * KNOCKBACK;
        body.motionY = y + (body.motionY - y) * KNOCKBACK;
        body.motionZ = z + (body.motionZ - z) * KNOCKBACK;
    }

    /**
     * Огонь жжёт, когда остаток делится на 20, и продление на ровные секунды
     * добавляло бы по ожогу на каждую пулю. Продлеваем, не сбивая счёта.
     */
    private static void burn(Entity target, int seconds) {
        int left = fire(target);
        target.setFire(seconds);   // зачарования от огня срок укорачивают
        int full = fire(target);
        if (left > 0 && full > left) {
            ReflectionHelper.setPrivateValue(Entity.class, target,
                    burnTicks(left, full), "fire", "field_190534_ay");
        }
    }

    private static int fire(Entity target) {
        return ReflectionHelper.<Integer, Entity>getPrivateValue(
                Entity.class, target, "fire", "field_190534_ay");
    }

    /** Остаток огня не больше полного и такой, что следующий ожог придёт в свой срок. */
    static int burnTicks(int left, int full) {
        return Math.max(left, full - TICKS - full % TICKS + left % TICKS);
    }

    /** Иссушение по той же причине обновляем, только когда прежнее на исходе. */
    private static void wither(EntityLivingBase target) {
        PotionEffect now = target.getActivePotionEffect(MobEffects.WITHER);
        if (now == null || now.getAmplifier() < 1 || now.getDuration() <= TICKS) {
            target.addPotionEffect(new PotionEffect(MobEffects.WITHER, 80, 1));
        }
    }

    static float cloudRadius(int hits) {
        return Math.min(CLOUD_LIMIT, CLOUD_START + CLOUD_STEP * hits);
    }

    /** Одно облако на место: новые попадания раздувают его и продлевают. */
    private static void feedCloud(World world, @Nullable EntityLivingBase shooter,
                                  Entity target, int hits) {
        float radius = cloudRadius(hits);
        EntityAreaEffectCloud cloud = null;
        for (EntityAreaEffectCloud old : world.getEntitiesWithinAABB(EntityAreaEffectCloud.class,
                target.getEntityBoundingBox().grow(2.0), c -> c.getTags().contains(CLOUD_TAG))) {
            cloud = old;
            radius = Math.max(radius, old.getRadius());
            break;
        }
        if (cloud == null) {
            cloud = new EntityAreaEffectCloud(world, target.posX, target.posY, target.posZ);
            cloud.addTag(CLOUD_TAG);
            cloud.setOwner(shooter);
            cloud.setWaitTime(0);
            cloud.setColor(CLOUD_COLOUR);
            cloud.setRadius(radius);
            cloud.setDuration(CLOUD_TICKS);
            cloud.addEffect(new PotionEffect(MobEffects.WITHER, 60, 0));
            if (Config.potionVisExhaust != null) {
                cloud.addEffect(new PotionEffect(Config.potionVisExhaust, 600, 0));
            }
            world.spawnEntity(cloud);
        } else {
            cloud.setRadius(radius);
            cloud.setDuration(cloud.ticksExisted + CLOUD_TICKS);
        }
        // Своих облако задевает сильнее: такова цена ленты (`flux_machinegun.md` §10).
        if (shooter != null && shooter.getDistanceSq(cloud) <= (radius + 1.0) * (radius + 1.0)) {
            wither(shooter);
            if (Config.potionVisExhaust != null) {
                shooter.addPotionEffect(new PotionEffect(Config.potionVisExhaust, 1200, 1));
            }
        } else if (radius >= CLOUD_THICK && target instanceof EntityLivingBase) {
            wither((EntityLivingBase) target);
        }
    }

    /** Осветительная лента: огни вдоль полёта. Там, где уже светло, новых не ставит. */
    static void lightPath(World world, BlockPos at) {
        if (world.isBlockLoaded(at) && world.isAirBlock(at)
                && world.getLightFor(EnumSkyBlock.BLOCK, at) < TRACER_DARK) {
            world.setBlockState(at, UTBlocks.photonLight.getDefaultState(), 3);
            world.scheduleUpdate(at, UTBlocks.photonLight, TRACER_LIGHT_TICKS);
        }
    }
}
