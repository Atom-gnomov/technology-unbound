package unboundtech.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
import unboundtech.common.entities.ArtisanTool;
import unboundtech.common.entities.EntityMechanistArtisan;
import unboundtech.common.rift.RiftKind;

/** Мастеровой: тело у всех одно, линза и инструмент в правой руке свои у каждого цеха. */
@SideOnly(Side.CLIENT)
public class RenderMechanistArtisan extends Render<EntityMechanistArtisan> {

    private static final float UNIT = 1.0F / 16.0F;
    /** Цвет знака над воротами, в порядке цехов. */
    private static final int[] LENS = {0x45E878, 0xA868F0, 0x6ADCF0, 0xFFA83C, 0xFF5A40};
    /** Светящийся конец инструмента, в вокселях от ладони. */
    private static final double[] TIP = {-15.6, -8.0, -14.2, -12.8, -14.4};

    private MeshRig rig;

    public RenderMechanistArtisan(RenderManager manager) {
        super(manager);
        this.shadowSize = 0.45F;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityMechanistArtisan artisan) {
        return this.rig.mesh.texture;
    }

    private static MeshRig build() {
        List<String> tree = new ArrayList<>(Arrays.asList("reel", "body", "apron", "body", "head", "body",
                "arm_r", "body", "arm_l", "body", "leg_r", "body", "leg_l", "body",
                "fore_r", "arm_r", "fore_l", "arm_l", "shin_r", "leg_r", "shin_l", "leg_l",
                "lens_off", "head"));
        for (RiftKind kind : RiftKind.values()) {
            tree.addAll(Arrays.asList("lens_" + kind.key, "head", kind.key, "fore_r",
                    kind.key + "_cold", kind.key, kind.key + "_hot", kind.key));
        }
        return new MeshRig(new BakedMesh("rift/mechanist_artisan", "rift/mechanist_artisan"), "body",
                tree.toArray(new String[0]));
    }

    @Override
    public void doRender(EntityMechanistArtisan artisan, double x, double y, double z, float yaw,
                         float partial) {
        if (this.rig == null) {
            this.rig = build();
        }
        RiftKind kind = artisan.kind();
        ArtisanTool tool = artisan.tool();
        byte action = artisan.action();
        float t = artisan.actionTicks + partial;
        float age = artisan.ticksExisted + partial;
        float dead = artisan.deathTime > 0
                ? Math.min(1.0F, (artisan.deathTime + partial) / 16.0F) : 0.0F;
        float turn = artisan.prevRenderYawOffset + MathHelper.wrapDegrees(artisan.renderYawOffset
                - artisan.prevRenderYawOffset) * partial;
        boolean hot = dead == 0.0F && (action == EntityMechanistArtisan.STRIKE && t < tool.hit + 3
                || action == EntityMechanistArtisan.MEND
                || action == EntityMechanistArtisan.WORK && touching(t));
        this.rig.rest();
        this.dress(kind, hot, dead < 0.5F);
        this.walk(artisan, age, partial, turn, dead);
        if (dead > 0.0F) {
            this.kneel(dead * dead * (3.0F - 2.0F * dead));
        } else if (action == EntityMechanistArtisan.WORK) {
            this.toil(tool, t);
        } else if (action == EntityMechanistArtisan.MEND) {
            this.mend(t);
        } else if (action == EntityMechanistArtisan.STRIKE) {
            this.strike(tool, t);
        }

        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180.0F - turn, 0.0F, 1.0F, 0.0F);
        GlStateManager.enableRescaleNormal();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        float hurt = artisan.hurtTime > 0 || dead > 0.0F ? 0.6F : 1.0F;
        GlStateManager.color(1.0F, hurt, hurt, 1.0F);
        this.bindEntityTexture(artisan);
        this.rig.draw(BakedMesh.SOLID);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        float light = 1.0F - Math.min(1.0F, dead * 1.6F);
        RiftLight.begin();
        RiftLight.bind(this.rig.mesh.glow);
        GlStateManager.color(1.0F, 1.0F, 1.0F, light);
        this.rig.draw(BakedMesh.GLOW);
        RiftLight.shine();
        GlStateManager.pushMatrix();
        this.rig.joint("head").enter();
        RiftLight.halo(0.0, 3.7, -5.6, 9.0F, LENS[kind.ordinal()], 0.45F * light);
        GlStateManager.popMatrix();
        if (hot || tool == ArtisanTool.LADLE) {
            float glow = !hot ? 0.3F : action == EntityMechanistArtisan.STRIKE
                    ? 0.3F + 0.6F * RiftLight.ease(t, 0.0F, tool.hit) : 0.6F;
            GlStateManager.pushMatrix();
            this.rig.joint(kind.key).enter();
            RiftLight.halo(0.0, TIP[kind.ordinal()], 0.0, 10.0F + 8.0F * glow,
                    tool == ArtisanTool.IRON ? 0xFFA83C : LENS[kind.ordinal()], glow * light);
            GlStateManager.popMatrix();
        }
        RiftLight.end();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
        super.doRender(artisan, x, y, z, yaw, partial);
    }

    private static boolean touching(float t) {
        float beat = t % EntityMechanistArtisan.WORK_CYCLE;
        return beat > EntityMechanistArtisan.WORK_TOUCH - 3 && beat < EntityMechanistArtisan.WORK_TOUCH + 9;
    }

    private void dress(RiftKind mine, boolean hot, boolean lit) {
        for (RiftKind kind : RiftKind.values()) {
            boolean other = kind != mine;
            this.rig.joint("lens_" + kind.key).hidden = other || !lit;
            this.rig.joint(kind.key).hidden = other;
            this.rig.joint(kind.key + "_cold").hidden = other || hot;
            this.rig.joint(kind.key + "_hot").hidden = other || !hot;
        }
        this.rig.joint("lens_off").hidden = lit;
    }

    /** Шаг тяжёлый: нога доходит до места и ненадолго замирает. */
    private void walk(EntityMechanistArtisan artisan, float age, float partial, float turn, float dead) {
        float amount = Math.min(1.0F, 2.6F * RiftLight.lerp(artisan.prevLimbSwingAmount,
                artisan.limbSwingAmount, partial)) * (1.0F - dead);
        float swing = MathHelper.sin((artisan.limbSwing - artisan.limbSwingAmount * (1.0F - partial)) * 0.95F);
        float step = MathHelper.clamp(swing * 1.6F, -1.0F, 1.0F) * amount;
        MeshRig.Joint body = this.rig.joint("body");
        body.y = -0.9F * Math.abs(step) + 0.12F * MathHelper.sin(age * 0.09F);
        body.rz = 2.0F * step;
        body.rx = -3.0F * amount;
        this.rig.joint("leg_r").rx = 26.0F * step + 4.0F;
        this.rig.joint("leg_l").rx = -26.0F * step + 4.0F;
        this.rig.joint("shin_r").rx = -8.0F - 26.0F * Math.max(0.0F, -step);
        this.rig.joint("shin_l").rx = -8.0F - 26.0F * Math.max(0.0F, step);
        this.rig.joint("apron").rx = 3.0F + 16.0F * Math.abs(step);
        this.pose("r", 16.0F - 8.0F * step, 0.0F, 5.0F, 50.0F);
        this.pose("l", 6.0F + 20.0F * step, 0.0F, -5.0F, 16.0F);
        this.rig.joint("reel").rx = dead > 0.0F ? 0.0F : age * 9.0F % 360.0F;
        float head = artisan.prevRotationYawHead + MathHelper.wrapDegrees(artisan.rotationYawHead
                - artisan.prevRotationYawHead) * partial;
        float nod = RiftLight.lerp(artisan.prevRotationPitch, artisan.rotationPitch, partial);
        this.rig.joint("head").ry = -MathHelper.clamp(MathHelper.wrapDegrees(head - turn), -60.0F, 60.0F);
        this.rig.joint("head").rx = -MathHelper.clamp(nod, -25.0F, 25.0F);
    }

    /** Плечо поднимает руку вперёд, локоть сгибает её ещё сильнее. */
    private void pose(String side, float lift, float turn, float open, float bend) {
        MeshRig.Joint arm = this.rig.joint("arm_" + side);
        arm.rx = lift;
        arm.ry = turn;
        arm.rz = open;
        this.rig.joint("fore_" + side).rx = bend;
    }

    /** Наклонился к машине и работает; левой рукой придерживает. */
    private void toil(ArtisanTool tool, float t) {
        float beat = t % EntityMechanistArtisan.WORK_CYCLE;
        float touch = EntityMechanistArtisan.WORK_TOUCH;
        float up = RiftLight.bump(beat, 2.0F, touch - 4.0F, touch - 3.0F, touch);
        float shake = touching(t) ? MathHelper.sin(t * 2.4F) : 0.0F;
        this.rig.joint("body").rx = -12.0F - 3.0F * (1.0F - up);
        this.rig.joint("head").rx = -14.0F;
        this.rig.joint("head").ry = 0.0F;
        this.pose("l", 38.0F, -8.0F, 0.0F, 42.0F);
        switch (tool) {
            case DRILL:
                this.pose("r", 34.0F + 14.0F * up + 2.0F * shake, 12.0F, 0.0F, 36.0F);
                this.pose("l", 40.0F + 14.0F * up + 2.0F * shake, -18.0F, 0.0F, 36.0F);
                break;
            case WAND:
                this.pose("r", 30.0F + 8.0F * up, 14.0F, 0.0F, 62.0F);
                this.rig.joint("wands").ry = 40.0F * MathHelper.sin(t * 0.16F);
                break;
            case LADLE:
                this.pose("r", 34.0F + 20.0F * up, 8.0F, 0.0F, 46.0F);
                this.rig.joint("foundry").rz = 24.0F * (1.0F - up);
                break;
            case SHOTGUN:   // обрез на весу, стучит левая рука
                this.pose("r", 26.0F, 16.0F, 0.0F, 62.0F);
                this.pose("l", 40.0F + 46.0F * up, -14.0F, 0.0F, 34.0F);
                break;
            default:
                this.pose("r", 34.0F + 10.0F * up + 1.2F * shake, 12.0F, 0.0F, 44.0F);
        }
    }

    private void mend(float t) {
        float down = RiftLight.bump(t, 0.0F, 6.0F, EntityMechanistArtisan.MEND_TICKS - 5.0F,
                EntityMechanistArtisan.MEND_TICKS);
        this.rig.joint("body").rx = -26.0F * down;
        this.rig.joint("head").rx = -16.0F * down;
        this.pose("r", 16.0F + 22.0F * down + 2.0F * MathHelper.sin(t * 2.4F), 8.0F, 4.0F, 50.0F - 26.0F * down);
        this.pose("l", 6.0F + 40.0F * down, -10.0F, -4.0F, 16.0F + 20.0F * down);
    }

    private void strike(ArtisanTool tool, float t) {
        float wind = RiftLight.ease(t, 0.0F, tool.hit - 4.0F);
        float go = RiftLight.ease(t, tool.hit - 2.5F, tool.hit + 0.5F);
        float back = 1.0F - RiftLight.ease(t, tool.hit + 6.0F, tool.end);
        float lift = wind * (1.0F - go);
        float hit = go * back;
        MeshRig.Joint body = this.rig.joint("body");
        MeshRig.Joint head = this.rig.joint("head");
        this.rig.joint("leg_r").rx = 4.0F - 16.0F * wind * back;
        this.rig.joint("leg_l").rx = 4.0F + 18.0F * wind * back;
        switch (tool) {
            case IRON:
                body.ry = -24.0F * lift + 18.0F * hit;
                body.rx = -10.0F * hit;
                this.pose("r", 16.0F - 46.0F * lift + 58.0F * hit, 0.0F, 5.0F, 50.0F + 44.0F * lift - 38.0F * hit);
                break;
            case DRILL:
                body.rx = 9.0F * lift - 24.0F * hit;
                this.pose("r", 16.0F + 108.0F * lift + 24.0F * hit, 14.0F * wind * back, 4.0F, 50.0F - 30.0F * wind * back);
                this.pose("l", 6.0F + 118.0F * lift + 38.0F * hit, -14.0F * wind * back, -4.0F, 16.0F);
                break;
            case WAND: {
                float kick = RiftLight.bump(t, tool.hit, tool.hit + 1.5F, tool.hit + 2.0F, tool.hit + 9.0F);
                float up = wind * back;
                body.ry = 8.0F * up;
                this.pose("r", 16.0F + 62.0F * up + 16.0F * kick, -6.0F * up, 5.0F, 50.0F - 38.0F * up);
                this.rig.joint("wands").ry = t * 24.0F * up;
                break;
            }
            case LADLE:
                body.ry = -30.0F * lift + 26.0F * hit;
                body.rx = -8.0F * hit;
                this.pose("r", 16.0F + 36.0F * (lift + hit), -26.0F * lift + 34.0F * hit, 5.0F, 50.0F - 24.0F * (lift + hit));
                this.rig.joint("foundry").rz = -50.0F * hit;
                break;
            default: {
                float kick = RiftLight.bump(t, tool.hit, tool.hit + 1.5F, tool.hit + 2.0F, tool.hit + 9.0F);
                float up = wind * back;
                body.rx = 6.0F * kick;
                this.pose("r", 16.0F + 60.0F * up + 18.0F * kick, 4.0F * up, 5.0F - 5.0F * up, 50.0F - 38.0F * up);
                this.pose("l", 6.0F + 60.0F * up + 12.0F * kick, -34.0F * up, -5.0F, 16.0F + 8.0F * up);
            }
        }
        head.ry -= body.ry;   // линза всё время смотрит на цель
    }

    /** Оседает на колени, руки опускаются, голова падает на грудь. */
    private void kneel(float down) {
        MeshRig.Joint body = this.rig.joint("body");
        body.y = -6.4F * down;
        body.rx = -22.0F * down;
        this.rig.joint("leg_r").rx = 18.0F * down;
        this.rig.joint("leg_l").rx = 30.0F * down;
        this.rig.joint("shin_r").rx = -8.0F - 84.0F * down;
        this.rig.joint("shin_l").rx = -8.0F - 92.0F * down;
        this.rig.joint("apron").rx = 40.0F * down;
        this.rig.joint("head").rx = -34.0F * down;
        this.pose("r", 16.0F + 24.0F * down, 0.0F, 8.0F, 50.0F - 10.0F * down);
        this.pose("l", 6.0F + 20.0F * down, 0.0F, -8.0F, 16.0F * (1.0F - down));
    }

    /**
     * Предупреждения рисуются отдельно от самих Мастеровых: тех, кто за спиной,
     * игра не рисует, а полоса от них проходит у игрока под ногами.
     */
    static void warnings(Entity eye, float partial) {
        for (Entity entity : eye.world.loadedEntityList) {
            if (!(entity instanceof EntityMechanistArtisan) || !entity.isEntityAlive()
                    || entity.getDistanceSq(eye) > 1600.0) {
                continue;
            }
            EntityMechanistArtisan artisan = (EntityMechanistArtisan) entity;
            float t = artisan.actionTicks + partial;
            if (artisan.action() == EntityMechanistArtisan.STRIKE && t < artisan.tool().hit + 4) {
                warning(artisan.tool(), LENS[artisan.kind().ordinal()],
                        along(artisan.lastTickPosX, artisan.posX, partial) - along(eye.lastTickPosX, eye.posX, partial),
                        along(artisan.lastTickPosY, artisan.posY, partial) - along(eye.lastTickPosY, eye.posY, partial),
                        along(artisan.lastTickPosZ, artisan.posZ, partial) - along(eye.lastTickPosZ, eye.posZ, partial),
                        t, artisan.course());
            }
        }
    }

    private static double along(double from, double to, float partial) {
        return from + (to - from) * partial;
    }

    /** На полу видно, куда придётся удар; за пятую долю секунды до него краска густеет. */
    private static void warning(ArtisanTool tool, int rgb, double x, double y, double z, float t, float turn) {
        float shown = RiftLight.ease(t, 1.0F, 6.0F) * (1.0F - RiftLight.ease(t, tool.hit, tool.hit + 4.0F));
        float strength = shown * (t > tool.hit - ArtisanTool.LOCK ? 0.95F : 0.5F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        RiftLight.begin();
        RiftLight.shine();
        if (tool.half == 0.0F) {
            Vec3d way = Vec3d.fromPitchYaw(0.0F, turn);
            float out = tool.reach * RiftLight.ease(t, 0.0F, 8.0F);
            RiftLight.beam(new Vec3d(0.0, 0.04, 0.0), new Vec3d(way.x * out, 0.04, way.z * out),
                    new Vec3d(0.0, 40.0, 0.0), 0.6, rgb, strength);
        } else {
            RiftLight.fan(0.03, tool.reach, turn, tool.half, rgb, 0.3F * strength, true);
            for (int side = -1; side <= 1; side += 2) {
                Vec3d edge = Vec3d.fromPitchYaw(0.0F, turn + side * tool.half).scale(tool.reach);
                RiftLight.beam(new Vec3d(0.0, 0.04, 0.0), new Vec3d(edge.x, 0.04, edge.z),
                        new Vec3d(0.0, 40.0, 0.0), 0.25, rgb, strength);
            }
            RiftLight.bind(RiftLight.WAVE);
            RiftLight.fan(0.04, tool.reach, turn, tool.half, rgb, strength, false);
            RiftLight.fan(0.05, tool.reach * Math.min(1.0F, t / tool.hit), turn, tool.half, 0xFFFFFF,
                    0.4F * shown, false);
        }
        RiftLight.end();
        GlStateManager.disableLighting();
        GlStateManager.popMatrix();
    }
}
