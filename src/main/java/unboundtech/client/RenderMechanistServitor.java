package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.client.model.BakedMesh;
import unboundtech.client.model.MeshRig;
import unboundtech.common.entities.EntityMechanistServitor;

/** Сервитор: шесть ног ходят тройками, линза краснеет, когда он бьёт. */
@SideOnly(Side.CLIENT)
public class RenderMechanistServitor extends Render<EntityMechanistServitor> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final int CYAN = 0x4FD0F0;
    private static final int RED = 0xFF4030;

    private MeshRig rig;
    private BakedMesh.Bone femur;
    private BakedMesh.Bone tibia;

    public RenderMechanistServitor(RenderManager manager) {
        super(manager);
        this.shadowSize = 0.6F;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityMechanistServitor servitor) {
        return this.rig.mesh.texture;
    }

    @Override
    public void doRender(EntityMechanistServitor servitor, double x, double y, double z, float yaw,
                         float partial) {
        if (this.rig == null) {
            this.rig = new MeshRig(new BakedMesh("rift/mechanist_servitor", "rift/mechanist_servitor"),
                    "body", "lens", "body", "lens_red", "body", "welder", "body");
            this.femur = this.rig.mesh.bone("femur");
            this.tibia = this.rig.mesh.bone("tibia");
        }
        float age = servitor.ticksExisted + partial;
        float dead = servitor.deathTime > 0 ? Math.min(1.0F, (servitor.deathTime + partial) / 12.0F) : 0.0F;
        float amount = Math.min(1.0F, 1.5F * RiftLight.lerp(servitor.prevLimbSwingAmount,
                servitor.limbSwingAmount, partial));
        float walk = (servitor.limbSwing - servitor.limbSwingAmount * (1.0F - partial)) * 1.6F;
        float bite = MathHelper.sin(servitor.getSwingProgress(partial) * (float) Math.PI);
        boolean angry = bite > 0.0F || servitor.hurtTime > 0;
        boolean welding = servitor.welding();

        this.rig.rest();
        MeshRig.Joint body = this.rig.joint("body");
        body.y = 0.35F * MathHelper.sin(age * 0.15F) + 0.7F * amount * Math.abs(MathHelper.sin(walk));
        body.rx = -9.0F * bite + (welding ? 12.0F : 0.0F);
        body.z = -4.0F * bite;
        this.rig.joint("lens").hidden = angry;
        this.rig.joint("lens_red").hidden = !angry;
        this.rig.joint("welder").hidden = !welding && !angry;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        float turn = servitor.prevRenderYawOffset + MathHelper.wrapDegrees(servitor.renderYawOffset
                - servitor.prevRenderYawOffset) * partial;
        GlStateManager.rotate(180.0F - turn, 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        if (dead > 0.0F) {   // опрокидывается на спину и поджимает ноги
            GlStateManager.translate(0.0F, 12.0F * dead, 0.0F);
            GlStateManager.rotate(180.0F * dead, 0.0F, 0.0F, 1.0F);
        }
        float hurt = servitor.hurtTime > 0 || dead > 0.0F ? 0.6F : 1.0F;
        GlStateManager.color(1.0F, hurt, hurt, 1.0F);
        this.bindEntityTexture(servitor);
        this.rig.draw(BakedMesh.SOLID);
        for (int leg = 0; leg < 6; leg++) {
            this.leg(leg, walk, amount, dead, body.y);
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        float light = dead > 0.0F ? 1.0F - dead : servitor.broken()
                && MathHelper.sin(age * 1.1F) * MathHelper.sin(age * 0.43F) > 0.1F ? 0.2F : 1.0F;
        RiftLight.begin();
        RiftLight.bind(this.rig.mesh.glow);
        GlStateManager.color(1.0F, 1.0F, 1.0F, light);
        this.rig.draw(BakedMesh.GLOW);
        RiftLight.shine();
        GlStateManager.pushMatrix();
        body.enter();
        RiftLight.halo(0.0, 1.4, -10.0, 13.0F, angry ? RED : CYAN, 0.7F * light);
        if (welding || angry) {
            RiftLight.halo(0.0, -2.4, -12.5, 7.0F + 5.0F * (servitor.ticksExisted * 7 % 5) / 5.0F,
                    0xD8FBFF, 0.9F);
        }
        GlStateManager.popMatrix();
        RiftLight.end();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();

        Entity patient = servitor.patient();
        if (patient != null && RiftLight.goggles()) {   // очки показывают, что он чинит
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, z);
            RiftLight.begin();
            RiftLight.shine();
            RiftLight.beam(new Vec3d(0.0, 0.6, 0.0), new Vec3d(patient.posX - servitor.posX,
                    patient.posY + 0.5 - servitor.posY, patient.posZ - servitor.posZ),
                    RiftLight.eye(x, y, z), 0.12, 0x58F078, 0.7F);
            RiftLight.end();
            GlStateManager.popMatrix();
        }
        super.doRender(servitor, x, y, z, yaw, partial);
    }

    private void leg(int leg, float walk, float amount, float dead, float bob) {
        int side = leg < 3 ? 1 : -1;
        int row = leg % 3;
        float phase = walk + (leg % 2 == 0 ? 0.0F : (float) Math.PI);
        float lift = Math.max(0.0F, MathHelper.cos(phase)) * amount;
        float reach = 32.0F * (1 - row) + 20.0F * MathHelper.sin(phase) * amount;
        GlStateManager.pushMatrix();
        GlStateManager.translate(side * 5.5F, 8.0F + bob, (row - 1) * 4.6F);
        GlStateManager.rotate(side > 0 ? reach : 180.0F - reach, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(22.0F * lift + 30.0F * dead, 0.0F, 0.0F, 1.0F);
        this.femur.draw(BakedMesh.SOLID);
        GlStateManager.translate(7.6F, 4.4F, 0.0F);
        GlStateManager.rotate(-14.0F * lift - 70.0F * dead, 0.0F, 0.0F, 1.0F);
        this.tibia.draw(BakedMesh.SOLID);
        GlStateManager.popMatrix();
    }
}
