package unboundtech.common;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import thaumcraft.common.CommonProxy;
import thaumcraft.common.config.Config;
import thaumcraft.common.lib.capabilities.IPlayerKnowledge;
import unboundtech.UnboundTech;
import unboundtech.common.items.ItemQuantIchorArmor;

/** Полёт и защита от Искажения у Квант-Ихорного комплекта. Всё решает сервер. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class UTQuantArmorHandler {

    /** Кому полёт дал именно наш нагрудник: чужой мы не отбираем. */
    private static final Set<UUID> FLYING = new HashSet<>();
    /** Счётчик Искажения, спрятанный на время проверки ТК. */
    private static final Map<UUID, Integer> HIDDEN_WARP = new HashMap<>();

    private UTQuantArmorHandler() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.world.isRemote) {
            return;
        }
        // Во Внешних Землях ТК летать запрещает, но клиенту об этом не сообщает.
        if (player.dimension != Config.dimensionOuterId
                && ItemQuantIchorArmor.grantsFlight(player.getItemStackFromSlot(EntityEquipmentSlot.CHEST))) {
            if (!player.capabilities.allowFlying) {
                FLYING.add(player.getUniqueID());
                player.capabilities.allowFlying = true;
                player.sendPlayerAbilities();
            }
        } else if (FLYING.remove(player.getUniqueID())
                && !player.capabilities.isCreativeMode && !player.isSpectator()) {
            player.capabilities.allowFlying = false;
            player.capabilities.isFlying = false;
            player.sendPlayerAbilities();
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        FLYING.remove(event.player.getUniqueID());
        HIDDEN_WARP.remove(event.player.getUniqueID());
    }

    /**
     * ТК проверяет Искажение в этом же событии и при нулевом счётчике ничего не
     * делает. Прячем счётчик до проверки и возвращаем сразу после неё: пока
     * комплект надет, накопленное не действует, но и не пропадает.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hideWarp(LivingEvent.LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayer) || event.getEntityLiving().world.isRemote) {
            return;
        }
        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        if (!wearsIchorSet(player)) {
            return;
        }
        IPlayerKnowledge knowledge = CommonProxy.getPlayerKnowledge(player);
        if (knowledge != null && knowledge.getWarpCounter() > 0) {
            HIDDEN_WARP.put(player.getUniqueID(), knowledge.getWarpCounter());
            knowledge.setWarpCounter(0);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void returnWarp(LivingEvent.LivingUpdateEvent event) {
        if (HIDDEN_WARP.isEmpty() || !(event.getEntityLiving() instanceof EntityPlayer)
                || event.getEntityLiving().world.isRemote) {
            return;
        }
        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        Integer hidden = HIDDEN_WARP.remove(player.getUniqueID());
        IPlayerKnowledge knowledge = hidden == null ? null : CommonProxy.getPlayerKnowledge(player);
        if (knowledge != null) {
            knowledge.setWarpCounter(knowledge.getWarpCounter() + hidden);
        }
    }

    private static boolean wearsIchorSet(EntityPlayer player) {
        for (ItemStack piece : player.getArmorInventoryList()) {
            if (!(piece.getItem() instanceof ItemQuantIchorArmor)) {
                return false;
            }
        }
        return true;
    }
}
