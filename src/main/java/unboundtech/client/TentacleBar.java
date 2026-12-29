package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.BossInfo;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import thaumcraft.common.config.ConfigItems;
import unboundtech.UnboundTech;
import unboundtech.common.entities.EntityRadTentacle;
import unboundtech.common.radiation.TentacleLoot;
import unboundtech.common.radiation.TentacleRules;

/** Очки откровений под полоской Рад-Щупальца пишут его тир и что оно уронит. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class TentacleBar {

    private static final int WIDTH = 182;
    private static final ResourceLocation BARS = new ResourceLocation("textures/gui/bars.png");

    private TentacleBar() {
    }

    @SubscribeEvent
    public static void onBossBar(RenderGameOverlayEvent.BossInfo event) {
        if (!RiftLight.goggles()) {
            return;
        }
        EntityRadTentacle tentacle = find(event.getBossInfo());
        if (tentacle == null) {
            return;
        }
        float share = TentacleRules.share(tentacle.tired());
        int y = event.getY() + 7;
        write(I18n.format("unboundtech.gui.tentacle", tentacle.tier(), Math.round(share * 100.0F)),
                event.getX(), y);
        write(share <= 0.0F ? I18n.format("unboundtech.gui.tentacle.nothing")
                : I18n.format("unboundtech.gui.tentacle.loot", loot(tentacle)), event.getX(), y + 10);
        event.setIncrement(event.getIncrement() + 21);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableBlend();
        Minecraft.getMinecraft().getTextureManager().bindTexture(BARS);   // полоску игра рисует сразу после нас
    }

    private static void write(String line, int x, int y) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.fontRenderer.drawStringWithShadow(line, x + (WIDTH - mc.fontRenderer.getStringWidth(line)) / 2.0F, y,
                0xC8F060);
    }

    private static String loot(EntityRadTentacle tentacle) {
        StringBuilder text = new StringBuilder();
        for (TentacleLoot.Line line : TentacleLoot.of(
                TentacleRules.lootTier(tentacle.tier(), tentacle.tainted()))) {
            String name = line.stack.getItem() == ConfigItems.itemShard
                    ? I18n.format("unboundtech.gui.tentacle.shard") : line.stack.getDisplayName();
            text.append(text.length() == 0 ? "" : ", ").append(name).append(' ')
                    .append(line.min == line.max ? "" + line.min : line.min + "–" + line.max);
        }
        return text.toString();
    }

    private static EntityRadTentacle find(BossInfo bar) {
        for (Entity next : Minecraft.getMinecraft().world.loadedEntityList) {
            if (next instanceof EntityRadTentacle && ((EntityRadTentacle) next).owns(bar)) {
                return (EntityRadTentacle) next;
            }
        }
        return null;
    }
}
