package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.entities.EntityVisClot;

/** Сгусток вис: белая середина, голубое сияние и короткий хвост. */
@SideOnly(Side.CLIENT)
public class RenderVisClot extends Render<EntityVisClot> {

    private static final int CYAN = 0x6ADCF0;

    public RenderVisClot(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityVisClot clot) {
        return null;
    }

    @Override
    public void doRender(EntityVisClot clot, double x, double y, double z, float yaw, float partial) {
        float beat = 1.0F + 0.15F * (float) Math.sin((clot.ticksExisted + partial) * 1.3F);
        Vec3d tail = new Vec3d(clot.motionX, clot.motionY, clot.motionZ).scale(-1.3);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 0.15, z);
        RiftLight.begin();
        RiftLight.shine();
        RiftLight.beam(Vec3d.ZERO, tail, new Vec3d(-x, -y - 0.15, -z), 0.3, CYAN, 0.6F);
        RiftLight.halo(0.0, 0.0, 0.0, 1.0F * beat, CYAN, 0.9F);
        RiftLight.halo(0.0, 0.0, 0.0, 0.42F, 0xFFFFFF, 1.0F);
        RiftLight.end();
        GlStateManager.popMatrix();
    }
}
