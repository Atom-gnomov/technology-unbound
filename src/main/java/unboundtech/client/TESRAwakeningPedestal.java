package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.UTItems;
import unboundtech.common.tiles.TileAwakeningPedestal;

/** Искры висят над гнёздами пьедестала, а во время боя кружат над ним. */
@SideOnly(Side.CLIENT)
public class TESRAwakeningPedestal extends TileEntitySpecialRenderer<TileAwakeningPedestal> {

    private static final int VIOLET = 0xA858E8;

    public static void register() {
        ClientRegistry.bindTileEntitySpecialRenderer(TileAwakeningPedestal.class,
                new TESRAwakeningPedestal());
    }

    @Override
    public void render(TileAwakeningPedestal tile, double x, double y, double z, float partial,
                       int destroyStage, float alpha) {
        int sparks = tile.sparks();
        if (sparks == 0 || tile.getWorld() == null) {
            return;
        }
        boolean fight = tile.fighting();
        float time = tile.getWorld().getTotalWorldTime() % 7200 + partial;
        ItemStack spark = new ItemStack(UTItems.chargedSpark);
        Vec3d[] places = new Vec3d[sparks];
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y, z + 0.5);
        RenderHelper.enableStandardItemLighting();
        for (int i = 0; i < sparks; i++) {
            float turn = (-90.0F + 120.0F * i + (fight ? time * 8.0F : 0.0F)) * 0.017453292F;
            float radius = fight ? 0.55F : 0.21F;
            places[i] = new Vec3d(MathHelper.cos(turn) * radius,
                    (fight ? 1.75 : 1.2) + 0.04 * MathHelper.sin(time * 0.1F + i * 2.0F),
                    MathHelper.sin(turn) * radius);
            GlStateManager.pushMatrix();
            GlStateManager.translate(places[i].x, places[i].y, places[i].z);
            GlStateManager.rotate(time * 3.0F + 120.0F * i, 0.0F, 1.0F, 0.0F);
            GlStateManager.scale(0.38F, 0.38F, 0.38F);
            Minecraft.getMinecraft().getRenderItem().renderItem(spark,
                    ItemCameraTransforms.TransformType.FIXED);
            GlStateManager.popMatrix();
        }
        RenderHelper.disableStandardItemLighting();
        RiftLight.begin();
        RiftLight.shine();
        Vec3d eye = RiftLight.eye(x + 0.5, y, z + 0.5);
        for (int i = 0; i < sparks; i++) {
            RiftLight.halo(places[i].x, places[i].y, places[i].z, 0.8F, VIOLET, 0.55F);
            if (fight || sparks == TileAwakeningPedestal.SPARKS) {
                RiftLight.arc(places[i], places[(i + 1) % sparks], eye, 0.05, 0.02, VIOLET, 0.9F,
                        (long) (time * 0.5F) * 31L + i);
            }
        }
        RiftLight.end();
        GlStateManager.popMatrix();
    }
}
