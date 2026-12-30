package unboundtech.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import unboundtech.UnboundTech;
import unboundtech.common.EnergySight;

/** Строки про ток у прицела, пока на голове очки откровений (machine_feedback §6.2). */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class EnergyGlass {

    private static final int ASK_EVERY = 10;
    private static final String[] TIERS = {"ULV", "LV", "MV", "HV", "EV", "IV"};

    private static BlockPos aim;
    private static int wait;
    private static EnergySight.Reading reading;

    private EnergyGlass() {
    }

    /** Из сетевого потока; картинку соберёт следующий кадр. */
    public static void accept(EnergySight.Reading fresh) {
        Minecraft.getMinecraft().addScheduledTask(() -> reading = fresh);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        BlockPos now = target();
        if (now == null) {
            aim = null;
            reading = null;
        } else if (!now.equals(aim) || --wait <= 0) {
            aim = now;
            wait = ASK_EVERY;
            EnergySight.ask(now);
        }
    }

    /** Блок с тайлом под прицелом. Остальные спрашивать незачем: тока в них нет. */
    private static BlockPos target() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null || mc.currentScreen != null || !RiftLight.goggles()) {
            return null;
        }
        Vec3d eyes = mc.player.getPositionEyes(1.0F);
        RayTraceResult hit = mc.world.rayTraceBlocks(eyes,
                eyes.add(mc.player.getLook(1.0F).scale(EnergySight.REACH)));
        return hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK
                && mc.world.getTileEntity(hit.getBlockPos()) != null ? hit.getBlockPos() : null;
    }

    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Post event) {
        EnergySight.Reading shown = reading;
        if (event.getType() != RenderGameOverlayEvent.ElementType.HOTBAR || shown == null
                || !shown.pos.equals(aim) || !shown.wired && shown.capacity <= 0) {
            return;
        }
        List<String> lines = new ArrayList<>();
        if (shown.takes >= 0) {
            lines.add(I18n.format("unboundtech.eu.takes", tier(shown.takes)));
        }
        if (shown.gives >= 0) {
            lines.add(I18n.format("unboundtech.eu.gives", tier(shown.gives)));
        }
        if (shown.capacity > 0) {
            lines.add(I18n.format("unboundtech.eu.stored", shown.stored, shown.capacity));
        } else if (shown.takes >= 0 || shown.gives >= 0) {   // у кабеля запаса нет вовсе
            lines.add(I18n.format("unboundtech.eu.unknown"));
        }
        if (shown.wired) {
            lines.add(I18n.format("unboundtech.eu.flow", amount(shown.in), amount(shown.out)));
        }
        if (shown.spirits > 0) {
            lines.add(I18n.format("unboundtech.eu.spirits", shown.spirits * 10));
        }
        int x = event.getResolution().getScaledWidth() / 2 + 12;
        int y = event.getResolution().getScaledHeight() / 2 + 8;
        for (String line : lines) {
            Minecraft.getMinecraft().fontRenderer.drawStringWithShadow(line, x, y, 0xE8D9A0);
            y += 10;
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static String tier(int tier) {
        return tier >= TIERS.length ? I18n.format("unboundtech.eu.any")
                : I18n.format("unboundtech.eu.tier", TIERS[tier], 8 << 2 * tier);
    }

    private static String amount(float value) {
        return value >= 100.0F || value == (int) value
                ? Integer.toString(Math.round(value)) : String.format("%.1f", value);
    }
}
