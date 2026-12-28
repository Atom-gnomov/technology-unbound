package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.client.model.BakedMesh;
import unboundtech.common.items.ItemFluxMachinegun;

/**
 * Флюкс-Пулемёт в руках (`flux_machinegun.md` §8). Лента висит сбоку и
 * укорачивается по остатку, ствол раскаляется и остывает, при перезарядке
 * крышка открывается и ленты меняются на глазах.
 *
 * Всё считается из NBT и времени мира, поэтому чужой пулемёт движется так же.
 */
@SideOnly(Side.CLIENT)
public class RenderFluxMachinegun extends TileEntityItemStackRenderer {

    /** Сетка в единицах 1/32 блока: дуло в -x, верх в +y. */
    private static final float UNIT = 1.0F / 32.0F;

    /** Одно звено на виду — четыре патрона. */
    private static final int ROUNDS_PER_LINK = 4;
    private static final int LINKS = 15;
    private static final int ICON_LINKS = 7;
    private static final float FEED_X = 1.0F;
    private static final float LINK_STEP = 2.05F;
    /** Места звеньев от приёмника вниз: y, z, наклон. Нулевое ещё внутри. */
    private static final float[][] CHAIN = chain();

    private static final float LID_X = -5.4F;
    private static final float LID_Y = 5.0F;
    private static final float LID_OPEN = 68.0F;

    private BakedMesh mesh;

    private static float[][] chain() {
        float[][] places = new float[LINKS + 3][];
        places[0] = new float[]{1.9F, 3.2F, 80.0F};
        float y = 2.2F;
        float z = 5.2F;
        float tilt = 62.0F;
        for (int i = 1; i < places.length; i++) {
            places[i] = new float[]{y, z, tilt};
            tilt = i == 1 ? tilt - 10.0F : Math.max(0.0F, tilt - 24.0F);
            y -= LINK_STEP * MathHelper.cos(tilt * 0.017453292F);
            z += LINK_STEP * MathHelper.sin(tilt * 0.017453292F);
        }
        return places;
    }

    @Override
    public void renderByItem(ItemStack stack, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (this.mesh == null) {
            this.mesh = new BakedMesh("weapon/flux_machinegun", "flux_machinegun");
        }
        boolean icon = PerspectiveCapture.context == ItemCameraTransforms.TransformType.GUI;
        boolean held = PerspectiveCapture.inHand() && mc.world != null;
        PerspectiveCapture.context = ItemCameraTransforms.TransformType.NONE;

        double now = held ? mc.world.getTotalWorldTime() + (double) partialTicks : 0.0;
        float since = held ? (float) ItemFluxMachinegun.sinceShot(stack, now) : 100.0F;
        int count = ItemFluxMachinegun.ammoCount(stack);
        boolean shot = count > 0 || ItemFluxMachinegun.heat(stack, now) > 0.0F;
        float kick = shot ? Math.max(0.0F, 1.0F - since / 4.0F) : 0.0F;
        kick *= kick;
        float heat = held ? ItemFluxMachinegun.heat(stack, now) / ItemFluxMachinegun.HEAT_TICKS : 0.0F;
        float reload = held && ItemFluxMachinegun.isReloading(stack, (long) now)
                ? MathHelper.clamp((float) ItemFluxMachinegun.reloadTime(stack, now)
                        / ItemFluxMachinegun.RELOAD_TICKS, 0.0F, 1.0F) : 0.0F;
        float open = ease(reload, 0.0F, 0.12F) * (1.0F - ease(reload, 0.84F, 0.95F));

        GlStateManager.pushMatrix();
        GlStateManager.translate(0.5F, 0.45F, 0.5F);
        GlStateManager.scale(UNIT, UNIT, UNIT);
        GlStateManager.enableCull();
        if (open > 0.0F) {
            // дулом вверх и приёмником к себе
            GlStateManager.rotate(-10.0F * open, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(14.0F * open, 1.0F, 0.0F, 0.0F);
        }
        if (kick > 0.0F) {
            // Каждый выстрел дёргает по-своему, но у всех зрителей одинаково.
            float jolt = MathHelper.sin(count * 2.4F);
            GlStateManager.translate(2.4F * kick, 0.0F, 0.5F * jolt * kick);
            GlStateManager.rotate(-1.8F * kick, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(1.6F * jolt * kick, 1.0F, 0.0F, 0.0F);
        }

        float bolt = Math.max(kick, ease(reload, 0.9F, 0.94F) * (1.0F - ease(reload, 0.96F, 1.0F)));
        this.drawMetal(mc, open, bolt);
        if (reload > 0.0F) {
            float drop = ease(reload, 0.14F, 0.4F);
            if (drop < 1.0F) {
                this.drawBelt(mc, stack, ItemFluxMachinegun.ammoType(stack), count, LINKS, 0.0F, 0.0F, drop);
            }
            float lift = 1.0F - ease(reload, 0.45F, 0.76F);
            if (lift < 1.0F) {
                this.drawBelt(mc, stack, ItemFluxMachinegun.reloadType(stack),
                        ItemFluxMachinegun.reloadCount(stack), LINKS, 0.0F, 0.0F, lift);
            }
        } else {
            float feed = shot ? Math.max(0.0F, 1.0F - since / 3.0F) : 0.0F;
            float sway = kick * 3.0F * MathHelper.sin((float) (now % 1000.0) * 1.7F);
            this.drawBelt(mc, stack, ItemFluxMachinegun.ammoType(stack), count,
                    icon ? ICON_LINKS : LINKS, feed, sway, 0.0F);
        }
        this.drawLight(mc, stack, count, heat, held && count >= 0 && shot && since < 1.6F ? kick : 0.0F, open);
        GlStateManager.popMatrix();
    }

    private void drawMetal(Minecraft mc, float open, float bolt) {
        mc.getTextureManager().bindTexture(this.mesh.texture);
        this.mesh.bone("body").draw(BakedMesh.SOLID);
        GlStateManager.pushMatrix();
        this.enterLid(open);
        this.mesh.bone("lid").draw(BakedMesh.SOLID);
        GlStateManager.popMatrix();
        GlStateManager.pushMatrix();
        GlStateManager.translate(7.0F + 4.2F * bolt, 3.1F, 4.0F);
        this.mesh.bone("bolt").draw(BakedMesh.SOLID);
        GlStateManager.popMatrix();
    }

    private void enterLid(float open) {
        GlStateManager.translate(LID_X, LID_Y, 0.0F);
        GlStateManager.rotate(LID_OPEN * open, 0.0F, 0.0F, 1.0F);
    }

    /**
     * @param feed  доля шага, на которую лента ещё не протянулась после выстрела
     * @param away  0 — на месте, 1 — уже упала или ещё не поднята
     */
    private void drawBelt(Minecraft mc, ItemStack stack, int type, int count, int limit,
                          float feed, float sway, float away) {
        if (count <= 0) {
            return;
        }
        int links = (count + ROUNDS_PER_LINK - 1) / ROUNDS_PER_LINK;
        float used = (links * ROUNDS_PER_LINK - count - feed) / ROUNDS_PER_LINK;
        links = Math.min(links, limit);
        float[] tint = AmmoTint.of(type);
        BakedMesh.Bone link = this.mesh.bone("link");
        BakedMesh.Bone head = this.mesh.bone("head");
        GlStateManager.pushMatrix();
        GlStateManager.translate(FEED_X, -26.0F * away * away, 3.0F * away);
        if (sway != 0.0F) {
            GlStateManager.translate(0.0F, 2.0F, 5.0F);
            GlStateManager.rotate(sway, 1.0F, 0.0F, 0.0F);
            GlStateManager.translate(0.0F, -2.0F, -5.0F);
        }
        for (int i = 0; i < links; i++) {
            float at = MathHelper.clamp(i + 1.0F - used, 0.0F, CHAIN.length - 1.001F);
            float[] from = CHAIN[(int) at];
            float[] to = CHAIN[(int) at + 1];
            float part = at - (int) at;
            GlStateManager.pushMatrix();
            GlStateManager.translate(0.0F, lerp(from[0], to[0], part), lerp(from[1], to[1], part));
            GlStateManager.rotate(-lerp(from[2], to[2], part), 1.0F, 0.0F, 0.0F);
            mc.getTextureManager().bindTexture(this.mesh.texture);
            link.draw(BakedMesh.SOLID);
            GlStateManager.color(tint[0], tint[1], tint[2], 1.0F);
            mc.getTextureManager().bindTexture(this.mesh.glow);
            head.draw(BakedMesh.SOLID);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.popMatrix();
        }
        GlStateManager.popMatrix();
    }

    /** Окно на крышке, накал ствола и вспышка: светятся сами. */
    private void drawLight(Minecraft mc, ItemStack stack, int count, float heat, float flash, float open) {
        float[] tint = AmmoTint.of(ItemFluxMachinegun.ammoType(stack));
        float lastX = OpenGlHelper.lastBrightnessX;
        float lastY = OpenGlHelper.lastBrightnessY;
        mc.getTextureManager().bindTexture(this.mesh.glow);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        float lit = count > 0 ? 1.0F : 0.22F;
        GlStateManager.color(tint[0] * lit, tint[1] * lit, tint[2] * lit, 1.0F);
        GlStateManager.pushMatrix();
        this.enterLid(open);
        this.mesh.bone("window").draw(BakedMesh.GLOW);
        GlStateManager.popMatrix();
        if (heat > 0.02F) {
            GlStateManager.color(1.0F, 0.16F + 0.34F * heat, 0.05F + 0.05F * heat,
                    Math.min(1.0F, heat * 1.15F) * 0.95F);
            this.mesh.bone("heat").draw(BakedMesh.GLOW);
            GlStateManager.color(1.0F, 0.22F, 0.04F, 0.55F * heat * heat);
            this.mesh.bone("ribs").draw(BakedMesh.GLOW);   // рёбра греются последними
        }
        if (flash > 0.0F) {
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE);
            GlStateManager.depthMask(false);
            GlStateManager.color(0.5F + tint[0] * 0.5F, 0.4F + tint[1] * 0.5F,
                    0.25F + tint[2] * 0.6F, 0.85F * flash);
            GlStateManager.pushMatrix();
            GlStateManager.rotate(count * 47.0F, 1.0F, 0.0F, 0.0F);
            this.mesh.bone("flash").draw(BakedMesh.GLOW);
            GlStateManager.popMatrix();
            GlStateManager.depthMask(true);
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        }
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lastX, lastY);
    }

    private static float lerp(float from, float to, float part) {
        return from + (to - from) * part;
    }

    /** Плавно от 0 до 1, пока p идёт от начала до конца. */
    private static float ease(float p, float start, float end) {
        float t = MathHelper.clamp((p - start) / (end - start), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
