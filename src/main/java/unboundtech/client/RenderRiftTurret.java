package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.client.model.BakedMesh;
import unboundtech.client.model.MeshRig;
import unboundtech.common.entities.EntityRiftTurret;

/** Дефектная Турель: водит головой, перед выстрелом линза краснеет. */
@SideOnly(Side.CLIENT)
public class RenderRiftTurret extends Render<EntityRiftTurret> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final int AMBER = 0xFFA040;
    private static final int RED = 0xFF3828;

    private MeshRig rig;

    public RenderRiftTurret(RenderManager manager) {
        super(manager);
        this.shadowSize = 0.5F;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityRiftTurret turret) {
        return this.rig.mesh.texture;
    }

    @Override
    public void doRender(EntityRiftTurret turret, double x, double y, double z, float yaw,
                         float partial) {
        if (this.rig == null) {
            this.rig = new MeshRig(new BakedMesh("rift/rift_turret", "rift/rift_turret"), "base",
                    "head", "base", "lens", "head", "lens_hot", "head", "lens_off", "head");
        }
        float age = turret.ticksExisted + partial;
        boolean dead = turret.deathTime > 0;
        boolean hot = turret.aiming();
        float fall = dead ? Math.min(1.0F, (turret.deathTime + partial) / 10.0F) : 0.0F;
        this.rig.rest();
        MeshRig.Joint head = this.rig.joint("head");
        float yawHead = turret.prevRotationYawHead + MathHelper.wrapDegrees(turret.rotationYawHead
                - turret.prevRotationYawHead) * partial;
        head.ry = -MathHelper.wrapDegrees(yawHead - turret.base());
        head.rx = -RiftLight.lerp(turret.prevRotationPitch, turret.rotationPitch, partial)
                - 34.0F * fall;
        // Подшипник разбит: голова то и дело вздрагивает.
        head.rz = dead ? 14.0F * fall : MathHelper.sin(age * 0.31F) * MathHelper.sin(age * 0.73F) > 0.7F
                ? 5.0F : 0.0F;
        head.x = hot ? 0.3F * MathHelper.sin(age * 3.0F) : 0.0F;
        this.rig.joint("lens").hidden = hot || dead;
        this.rig.joint("lens_hot").hidden = !hot || dead;
        this.rig.joint("lens_off").hidden = !dead;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180.0F - turret.base(), 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        float hurt = turret.hurtTime > 0 || dead ? 0.6F : 1.0F;
        GlStateManager.color(1.0F, hurt, hurt, 1.0F);
        this.bindEntityTexture(turret);
        this.rig.draw(BakedMesh.SOLID);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        if (!dead) {
            RiftLight.begin();
            RiftLight.bind(this.rig.mesh.glow);
            this.rig.draw(BakedMesh.GLOW);
            RiftLight.shine();
            head.enter();
            RiftLight.halo(0.0, 0.2, -7.4, hot ? 26.0F : 12.0F, hot ? RED : AMBER, hot ? 0.9F : 0.5F);
            RiftLight.end();
        }
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        super.doRender(turret, x, y, z, yaw, partial);
    }
}
