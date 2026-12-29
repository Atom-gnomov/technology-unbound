package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import unboundtech.UnboundTech;
import unboundtech.common.entities.EntityFluxColossus;
import unboundtech.common.rift.ColossusRules;

/**
 * Вторая полоска под здоровьем Колосса: щит, набранный из чужого заряда.
 * Зарубка показывает, ниже какой доли здоровья его не пробить, пока пилоны
 * целы. В очках откровений то же написано числами.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class ColossusBar {

    private static final int WIDTH = 182;

    private ColossusBar() {
    }

    @SubscribeEvent
    public static void onBossBar(RenderGameOverlayEvent.BossInfo event) {
        EntityFluxColossus colossus = find(event.getBossInfo().getName().getUnformattedText());
        if (colossus == null) {
            return;
        }
        int x = event.getX();
        int y = event.getY() + 6;
        int floor = MathHelper.ceil(WIDTH * ColossusRules.floor(colossus.livePylons()));
        if (floor > 0) {
            Gui.drawRect(x + floor - 1, y - 7, x + floor + 1, y - 6, 0xFFE8C060);
            Gui.drawRect(x + floor - 1, y - 1, x + floor + 1, y + 1, 0xFFE8C060);
        }
        float shield = colossus.shield();
        if (shield > 0.0F) {
            int filled = MathHelper.ceil(WIDTH * Math.min(1.0F, shield / ColossusRules.SHIELD_LIMIT));
            Gui.drawRect(x, y, x + WIDTH, y + 3, 0xFF0A2030);
            Gui.drawRect(x, y, x + filled, y + 3, 0xFF2FBCDC);
            Gui.drawRect(x, y, x + filled, y + 1, 0xFFA6F0FA);
            event.setIncrement(event.getIncrement() + 3);
        }
        if (RiftLight.goggles()) {
            String line = I18n.format("unboundtech.gui.colossus", colossus.livePylons(),
                    String.format("%,d", (long) (shield * ColossusRules.EU_PER_SHIELD)).replace(',', ' ')
                            .replace('\u00a0', ' '));
            Minecraft mc = Minecraft.getMinecraft();
            mc.fontRenderer.drawStringWithShadow(line, x + (WIDTH - mc.fontRenderer.getStringWidth(line)) / 2,
                    y + 4, 0xB8E8F4);
            event.setIncrement(event.getIncrement() + 11);
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        mcIcons();
    }

    /** Полоску здоровья игра рисует сразу после нас, и текстура должна быть её. */
    private static void mcIcons() {
        Minecraft.getMinecraft().getTextureManager().bindTexture(
                new net.minecraft.util.ResourceLocation("textures/gui/bars.png"));
    }

    private static EntityFluxColossus find(String name) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityFluxColossus best = null;
        for (Entity next : mc.world.loadedEntityList) {
            if (next instanceof EntityFluxColossus && !((EntityFluxColossus) next).asleep()
                    && next.getDisplayName().getUnformattedText().equals(name)
                    && (best == null || next.getDistanceSq(mc.player) < best.getDistanceSq(mc.player))) {
                best = (EntityFluxColossus) next;
            }
        }
        return best;
    }
}
