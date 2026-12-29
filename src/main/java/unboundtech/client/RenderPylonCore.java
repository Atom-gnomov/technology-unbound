package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.client.model.BakedMesh;
import unboundtech.common.entities.EntityPylonCore;

/** Катушка пилона: чем меньше заряда, тем медленнее кольцо и слабее свет. */
@SideOnly(Side.CLIENT)
public class RenderPylonCore extends Render<EntityPylonCore> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final int CYAN = 0x4FD0F0;

    private BakedMesh mesh;

    public RenderPylonCore(RenderManager manager) {
        super(manager);
        this.shadowSize = 0.0F;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityPylonCore core) {
        return this.mesh.texture;
    }

    @Override
    public void doRender(EntityPylonCore core, double x, double y, double z, float yaw, float partial) {
        if (this.mesh == null) {
            this.mesh = new BakedMesh("rift/pylon_core", "rift/pylon_core");
        }
        float age = core.ticksExisted + partial;
        boolean live = core.live();
        boolean shunted = core.state() == EntityPylonCore.SHUNTED;
        float power = live ? core.power() : 0.0F;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y + 0.48, z);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        float hurt = core.hurtTime > 0 ? 0.65F : 1.0F;
        GlStateManager.color(1.0F, hurt, hurt, 1.0F);
        this.bindEntityTexture(core);
        this.mesh.bone("coil").draw(BakedMesh.SOLID);
        this.mesh.bone(live ? "core" : "dead_core").draw(BakedMesh.SOLID);
        if (shunted) {
            this.mesh.bone("shunt").draw(BakedMesh.SOLID);
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, live ? 1.2F * MathHelper.sin(age * 0.12F) : -3.4F, 0.0F);
        GlStateManager.rotate(live ? age * 5.0F % 360.0F : 0.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(live ? 0.0F : 6.0F, 1.0F, 0.0F, 0.0F);
        this.mesh.bone("ring").draw(BakedMesh.SOLID);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        RiftLight.begin();
        RiftLight.bind(this.mesh.glow);
        boolean blink = power < 0.4F && MathHelper.sin(age * 0.9F) > 0.2F;
        float light = live ? (0.35F + 0.65F * power) * (blink ? 0.35F : 1.0F) : 0.0F;
        if (live) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, light);
            this.mesh.bone("core").draw(BakedMesh.GLOW);
        } else if (shunted) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            this.mesh.bone("shunt").draw(BakedMesh.GLOW);
        }
        RiftLight.shine();
        RiftLight.halo(0.0, 0.0, 0.0, 40.0F, CYAN, 0.65F * light);
        if (shunted) {   // разряд ходит по зажиму
            long beat = (long) (age * 0.5F) + core.getEntityId();
            RiftLight.halo(0.0, 1.4, -10.0, 10.0F, 0x58F078, 0.7F);
            RiftLight.arc(new Vec3d(-6.5, 3.4, -6.0), new Vec3d(6.5, -3.4, -6.0),
                    new Vec3d(0.0, 0.0, -300.0), 1.4, 0.6, CYAN, 0.9F, beat);
        }
        RiftLight.end();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }
}
