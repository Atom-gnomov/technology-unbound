package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.entities.EntityRadSpit;

/** Плевок: зелёный ком с хвостом капель. */
@SideOnly(Side.CLIENT)
public class RenderRadSpit extends Render<EntityRadSpit> {

    private static final int GREEN = 0x7CE82C;

    public RenderRadSpit(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityRadSpit spit) {
        return null;
    }

    @Override
    public void doRender(EntityRadSpit spit, double x, double y, double z, float yaw, float partial) {
        float beat = 1.0F + 0.12F * (float) Math.sin((spit.ticksExisted + partial) * 1.7F);
        Vec3d way = new Vec3d(spit.motionX, spit.motionY, spit.motionZ);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 0.2, z);
        RiftLight.begin();
        RiftLight.shine();
        for (int i = 1; i <= 4; i++) {
            Vec3d drop = way.scale(-0.45 * i);
            RiftLight.halo(drop.x, drop.y, drop.z, (0.85F - 0.15F * i) * beat, GREEN, 0.8F - 0.16F * i);
        }
        RiftLight.halo(0.0, 0.0, 0.0, 1.3F * beat, GREEN, 0.9F);
        RiftLight.halo(0.0, 0.0, 0.0, 0.5F, 0xF2FFD0, 1.0F);
        RiftLight.end();
        GlStateManager.popMatrix();
    }
}
