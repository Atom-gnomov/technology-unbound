package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.client.model.BakedMesh;
import unboundtech.common.items.ItemDisintegrator;

/**
 * Дезинтегратор. Сердце в клетке показывает заряд: вращается, пока энергии
 * хватает на выстрел, раскручивается после выстрела и стоит тёмным без неё.
 */
@SideOnly(Side.CLIENT)
public class RenderDisintegrator extends TileEntityItemStackRenderer {

    private static final float UNIT = 1.0F / 32.0F;
    private static final float HEART_X = -1.7F;
    private static final float HEART_SCALE = 0.52F;
    private static final double SPIN = 9.0;
    private static final int LAMPS = 5;
    private static final int LIGHT = 0xE6F6FF;

    private BakedMesh mesh;
    private BakedMesh heart;

    @Override
    public void renderByItem(ItemStack stack, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (this.mesh == null) {
            this.mesh = new BakedMesh("weapon/disintegrator", "disintegrator");
            this.heart = new BakedMesh("rift/colossus_heart", "rift/colossus_heart");
        }
        boolean held = PerspectiveCapture.inHand() && mc.world != null;
        PerspectiveCapture.context = ItemCameraTransforms.TransformType.NONE;
        double now = mc.world == null ? 0.0 : mc.world.getTotalWorldTime() + (double) partialTicks;
        double charge = ItemDisintegrator.charge(stack);
        boolean live = charge >= ItemDisintegrator.SHOT_COST;
        double since = ItemDisintegrator.sinceShot(stack, now);
        float ready = live ? (float) Math.min(1.0, since / ItemDisintegrator.RELOAD_TICKS) : 0.0F;
        float kick = held && since < 6.0 ? 1.0F - (float) since / 6.0F : 0.0F;
        kick *= kick;

        GlStateManager.pushMatrix();
        GlStateManager.translate(0.5F, 0.45F, 0.5F);
        GlStateManager.scale(UNIT, UNIT, UNIT);
        GlStateManager.enableCull();
        GlStateManager.enableRescaleNormal();
        if (kick > 0.0F) {
            GlStateManager.translate(6.0F * kick, 0.0F, 0.0F);
            GlStateManager.rotate(-7.0F * kick, 0.0F, 0.0F, 1.0F);
        }
        mc.getTextureManager().bindTexture(this.mesh.texture);
        this.mesh.bone("body").draw(BakedMesh.SOLID);
        mc.getTextureManager().bindTexture(this.heart.texture);
        double turn = live ? spin(since) : 0.0;
        this.drawHeart(BakedMesh.SOLID, turn);

        RiftLight.begin();
        if (live) {
            RiftLight.bind(this.heart.glow);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 0.35F + 0.65F * ready);
            this.drawHeart(BakedMesh.GLOW, turn);
        }
        RiftLight.bind(this.mesh.glow);
        float ring = 0.12F + 0.88F * ready * ready;
        GlStateManager.color(0.85F * ring, 0.95F * ring, ring, 1.0F);
        this.mesh.bone("throat").draw(BakedMesh.GLOW);
        int lit = (int) Math.ceil(LAMPS * charge / ItemDisintegrator.CAPACITY - 1.0E-6);
        for (int i = 0; i < LAMPS; i++) {
            float lamp = i < lit ? 1.0F : 0.14F;
            GlStateManager.color(0.8F * lamp, 0.94F * lamp, lamp, 1.0F);
            GlStateManager.pushMatrix();
            GlStateManager.translate(9.5F + 2.0F * i, 0.0F, 0.0F);
            this.mesh.bone("lamp").draw(BakedMesh.GLOW);
            GlStateManager.popMatrix();
        }
        if (live) {
            RiftLight.shine();
            RiftLight.halo(HEART_X, 0.0, 0.0, 15.0F, LIGHT, 0.5F * ready);
            RiftLight.halo(-14.0, 0.0, 0.0, 15.0F, LIGHT, 0.3F * ready + 0.7F * kick);
        }
        RiftLight.end();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }

    /** Угол: за перезарядку скорость растёт от нуля, потом держится, и рывка нет. */
    private static double spin(double since) {
        double full = ItemDisintegrator.RELOAD_TICKS;
        double run = since < full ? since * since / (2.0 * full) : since - full / 2.0;
        return run * SPIN % 360.0;
    }

    private void drawHeart(int pass, double turn) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(HEART_X, 0.0F, 0.0F);
        GlStateManager.scale(HEART_SCALE, HEART_SCALE, HEART_SCALE);
        GlStateManager.rotate((float) turn, 1.0F, 0.0F, 0.0F);
        this.heart.bone("shell").draw(pass);
        this.heart.bone("glow").draw(pass);
        this.heart.bone("ring0").draw(pass);
        GlStateManager.popMatrix();
    }
}
