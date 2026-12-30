package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.crafting.GogglesInside;

/** Встроенные очки видно поверх шлема: рисунок тот же, что у самих Очков откровения. */
@SideOnly(Side.CLIENT)
public final class LayerGoggles implements LayerRenderer<AbstractClientPlayer> {

    private static final ResourceLocation LOOK = new ResourceLocation("thaumcraft", "textures/models/goggles.png");

    private final RenderPlayer owner;
    /** Броня раздута на единицу, очки сидят чуть дальше. */
    private final ModelBiped goggles = new ModelBiped(1.15F);

    private LayerGoggles(RenderPlayer owner) {
        this.owner = owner;
    }

    static void attach() {
        for (RenderPlayer render : Minecraft.getMinecraft().getRenderManager().getSkinMap().values()) {
            render.addLayer(new LayerGoggles(render));
        }
    }

    @Override
    public void doRenderLayer(AbstractClientPlayer player, float swing, float swingAmount, float partialTicks,
                              float age, float yaw, float pitch, float scale) {
        if (!GogglesInside.foreign(player.getItemStackFromSlot(EntityEquipmentSlot.HEAD))) {
            return;
        }
        ModelBase.copyModelAngles(this.owner.getMainModel().bipedHead, this.goggles.bipedHead);
        this.owner.bindTexture(LOOK);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.pushMatrix();
        if (player.isSneaking()) {
            GlStateManager.translate(0.0F, 0.2F, 0.0F);
        }
        this.goggles.bipedHead.render(scale);
        GlStateManager.popMatrix();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
