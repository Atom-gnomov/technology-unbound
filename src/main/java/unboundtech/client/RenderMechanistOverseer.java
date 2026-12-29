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
import unboundtech.client.model.MeshRig;
import unboundtech.common.entities.EntityMechanistOverseer;

/** Надзиратель: спит, сложившись на полу; перед рывком припадает и краснеет линзой. */
@SideOnly(Side.CLIENT)
public class RenderMechanistOverseer extends Render<EntityMechanistOverseer> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final int AMBER = 0xFFA040;
    private static final int RED = 0xFF3828;
    private static final int VIOLET = 0xB060F0;
    private static final int CYAN = 0x9FF0FF;
    /** Насколько корпус ниже обычного, когда он спит или лежит оглушённый. */
    private static final float SLUMP = 7.4F;
    private static final double LANE = 11.0;

    private MeshRig rig;
    private BakedMesh.Bone femur;
    private BakedMesh.Bone tibia;

    public RenderMechanistOverseer(RenderManager manager) {
        super(manager);
        this.shadowSize = 1.3F;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityMechanistOverseer overseer) {
        return this.rig.mesh.texture;
    }

    @Override
    public void doRender(EntityMechanistOverseer overseer, double x, double y, double z, float yaw,
                         float partial) {
        if (this.rig == null) {
            this.rig = new MeshRig(new BakedMesh("rift/mechanist_overseer", "rift/mechanist_overseer"),
                    "body", "lens", "body", "lens_red", "body", "lens_off", "body", "press", "body");
            this.femur = this.rig.mesh.bone("femur");
            this.tibia = this.rig.mesh.bone("tibia");
        }
        byte action = overseer.action();
        float t = overseer.actionTicks + partial;
        float age = overseer.ticksExisted + partial;
        float dead = overseer.deathTime > 0
                ? Math.min(1.0F, (overseer.deathTime + partial) / 16.0F) : 0.0F;
        float amount = Math.min(1.0F, 1.6F * RiftLight.lerp(overseer.prevLimbSwingAmount,
                overseer.limbSwingAmount, partial));
        float walk = (overseer.limbSwing - overseer.limbSwingAmount * (1.0F - partial)) * 0.9F;
        float bite = MathHelper.sin(overseer.getSwingProgress(partial) * (float) Math.PI);

        float slump = 0.0F;
        float lean = 0.0F;
        float push = 7.0F * bite;
        float shake = 0.0F;
        boolean off = false;
        boolean red = bite > 0.0F;
        switch (action) {
            case EntityMechanistOverseer.ASLEEP:
                slump = 1.0F;
                off = true;
                break;
            case EntityMechanistOverseer.CROUCH: {
                float w = RiftLight.ease(t, 0.0F, 12.0F);
                slump = 0.6F * w;
                lean = 8.0F * w;
                push = -5.0F * w;
                shake = t > EntityMechanistOverseer.AIMED ? 0.5F : 0.0F;
                red = true;
                break;
            }
            case EntityMechanistOverseer.CHARGE:
                lean = 9.0F;
                push = 8.0F * RiftLight.ease(t, 0.0F, 4.0F);
                amount = 1.0F;
                walk = t * 1.5F;
                red = true;
                break;
            case EntityMechanistOverseer.STUNNED: {
                float w = RiftLight.bump(t, 0.0F, 5.0F, 50.0F, EntityMechanistOverseer.STUN_TICKS);
                slump = 0.95F * w;
                lean = 7.0F * w;
                off = MathHelper.sin(age * 1.3F) * MathHelper.sin(age * 0.47F) < 0.25F;
                break;
            }
            case EntityMechanistOverseer.PULSE: {
                float w = RiftLight.bump(t, 0.0F, 20.0F, EntityMechanistOverseer.PULSE_TICKS,
                        EntityMechanistOverseer.PULSE_TICKS + 4.0F);
                slump = -0.35F * w;
                shake = 0.7F * w;
                break;
            }
            default:
                slump = 0.25F * (1.0F - RiftLight.ease(t, 0.0F, 8.0F));
        }

        this.rig.rest();
        MeshRig.Joint body = this.rig.joint("body");
        body.y = -SLUMP * slump + (off ? 0.0F : 0.4F * MathHelper.sin(age * 0.11F))
                + 1.1F * amount * Math.abs(MathHelper.sin(walk));
        body.x = shake * MathHelper.sin(age * 2.9F);
        body.rx = -lean - 6.0F * bite;
        this.rig.joint("press").z = -push;
        this.rig.joint("lens").hidden = red || off;
        this.rig.joint("lens_red").hidden = !red || off;
        this.rig.joint("lens_off").hidden = !off;

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        float turn = overseer.prevRenderYawOffset + MathHelper.wrapDegrees(overseer.renderYawOffset
                - overseer.prevRenderYawOffset) * partial;
        GlStateManager.rotate(180.0F - turn, 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        if (dead > 0.0F) {   // заваливается набок, ноги складываются
            GlStateManager.translate(0.0F, 6.0F * dead, 0.0F);
            GlStateManager.rotate(74.0F * dead, 0.0F, 0.0F, 1.0F);
        }
        float hurt = overseer.hurtTime > 0 || dead > 0.0F ? 0.6F : 1.0F;
        GlStateManager.color(1.0F, hurt, hurt, 1.0F);
        this.bindEntityTexture(overseer);
        this.rig.draw(BakedMesh.SOLID);
        for (int leg = 0; leg < 6; leg++) {
            this.leg(leg, walk, amount, Math.max(slump, dead), body.y, body.x);
        }
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        float light = 1.0F - dead;
        RiftLight.begin();
        RiftLight.bind(this.rig.mesh.glow);
        GlStateManager.color(1.0F, 1.0F, 1.0F, light);
        this.rig.draw(BakedMesh.GLOW);
        RiftLight.shine();
        GlStateManager.pushMatrix();
        body.enter();
        if (!off) {
            RiftLight.halo(0.0, 2.8, -19.0, red ? 34.0F : 24.0F, red ? RED : AMBER,
                    0.7F * light * (0.88F + 0.12F * MathHelper.sin(age * 0.2F)));
        }
        if (action == EntityMechanistOverseer.PULSE) {
            float w = RiftLight.ease(t, 0.0F, 22.0F);
            RiftLight.halo(0.0, 14.0, 1.0, 20.0F + 46.0F * w, VIOLET, 0.8F * w);
            for (int i = 0; i < 3; i++) {
                double a = age * 0.3 + i * 2.1;
                RiftLight.halo(9.0 * Math.cos(a), 16.0 + i * 2.0, 9.0 * Math.sin(a),
                        9.0F, CYAN, w);
            }
        }
        GlStateManager.popMatrix();
        RiftLight.end();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();

        if (dead == 0.0F) {
            this.warnings(overseer, x, y, z, action, t);
        }
        super.doRender(overseer, x, y, z, yaw, partial);
    }

    /** Полоса на полу перед рывком и кольцо разряда. */
    private void warnings(EntityMechanistOverseer overseer, double x, double y, double z,
                          byte action, float t) {
        if (action != EntityMechanistOverseer.CROUCH && action != EntityMechanistOverseer.PULSE
                && !(action == EntityMechanistOverseer.HUNT && t < 10.0F && overseer.raging())) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        RiftLight.begin();
        RiftLight.shine();
        if (action == EntityMechanistOverseer.CROUCH) {
            Vec3d way = Vec3d.fromPitchYaw(0.0F, overseer.course());
            float ready = RiftLight.ease(t, 2.0F, EntityMechanistOverseer.AIMED);
            Vec3d above = new Vec3d(0.0, 40.0, 0.0);
            RiftLight.beam(way.scale(1.2).add(0.0, 0.04, 0.0),
                    way.scale(1.2 + LANE * ready).add(0.0, 0.04, 0.0), above, 2.8, RED,
                    ready * (t > EntityMechanistOverseer.AIMED ? 1.0F : 0.5F));
        } else {
            RiftLight.bind(RiftLight.WAVE);
            float reach = (float) EntityMechanistOverseer.PULSE_RANGE;
            if (action == EntityMechanistOverseer.PULSE) {
                RiftLight.disc(0.0, 0.04, 0.0, reach, VIOLET, 0.7F * RiftLight.ease(t, 0.0F, 10.0F));
                RiftLight.disc(0.0, 0.05, 0.0, reach * Math.min(1.0F, t
                        / EntityMechanistOverseer.PULSE_TICKS), CYAN, 0.5F);
            } else if (this.fired(overseer)) {
                float out = t / 10.0F;
                RiftLight.disc(0.0, 0.05, 0.0, 1.0F + reach * out, CYAN, 1.0F - out);
                RiftLight.disc(0.0, 1.2, 0.0, 0.8F + reach * out, VIOLET, 0.8F * (1.0F - out));
            }
        }
        RiftLight.end();
        GlStateManager.popMatrix();
    }

    private boolean fired(EntityMechanistOverseer overseer) {
        return overseer.lastAction == EntityMechanistOverseer.PULSE;
    }

    private void leg(int leg, float walk, float amount, float slump, float bob, float shake) {
        int side = leg < 3 ? 1 : -1;
        int row = leg % 3;
        float phase = walk + (leg % 2 == 0 ? 0.0F : (float) Math.PI);
        float lift = Math.max(0.0F, MathHelper.cos(phase)) * amount;
        float reach = 32.0F * (1 - row) + 20.0F * MathHelper.sin(phase) * amount;
        // Корпус опустился, а ступни остались на полу: колени выгибаются выше.
        float bend = 16.0F * Math.max(-0.4F, slump);
        GlStateManager.pushMatrix();
        GlStateManager.translate(side * 11.0F + shake, 16.0F + bob, (row - 1) * 9.2F);
        GlStateManager.rotate(side > 0 ? reach : 180.0F - reach, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(22.0F * lift + bend * 1.6F, 0.0F, 0.0F, 1.0F);
        this.femur.draw(BakedMesh.SOLID);
        GlStateManager.translate(15.2F, 8.8F, 0.0F);
        GlStateManager.rotate(-14.0F * lift - bend * 1.1F, 0.0F, 0.0F, 1.0F);
        this.tibia.draw(BakedMesh.SOLID);
        GlStateManager.popMatrix();
    }
}
