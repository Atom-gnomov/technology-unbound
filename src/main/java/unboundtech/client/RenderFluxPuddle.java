package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.entities.EntityFluxPuddle;

/** Сгусток в полёте и лужа, в которую он превращается. */
@SideOnly(Side.CLIENT)
public class RenderFluxPuddle extends Render<EntityFluxPuddle> {

    private static final int VIOLET = 0xA858E8;

    public RenderFluxPuddle(RenderManager manager) {
        super(manager);
        this.shadowSize = 0.0F;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityFluxPuddle puddle) {
        return RiftLight.PUDDLE;
    }

    @Override
    public void doRender(EntityFluxPuddle puddle, double x, double y, double z, float yaw, float partial) {
        float age = puddle.ticksExisted + partial;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        RiftLight.begin();
        GlStateManager.disableCull();
        RiftLight.bind(RiftLight.PUDDLE);
        if (age < EntityFluxPuddle.FLIGHT) {
            Vec3d at = puddle.flight(age);
            RiftLight.halo(at.x, at.y, at.z, 1.0F + 0.15F * MathHelper.sin(age), 0xFFFFFF, 1.0F);
            RiftLight.shine();
            RiftLight.halo(at.x, at.y, at.z, 2.4F, VIOLET, 0.8F);
            // Куда прилетит, видно заранее.
            RiftLight.disc(0.0, 0.01, 0.0, EntityFluxPuddle.RADIUS, VIOLET, 0.6F * age / EntityFluxPuddle.FLIGHT);
        } else {
            float size = puddle.spread(age);
            float radius = EntityFluxPuddle.RADIUS * size * (1.0F + 0.03F * MathHelper.sin(age * 0.2F));
            RiftLight.disc(0.0, 0.01, 0.0, radius, 0xFFFFFF, 0.9F);
            RiftLight.shine();
            RiftLight.disc(0.0, 0.03, 0.0, radius * 1.35F, VIOLET, 0.35F * size);
            for (int i = 0; i < 5; i++) {   // пузыри всплывают и лопаются
                float t = (age * 0.03F + i * 0.2F) % 1.0F;
                float turn = i * 2.4F + puddle.getEntityId() + (int) (age * 0.03F + i * 0.2F) * 1.7F;
                RiftLight.halo(MathHelper.cos(turn) * radius * 0.6F, 0.05F + 0.35F * t,
                        MathHelper.sin(turn) * radius * 0.6F, 0.35F * t, 0xDBAAFC, 0.8F * (1.0F - t));
            }
        }
        RiftLight.end();
        GlStateManager.popMatrix();
    }
}
