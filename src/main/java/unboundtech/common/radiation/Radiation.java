package unboundtech.common.radiation;

import ic2.api.info.Info;
import ic2.api.item.IHazmatLike;
import java.util.ArrayList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import thaumcraft.api.entities.ITaintedMob;
import unboundtech.module.UTModule;

/**
 * Облучение. Эффект и урон берём у IC2 через его API: второй радиации в сборке
 * быть не должно. Костюм проверяем сами, потому что сам эффект его не смотрит.
 */
public final class Radiation {

    private Radiation() {
    }

    /** Кого радиация вообще берёт: живое, а не нежить, механизмы и саму скверну. */
    public static boolean harms(EntityLivingBase body) {
        if (body instanceof EntityPlayer) {
            return !((EntityPlayer) body).capabilities.disableDamage && !((EntityPlayer) body).isSpectator();
        }
        return body.isEntityAlive() && !body.isEntityUndead() && body.isNonBoss()
                && !(body instanceof EntityArmorStand) && !(body instanceof EntityGolem)
                && !(body instanceof ITaintedMob) && !Mutation.is(body)
                && !body.getClass().getName().startsWith("unboundtech.");
    }

    public static boolean shielded(EntityLivingBase body) {
        return IHazmatLike.hasCompleteHazmat(body);
    }

    /** Добавить дозу; полный костюм не пропускает ничего. */
    public static void expose(EntityLivingBase body, int add, int cap) {
        if (!UTModule.RADIATION.isEnabled() || Info.POTION_RADIATION == null || !harms(body) || shielded(body)) {
            return;
        }
        PotionEffect now = body.getActivePotionEffect(Info.POTION_RADIATION);
        int left = now == null ? 0 : now.getDuration();
        int next = RadRules.dose(left, add, cap);
        if (next > left) {
            body.addPotionEffect(sickness(next));
        }
    }

    /** Молоко радиацию не лечит, как и у самого IC2. Звать, только если IC2 завёл своё зелье. */
    public static PotionEffect sickness(int ticks) {
        PotionEffect effect = new PotionEffect(Info.POTION_RADIATION, ticks);
        effect.setCurativeItems(new ArrayList<>());
        return effect;
    }

    /** Проглоченное костюм не держит. */
    public static void swallow(EntityLivingBase body, int ticks) {
        if (Info.POTION_RADIATION != null) {
            body.addPotionEffect(sickness(ticks));
        }
    }

    public static boolean by(DamageSource source) {
        return source == Info.DMG_RADIATION || "radiation".equals(source.getDamageType());
    }

    /** Достаёт ли сюда дождь. Стекло и листва тоже крыша: сквозь них не капает. */
    public static boolean open(World world, BlockPos at) {
        return world.provider.hasSkyLight() && at.getY() >= world.getPrecipitationHeight(at).getY();
    }

    public static boolean open(EntityLivingBase body) {
        return open(body.world, new BlockPos(body.posX, body.posY + body.getEyeHeight(), body.posZ));
    }
}
