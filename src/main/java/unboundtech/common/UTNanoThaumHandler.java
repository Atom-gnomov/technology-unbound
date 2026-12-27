package unboundtech.common;

import java.util.Iterator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import thaumcraft.common.items.armor.Hover;
import unboundtech.UnboundTech;
import unboundtech.common.items.ItemNanoThaumBoots;
import unboundtech.common.items.ItemThaumElectricArmor;

/** Свойства Нано-Таума, которые нельзя выразить методами самого предмета. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class UTNanoThaumHandler {

    /** Ванильная высота шага игрока; порт возвращает 0.5, и плиты перестают браться. */
    private static final float VANILLA_STEP = 0.6F;
    /** Как у родных Ботинок Путешественника ({@code EventHandlerEntity.onLivingJump}). */
    private static final double JUMP_BONUS = 0.275D;

    /** Только клиент: были ли ботинки на игроке в прошлый тик. */
    private static boolean worn;

    private UTNanoThaumHandler() {
    }

    private static boolean wears(EntityPlayer player, EntityEquipmentSlot slot, Class<?> type) {
        return type.isInstance(player.getItemStackFromSlot(slot).getItem());
    }

    @SubscribeEvent
    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntityLiving() instanceof EntityPlayer
                && wears((EntityPlayer) event.getEntityLiving(), EntityEquipmentSlot.FEET, ItemNanoThaumBoots.class)) {
            event.getEntityLiving().motionY += JUMP_BONUS;
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || !player.world.isRemote || !player.isUser()) {
            return;
        }
        boolean boots = wears(player, EntityEquipmentSlot.FEET, ItemNanoThaumBoots.class);
        if (!boots && worn) {
            Hover.resetHover(player);
        }
        if ((boots || worn) && player.stepHeight < VANILLA_STEP) {
            player.stepHeight = VANILLA_STEP;
        }
        worn = boots;
    }

    /**
     * Взрыв не сдвигает носителя нагрудника, Нано-Таума или квантового (§4.2). Атрибут стойкости взрывы не
     * читают, а толчок игроку уходит пакетом сразу после расчёта. Поэтому
     * снимаем игрока со списка и наносим тот же урон сами, по формуле
     * {@code Explosion.doExplosionA}.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getWorld().isRemote) {
            return;
        }
        Explosion explosion = event.getExplosion();
        Vec3d centre = explosion.getPosition();
        for (Iterator<Entity> it = event.getAffectedEntities().iterator(); it.hasNext(); ) {
            Entity entity = it.next();
            if (!(entity instanceof EntityPlayer)
                    || !wears((EntityPlayer) entity, EntityEquipmentSlot.CHEST, ItemThaumElectricArmor.class)) {
                continue;
            }
            it.remove();
            float reach = 2.0F * ReflectionHelper.<Float, Explosion>getPrivateValue(
                    Explosion.class, explosion, "size", "field_77280_f");
            double distance = entity.getDistance(centre.x, centre.y, centre.z) / reach;
            if (distance <= 1.0D) {
                double force = (1.0D - distance)
                        * event.getWorld().getBlockDensity(centre, entity.getEntityBoundingBox());
                entity.attackEntityFrom(DamageSource.causeExplosionDamage(explosion),
                        blastDamage(force, reach));
            }
        }
    }

    private static float blastDamage(double force, float reach) {
        return (int) ((force * force + force) / 2.0D * 7.0D * reach + 1.0D);
    }
}
