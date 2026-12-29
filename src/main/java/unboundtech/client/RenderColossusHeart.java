package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.client.model.BakedMesh;

/** Сердце Колосса: три разомкнутых кольца вращаются вразнобой, середина бьётся раз в две секунды. */
@SideOnly(Side.CLIENT)
public class RenderColossusHeart extends TileEntityItemStackRenderer {

    private static final float UNIT = 1.0F / 22.0F;
    private static final float[][] AXES = {{0.2F, 1.0F, 0.1F}, {1.0F, 0.3F, 0.0F}, {0.5F, 0.6F, 0.7F}};
    private static final float[] SPEED = {2.6F, -1.9F, 1.3F};

    private BakedMesh mesh;

    @Override
    public void renderByItem(ItemStack stack, float partial) {
        if (this.mesh == null) {
            this.mesh = new BakedMesh("rift/colossus_heart", "rift/colossus_heart");
        }
        float time = Minecraft.getSystemTime() % 720_000L / 50.0F;
        float beat = Math.max(0.0F, MathHelper.sin(time * 0.157F));
        beat *= beat * beat;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.5F, 0.5F, 0.5F);
        GlStateManager.scale(UNIT, UNIT, UNIT);
        GlStateManager.enableRescaleNormal();
        Minecraft.getMinecraft().getTextureManager().bindTexture(this.mesh.texture);
        this.parts(BakedMesh.SOLID, time, beat);
        RiftLight.begin();
        RiftLight.bind(this.mesh.glow);
        this.parts(BakedMesh.GLOW, time, beat);
        RiftLight.shine();
        RiftLight.halo(0.0, 0.0, 0.0, 22.0F + 8.0F * beat, 0x4FD0F0, 0.3F + 0.45F * beat);
        RiftLight.end();
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }

    private void parts(int pass, float time, float beat) {
        GlStateManager.pushMatrix();
        float swell = 1.0F + 0.09F * beat;
        GlStateManager.scale(swell, swell, swell);
        GlStateManager.rotate(time * 0.8F, 0.0F, 1.0F, 0.0F);
        this.mesh.bone("shell").draw(pass);
        this.mesh.bone("glow").draw(pass);
        GlStateManager.popMatrix();
        for (int i = 0; i < 3; i++) {
            GlStateManager.pushMatrix();
            GlStateManager.rotate(time * SPEED[i] + 70.0F * i, AXES[i][0], AXES[i][1], AXES[i][2]);
            this.mesh.bone("ring" + i).draw(pass);
            GlStateManager.popMatrix();
        }
    }
}
