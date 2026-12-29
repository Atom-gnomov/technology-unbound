package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.client.model.BakedMesh;
import unboundtech.common.tiles.TileRiftPress;

/** Головка пресса и шток, на котором она висит. */
@SideOnly(Side.CLIENT)
public class TESRRiftPress extends TileEntitySpecialRenderer<TileRiftPress> {

    private static final float UNIT = 1.0F / 16.0F;

    private BakedMesh mesh;

    public static void register() {
        ClientRegistry.bindTileEntitySpecialRenderer(TileRiftPress.class, new TESRRiftPress());
    }

    @Override
    public void render(TileRiftPress press, double x, double y, double z, float partial,
                       int destroyStage, float alpha) {
        if (press.getWorld() == null) {
            return;
        }
        if (this.mesh == null) {
            this.mesh = new BakedMesh("rift/rift_press", "rift/rift_press");
        }
        float drop = press.drop(partial);
        // Сам блок замурован в потолке, света в нём нет: берём свет под ним.
        int light = press.getWorld().getCombinedLight(press.getPos().down(), 0);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light % 65536,
                light / 65536);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y - drop, z + 0.5);
        GlStateManager.enableRescaleNormal();
        RenderHelper.enableStandardItemLighting();
        GlStateManager.scale(UNIT, UNIT, UNIT);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        RiftLight.bind(this.mesh.texture);
        this.mesh.bone("head").draw(BakedMesh.SOLID);
        for (int i = 0; i < drop; i++) {
            this.mesh.bone("rod").draw(BakedMesh.SOLID);
            GlStateManager.translate(0.0F, 16.0F, 0.0F);
        }
        GlStateManager.disableRescaleNormal();
        GlStateManager.popMatrix();
    }
}
