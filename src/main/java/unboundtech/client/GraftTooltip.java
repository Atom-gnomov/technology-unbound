package unboundtech.client;

import net.minecraft.client.resources.I18n;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import unboundtech.UnboundTech;
import unboundtech.common.graft.Graft;

/** Подпись скрещённой вещи и шлема с очками: у чужого предмета своей строки для этого нет. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = UnboundTech.MODID)
public final class GraftTooltip {

    private GraftTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (unboundtech.common.crafting.GogglesInside.foreign(event.getItemStack())) {
            event.getToolTip().add("§5" + I18n.format("unboundtech.tooltip.goggles_inside"));
        }
        Graft graft = Graft.of(event.getItemStack());
        if (graft == null) {
            return;
        }
        String key = "unboundtech.graft." + graft.id();
        event.getToolTip().add("§5" + I18n.format(key));
        event.getToolTip().add("§7" + I18n.format(key + ".desc"));
        if (Graft.mutated(event.getItemStack())) {
            event.getToolTip().add("§2" + I18n.format("unboundtech.graft.mutated"));
        }
    }
}
