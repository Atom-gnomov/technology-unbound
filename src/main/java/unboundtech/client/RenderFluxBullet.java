package unboundtech.client;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import unboundtech.common.entities.EntityFluxBullet;

/** Пуля в полёте: короткий светящийся след цвета патрона. */
@SideOnly(Side.CLIENT)
public class RenderFluxBullet extends Render<EntityFluxBullet> {

    private static final double LENGTH = 2.2;
    private static final double WIDTH = 0.05;

    public RenderFluxBullet(RenderManager manager) {
        super(manager);
    }

    @Override
    public void doRender(EntityFluxBullet bullet, double x, double y, double z, float yaw,
                         float partialTicks) {
        Vec3d way = new Vec3d(bullet.motionX, bullet.motionY, bullet.motionZ);
        double speed = way.length();
        double tail = Math.min(LENGTH, (bullet.ticksExisted - 1 + partialTicks) * speed);
        if (speed < 1.0E-3 || tail <= 0.05) {
            return;   // ещё в стволе
        }
        way = way.scale(1.0 / speed);
        Vec3d shift = bullet.muzzleShift(partialTicks);
        // Две полосы крест-накрест видны с любой стороны, хотя толщины у них нет.
        Vec3d side = way.crossProduct(new Vec3d(0.0, 1.0, 0.0));
        side = side.length() < 1.0E-3 ? new Vec3d(1.0, 0.0, 0.0) : side.normalize();
        Vec3d up = side.crossProduct(way);
        float[] tint = AmmoTint.of(bullet.type());

        GlStateManager.pushMatrix();
        GlStateManager.translate(x + shift.x, y + shift.y, z + shift.z);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(false);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        float lastX = OpenGlHelper.lastBrightnessX;
        float lastY = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (Vec3d across : new Vec3d[]{side, up}) {
            streak(buffer, way, across, tail, WIDTH, tint, 0.0F, 0.75F);
            streak(buffer, way, across, tail * 0.55, WIDTH * 0.45, tint, 0.7F, 1.0F);
        }
        Tessellator.getInstance().draw();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    private static void streak(BufferBuilder buffer, Vec3d way, Vec3d across, double length,
                               double width, float[] tint, float white, float alpha) {
        Vec3d edge = across.scale(width);
        Vec3d end = way.scale(-length);
        float r = tint[0] + (1.0F - tint[0]) * white;
        float g = tint[1] + (1.0F - tint[1]) * white;
        float b = tint[2] + (1.0F - tint[2]) * white;
        buffer.pos(edge.x, edge.y, edge.z).color(r, g, b, alpha).endVertex();
        buffer.pos(-edge.x, -edge.y, -edge.z).color(r, g, b, alpha).endVertex();
        buffer.pos(end.x - edge.x * 0.3, end.y - edge.y * 0.3, end.z - edge.z * 0.3)
                .color(r, g, b, 0.0F).endVertex();
        buffer.pos(end.x + edge.x * 0.3, end.y + edge.y * 0.3, end.z + edge.z * 0.3)
                .color(r, g, b, 0.0F).endVertex();
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityFluxBullet bullet) {
        return null;
    }
}
