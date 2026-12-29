package unboundtech.client;

import java.nio.FloatBuffer;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import thaumcraft.api.IGoggles;
import unboundtech.UnboundTech;

/** Свет Разлома: ореолы, лучи, молнии и круги на полу. Рисовать между begin и end. */
@SideOnly(Side.CLIENT)
public final class RiftLight {

    static final ResourceLocation SPOT = texture("light");
    static final ResourceLocation WAVE = texture("wave");
    static final ResourceLocation PUDDLE = texture("puddle");

    private static final FloatBuffer MATRIX = GLAllocation.createDirectFloatBuffer(16);
    private static float lastX;
    private static float lastY;

    private RiftLight() {
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(UnboundTech.MODID, "textures/models/rift/" + name + ".png");
    }

    /** Полная яркость без теней; дальше можно рисовать и светящиеся грани сетки. */
    public static void begin() {
        lastX = OpenGlHelper.lastBrightnessX;
        lastY = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        paint();
    }

    /** Обычное наложение: краска ложится поверх. */
    static void paint() {
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
    }

    /** Сложение с фоном, без записи глубины: так рисуется само сияние. */
    static void shine() {
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        bind(SPOT);
    }

    public static void end() {
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        paint();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
    }

    public static void bind(ResourceLocation texture) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
    }

    static void tint(int rgb, float alpha) {
        GlStateManager.color((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F,
                (rgb & 255) / 255.0F, MathHelper.clamp(alpha, 0.0F, 1.0F));
    }

    /** Пятно лицом к зрителю, размер в единицах текущей матрицы. */
    static void halo(double x, double y, double z, float size, int rgb, float alpha) {
        if (alpha <= 0.01F) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        float unit = MathHelper.sqrt(MATRIX.get(0) * MATRIX.get(0) + MATRIX.get(1) * MATRIX.get(1)
                + MATRIX.get(2) * MATRIX.get(2));
        for (int i = 0; i < 12; i++) {
            MATRIX.put(i, i % 5 == 0 ? unit : 0.0F);
        }
        GL11.glLoadMatrix(MATRIX);
        tint(rgb, alpha);
        float r = size / 2.0F;
        GlStateManager.glBegin(GL11.GL_QUADS);
        corner(0.0F, 0.0F, -r, -r, 0.0F);
        corner(1.0F, 0.0F, r, -r, 0.0F);
        corner(1.0F, 1.0F, r, r, 0.0F);
        corner(0.0F, 1.0F, -r, r, 0.0F);
        GlStateManager.glEnd();
        GlStateManager.popMatrix();
    }

    /** Круг, лежащий на полу. */
    static void disc(double x, double y, double z, float radius, int rgb, float alpha) {
        if (alpha <= 0.01F || radius <= 0.0F) {
            return;
        }
        tint(rgb, alpha);
        GlStateManager.glBegin(GL11.GL_QUADS);
        corner(0.0F, 0.0F, x - radius, y, z - radius);
        corner(0.0F, 1.0F, x - radius, y, z + radius);
        corner(1.0F, 1.0F, x + radius, y, z + radius);
        corner(1.0F, 0.0F, x + radius, y, z - radius);
        GlStateManager.glEnd();
    }

    /** Сектор круга перед тем, кто смотрит по {@code yaw}: рисунок круга или ровный цвет. */
    static void fan(double y, float radius, float yaw, float half, int rgb, float alpha, boolean flat) {
        if (alpha <= 0.01F || radius <= 0.0F) {
            return;
        }
        tint(rgb, alpha);
        GlStateManager.glBegin(GL11.GL_TRIANGLE_FAN);
        corner(0.5F, 0.5F, 0.0, y, 0.0);
        for (int i = 0; i <= 12; i++) {
            Vec3d way = Vec3d.fromPitchYaw(0.0F, yaw - half + half * i / 6.0F);
            corner(0.5F + (flat ? 0.0F : (float) way.x / 2.0F),
                    0.5F + (flat ? 0.0F : (float) way.z / 2.0F), way.x * radius, y, way.z * radius);
        }
        GlStateManager.glEnd();
    }

    /** Клетка пола целиком, цвет ровный. */
    static void cell(double x, double y, double z, int rgb, float alpha) {
        tint(rgb, alpha);
        GlStateManager.glBegin(GL11.GL_QUADS);
        corner(0.5F, 0.5F, x - 0.5, y, z - 0.5);
        corner(0.5F, 0.5F, x - 0.5, y, z + 0.5);
        corner(0.5F, 0.5F, x + 0.5, y, z + 0.5);
        corner(0.5F, 0.5F, x + 0.5, y, z - 0.5);
        GlStateManager.glEnd();
    }

    private static void corner(float u, float v, double x, double y, double z) {
        GL11.glTexCoord2f(u, v);
        GL11.glVertex3d(x, y, z);
    }

    /** Мягкий луч; eye — глаза зрителя в тех же координатах. */
    static void beam(Vec3d from, Vec3d to, Vec3d eye, double width, int rgb, float alpha) {
        if (alpha <= 0.01F) {
            return;
        }
        Vec3d side = to.subtract(from).crossProduct(from.subtract(eye)).normalize().scale(width / 2.0);
        tint(rgb, alpha);
        GlStateManager.glBegin(GL11.GL_QUADS);
        corner(0.5F, 0.0F, from.x - side.x, from.y - side.y, from.z - side.z);
        corner(0.5F, 1.0F, from.x + side.x, from.y + side.y, from.z + side.z);
        corner(0.5F, 1.0F, to.x + side.x, to.y + side.y, to.z + side.z);
        corner(0.5F, 0.0F, to.x - side.x, to.y - side.y, to.z - side.z);
        GlStateManager.glEnd();
    }

    /** Ломаная молния: цветная кайма и белая середина. */
    static void arc(Vec3d from, Vec3d to, Vec3d eye, double kink, double width, int rgb,
                    float alpha, long seed) {
        Random random = new Random(seed);
        Vec3d whole = to.subtract(from);
        int parts = Math.max(4, (int) (whole.length() * 2.2));
        Vec3d last = from;
        for (int i = 1; i <= parts; i++) {
            Vec3d next = from.add(whole.scale((double) i / parts));
            if (i < parts) {
                next = next.add(random.nextGaussian() * kink, random.nextGaussian() * kink,
                        random.nextGaussian() * kink);
            }
            beam(last, next, eye, width * 4.0, rgb, alpha * 0.8F);
            beam(last, next, eye, width, 0xFFFFFF, alpha);
            last = next;
        }
    }

    /** Глаза зрителя, если начало координат стоит в (x, y, z) от точки показа. */
    static Vec3d eye(double x, double y, double z) {
        return ActiveRenderInfo.getCameraPosition().subtract(x, y, z);
    }

    /** Надеты ли очки откровений. */
    static boolean goggles() {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        if (player == null) {
            return false;
        }
        ItemStack head = player.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
        return head.getItem() instanceof IGoggles
                && ((IGoggles) head.getItem()).showIngamePopups(head, player);
    }

    /** Плавно от 0 до 1, пока t идёт от начала до конца. */
    static float ease(float t, float start, float end) {
        float p = MathHelper.clamp((t - start) / (end - start), 0.0F, 1.0F);
        return p * p * (3.0F - 2.0F * p);
    }

    /** Поднялось и опустилось. */
    static float bump(float t, float up, float top, float hold, float down) {
        return ease(t, up, top) * (1.0F - ease(t, hold, down));
    }

    static float lerp(float from, float to, float part) {
        return from + (to - from) * part;
    }
}
