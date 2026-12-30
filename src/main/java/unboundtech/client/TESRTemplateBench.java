package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.tiles.TileTemplateBench;

/** Образец лежит на доске Стола Шаблонов рядом с чертежом. */
@SideOnly(Side.CLIENT)
public class TESRTemplateBench extends TileEntitySpecialRenderer<TileTemplateBench> {

    public static void register() {
        ClientRegistry.bindTileEntitySpecialRenderer(TileTemplateBench.class, new TESRTemplateBench());
    }

    @Override
    public void render(TileTemplateBench tile, double x, double y, double z, float partial,
                       int destroyStage, float alpha) {
        ItemStack sample = tile.sample();
        if (sample.isEmpty() || tile.getWorld() == null) {
            return;
        }
        IBlockState state = tile.getWorld().getBlockState(tile.getPos());
        if (!(state.getBlock() instanceof BlockMachineBase)) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5, y + 0.625, z + 0.5);
        GlStateManager.rotate(180.0F - state.getValue(BlockMachineBase.FACING).getHorizontalAngle(), 0, 1, 0);
        GlStateManager.rotate(-22.5F, 1, 0, 0);
        GlStateManager.translate(0.29, 0.03, -0.12);
        GlStateManager.rotate(90.0F, 1, 0, 0);
        GlStateManager.scale(0.34F, 0.34F, 0.34F);
        RenderHelper.enableStandardItemLighting();
        Minecraft.getMinecraft().getRenderItem().renderItem(sample, ItemCameraTransforms.TransformType.FIXED);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
    }
}
