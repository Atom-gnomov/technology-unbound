package unboundtech.client;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.IntBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import unboundtech.UTLog;
import unboundtech.UnboundTech;
import unboundtech.common.radiation.Mutation;

/**
 * Пепельная шкура и светящиеся прожилки поверх любого моба, и чужого тоже.
 * Узор один раз переносится на развёртку самого моба и вырезается по его шкуре:
 * там, где шкура прозрачна (шляпа зомби, например), не будет и пепла.
 */
@SideOnly(Side.CLIENT)
public final class LayerMutation implements LayerRenderer<EntityLivingBase> {

    private static final ResourceLocation ASH =
            new ResourceLocation(UnboundTech.MODID, "textures/entity/mutation_ash.png");
    private static final ResourceLocation VEINS =
            new ResourceLocation(UnboundTech.MODID, "textures/entity/mutation_veins.png");
    /** Больше такой стороны шкур почти не бывает, а память на них жалко. */
    private static final int MAX_SIDE = 1_024;
    private static final Method SKIN = ReflectionHelper.findMethod(Render.class, "getEntityTexture",
            "func_110775_a", Entity.class);
    /** По шкуре моба: пепел и прожилки. Пустая пара значит, что шкуру прочесть не вышло. */
    private static final Map<ResourceLocation, DynamicTexture[]> COATS = new HashMap<>();

    private final RenderLivingBase<?> owner;

    private LayerMutation(RenderLivingBase<?> owner) {
        this.owner = owner;
    }

    static void attach() {
        Minecraft mc = Minecraft.getMinecraft();
        for (Render<?> render : mc.getRenderManager().entityRenderMap.values()) {
            if (render instanceof RenderLivingBase && !(render instanceof RenderPlayer)) {
                add((RenderLivingBase<?>) render);
            }
        }
        ((IReloadableResourceManager) mc.getResourceManager()).registerReloadListener(
                (IResourceManagerReloadListener) manager -> forget());
    }

    private static void forget() {
        for (DynamicTexture[] coat : COATS.values()) {
            for (DynamicTexture part : coat) {
                part.deleteGlTexture();
            }
        }
        COATS.clear();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(RenderLivingBase render) {
        render.addLayer(new LayerMutation(render));
    }

    private DynamicTexture[] coat(EntityLivingBase body, ModelBase model) {
        ResourceLocation skin;
        try {
            skin = (ResourceLocation) SKIN.invoke(this.owner, body);
        } catch (ReflectiveOperationException e) {
            return new DynamicTexture[0];
        }
        if (skin == null) {
            return new DynamicTexture[0];
        }
        DynamicTexture[] coat = COATS.get(skin);
        if (coat == null) {
            this.owner.bindTexture(skin);
            coat = sew(model);
            COATS.put(skin, coat);
        }
        return coat;
    }

    /** Читает шкуру, которая сейчас привязана, и кроит по ней обе накладки. */
    private static DynamicTexture[] sew(ModelBase model) {
        int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        if (width <= 0 || height <= 0 || width > MAX_SIDE || height > MAX_SIDE
                || model.textureWidth <= 0 || model.textureHeight <= 0) {
            return new DynamicTexture[0];
        }
        IntBuffer pixels = GLAllocation.createDirectIntBuffer(width * height);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        try {
            return new DynamicTexture[]{
                    cut(pattern(ASH), pixels, width, height, model),
                    cut(pattern(VEINS), pixels, width, height, model)};
        } catch (IOException e) {
            UTLog.warn("Mutation pattern is missing: {}", e.toString());
            return new DynamicTexture[0];
        }
    }

    private static BufferedImage pattern(ResourceLocation name) throws IOException {
        try (InputStream in = Minecraft.getMinecraft().getResourceManager().getResource(name).getInputStream()) {
            return TextureUtil.readBufferedImage(in);
        }
    }

    /** Клетка узора равна клетке развёртки модели, какой бы подробной ни была сама шкура. */
    private static DynamicTexture cut(BufferedImage pattern, IntBuffer skin, int width, int height,
                                      ModelBase model) {
        DynamicTexture coat = new DynamicTexture(width, height);
        int[] data = coat.getTextureData();
        for (int y = 0; y < height; y++) {
            int v = y * model.textureHeight / height % pattern.getHeight();
            for (int x = 0; x < width; x++) {
                int at = y * width + x;
                if (skin.get(at) >>> 24 > 25) {
                    data[at] = pattern.getRGB(x * model.textureWidth / width % pattern.getWidth(), v);
                }
            }
        }
        coat.updateDynamicTexture();
        return coat;
    }

    @Override
    public void doRenderLayer(EntityLivingBase body, float swing, float swingAmount, float partialTicks,
                              float age, float yaw, float pitch, float scale) {
        if (body.isInvisible() || !Mutation.is(body)) {
            return;
        }
        ModelBase model = this.owner.getMainModel();
        DynamicTexture[] coat = coat(body, model);
        if (coat.length == 0) {
            return;
        }
        GlStateManager.enableBlend();
        GlStateManager.depthMask(false);
        GlStateManager.enablePolygonOffset();   // чуть ближе шкуры, иначе по ней идёт рябь
        GlStateManager.doPolygonOffset(-1.0F, -2.0F);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.01F);

        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.bindTexture(coat[0].getGlTextureId());
        model.render(body, swing, swingAmount, age, yaw, pitch, scale);

        float pulse = 0.75F + 0.25F * MathHelper.sin(age * 0.12F + body.getEntityId());
        GlStateManager.disableLighting();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.color(pulse, pulse, pulse, 1.0F);
        GlStateManager.doPolygonOffset(-2.0F, -4.0F);
        GlStateManager.bindTexture(coat[1].getGlTextureId());
        model.render(body, swing, swingAmount, age, yaw, pitch, scale);

        int light = body.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536, light / 65536);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableLighting();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.doPolygonOffset(0.0F, 0.0F);
        GlStateManager.disablePolygonOffset();
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
