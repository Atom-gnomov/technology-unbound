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
import unboundtech.common.entities.ColossusFight;
import unboundtech.common.entities.EntityFluxColossus;
import unboundtech.common.rift.Arena;
import unboundtech.common.rift.ColossusRules;
import unboundtech.common.rift.RiftPlan;

/**
 * Флюкс-Колосс (`flux_colossus.md` §8). Он же рисует всё, что видно на арене от
 * его боя: лучи от пилонов, накал жил на полу, волну и щит.
 */
@SideOnly(Side.CLIENT)
public class RenderFluxColossus extends Render<EntityFluxColossus> {

    private static final float UNIT = 1.0F / 16.0F;
    private static final float DEG = 0.017453292F;
    private static final int CYAN = 0x4FD0F0;
    private static final int VIOLET = 0xA858E8;
    private static final int AMBER = 0xFF9A3C;
    private static final int RAGE = 0xFF4A28;

    /** Длина бедра и голени до щиколотки, высота щиколотки, в вокселях. */
    private static final float THIGH = 13.0F;
    private static final float SHIN = 11.0F;

    private MeshRig rig;

    public RenderFluxColossus(RenderManager manager) {
        super(manager);
        this.shadowSize = 1.7F;
    }

    private static MeshRig build() {
        return new MeshRig(new BakedMesh("rift/flux_colossus", "rift/flux_colossus"), "pelvis",
                "thigh_r", "pelvis", "shin_r", "thigh_r", "foot_r", "shin_r", "greave_r", "shin_r",
                "thigh_l", "pelvis", "shin_l", "thigh_l", "foot_l", "shin_l", "greave_l", "shin_l",
                "torso", "pelvis", "head", "torso", "crown", "head",
                "coil_r", "torso", "coil_l", "torso", "arm_l", "torso", "fist", "arm_l",
                "arm_r", "torso", "magnet", "arm_r", "plate_shoulder", "arm_r",
                "plate_chest", "torso", "plate_belly", "torso");
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityFluxColossus colossus) {
        return this.rig.mesh.texture;
    }

    @Override
    public void doRender(EntityFluxColossus colossus, double x, double y, double z, float yaw,
                         float partial) {
        if (this.rig == null) {
            this.rig = build();
        }
        float age = colossus.ticksExisted + partial;
        float death = colossus.deathTime > 0 ? colossus.deathTime + partial : 0.0F;
        float light = light(colossus, age, partial, death);
        this.pose(colossus, age, partial, death);
        this.armour(colossus);

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180.0F - this.turn(colossus, partial), 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        float fall = RiftLight.ease(death, 44.0F, 62.0F);
        if (fall > 0.0F) {
            GlStateManager.translate(0.0F, 7.0F * fall, 0.0F);
            GlStateManager.rotate(-84.0F * fall * fall, 1.0F, 0.0F, 0.0F);
        }
        float hurt = colossus.hurtTime > 0 && death == 0.0F ? colossus.hurtTime / 10.0F : 0.0F;
        GlStateManager.color(1.0F, 1.0F - 0.35F * hurt, 1.0F - 0.35F * hurt, 1.0F);
        this.bindEntityTexture(colossus);
        this.rig.draw(BakedMesh.SOLID);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        RiftLight.begin();
        RiftLight.bind(this.rig.mesh.glow);
        boolean rage = colossus.inAgony();
        GlStateManager.color(1.0F, rage ? 0.68F : 1.0F, rage ? 0.6F : 1.0F, light);
        this.rig.draw(BakedMesh.GLOW);
        RiftLight.shine();
        this.haloes(colossus, age, partial, light);
        RiftLight.end();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        RiftLight.begin();
        RiftLight.shine();
        this.surroundings(colossus, RiftLight.eye(x, y, z), age, partial, light, death);
        RiftLight.end();
        GlStateManager.popMatrix();
        super.doRender(colossus, x, y, z, yaw, partial);
    }

    private float turn(EntityFluxColossus colossus, float partial) {
        return colossus.prevRenderYawOffset + MathHelper.wrapDegrees(colossus.renderYawOffset
                - colossus.prevRenderYawOffset) * partial;
    }

    /** Насколько горят лампы: спящий едва тлеет, просыпаясь мигает. */
    private static float light(EntityFluxColossus colossus, float age, float partial, float death) {
        if (death > 0.0F) {
            float left = 1.0F - RiftLight.ease(death, 20.0F, 90.0F);
            return left * (MathHelper.sin(death * 1.7F) * MathHelper.sin(death * 0.61F) > 0.35F ? 0.25F : 1.0F);
        }
        if (colossus.asleep()) {
            return 0.10F + 0.05F * MathHelper.sin(age * 0.05F);
        }
        if (colossus.state() == EntityFluxColossus.WAKING) {
            float t = colossus.stateTicks + partial;
            float on = RiftLight.ease(t, 20.0F, 130.0F);
            return 0.12F + 0.88F * on * (on < 0.95F && MathHelper.sin(t * 1.3F) * MathHelper.sin(t * 0.37F) > 0.3F
                    ? 0.3F : 1.0F);
        }
        return 1.0F;
    }

    /** Навесная броня осыпается с каждой фазой. */
    private void armour(EntityFluxColossus colossus) {
        boolean fighting = colossus.state() >= EntityFluxColossus.AWAKE;
        int phase = !fighting ? 1 : colossus.inAgony() ? 3 : ColossusRules.phase(colossus.livePylons());
        for (String plate : new String[]{"plate_shoulder", "plate_belly", "greave_l"}) {
            this.rig.joint(plate).hidden = phase >= 2;
        }
        for (String plate : new String[]{"plate_chest", "crown", "greave_r"}) {
            this.rig.joint(plate).hidden = phase >= 3;
        }
    }

    // ================= позы =================

    private void pose(EntityFluxColossus colossus, float age, float partial, float death) {
        this.rig.rest();
        MeshRig.Joint pelvis = this.rig.joint("pelvis");
        MeshRig.Joint torso = this.rig.joint("torso");
        MeshRig.Joint head = this.rig.joint("head");
        MeshRig.Joint fistArm = this.rig.joint("arm_l");
        MeshRig.Joint fist = this.rig.joint("fist");
        MeshRig.Joint arm = this.rig.joint("arm_r");
        MeshRig.Joint magnet = this.rig.joint("magnet");

        float state = colossus.stateTicks + partial;
        float sleep = colossus.asleep() ? 1.0F : colossus.state() == EntityFluxColossus.WAKING
                ? 1.0F - RiftLight.ease(state, 55.0F, 165.0F) : 0.0F;
        float kneel = RiftLight.ease(death, 4.0F, 34.0F);
        float crouch = 17.0F * Math.max(sleep, 0.8F * kneel);

        // походка: шаг тяжёлый, корпус переваливается
        float amount = Math.min(1.0F, 1.7F * RiftLight.lerp(colossus.prevLimbSwingAmount,
                colossus.limbSwingAmount, partial)) * (1.0F - sleep) * (1.0F - kneel);
        float walk = (colossus.limbSwing - colossus.limbSwingAmount * (1.0F - partial)) * 0.6F;
        float swing = MathHelper.sin(walk) * amount;
        float lift = MathHelper.cos(walk) * amount;
        torso.rx = -5.0F * amount - 38.0F * sleep - 16.0F * kneel;
        torso.rz = 3.5F * swing;
        torso.ry = 5.0F * swing;
        fistArm.rx = -13.0F * swing + 58.0F * sleep + 20.0F * kneel;
        fist.rx = 8.0F + 20.0F * sleep;
        arm.rx = 15.0F * swing + 58.0F * sleep + 24.0F * kneel;
        magnet.rx = 10.0F + 14.0F * sleep;

        // дыхание и взгляд
        torso.rx += 1.1F * MathHelper.sin(age * 0.07F) * (1.0F - amount);
        float look = MathHelper.wrapDegrees(colossus.prevRotationYawHead + MathHelper.wrapDegrees(
                colossus.rotationYawHead - colossus.prevRotationYawHead) * partial
                - this.turn(colossus, partial));
        head.ry = -MathHelper.clamp(look, -50.0F, 50.0F) * (1.0F - sleep);
        head.rx = -RiftLight.lerp(colossus.prevRotationPitch, colossus.rotationPitch, partial)
                * 0.7F * (1.0F - sleep) - 26.0F * sleep - 24.0F * kneel;

        if (colossus.state() == EntityFluxColossus.WAKING) {
            float roar = RiftLight.bump(state, 160.0F, 178.0F, 196.0F, 215.0F);
            this.spread(roar);
            head.rx += 24.0F * roar;
        } else if (colossus.inAgony() && death == 0.0F) {
            float roar = RiftLight.bump(state, 0.0F, 8.0F, 26.0F, 40.0F);
            this.spread(roar);
            head.rx += 24.0F * roar + 3.0F * MathHelper.sin(age * 1.9F);
            torso.rz += 1.6F * MathHelper.sin(age * 1.37F);
            torso.rx -= 9.0F * (1.0F - roar);
        }
        if (death == 0.0F) {
            crouch = Math.max(crouch, this.act(colossus.action(), colossus.actionTicks + partial, age));
        }
        this.legs(pelvis, crouch, swing, lift);
    }

    private void spread(float w) {
        this.rig.joint("torso").rx += 14.0F * w;
        this.rig.joint("arm_l").rz += 42.0F * w;
        this.rig.joint("arm_r").rz -= 46.0F * w;
        this.rig.joint("arm_l").rx += 18.0F * w;
        this.rig.joint("arm_r").rx += 18.0F * w;
    }

    /** Поза действия; возвращает, насколько он присел. */
    private float act(byte action, float t, float age) {
        MeshRig.Joint torso = this.rig.joint("torso");
        MeshRig.Joint head = this.rig.joint("head");
        MeshRig.Joint fistArm = this.rig.joint("arm_l");
        MeshRig.Joint arm = this.rig.joint("arm_r");
        switch (action) {
            case ColossusFight.FIST: {
                float raise = RiftLight.bump(t, 0.0F, 15.0F, 17.0F, 20.0F);
                float strike = RiftLight.bump(t, 17.0F, 20.0F, 23.0F, 32.0F);
                torso.rx += 12.0F * raise - 34.0F * strike;
                torso.ry += -20.0F * raise + 16.0F * strike;
                fistArm.rx += 150.0F * raise + 70.0F * strike;
                this.rig.joint("fist").rx += 26.0F * raise - 6.0F * strike;
                head.rx += 14.0F * strike;
                arm.rx -= 24.0F * strike;
                return 9.0F * strike;
            }
            case ColossusFight.PULL: {
                float w = RiftLight.bump(t, 2.0F, 17.0F, 56.0F, 64.0F);
                torso.rx += 7.0F * w;
                torso.ry -= 16.0F * w;
                arm.rx += 82.0F * w;
                arm.rz += 1.4F * w * MathHelper.sin(age * 2.3F);
                fistArm.rx -= 18.0F * w;
                head.ry += 10.0F * w;
                return 4.0F * w;
            }
            case ColossusFight.PULSE: {
                float gather = RiftLight.bump(t, 0.0F, 16.0F, 19.0F, 21.0F);
                float burst = RiftLight.bump(t, 19.0F, 22.0F, 26.0F, 34.0F);
                torso.rx -= 24.0F * gather;
                fistArm.rx += 46.0F * gather;
                fistArm.rz -= 16.0F * gather;
                arm.rx += 46.0F * gather;
                arm.rz += 16.0F * gather;
                head.rx += 22.0F * burst - 12.0F * gather;
                this.spread(burst);
                return 9.0F * gather;
            }
            case ColossusFight.CALL: {
                float w = RiftLight.bump(t, 0.0F, 14.0F, 24.0F, 32.0F);
                torso.rx += 8.0F * w;
                arm.rx += 166.0F * w;
                arm.rz -= 10.0F * w;
                head.rx += 18.0F * w;
                return 0.0F;
            }
            case ColossusFight.SPIT: {
                float back = RiftLight.bump(t, 0.0F, 9.0F, 10.0F, 13.0F);
                float out = RiftLight.bump(t, 10.0F, 13.0F, 15.0F, 22.0F);
                torso.rx += 15.0F * back - 20.0F * out;
                head.rx += 18.0F * back + 8.0F * out;
                fistArm.rz += 14.0F * back;
                arm.rz -= 14.0F * back;
                return 5.0F * out;
            }
            default:
                return 0.0F;
        }
    }

    /** Ноги сгибаются так, чтобы ступни оставались на полу. */
    private void legs(MeshRig.Joint pelvis, float crouch, float swing, float lift) {
        float height = Math.min(THIGH + SHIN - 0.05F, THIGH + SHIN - crouch);
        float hip = (float) Math.acos(MathHelper.clamp((THIGH * THIGH + height * height - SHIN * SHIN)
                / (2.0F * THIGH * height), -1.0F, 1.0F)) / DEG;
        float knee = (float) Math.asin(MathHelper.clamp(THIGH * MathHelper.sin(hip * DEG) / SHIN,
                -1.0F, 1.0F)) / DEG;
        float reach = 0.0F;
        for (int side = -1; side <= 1; side += 2) {
            String name = side < 0 ? "_r" : "_l";
            MeshRig.Joint thigh = this.rig.joint("thigh" + name);
            MeshRig.Joint shin = this.rig.joint("shin" + name);
            thigh.rx = hip - side * 25.0F * swing + 12.0F * Math.max(0.0F, -side * lift);
            shin.rx = -hip - knee - 38.0F * Math.max(0.0F, -side * lift);
            float whole = thigh.rx + shin.rx;
            this.rig.joint("foot" + name).rx = -whole * 0.9F;
            reach = Math.max(reach, THIGH * MathHelper.cos(thigh.rx * DEG)
                    + SHIN * MathHelper.cos(whole * DEG));
        }
        pelvis.y = reach - THIGH - SHIN;
    }

    // ================= свет =================

    /** Ореолы на самом Колоссе и дуга между катушками на плечах. */
    private void haloes(EntityFluxColossus colossus, float age, float partial, float light) {
        boolean rage = colossus.inAgony();
        float charge = colossus.action() == ColossusFight.PULSE
                ? RiftLight.bump(colossus.actionTicks + partial, 0.0F, 18.0F, 20.0F, 26.0F) : 0.0F;
        float beat = 0.85F + 0.15F * MathHelper.sin(age * (rage ? 0.5F : 0.16F));
        GlStateManager.pushMatrix();
        this.rig.joint("head").enter();
        RiftLight.halo(-4.6, 10.5, -15.0, 26.0F, rage ? RAGE : AMBER, 0.7F * light * beat);
        GlStateManager.popMatrix();

        GlStateManager.pushMatrix();
        this.rig.joint("torso").enter();
        RiftLight.halo(0.0, 15.5, -12.5, 30.0F, rage ? RAGE : AMBER, 0.6F * light * beat);
        float coil = (0.55F + 0.45F * charge) * light;
        for (int side = -1; side <= 1; side += 2) {
            RiftLight.halo(side * 16.0, 57.0, 5.0, 24.0F + 34.0F * charge, VIOLET, coil);
        }
        // Дуга между катушками вспыхивает рывками, при заряде горит постоянно.
        long beatOf = (long) (age * 0.5F);
        if (light > 0.5F && (charge > 0.2F || (beatOf * 2654435761L >>> 7 & 7) < (rage ? 5 : 2))) {
            Vec3d a = new Vec3d(-16.0, 57.0, 5.0);
            Vec3d b = new Vec3d(16.0, 57.0, 5.0);
            this.coilArc(a, b, colossus.getEntityId() * 31L + beatOf);
        }
        GlStateManager.popMatrix();

        if (colossus.action() == ColossusFight.PULL) {
            float w = RiftLight.bump(colossus.actionTicks + partial, 4.0F, 20.0F, 56.0F, 64.0F);
            GlStateManager.pushMatrix();
            this.rig.joint("magnet").enter();
            RiftLight.halo(0.0, -29.0, 0.0, 60.0F, CYAN, w);
            RiftLight.bind(RiftLight.WAVE);
            for (int i = 0; i < 3; i++) {   // кольца стягиваются к магниту
                float t = (age * 0.06F + i / 3.0F) % 1.0F;
                RiftLight.halo(0.0, -29.0, 0.0, 20.0F + 130.0F * (1.0F - t), CYAN, w * t * 0.8F);
            }
            RiftLight.bind(RiftLight.SPOT);
            GlStateManager.popMatrix();
        }
    }

    /** Молния в координатах торса: лента видна с любой стороны, потому что сложена накрест. */
    private void coilArc(Vec3d from, Vec3d to, long seed) {
        RiftLight.arc(from, to, new Vec3d(0.0, 40.0, -400.0), 2.6, 1.1, VIOLET, 0.9F, seed);
        RiftLight.arc(from, to, new Vec3d(0.0, 600.0, 5.0), 2.6, 1.1, VIOLET, 0.9F, seed);
    }

    /** Всё вокруг него; начало координат у его ног, оси мира. */
    private void surroundings(EntityFluxColossus colossus, Vec3d eye, float age, float partial,
                              float light, float death) {
        Arena arena = colossus.arena();
        Vec3d feet = new Vec3d(
                colossus.lastTickPosX + (colossus.posX - colossus.lastTickPosX) * partial,
                colossus.lastTickPosY + (colossus.posY - colossus.lastTickPosY) * partial,
                colossus.lastTickPosZ + (colossus.posZ - colossus.lastTickPosZ) * partial);
        Vec3d chest = new Vec3d(0.0, 2.9, 0.0);
        if (death == 0.0F && !colossus.asleep()) {
            for (int i = 0; i < ColossusRules.PYLONS; i++) {
                if (colossus.fedBy(i)) {
                    int[] at = RiftPlan.pylon(i);
                    Vec3d from = arena.floor(at[0], at[1]).add(0.0, 1.5, 0.0).subtract(feet);
                    this.feed(from, chest, eye, age + i * 7.0F, light);
                }
            }
        }
        this.veins(colossus, arena, feet, eye, partial);

        float t = colossus.actionTicks + partial;
        Vec3d floor = arena.floor(0, 0).subtract(feet);
        double ground = Math.abs(floor.y) < 2.0 ? floor.y + 0.03 : 0.03;
        if (colossus.action() == ColossusFight.PULSE) {
            float reach = (float) ColossusFight.PULSE_RANGE + colossus.width / 2.0F;
            float ready = ColossusFight.WINDUP[ColossusFight.PULSE];
            RiftLight.bind(RiftLight.WAVE);
            // Кольцо на полу показывает, докуда достанет волна.
            RiftLight.disc(0.0, ground, 0.0, reach, VIOLET, 0.6F * RiftLight.bump(t, 0.0F, 8.0F, ready, ready + 2.0F));
            float out = (t - ready) / 9.0F;
            if (out > 0.0F && out < 1.0F) {
                RiftLight.disc(0.0, ground + 0.02, 0.0, 1.0F + reach * out, CYAN, 1.0F - out);
                RiftLight.disc(0.0, ground + 1.4, 0.0, 0.8F + reach * 0.96F * out, VIOLET, 0.8F * (1.0F - out));
                RiftLight.disc(0.0, ground + 2.8, 0.0, 0.6F + reach * 0.86F * out, CYAN, 0.6F * (1.0F - out));
            }
            RiftLight.bind(RiftLight.SPOT);
        } else if (colossus.action() == ColossusFight.FIST) {
            Vec3d ahead = Vec3d.fromPitchYaw(0.0F, colossus.renderYawOffset).scale(2.7);
            RiftLight.disc(ahead.x, ground, ahead.z, 2.9F, RAGE, 0.75F * RiftLight.bump(t, 0.0F, 17.0F, 20.0F, 26.0F));
        }

        if (colossus.shield() > 0.5F && death == 0.0F) {
            float strength = Math.min(1.0F, colossus.shield() / ColossusRules.SHIELD_LIMIT);
            RiftLight.bind(RiftLight.WAVE);
            RiftLight.halo(0.0, 2.8, 0.0, 7.4F, CYAN, 0.25F + 0.65F * strength);
            RiftLight.halo(0.0, 2.8, 0.0, 6.9F + 0.2F * MathHelper.sin(age * 0.2F), VIOLET,
                    0.15F + 0.5F * strength);
            RiftLight.bind(RiftLight.SPOT);
        }
    }

    /** Луч от пилона; по нему к Колоссу бегут сгустки. */
    private void feed(Vec3d from, Vec3d to, Vec3d eye, float age, float light) {
        float flicker = 0.75F + 0.25F * MathHelper.sin(age * 0.9F);
        RiftLight.beam(from, to, eye, 0.55, CYAN, 0.35F * light * flicker);
        RiftLight.beam(from, to, eye, 0.14, 0xD8FBFF, 0.8F * light * flicker);
        for (int i = 0; i < 3; i++) {
            double t = (age * 0.03 + i / 3.0) % 1.0;
            Vec3d at = from.add(to.subtract(from).scale(t));
            RiftLight.halo(at.x, at.y, at.z, 0.7F, 0xBFF4FF, 0.9F * light);
        }
        RiftLight.arc(from, to, eye, 0.12, 0.03, CYAN, 0.5F * light, (long) (age * 0.4F));
    }

    /** Куски жил накаляются полторы секунды, потом бьют вверх. */
    private void veins(EntityFluxColossus colossus, Arena arena, Vec3d feet, Vec3d eye, float partial) {
        int hot = colossus.hotVeins();
        float t = colossus.veinTicks + partial;
        int mask = hot != 0 ? hot : colossus.spentVeins;
        if (mask == 0) {
            return;
        }
        float heat = hot != 0 ? 0.2F + 0.6F * Math.min(1.0F, t / ColossusFight.VEIN_WARNING)
                : Math.max(0.0F, 1.0F - t / 10.0F);
        int colour = hot != 0 && (int) (t * (0.15F + t * 0.02F)) % 2 == 0 ? VIOLET : 0xF0C8FF;
        for (int i = 0; i < RiftPlan.VEINS.size(); i++) {
            if ((mask >> i & 1) == 0) {
                continue;
            }
            for (int[] cell : RiftPlan.VEINS.get(i)) {
                Vec3d at = arena.floor(cell[0], cell[1]).subtract(feet);
                RiftLight.cell(at.x, at.y + 0.015, at.z, colour, heat * 0.8F);
                if (hot == 0) {
                    RiftLight.beam(at, at.add(0.0, 2.2, 0.0), eye, 0.9, VIOLET, heat);
                    RiftLight.beam(at, at.add(0.0, 2.0, 0.0), eye, 0.25, 0xFFFFFF, heat);
                }
            }
        }
    }
}
