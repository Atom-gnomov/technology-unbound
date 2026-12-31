package unboundtech.client.model;

import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BannerTextures;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityBanner;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import thaumcraft.api.aspects.Aspect;
import unboundtech.client.JetFlames;

/**
 * Нано-Таум: самурайский доспех из таумия поверх нано-костюма.
 *
 * ПНВ опускается на глаза, когда он включён и есть заряд, иначе откинут на лоб. Флаг за спиной
 * свёрнут, на бегу и верхом мачта выдвигается и он разворачивается. Из сопел
 * ранца в полёте бьют струи. В ножнах видна рукоять, пока сабля не в руке.
 *
 * Форма — {@code tools/gen_nano_armour.py}, здесь только движение.
 */
@SideOnly(Side.CLIENT)
public class ModelNanoThaumArmor extends ModelQuantumArmour {

    /** Где лежит свёрнутый флаг и на сколько поднимается (REST_Y, REST_Z, LIFT генератора). */
    private static final float REST_Y = 22.9F;
    private static final float REST_Z = 7.1F;
    private static final float LIFT = 18.6F;
    private static final float LOWER_LIFT = 9.0F;
    private static final int ROWS = 9;
    private static final float ROW = 1.5F;
    private static final float HALF_WIDTH = 3.5F;
    /** Скорость скакуна, с которой флаг поднимается, блоков за тик. */
    private static final double GALLOP = 0.12;

    private static final ResourceLocation THAUM_BANNER =
            new ResourceLocation("thaumcraft", "textures/models/banner_blank.png");
    private static final ResourceLocation CULTIST_BANNER =
            new ResourceLocation("thaumcraft", "textures/models/banner_cultist.png");

    /** Полотнище по меткам предмета: разбирать узор каждый кадр дорого. */
    private static final class Flag {
        /** Обычный флаг; {@code null} у вымпела Таумкрафта. */
        @Nullable
        private TileEntityBanner vanilla;
        private ResourceLocation cloth;
        private int tint = 0xFFFFFF;
        @Nullable
        private Aspect aspect;
        private float u0;
        private float u1;
        private float v0;
        private float v1;

        private Flag(ItemStack banner) {
            if (banner.getItem() instanceof ItemBanner) {
                this.vanilla = new TileEntityBanner();
                this.vanilla.setItemValues(banner, false);
                this.uv(1 / 64.0F, 21 / 64.0F, 1 / 64.0F, 41 / 64.0F);
                return;
            }
            NBTTagCompound tag = banner.getTagCompound();
            int dye = tag != null && tag.hasKey("color") ? tag.getByte("color") : -1;
            if (dye >= 0 && dye < ItemDye.DYE_COLORS.length) {
                this.tint = ItemDye.DYE_COLORS[dye];
            }
            this.aspect = tag != null && !tag.getString("aspect").isEmpty()
                    ? Aspect.getAspect(tag.getString("aspect")) : null;
            this.cloth = dye < 0 && this.aspect == null ? CULTIST_BANNER : THAUM_BANNER;
            this.uv(1 / 128.0F, 15 / 128.0F, 1 / 64.0F, 29 / 64.0F);
        }

        private void uv(float left, float right, float top, float bottom) {
            this.u0 = left;
            this.u1 = right;
            this.v0 = top;
            this.v1 = bottom;
        }

        /** Ваниль выбрасывает узор из памяти, если его не спрашивать каждый кадр. */
        @Nullable
        private ResourceLocation texture() {
            return this.vanilla == null ? this.cloth : BannerTextures.BANNER_DESIGNS.getResourceLocation(
                    this.vanilla.getPatternResourceLocation(), this.vanilla.getPatternList(),
                    this.vanilla.getColorList());
        }
    }

    private final Map<NBTTagCompound, Flag> flags = new WeakHashMap<>();
    private int burns;
    private boolean engine;
    private boolean sheathed;
    private boolean nightVision;
    @Nullable
    private Flag flag;
    private boolean glint;

    public ModelNanoThaumArmor() {
        super("nano_thaum_armor");
    }

    /**
     * @param jetBurns  счётчик тактов ранца, меняется, пока он работает
     * @param hasEngine включён ли ранец
     * @param banner    метка флага на нагруднике или {@code null}
     */
    public void prepare(EntityEquipmentSlot armourSlot, boolean hasPower, boolean lampsOn,
                        boolean nightVisionOn, boolean hasEngine, boolean sabre, int jetBurns,
                        @Nullable NBTTagCompound banner) {
        this.prepare(armourSlot, hasPower, lampsOn);
        this.burns = jetBurns;
        this.nightVision = nightVisionOn;
        this.engine = hasEngine;
        this.sheathed = sabre;
        this.flag = banner == null ? null
                : this.flags.computeIfAbsent(banner, tag -> new Flag(new ItemStack(tag)));
    }

    // ================= носитель =================

    @Override
    protected void moved(Entity entity, Motion m, float dt) {
        m.goggles = approach(m.goggles, this.powered && this.nightVision ? 1.0F : 0.0F, dt * 0.09F);
        Entity body = entity.isRiding() ? entity.getRidingEntity() : entity;
        double speed = Math.hypot(body.posX - body.prevPosX, body.posZ - body.prevPosZ);
        boolean runs = body == entity ? entity.isSprinting() : speed > GALLOP;
        m.runTicks = runs ? 8.0F : m.runTicks - dt;   // короткая заминка флаг не роняет
        m.flag = approach(m.flag, m.runTicks > 0.0F ? 1.0F : 0.0F, dt * 0.07F);
        m.wind = approach(m.wind, (float) Math.min(1.0, speed / 0.30), dt * 0.06F);

        // Клавиши чужого игрока клиенту неизвестны, а метка его нагрудника известна.
        boolean fires = m.lastBurns != this.burns && m.lastBurns != -1000 || entity instanceof EntityPlayer
                && ((EntityPlayer) entity).capabilities.isFlying;
        m.lastBurns = this.burns;
        m.jetTicks = fires && this.powered && this.engine && m.airTicks > 1 ? 5.0F : m.jetTicks - dt;
        m.jet = approach(m.jet, m.jetTicks > 0.0F && m.airTicks > 0 ? 1.0F : 0.0F, dt * 0.22F);
    }

    // ================= детали =================

    @Override
    protected void drawPass(int pass, float scale) {
        this.glint = pass == BakedMesh.SOLID && GL11.glGetInteger(GL11.GL_DEPTH_FUNC) == GL11.GL_EQUAL;
        if (pass != BakedMesh.SOLID) {
            GlStateManager.color(1.0F, 1.0F, 1.0F,
                    this.openness() * (0.90F + 0.10F * wave(this.time * 0.10F)));
        }
        for (BakedMesh.Bone bone : this.mesh().bones) {
            if (bone.slot != this.slot || !bone.has(pass) || isFlag(bone.name)
                    || bone.name.equals("sabre") && !this.sheathed) {
                continue;
            }
            this.enterPart(bone.part, follow(bone.name), scale);
            this.pose(bone);
            bone.draw(pass);
            this.leavePart();
        }
        if (this.slot == 1) {
            this.enterPart(1, 1.0F, scale);
            this.drawFlag(pass);
            this.leavePart();
            // Не вместе с лампами: на исходе заряда они мигают, а ранец тянет ровно.
            if (pass == BakedMesh.SOLID && !this.glint && !outlining()
                    && this.motion.jet > 0.01F) {
                this.deferJets(scale);
            }
        }
    }

    private static boolean isFlag(String name) {
        return name.startsWith("cloth") || name.startsWith("mast")
                || name.equals("yard") || name.equals("roll");
    }

    /** Наплечники и юбка висят на шнурах и отстают от руки и ноги. */
    private static float follow(String name) {
        return name.startsWith("sode") ? 0.55F : name.startsWith("kusazuri") ? 0.85F : 1.0F;
    }

    private void pose(BakedMesh.Bone bone) {
        float e = smooth(this.openness());
        GlStateManager.translate(bone.dock[0], bone.dock[1], bone.dock[2]);
        float rx = lerp(bone.dock[3], bone.fly[3],
                bone.name.equals("nvg") ? smooth(this.motion.goggles) : e);
        float ry = 0.0F;
        float rz = 0.0F;
        float side = bone.name.endsWith("_l") ? 1.0F : -1.0F;
        if (bone.name.startsWith("sode")) {
            // Край отходит наружу: в воздухе сильнее, на бегу хлопает.
            rz = side * (1.2F + 1.2F * wave(this.time * 0.08F) + 16.0F * smooth(this.motion.air)
                    + this.motion.walk * (4.0F + 3.0F * wave(this.time * 0.65F)));
        } else if (bone.name.startsWith("jet")) {
            rx = this.gimbal();
            rz = side * 7.0F * this.motion.jet;
        } else if (bone.name.equals("saya") || bone.name.equals("sabre")) {
            rx += this.isRiding ? -12.0F : this.motion.walk * 4.0F * wave(this.time * 0.65F)
                    - 10.0F * smooth(this.motion.air);
            ry = 5.0F + this.motion.walk * 2.0F * wave(this.time * 0.65F + 1.0F);
        }
        GlStateManager.rotate(rz, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(ry, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(rx, 1.0F, 0.0F, 0.0F);
    }

    /** Сопла отклоняются назад, когда носитель летит вперёд. */
    private float gimbal() {
        return -26.0F * this.motion.wind * this.motion.jet;
    }

    // ================= флаг =================

    private void drawFlag(int pass) {
        float up = smooth(this.motion.flag * 1.6F);           // сперва мачта
        float open = smooth((this.motion.flag - 0.35F) / 0.65F);   // потом ткань
        this.stand("mast0", 17.9F + LOWER_LIFT * up, 1.0F, pass);
        this.stand("mast1", 17.9F + LIFT * up, 1.0F, pass);
        this.stand("yard", REST_Y + LIFT * up, 1.0F, pass);
        boolean own = this.flag != null;
        if (own && pass != BakedMesh.SOLID) {
            return;   // чужое полотнище не светится
        }
        ResourceLocation art = own ? this.flag.texture() : null;
        if (own && art == null) {
            return;   // узор ещё собирается
        }
        if (own) {
            this.bind(art, this.flag.tint);
        }
        float roll = lerp(1.0F, 0.3F, open);
        if (own) {
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, REST_Y + LIFT * up, REST_Z);
            GlStateManager.scale(1.0F, roll, roll);
            this.drawRoll(this.flag);
            GlStateManager.popMatrix();
        } else {
            this.stand("roll", REST_Y + LIFT * up, roll, pass);
        }
        if (open > 0.0F) {
            this.hang(REST_Y - 0.3F + LIFT * up, open, i -> {
                if (own) {
                    this.strip(this.flag, i);
                } else {
                    this.mesh().bone("cloth" + i).draw(pass);
                }
            });
            if (own && this.flag.aspect != null && !this.glint) {
                this.drawAspect(REST_Y - 0.3F + LIFT * up, open);
            }
        }
        if (own) {
            this.bind(this.mesh().texture, 0xFFFFFF);
        }
    }

    private interface Row {
        void draw(int index);
    }

    private void stand(String name, float y, float thick, int pass) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, y, REST_Z);
        GlStateManager.scale(1.0F, thick, thick);
        this.mesh().bone(name).draw(pass);
        GlStateManager.popMatrix();
    }

    /** Полосы ткани висят цепочкой, каждая на нижнем крае прошлой; волна бежит вниз. */
    private void hang(float top, float open, Row row) {
        float wind = this.motion.wind;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, top, REST_Z);
        for (int i = 0; i < ROWS; i++) {
            float shown = MathHelper.clamp(open * ROWS - i, 0.0F, 1.0F);
            if (shown <= 0.0F) {
                break;
            }
            float bend = i == 0 ? 6.0F + 22.0F * wind : 1.0F + 4.0F * wind;
            float ripple = (2.0F + 9.0F * wind) * wave(this.time * (0.12F + 0.33F * wind) - i * 0.9F);
            GlStateManager.rotate(-bend - (i == 0 ? 0.4F : 1.0F) * ripple, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(0.8F * wind * wave(this.time * 0.21F + i), 0.0F, 0.0F, 1.0F);
            GlStateManager.pushMatrix();
            GlStateManager.scale(1.0F, shown, 1.0F);
            row.draw(i);
            GlStateManager.popMatrix();
            GlStateManager.translate(0.0F, -ROW * shown, 0.0F);
        }
        GlStateManager.popMatrix();
    }

    /** Блеск чар рисуется своей текстурой, поэтому здесь её не трогаем. */
    private void bind(ResourceLocation art, int tint) {
        if (!this.glint) {
            Minecraft.getMinecraft().getTextureManager().bindTexture(art);
            GlStateManager.color((tint >> 16 & 255) / 255.0F, (tint >> 8 & 255) / 255.0F,
                    (tint & 255) / 255.0F, 1.0F);
        }
    }

    private void strip(Flag f, int i) {
        float top = lerp(f.v0, f.v1, i / (float) ROWS);
        float bottom = lerp(f.v0, f.v1, (i + 1) / (float) ROWS);
        sheet(HALF_WIDTH, 0.0F, -ROW, 0.15F, f.u0, f.u1, top, bottom);
    }

    /** Лоскут с двух сторон; на обеих узор читается слева направо. */
    private static void sheet(float half, float top, float bottom, float depth,
                              float u0, float u1, float v0, float v1) {
        GlStateManager.glBegin(GL11.GL_QUADS);
        for (int face = -1; face <= 1; face += 2) {
            GL11.glNormal3f(0.0F, 0.0F, face);
            // зритель перед лицом (z < 0) видит +x справа от себя, как и на эскизе
            float left = face * half;
            GL11.glTexCoord2f(u0, v0);
            GL11.glVertex3f(left, top, face * depth);
            GL11.glTexCoord2f(u0, v1);
            GL11.glVertex3f(left, bottom, face * depth);
            GL11.glTexCoord2f(u1, v1);
            GL11.glVertex3f(-left, bottom, face * depth);
            GL11.glTexCoord2f(u1, v0);
            GL11.glVertex3f(-left, top, face * depth);
        }
        GlStateManager.glEnd();
    }

    private void drawRoll(Flag f) {
        float v = lerp(f.v0, f.v1, 0.14F);
        for (int i = 0; i < 2; i++) {
            sheet(HALF_WIDTH + 0.05F, 0.8F, -0.8F, 0.8F, f.u0, f.u1, f.v0, v);
            GlStateManager.rotate(90.0F, 1.0F, 0.0F, 0.0F);
        }
    }

    /** Символ аспекта на вымпеле Таумкрафта: квадрат, разрезанный по тем же полосам. */
    private void drawAspect(float top, float open) {
        final float half = 2.4F;
        final float from = 3.2F;
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        this.bind(this.flag.aspect.getImage(), 0xFFFFFF);
        this.hang(top, open, i -> {
            float a = Math.max(i * ROW, from);
            float b = Math.min((i + 1) * ROW, from + 2 * half);
            if (a < b) {
                sheet(half, i * ROW - a, i * ROW - b, 0.19F, 0.0F, 1.0F,
                        (a - from) / (2 * half), (b - from) / (2 * half));
            }
        });
        GlStateManager.disableBlend();
    }

    // ================= свет =================

    @Override
    protected void drawLight(float scale) {
        float e = this.openness();
        if (this.slot == 0) {
            this.enterPart(0, 1.0F, scale);
            halo(0.0, 28.4, -8.6, 9.0F, 0.26F, 0.95F, 0.33F, 0.26F * smooth(this.motion.goggles));
            this.leavePart();
        }
    }

    private void deferJets(float scale) {
        final float power = this.motion.jet;
        for (int k = -1; k <= 1; k += 2) {
            final float now = this.time + k;
            this.enterPart(1, 1.0F, scale);
            GlStateManager.translate(3.2F * k, 16.0F, 4.1F);
            GlStateManager.rotate(k * 7.0F * power, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(this.gimbal(), 1.0F, 0.0F, 0.0F);
            GlStateManager.translate(0.0F, -1.9F, 0.0F);
            JetFlames.defer(this.mesh().glow, () -> drawJet(power, now));
            this.leavePart();
        }
    }

    /** Струя: широкий зелёный факел, белая сердцевина и сгустки, бегущие вниз. */
    private static void drawJet(float power, float time) {
        float flicker = 0.88F + 0.08F * wave(time * 2.3F) + 0.04F * wave(time * 5.1F);
        float length = 19.0F * power * flicker;
        plume(1.5F, length, 0.20F, 0.95F, 0.30F, 0.62F * power);
        plume(0.75F, length * 0.55F, 0.85F, 1.0F, 0.80F, 0.95F * power);
        halo(0.0, -0.4, 0.0, 7.0F * power, 0.30F, 1.0F, 0.42F, 0.75F * power);
        for (int i = 0; i < 3; i++) {
            float at = (i + time * 0.35F) / 3.0F;
            at -= (float) Math.floor(at);
            halo(0.0, -length * at, 0.0, 4.6F * (1.0F - 0.6F * at), 0.40F, 1.0F, 0.50F,
                    0.55F * power * (1.0F - at));
        }
    }

    /** Две скрещённые полосы, которые расширяются у сопла и сходят на нет. */
    private static void plume(float width, float length, float r, float g, float b, float a) {
        final int steps = 7;
        GlStateManager.glBegin(GL11.GL_QUADS);
        for (int plane = 0; plane < 2; plane++) {
            for (int i = 0; i < steps; i++) {
                for (int c = 0; c < 4; c++) {
                    float t = (i + (c == 1 || c == 2 ? 1 : 0)) / (float) steps;
                    float w = width * (0.8F + 0.9F * t) * (1.0F - t * t) * (c >= 2 ? 1 : -1);
                    GL11.glColor4f(r, g, b, a * (1.0F - t) * (1.0F - t));
                    GL11.glTexCoord2f(476.0F / 512.0F, 482.0F / 512.0F);
                    GL11.glVertex3f(plane == 0 ? w : 0.0F, -length * t, plane == 0 ? 0.0F : w);
                }
            }
        }
        GlStateManager.glEnd();
        GlStateManager.resetColor();   // красили мимо менеджера
    }
}
