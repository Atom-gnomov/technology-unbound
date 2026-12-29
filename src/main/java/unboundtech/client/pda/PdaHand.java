package unboundtech.client.pda;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.UnboundTech;
import unboundtech.client.RiftLight;
import unboundtech.client.model.BakedMesh;
import unboundtech.common.items.ItemMechanistPda;

/**
 * КПК в руках. Держат его как карту: двумя руками перед собой, а если вторая
 * рука занята — одной сбоку. Повороты рук взяты из ItemRenderer.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class PdaHand extends TileEntityItemStackRenderer {

    /**
     * Точек на стороне карты и высота строки над ней; вместе это экран прибора. Строка
     * сверху, потому что низ прибора виден, только когда смотришь под ноги.
     */
    public static final int MAP = 128;
    private static final int LINE = 20;
    /** Точек карты в одном вокселе корпуса. */
    private static final float VOXEL = 4.0F;

    private static final PdaArt ART = new PdaArt(MAP, signal -> true);
    private static BakedMesh mesh;

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void onHand(RenderSpecificHandEvent event) {
        if (!(event.getItemStack().getItem() instanceof ItemMechanistPda)) {
            return;
        }
        event.setCanceled(true);
        AbstractClientPlayer player = Minecraft.getMinecraft().player;
        float swing = event.getSwingProgress();
        float equip = event.getEquipProgress();
        GlStateManager.pushMatrix();
        if (event.getHand() == EnumHand.MAIN_HAND && player.getHeldItemOffhand().isEmpty()) {
            both(player, event.getInterpolatedPitch(), equip, swing, event.getItemStack(),
                    event.getPartialTicks());
        } else {
            boolean main = event.getHand() == EnumHand.MAIN_HAND;
            aside(player, main ? player.getPrimaryHand() : player.getPrimaryHand().opposite(), equip,
                    swing, event.getItemStack(), event.getPartialTicks());
        }
        GlStateManager.popMatrix();
    }

    private static void both(AbstractClientPlayer player, float pitch, float equip, float swing,
                             ItemStack stack, float partial) {
        float root = MathHelper.sqrt(swing);
        GlStateManager.translate(0.0F, 0.1F * MathHelper.sin(swing * (float) Math.PI),
                -0.4F * MathHelper.sin(root * (float) Math.PI));
        float tilt = MathHelper.clamp(1.1F - pitch / 45.0F, 0.0F, 1.0F);
        tilt = -MathHelper.cos(tilt * (float) Math.PI) * 0.5F + 0.5F;
        GlStateManager.translate(0.0F, 0.04F + equip * -1.2F + tilt * -0.5F, -0.72F);
        GlStateManager.rotate(tilt * -85.0F, 1.0F, 0.0F, 0.0F);
        if (!player.isInvisible()) {
            GlStateManager.disableCull();
            for (EnumHandSide side : EnumHandSide.values()) {
                float way = side == EnumHandSide.RIGHT ? 1.0F : -1.0F;
                GlStateManager.pushMatrix();
                GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.rotate(92.0F, 0.0F, 1.0F, 0.0F);
                GlStateManager.rotate(45.0F, 1.0F, 0.0F, 0.0F);
                GlStateManager.rotate(way * -41.0F, 0.0F, 0.0F, 1.0F);
                GlStateManager.translate(way * 0.3F, -1.1F, 0.45F);
                arm(player, side);
                GlStateManager.popMatrix();
            }
            GlStateManager.enableCull();
        }
        GlStateManager.rotate(MathHelper.sin(root * (float) Math.PI) * 20.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(2.0F, 2.0F, 2.0F);
        device(player, stack, 0.002F, partial);
    }

    private static void aside(AbstractClientPlayer player, EnumHandSide hand, float equip, float swing,
                              ItemStack stack, float partial) {
        float way = hand == EnumHandSide.RIGHT ? 1.0F : -1.0F;
        float root = MathHelper.sqrt(swing);
        float wave = MathHelper.sin(root * (float) Math.PI);
        float twice = MathHelper.sin(root * (float) Math.PI * 2.0F);
        float late = MathHelper.sin(swing * (float) Math.PI);
        GlStateManager.translate(way * 0.125F, -0.125F, 0.0F);
        if (!player.isInvisible()) {
            GlStateManager.pushMatrix();
            GlStateManager.rotate(way * 10.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.translate(way * (-0.3F * wave + 0.64F), 0.4F * twice - 0.6F - equip * 0.6F,
                    -0.4F * late - 0.72F);
            GlStateManager.rotate(way * 45.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(way * wave * 70.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(way * MathHelper.sin(swing * swing * (float) Math.PI) * -20.0F,
                    0.0F, 0.0F, 1.0F);
            GlStateManager.translate(way * -1.0F, 3.6F, 3.5F);
            GlStateManager.rotate(way * 120.0F, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(200.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(way * -135.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(way * 5.6F, 0.0F, 0.0F);
            GlStateManager.disableCull();
            arm(player, hand);
            GlStateManager.enableCull();
            GlStateManager.popMatrix();
        }
        GlStateManager.translate(way * 0.51F, -0.08F - equip * 1.2F, -0.75F);
        GlStateManager.translate(way * -0.5F * wave, 0.4F * twice - 0.3F * wave, -0.3F * late);
        GlStateManager.rotate(wave * -45.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.rotate(way * wave * -30.0F, 0.0F, 1.0F, 0.0F);
        device(player, stack, 0.0022F, partial);
    }

    private static void arm(AbstractClientPlayer player, EnumHandSide side) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager().bindTexture(player.getLocationSkin());
        RenderPlayer body = (RenderPlayer) mc.getRenderManager()
                .<AbstractClientPlayer>getEntityRenderObject(player);
        if (side == EnumHandSide.RIGHT) {
            body.renderRightArm(player);
        } else {
            body.renderLeftArm(player);
        }
    }

    /** Прибор на месте карты: середина экрана в нуле, смотрит на игрока; {@code point} — размер точки. */
    private static void device(EntityPlayer player, ItemStack stack, float point, float partial) {
        boolean on = ItemMechanistPda.on(stack);
        GlStateManager.pushMatrix();
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.scale(point * VOXEL, point * VOXEL, point * VOXEL);
        body(on, false);
        GlStateManager.popMatrix();
        GlStateManager.pushMatrix();
        GlStateManager.rotate(180.0F, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(point, point, point);
        GlStateManager.translate(-MAP / 2.0F, -(MAP + LINE) / 2.0F, 0.6F);
        float skyX = OpenGlHelper.lastBrightnessX;
        float skyY = OpenGlHelper.lastBrightnessY;
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);   // всё лежит в одной плоскости, порядок задаёт рисование
        if (on) {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
            screen(player, stack, partial);
        }
        GlStateManager.depthMask(true);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, skyX, skyY);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    /** @param picture нарисовать на экране условную карту: настоящую видит только хозяин */
    private static void body(boolean on, boolean picture) {
        if (mesh == null) {
            mesh = new BakedMesh("rift/mechanist_pda", "rift/mechanist_pda");
        }
        GlStateManager.enableRescaleNormal();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(mesh.texture);
        parts(BakedMesh.SOLID, on);
        if (picture) {
            mesh.bone("picture").draw(BakedMesh.SOLID);
        }
        if (on) {
            RiftLight.begin();
            RiftLight.bind(mesh.glow);
            parts(BakedMesh.GLOW, true);
            if (picture) {
                mesh.bone("picture").draw(BakedMesh.GLOW);
            }
            RiftLight.end();
        }
    }

    private static void parts(int pass, boolean on) {
        mesh.bone("body").draw(pass);
        mesh.bone(on ? "spark" : "spark_off").draw(pass);
        mesh.bone(on ? "lamp" : "lamp_off").draw(pass);
    }

    private static void screen(EntityPlayer player, ItemStack stack, float partial) {
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        if (player.dimension != 0) {
            String text = I18n.format("unboundtech.pda.no_signal");
            font.drawString(text, (MAP - font.getStringWidth(text)) / 2, (MAP + LINE) / 2 - 4, 0xE45A40);
            return;
        }
        ItemMechanistPda.Goal goal = ItemMechanistPda.goal(stack);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, LINE, 0.0F);
        ART.draw(player, ItemMechanistPda.zoom(stack), goal, partial, null);
        GlStateManager.popMatrix();
        if (goal == null) {
            fit(font, I18n.format("unboundtech.pda.found", PdaData.signals().size()), 4, 2, MAP - 8, 0xE8E2D0);
            fit(font, PdaData.waiting() > 0 ? I18n.format("unboundtech.pda.scanning", PdaData.waiting())
                    : I18n.format("unboundtech.pda.pick"), 4, 11, MAP - 8, 0x9FB8A6);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(10.0F, LINE / 2.0F, 0.0F);
        PdaArt.needle(player, goal.entrance, partial);
        GlStateManager.popMatrix();
        fit(font, I18n.format(goal.kind.titleKey(goal.small)), 20, 2, MAP - 22, 0xFFC268);
        fit(font, distance(player, goal), 20, 11, MAP - 22, 0xE8E2D0);
    }

    /** Расстояние до входа, а у самых ворот — «Вы на месте». */
    public static String distance(EntityPlayer player, ItemMechanistPda.Goal goal) {
        int away = (int) PdaData.away(goal.entrance, player.posX, player.posZ);
        return away < 12 ? I18n.format("unboundtech.pda.arrived")
                : I18n.format("unboundtech.pda.blocks", away);
    }

    /** Строка, ужатая до ширины, если не влезает. */
    public static void fit(FontRenderer font, String text, int x, int y, int width, int colour) {
        float size = Math.min(1.0F, width / (float) Math.max(1, font.getStringWidth(text)));
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 4.0F * (1.0F - size), 0.0F);
        GlStateManager.scale(size, size, 1.0F);
        font.drawString(text, 0, 0, colour);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(PdaArt.SHEET);
    }

    /** Вид со стороны: тот же корпус, на экране условная карта. */
    @Override
    public void renderByItem(ItemStack stack, float partial) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.5F, 0.5F, 0.5F);
        GlStateManager.scale(1.0F / 64.0F, 1.0F / 64.0F, 1.0F / 64.0F);
        boolean on = ItemMechanistPda.on(stack);
        body(on, on);
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }
}
