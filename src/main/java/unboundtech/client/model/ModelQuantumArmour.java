package unboundtech.client.model;

import java.nio.FloatBuffer;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/**
 * Общее у Нано-Таума и двух путей Квант-Гибридной брони: сетка из {@link BakedMesh},
 * проходы рисования и состояние носителя.
 *
 * Детали стоят в координатах эскиза (воксели, y вверх, ступни в нуле).
 * {@link #enterPart} ставит матрицу на часть тела, дальше числа совпадают с
 * числами эскиза.
 */
@SideOnly(Side.CLIENT)
abstract class ModelQuantumArmour extends ModelBiped {

    private static final float DEGREES = 180.0F / (float) Math.PI;
    /** Мягкое пятно и полоска нити в атласе свечения. */
    private static final float SPOT = 480.0F / 512.0F;
    private static final float THREAD_U = 476.0F / 512.0F;
    private static final float THREAD_V = 482.0F / 512.0F;
    private static final FloatBuffer HALO_MATRIX = GLAllocation.createDirectFloatBuffer(16);

    /** Плавные величины носителя; каждая 0..1. */
    static final class Motion {
        float last = Float.NaN;
        /** Раскрытие: 0 — без заряда, 1 — под током. У каждого предмета модель своя. */
        float open;
        /** ПНВ: 0 — поднят на лоб, 1 — на глазах. */
        float goggles;
        /** Бежит. */
        float walk;
        /** В воздухе дольше прыжка. */
        float air;
        /** Недавно ранен. */
        float hurt;
        /** Накопленный оборот в градусах: скорость меняется, угол не скачет. */
        float spin;
        float idleSpin;
        int airTicks;
        /** Квант-Ихор: 0 — закрытая ряса, 1 — раскрытые латы и крылья. */
        float unfold;
        private int seenTick;
        /** Нано-Таум: тяга ранца, поднятый флаг, ветер в лицо. */
        float jet;
        float flag;
        float wind;
        float jetTicks;
        float runTicks;
        /** Счётчик тактов ранца в прошлый раз; -1000 — ещё не видели. */
        int lastBurns = -1000;
    }

    private final Map<Entity, Motion> motions = new WeakHashMap<>();
    private final String meshName;
    private BakedMesh mesh;
    @Nullable
    private ModelBiped wearer;

    protected int slot;
    protected boolean powered;
    /** Горят ли огни прямо сейчас: на исходе заряда мигают. */
    protected boolean lit;
    protected float time;
    protected Motion motion;

    ModelQuantumArmour(String meshName) {
        super(0.0F);
        this.meshName = meshName;
    }

    /** Сетка читается при первом показе: к этому времени ресурсы уже загружены. */
    protected final BakedMesh mesh() {
        if (this.mesh == null) {
            this.mesh = new BakedMesh("armor/" + this.meshName, "armor/" + this.meshName);
            this.meshLoaded();
        }
        return this.mesh;
    }

    protected void meshLoaded() {
    }

    public void prepare(EntityEquipmentSlot armourSlot, boolean hasPower, boolean lampsOn) {
        this.slot = 3 - armourSlot.getIndex();
        this.powered = hasPower;
        this.lit = lampsOn;
    }

    // ================= рисование =================

    @Override
    public void setModelAttributes(ModelBase source) {
        super.setModelAttributes(source);
        this.wearer = source instanceof ModelBiped ? (ModelBiped) source : null;
    }

    /** Зомби тянет руки, у стойки своя поза: броня повторяет носителя, а не считает заново. */
    private void copyPose() {
        if (this.wearer != null) {
            copyModelAngles(this.wearer.bipedHead, this.bipedHead);
            copyModelAngles(this.wearer.bipedBody, this.bipedBody);
            copyModelAngles(this.wearer.bipedRightArm, this.bipedRightArm);
            copyModelAngles(this.wearer.bipedLeftArm, this.bipedLeftArm);
            copyModelAngles(this.wearer.bipedRightLeg, this.bipedRightLeg);
            copyModelAngles(this.wearer.bipedLeftLeg, this.bipedLeftLeg);
        }
    }

    /** Один проход; нужный атлас и смешивание уже включены. */
    protected abstract void drawPass(int pass, float scale);

    /** Ореолы и нити: атлас свечения, сложение цветов. */
    protected abstract void drawLight(float scale);

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                       float netHeadYaw, float headPitch, float scale) {
        this.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch,
                scale, entity);
        this.copyPose();
        this.time = ageInTicks;
        this.motion = this.track(entity, limbSwingAmount, ageInTicks);
        BakedMesh parts = this.mesh();
        // Блеск чар ваниль рисует повтором с depthFunc(EQUAL) и своей текстурой.
        boolean glint = GL11.glGetInteger(GL11.GL_DEPTH_FUNC) == GL11.GL_EQUAL;

        GlStateManager.pushMatrix();
        if (!this.isChild && entity != null && entity.isSneaking()) {
            GlStateManager.translate(0.0F, 0.2F, 0.0F);   // как ModelBiped.render
        }
        GlStateManager.enableNormalize();
        if (!glint) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(parts.texture);
        }
        this.drawPass(BakedMesh.SOLID, scale);
        if (!glint && !outlining() && this.lit && this.openness() > 0.01F) {
            this.drawLit(parts, scale);
        }
        GlStateManager.disableNormalize();
        GlStateManager.popMatrix();
    }

    /** Проход контура у эффекта свечения: смешивание портит в нём силуэт, огни там не нужны. */
    static boolean outlining() {
        return GL11.glGetTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE) == GL13.GL_COMBINE
                && GL11.glGetTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB) == GL13.GL_CONSTANT;
    }

    private void drawLit(BakedMesh parts, float scale) {
        float lastX = OpenGlHelper.lastBrightnessX;
        float lastY = OpenGlHelper.lastBrightnessY;
        Minecraft.getMinecraft().getTextureManager().bindTexture(parts.glow);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004F);
        this.drawPass(BakedMesh.GLOW, scale);
        GlStateManager.depthMask(false);
        this.drawPass(BakedMesh.GHOST, scale);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE);
        this.drawLight(scale);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
    }

    // ================= носитель =================

    protected final float openness() {
        return this.motion.open;
    }

    /** Доля раскрытия с задержкой: детали трогаются одна за другой. */
    protected final float openness(float delay) {
        return smooth(this.openness() * (1.0F + delay) - delay);
    }

    /** Свои величины модели; {@code dt} — сколько тиков прошло с прошлого кадра. */
    protected void moved(Entity entity, Motion m, float dt) {
    }

    private Motion track(Entity entity, float limbSwingAmount, float now) {
        Motion m = this.motions.computeIfAbsent(entity, e -> new Motion());
        float dt = now - m.last;
        if (dt < 0.0F && dt > -2.0F) {
            return m;   // окно инвентаря уже нарисовало носителя на долю тика вперёд
        } else if (!(dt >= 0.0F && dt < 40.0F)) {   // первый показ или долго не видели
            m.open = this.powered ? 1.0F : 0.0F;
            dt = 0.0F;
        }
        m.open = approach(m.open, this.powered ? 1.0F : 0.0F, dt * 0.035F);
        if (dt > 0.0F) {
            if (entity.ticksExisted != m.seenTick) {
                m.seenTick = entity.ticksExisted;
                m.airTicks = entity.onGround || entity.isInWater() || entity.isRiding()
                        || entity instanceof EntityArmorStand
                        || entity instanceof EntityLivingBase
                        && ((EntityLivingBase) entity).isOnLadder()
                        ? 0 : m.airTicks + 1;
            }
            boolean flying = m.airTicks > 8 || entity instanceof EntityPlayer
                    && ((EntityPlayer) entity).capabilities.isFlying
                    || entity instanceof EntityLivingBase
                    && ((EntityLivingBase) entity).isElytraFlying();
            // Пока плиты раскрываются, угол стоит: его доля не должна прыгать
            // при переходе через полный оборот.
            float turn = m.open < 1.0F ? 0.0F : dt;
            m.spin = (m.spin + turn * (0.9F + 2.2F * m.air)) % 360.0F;
            m.idleSpin = (m.idleSpin + turn) % 3600.0F;
            m.air = approach(m.air, flying ? 1.0F : 0.0F, dt * 0.10F);
            m.walk = approach(m.walk, limbSwingAmount > 0.25F && !flying ? 1.0F : 0.0F, dt * 0.08F);
            m.hurt = entity instanceof EntityLivingBase
                    ? Math.max(m.hurt - dt * 0.08F, ((EntityLivingBase) entity).hurtTime / 10.0F) : 0.0F;
        }
        this.moved(entity, m, dt);
        m.last = now;
        return m;
    }

    static float approach(float value, float target, float step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    static float smooth(float t) {
        float c = MathHelper.clamp(t, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float wave(float phase) {
        return (float) Math.sin(phase);   // таблица ванили сбивается на больших углах
    }

    // ================= части тела =================

    private ModelRenderer part(int index) {
        switch (index) {
            case 0: case 6: return this.bipedHead;
            case 1: return this.bipedBody;
            case 2: return this.bipedRightArm;
            case 3: return this.bipedLeftArm;
            case 4: return this.bipedRightLeg;
            default: return this.bipedLeftLeg;
        }
    }

    /** Точка эскиза, вокруг которой поворачивается часть тела. */
    private static float pivotX(int part) {
        return part == 2 ? -5.0F : part == 3 ? 5.0F : part == 4 ? -1.9F : part == 5 ? 1.9F : 0.0F;
    }

    private static float pivotY(int part) {
        return part == 2 || part == 3 ? 22.0F : part == 4 || part == 5 ? 12.0F : 24.0F;
    }

    /**
     * Ставит матрицу на часть тела; дальше координаты эскиза.
     *
     * @param follow какую долю поворота части повторять: парящая плита
     *               отстаёт от руки, пристёгнутая идёт с ней целиком
     */
    protected final void enterPart(int index, float follow, float scale) {
        GlStateManager.pushMatrix();
        this.shrinkChild(index == 0 || index == 6, scale);
        ModelRenderer r = this.part(index);
        GlStateManager.translate(r.rotationPointX * scale, r.rotationPointY * scale,
                r.rotationPointZ * scale);
        boolean neck = index == 6;   // нимб стоит за головой, но не кивает вместе с ней
        float yaw = r.rotateAngleY * (neck ? 0.5F : follow);
        if (!neck && r.rotateAngleZ != 0.0F) {
            GlStateManager.rotate(r.rotateAngleZ * follow * DEGREES, 0.0F, 0.0F, 1.0F);
        }
        if (yaw != 0.0F) {
            GlStateManager.rotate(yaw * DEGREES, 0.0F, 1.0F, 0.0F);
        }
        if (!neck && r.rotateAngleX != 0.0F) {
            GlStateManager.rotate(r.rotateAngleX * follow * DEGREES, 1.0F, 0.0F, 0.0F);
        }
        GlStateManager.scale(scale, -scale, scale);
        GlStateManager.translate(-pivotX(index), -pivotY(index), 0.0F);
    }

    protected final void leavePart() {
        GlStateManager.popMatrix();
    }

    /** Координаты эскиза без привязки к части тела. */
    protected final void enterRoot(float scale) {
        GlStateManager.pushMatrix();
        this.shrinkChild(false, scale);
        GlStateManager.scale(scale, -scale, scale);
        GlStateManager.translate(0.0F, -24.0F, 0.0F);
    }

    /** Ребёнок вдвое меньше, а голова у него крупнее: как в ModelBiped.render. */
    private void shrinkChild(boolean head, float scale) {
        if (this.isChild) {
            float size = head ? 0.75F : 0.5F;
            GlStateManager.scale(size, size, size);
            GlStateManager.translate(0.0F, (head ? 16.0F : 24.0F) * scale, 0.0F);
        }
    }

    /** То же, что {@link #enterPart}, но считает точку: из части тела в корень. */
    protected final double[] toRoot(int index, float follow, double x, double y, double z) {
        ModelRenderer r = this.part(index);
        double px = x - pivotX(index);
        double py = pivotY(index) - y;
        double pz = z;
        double a = r.rotateAngleX * follow;
        double t = py * Math.cos(a) - pz * Math.sin(a);
        pz = py * Math.sin(a) + pz * Math.cos(a);
        py = t;
        a = r.rotateAngleY * follow;
        t = px * Math.cos(a) + pz * Math.sin(a);
        pz = -px * Math.sin(a) + pz * Math.cos(a);
        px = t;
        a = r.rotateAngleZ * follow;
        t = px * Math.cos(a) - py * Math.sin(a);
        py = px * Math.sin(a) + py * Math.cos(a);
        px = t;
        return new double[]{px + r.rotationPointX, 24.0 - (py + r.rotationPointY),
                pz + r.rotationPointZ};
    }

    // ================= свет =================

    /** Мягкий ореол лицом к зрителю; матрица стоит в координатах эскиза. */
    protected static void halo(double x, double y, double z, float size,
                               float r, float g, float b, float a) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        FloatBuffer m = HALO_MATRIX;
        m.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, m);
        float unit = MathHelper.sqrt(m.get(0) * m.get(0) + m.get(1) * m.get(1) + m.get(2) * m.get(2));
        for (int i = 0; i < 12; i++) {
            m.put(i, i % 5 == 0 ? unit : 0.0F);
        }
        GL11.glLoadMatrix(m);
        GlStateManager.color(r, g, b, a);
        GlStateManager.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < 4; i++) {
            float u = i == 1 || i == 2 ? 1.0F : 0.0F;
            float v = i >= 2 ? 1.0F : 0.0F;
            GL11.glTexCoord2f(lerp(SPOT, 1.0F, u), lerp(SPOT, 1.0F, v));
            GL11.glVertex3f((u - 0.5F) * size, (v - 0.5F) * size, 0.0F);
        }
        GlStateManager.glEnd();
        GlStateManager.popMatrix();
    }

    /** Нить из двух скрещённых полосок; по ней от начала к концу бежит яркий сгусток. */
    protected static void thread(double[] from, double[] to, float width, float runner,
                                 float r, float g, float b, float a) {
        final int pieces = 8;
        GlStateManager.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < pieces; i++) {
            float d = Math.abs((i + 0.5F) / pieces - runner);
            GlStateManager.color(r, g, b, a * (0.45F + 0.55F * Math.max(0.0F, 1.0F - 4.0F * d)));
            GL11.glColor4f(r, g, b, a * (0.45F + 0.55F * Math.max(0.0F, 1.0F - 4.0F * d)));
            for (int plane = 0; plane < 2; plane++) {
                double wx = plane == 0 ? 0.0 : width / 2;
                double wy = plane == 0 ? width / 2 : 0.0;
                for (int c = 0; c < 4; c++) {
                    double t = (i + (c == 1 || c == 2 ? 1 : 0)) / (double) pieces;
                    int side = c >= 2 ? 1 : -1;
                    GL11.glTexCoord2f(THREAD_U, THREAD_V);
                    GL11.glVertex3d(from[0] + (to[0] - from[0]) * t + wx * side,
                            from[1] + (to[1] - from[1]) * t + wy * side,
                            from[2] + (to[2] - from[2]) * t);
                }
            }
        }
        GlStateManager.glEnd();
    }
}
