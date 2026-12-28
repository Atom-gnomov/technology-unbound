package unboundtech.client;

import java.util.Random;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

/**
 * Разряд искрового патрона. Молния порта складывает цвета с фоном и днём на
 * небе не видна, поэтому здесь плотная голубая лента с белой серединой.
 */
final class SparkArcParticle extends Particle {

    private static final double KINK = 0.22;

    private final Vec3d to;
    private final long seed;

    SparkArcParticle(World world, Vec3d from, Vec3d to) {
        super(world, from.x, from.y, from.z);
        this.to = to;
        this.seed = this.rand.nextLong();
        this.particleMaxAge = 5;
        this.canCollide = false;
    }

    @Override
    public void onUpdate() {
        if (this.particleAge++ >= this.particleMaxAge) {
            this.setExpired();
        }
    }

    @Override
    public int getFXLayer() {
        return 3;   // рисует себя сама
    }

    @Override
    public void renderParticle(BufferBuilder buffer, Entity viewer, float partialTicks,
                               float rotationX, float rotationZ, float rotationYZ,
                               float rotationXY, float rotationXZ) {
        Vec3d feet = new Vec3d(
                viewer.lastTickPosX + (viewer.posX - viewer.lastTickPosX) * partialTicks,
                viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks,
                viewer.lastTickPosZ + (viewer.posZ - viewer.lastTickPosZ) * partialTicks);
        Vec3d[] path = this.path(feet);
        Vec3d eye = new Vec3d(0.0, viewer.getEyeHeight(), 0.0);
        float fade = 1.0F - Math.min(1.0F, (this.particleAge + partialTicks)
                / (this.particleMaxAge + 1.0F));
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(false);
        ribbon(buffer, path, eye, 0.07, 0.10F, 0.55F, 1.0F, 0.75F * fade);
        ribbon(buffer, path, eye, 0.03, 0.85F, 1.0F, 1.0F, fade);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Ломаная от цели к соседу; каждый тик изгибается заново. */
    private Vec3d[] path(Vec3d feet) {
        Vec3d from = new Vec3d(this.posX, this.posY, this.posZ).subtract(feet);
        Vec3d whole = this.to.subtract(this.posX, this.posY, this.posZ);
        int parts = Math.max(3, (int) Math.ceil(whole.length() * 2.5));
        Random random = new Random(this.seed + this.particleAge * 31L);
        Vec3d[] path = new Vec3d[parts + 1];
        for (int i = 0; i <= parts; i++) {
            path[i] = from.add(whole.scale((double) i / parts));
            if (i > 0 && i < parts) {
                path[i] = path[i].add(random.nextGaussian() * KINK, random.nextGaussian() * KINK,
                        random.nextGaussian() * KINK);
            }
        }
        return path;
    }

    /** Лента, повёрнутая к глазам. Точки пути отсчитаны от ног смотрящего. */
    private static void ribbon(BufferBuilder buffer, Vec3d[] path, Vec3d eye, double half,
                               float red, float green, float blue, float alpha) {
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 1; i < path.length; i++) {
            Vec3d a = path[i - 1];
            Vec3d b = path[i];
            Vec3d side = b.subtract(a).crossProduct(a.subtract(eye)).normalize().scale(half);
            Vec3d[] corners = {a.add(side), a.subtract(side), b.subtract(side), b.add(side)};
            for (Vec3d at : corners) {
                buffer.pos(at.x, at.y, at.z).color(red, green, blue, alpha).endVertex();
            }
        }
        Tessellator.getInstance().draw();
    }
}
