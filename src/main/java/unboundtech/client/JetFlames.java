package unboundtech.client;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import unboundtech.UnboundTech;

/**
 * Прозрачный огонь брони. Нагрудник рисуется раньше поножей и ботинок, и они
 * закрасили бы струи, поэтому огонь откладывается до конца отрисовки носителя.
 */
@SideOnly(Side.CLIENT)
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class JetFlames {

    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);
    private static final List<float[]> PLACES = new ArrayList<>();
    private static final List<Runnable> FLAMES = new ArrayList<>();
    private static ResourceLocation atlas;

    private JetFlames() {
    }

    /** Запоминает место, где сейчас стоит матрица; {@code flame} нарисует огонь позже. */
    public static void defer(ResourceLocation texture, Runnable flame) {
        float[] place = new float[16];
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        MATRIX.get(place);
        PLACES.add(place);
        FLAMES.add(flame);
        atlas = texture;
    }

    @SubscribeEvent
    public static void afterWearer(RenderLivingEvent.Post<?> event) {
        if (FLAMES.isEmpty()) {
            return;
        }
        float lastX = OpenGlHelper.lastBrightnessX;
        float lastY = OpenGlHelper.lastBrightnessY;
        Minecraft.getMinecraft().getTextureManager().bindTexture(atlas);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        GlStateManager.depthMask(false);
        for (int i = 0; i < FLAMES.size(); i++) {
            GlStateManager.pushMatrix();
            MATRIX.clear();
            MATRIX.put(PLACES.get(i));
            MATRIX.flip();
            GL11.glLoadMatrix(MATRIX);
            FLAMES.get(i).run();
            GlStateManager.popMatrix();
        }
        PLACES.clear();
        FLAMES.clear();
        GlStateManager.depthMask(true);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
    }
}
