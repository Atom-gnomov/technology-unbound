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
import unboundtech.common.entities.EntityThaumonaut;

/** Таумонавт: справа гарпунное ружьё, слева якорь, на спине бак, по которому видно заряд. */
@SideOnly(Side.CLIENT)
public class RenderThaumonaut extends Render<EntityThaumonaut> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final int YELLOW = 0xFFD860;
    private static final int ROSE = 0xDC74F8;
    private static final int RED = 0xFF3828;
    private static final double AIM_LINE = 14.0;
    /** Как он держит якорь, когда не бьёт: наискось вверх перед собой. */
    private static final float CARRY_ARM = 32.0F;
    private static final float CARRY_ANCHOR = 104.0F;

    private MeshRig rig;

    public RenderThaumonaut(RenderManager manager) {
        super(manager);
        this.shadowSize = 0.8F;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityThaumonaut guard) {
        return this.rig.mesh.texture;
    }

    @Override
    public void doRender(EntityThaumonaut guard, double x, double y, double z, float yaw,
                         float partial) {
        if (this.rig == null) {
            this.rig = new MeshRig(new BakedMesh("rift/thaumonaut", "rift/thaumonaut"), "body",
                    "helm", "body", "tank", "body", "fluid", "tank", "shards", "tank",
                    "arm_r", "body", "arm_l", "body", "leg_r", "body", "leg_l", "body",
                    "gun", "arm_r", "hook", "gun", "anchor", "arm_l");
        }
        byte action = guard.action();
        float t = guard.actionTicks + partial;
        float age = guard.ticksExisted + partial;
        float dead = guard.deathTime > 0
                ? Math.min(1.0F, (guard.deathTime + partial) / 18.0F) : 0.0F;
        float turn = guard.prevRenderYawOffset + MathHelper.wrapDegrees(guard.renderYawOffset
                - guard.prevRenderYawOffset) * partial;
        this.pose(guard, action, t, age, partial, turn);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180.0F - turn, 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        if (dead > 0.0F) {   // падает лицом вниз, баком кверху
            GlStateManager.translate(0.0F, 5.0F * dead, 0.0F);
            GlStateManager.rotate(-86.0F * dead * dead, 1.0F, 0.0F, 0.0F);
        }
        float hurt = guard.hurtTime > 0 || dead > 0.0F ? 0.6F : 1.0F;
        GlStateManager.color(1.0F, hurt, hurt, 1.0F);
        this.bindEntityTexture(guard);
        this.rig.draw(BakedMesh.SOLID);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        float light = (1.0F - dead) * (action == EntityThaumonaut.BURST
                && MathHelper.sin(age * 1.9F) > 0.3F ? 0.45F : 1.0F);
        RiftLight.begin();
        RiftLight.bind(this.rig.mesh.glow);
        GlStateManager.color(1.0F, 1.0F, 1.0F, light);
        this.rig.draw(BakedMesh.GLOW);
        RiftLight.shine();
        GlStateManager.pushMatrix();
        this.rig.joint("helm").enter();
        RiftLight.halo(0.0, 6.2, -9.5, 22.0F, YELLOW, 0.45F * light);
        GlStateManager.popMatrix();
        if (!guard.spent()) {
            GlStateManager.pushMatrix();
            this.rig.joint("tank").enter();
            float swell = action == EntityThaumonaut.BURST
                    ? RiftLight.ease(t, 0.0F, EntityThaumonaut.BURST_TICKS) : 0.0F;
            RiftLight.halo(0.0, -1.0, 9.0, 26.0F + 40.0F * swell, ROSE, (0.3F + 0.6F * swell) * light);
            GlStateManager.popMatrix();
        }
        RiftLight.end();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        if (dead == 0.0F) {
            this.warnings(guard, x, y, z, action, t, turn);
        }
        super.doRender(guard, x, y, z, yaw, partial);
    }

    private void pose(EntityThaumonaut guard, byte action, float t, float age, float partial,
                      float turn) {
        float amount = Math.min(1.0F, 2.2F * RiftLight.lerp(guard.prevLimbSwingAmount,
                guard.limbSwingAmount, partial));
        float walk = (guard.limbSwing - guard.limbSwingAmount * (1.0F - partial)) * 0.7F;
        float step = MathHelper.sin(walk) * amount;
        this.rig.rest();
        MeshRig.Joint body = this.rig.joint("body");
        MeshRig.Joint right = this.rig.joint("arm_r");
        MeshRig.Joint left = this.rig.joint("arm_l");
        MeshRig.Joint anchor = this.rig.joint("anchor");
        MeshRig.Joint helm = this.rig.joint("helm");
        body.y = -0.6F * Math.abs(step) + 0.25F * MathHelper.sin(age * 0.08F);
        body.rz = 2.5F * step;   // тяжёлая походка: переваливается с ноги на ногу
        this.rig.joint("leg_r").rx = 30.0F * step;
        this.rig.joint("leg_l").rx = -30.0F * step;
        right.rx = 8.0F - 14.0F * step;
        right.rz = 4.0F;
        left.rx = CARRY_ARM + 5.0F * step;
        left.rz = -4.0F;
        anchor.rx = CARRY_ANCHOR;
        float head = guard.prevRotationYawHead + MathHelper.wrapDegrees(guard.rotationYawHead
                - guard.prevRotationYawHead) * partial;
        helm.ry = -MathHelper.clamp(MathHelper.wrapDegrees(head - turn), -40.0F, 40.0F);
        this.rig.joint("shards").hidden = !guard.spent();
        this.rig.joint("fluid").hidden = guard.spent();
        switch (action) {
            case EntityThaumonaut.HARPOON: {
                float up = RiftLight.ease(t, 0.0F, 12.0F);
                float kick = RiftLight.bump(t, EntityThaumonaut.THROW, EntityThaumonaut.THROW + 1.5F,
                        EntityThaumonaut.THROW + 2.0F, EntityThaumonaut.THROW + 12.0F);
                right.rx = 8.0F + 78.0F * up + 16.0F * kick;
                body.ry = 10.0F * up;
                right.ry = -10.0F * up;
                body.rx = -5.0F * up + 6.0F * kick;
                this.rig.joint("hook").hidden = t > EntityThaumonaut.THROW;
                break;
            }
            case EntityThaumonaut.ANCHOR: {
                float up = RiftLight.ease(t, 0.0F, EntityThaumonaut.STRIKE - 3.0F);
                float down = RiftLight.ease(t, EntityThaumonaut.STRIKE - 3.0F, EntityThaumonaut.STRIKE + 1.0F);
                float back = RiftLight.ease(t, EntityThaumonaut.STRIKE + 6.0F, EntityThaumonaut.STRIKE_END);
                float lift = up * (1.0F - down);
                float low = down * (1.0F - back);
                left.rx = CARRY_ARM + 128.0F * lift + 22.0F * low;
                anchor.rx = CARRY_ANCHOR - 40.0F * lift - 72.0F * low;
                body.rx = 9.0F * lift - 16.0F * low;
                body.ry = 14.0F * lift - 20.0F * low;
                break;
            }
            case EntityThaumonaut.BURST: {
                float bent = RiftLight.bump(t, 0.0F, 14.0F, EntityThaumonaut.BURST_TICKS - 4.0F,
                        EntityThaumonaut.BURST_TICKS);
                body.rx = -18.0F * bent;
                body.x = 0.5F * bent * MathHelper.sin(age * 3.1F);
                right.rx = -20.0F * bent;
                left.rx = CARRY_ARM - 30.0F * bent;
                helm.rx = -10.0F * bent;
                break;
            }
            default:
        }
    }

    /** Куда полетит гарпун и докуда достанет прорвавшийся бак. */
    private void warnings(EntityThaumonaut guard, double x, double y, double z, byte action,
                          float t, float turn) {
        boolean aim = action == EntityThaumonaut.HARPOON && t < EntityThaumonaut.THROW;
        boolean burst = action == EntityThaumonaut.BURST;
        boolean wave = guard.lastAction == EntityThaumonaut.BURST && t < 12.0F;
        if (!aim && !burst && !wave) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        RiftLight.begin();
        RiftLight.shine();
        if (aim) {
            Vec3d way = Vec3d.fromPitchYaw(0.0F, turn);
            Vec3d from = guard.hand().subtract(guard.getPositionVector());
            Vec3d floor = new Vec3d(from.x, 0.04, from.z);
            RiftLight.beam(floor, floor.add(way.scale(AIM_LINE * RiftLight.ease(t, 2.0F, 14.0F))),
                    new Vec3d(0.0, 40.0, 0.0), 0.5, RED, t > EntityThaumonaut.THROW - 6 ? 0.9F : 0.5F);
        } else {
            RiftLight.bind(RiftLight.WAVE);
            float reach = (float) EntityThaumonaut.BURST_RANGE;
            if (burst) {
                RiftLight.disc(0.0, 0.04, 0.0, reach, ROSE, 0.7F * RiftLight.ease(t, 0.0F, 10.0F));
                RiftLight.disc(0.0, 0.05, 0.0, reach * Math.min(1.0F, t / EntityThaumonaut.BURST_TICKS),
                        0xFFFFFF, 0.4F);
            } else {
                float out = t / 12.0F;
                RiftLight.disc(0.0, 0.05, 0.0, 1.0F + reach * out, ROSE, 1.0F - out);
                RiftLight.disc(0.0, 1.3, 0.0, 0.8F + reach * out, ROSE, 0.8F * (1.0F - out));
            }
        }
        RiftLight.end();
        GlStateManager.popMatrix();
    }
}
