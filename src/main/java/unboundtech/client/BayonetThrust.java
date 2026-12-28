package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import unboundtech.UnboundTech;
import unboundtech.common.items.Bayonet;
import unboundtech.common.items.ItemFluxArquebus;

/** Штыком колют, а не машут (`bayonet_arquebus.md` §8): выпад вместо обычного взмаха. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class BayonetThrust {

    private static final float FORWARD = 0.75F;
    private static final float INWARD = 0.22F;
    private static final float UPWARD = 0.1F;

    private BayonetThrust() {
    }

    @SubscribeEvent
    public static void onHand(RenderSpecificHandEvent event) {
        if (event.getHand() != EnumHand.MAIN_HAND || event.getSwingProgress() <= 0.0F
                || !(event.getItemStack().getItem() instanceof ItemFluxArquebus)
                || !Bayonet.isFixed(event.getItemStack())) {
            return;
        }
        event.setCanceled(true);
        EntityPlayer player = Minecraft.getMinecraft().player;
        boolean right = player.getPrimaryHand() == EnumHandSide.RIGHT;
        float side = right ? 1.0F : -1.0F;
        // Резко вперёд, медленнее назад, как у ванильного взмаха.
        float reach = MathHelper.sin(MathHelper.sqrt(event.getSwingProgress()) * (float) Math.PI);
        GlStateManager.pushMatrix();
        // Место предмета в руке — то же, что в ItemRenderer.
        GlStateManager.translate(side * (0.56F - INWARD * reach),
                -0.52F - event.getEquipProgress() * 0.6F + UPWARD * reach, -0.72F - FORWARD * reach);
        Minecraft.getMinecraft().getItemRenderer().renderItemSide(player, event.getItemStack(),
                right ? TransformType.FIRST_PERSON_RIGHT_HAND : TransformType.FIRST_PERSON_LEFT_HAND, !right);
        GlStateManager.popMatrix();
    }
}
