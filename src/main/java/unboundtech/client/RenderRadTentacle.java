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
import unboundtech.common.entities.EntityRadTentacle;
import unboundtech.common.radiation.TentacleRules;

/**
 * Рад-Щупальце. Прожилки в атласе белёсые, цвет даёт рендер: зелёный или, в
 * Искажении, фиолетовый. Перед плевком глотка разгорается, перед хлыстом
 * ствол сжимается пружиной.
 */
@SideOnly(Side.CLIENT)
public class RenderRadTentacle extends Render<EntityRadTentacle> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final int RINGS = 6;
    private static final int GREEN = 0x86F03A;
    private static final int PURPLE = 0xB45CF4;

    private final MeshRig.Joint[] ring = new MeshRig.Joint[RINGS];
    private final MeshRig.Joint[] crack = new MeshRig.Joint[RINGS];
    private final MeshRig.Joint[] petal = new MeshRig.Joint[4];
    private MeshRig rig;

    public RenderRadTentacle(RenderManager manager) {
        super(manager);
        this.shadowSize = 0.9F;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityRadTentacle tentacle) {
        return this.rig.mesh.texture;
    }

    private void load() {
        String[] tree = {"seg0", "root", "seg1", "seg0", "seg2", "seg1", "seg3", "seg2", "seg4", "seg3",
                "seg5", "seg4", "head", "seg5", "throat", "head", "petal0", "head", "petal1", "head",
                "petal2", "head", "petal3", "head", "crack0", "seg0", "crack1", "seg1", "crack2", "seg2",
                "crack3", "seg3", "crack4", "seg4", "crack5", "seg5"};
        this.rig = new MeshRig(new BakedMesh("rift/rad_tentacle", "rift/rad_tentacle"), "root", tree);
        for (int i = 0; i < RINGS; i++) {
            this.ring[i] = this.rig.joint("seg" + i);
            this.crack[i] = this.rig.joint("crack" + i);
        }
        for (int i = 0; i < this.petal.length; i++) {
            this.petal[i] = this.rig.joint("petal" + i);
        }
    }

    @Override
    public void doRender(EntityRadTentacle tentacle, double x, double y, double z, float yaw, float partial) {
        if (this.rig == null) {
            this.load();
        }
        float age = tentacle.ticksExisted + partial;
        boolean dead = tentacle.getHealth() <= 0.0F;
        float out = tentacle.grown() ? 1.0F : RiftLight.ease(age, 0.0F, TentacleRules.GROW);
        float gone = dead ? RiftLight.ease(tentacle.deathTime + partial, 8.0F, TentacleRules.GROW)
                : tentacle.sinking() ? RiftLight.ease(age - tentacle.sinkStart, 0.0F, TentacleRules.GROW) : 0.0F;
        out = Math.min(out, 1.0F - gone);
        float act = tentacle.move() == EntityRadTentacle.REST || dead ? 99.0F : age - tentacle.moveStart;
        boolean whip = tentacle.move() == EntityRadTentacle.WHIP;
        float wind = TentacleRules.WINDUP;
        float coil = RiftLight.bump(act, 0.0F, wind - 1.0F, wind, wind + 3.0F);
        float strike = RiftLight.bump(act, wind - 1.0F, wind + 2.0F, wind + 5.0F, TentacleRules.ACT);
        boolean cracked = tentacle.getHealth() <= tentacle.getMaxHealth() / 2.0F;

        this.pose(tentacle, age, partial, out, dead, whip, coil, strike);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        float tone = dead ? 0.75F - 0.35F * gone : 1.0F;
        float hurt = tentacle.hurtTime > 0 && !dead ? 0.6F : 1.0F;
        GlStateManager.color(tone, tone * hurt, tone * hurt, 1.0F);
        this.bindEntityTexture(tentacle);
        this.show(true, true, false);
        this.rig.draw(BakedMesh.SOLID);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        float pulse = 0.72F + 0.18F * MathHelper.sin(age * 0.13F);
        float skin = dead ? 1.0F - gone : cracked ? Math.min(1.0F, pulse + 0.25F) : pulse;
        float maw = dead ? 1.0F - gone : Math.min(1.0F, 0.55F + (whip ? 0.0F : 0.45F * coil) + 0.2F * strike);
        if (skin > 0.02F) {
            RiftLight.begin();
            RiftLight.bind(this.rig.mesh.glow);
            this.show(true, false, cracked);
            RiftLight.tint(tentacle.tainted() ? PURPLE : GREEN, skin);
            this.rig.draw(BakedMesh.GLOW);
            this.show(false, true, false);
            RiftLight.tint(GREEN, maw);
            this.rig.draw(BakedMesh.GLOW);
            if (out > 0.6F) {
                RiftLight.shine();
                GlStateManager.pushMatrix();
                this.rig.joint("throat").enter();
                RiftLight.halo(0.0, 4.0, 0.0, 16.0F + (whip ? 0.0F : 26.0F * coil), GREEN, maw * 0.7F);
                GlStateManager.popMatrix();
            }
            RiftLight.end();
        }
        this.show(true, true, true);
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        super.doRender(tentacle, x, y, z, yaw, partial);
    }

    private void pose(EntityRadTentacle tentacle, float age, float partial, float out, boolean dead,
                      boolean whip, float coil, float strike) {
        this.rig.rest();
        float yaw = tentacle.prevRotationYawHead + MathHelper.wrapDegrees(tentacle.rotationYawHead
                - tentacle.prevRotationYawHead) * partial;
        this.ring[0].y = -62.0F * (1.0F - out);
        this.ring[0].ry = -yaw;
        this.rig.joint("root").y = -5.0F * (1.0F - Math.min(1.0F, out * 3.0F));
        if (whip) {   // закрутилось против хода и прошло полный круг, пригнувшись
            this.ring[0].ry += 50.0F * coil;
            float spin = RiftLight.ease(age - tentacle.moveStart, TentacleRules.WINDUP - 1.0F,
                    TentacleRules.WINDUP + 6.0F);
            this.ring[0].ry -= tentacle.move() == EntityRadTentacle.REST ? 0.0F : 360.0F * spin;
        }
        for (int i = 0; i < RINGS; i++) {
            float slow = 0.6F + 0.12F * i;
            float bend = 2.6F * MathHelper.sin(age * 0.055F - i * 0.55F) * slow - 1.4F;
            float side = 2.4F * MathHelper.sin(age * 0.041F - i * 0.6F + 1.3F) * slow;
            if (whip) {
                bend += (i < 3 ? 9.0F : -14.0F) * coil - (i == 0 ? 26.0F : 13.0F) * strike;
                side += 5.0F * strike;
            } else {
                bend += 7.0F * coil - (i > 1 ? 13.0F : 5.0F) * strike;
            }
            if (dead) {
                bend -= 7.0F * RiftLight.ease(tentacle.deathTime + partial, 0.0F, 22.0F);
            }
            this.ring[i].rx = bend * out;
            this.ring[i].rz = side * out;
        }
        float open = dead ? 14.0F : 9.0F + 3.0F * MathHelper.sin(age * 0.09F)
                + (whip ? 0.0F : 34.0F * coil + 26.0F * strike);
        this.petal[0].rx = -open;
        this.petal[2].rx = open;
        this.petal[1].rz = -open;
        this.petal[3].rz = open;
    }

    private void show(boolean skin, boolean maw, boolean cracks) {
        this.rig.joint("root").hidden = !skin;
        this.rig.joint("head").hidden = !skin;
        this.rig.joint("throat").hidden = !maw;
        for (int i = 0; i < RINGS; i++) {
            this.ring[i].hidden = !skin;
            this.crack[i].hidden = !cracks;
        }
        for (MeshRig.Joint one : this.petal) {
            one.hidden = !skin;
        }
    }
}
