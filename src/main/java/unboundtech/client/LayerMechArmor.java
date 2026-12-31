package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelArmorStandArmor;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelZombie;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderLivingBase;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.UnboundTech;
import unboundtech.common.mech.MechKit;

/**
 * Механистская раскраска на теле: у IC2 путь к текстуре зашит в предмете,
 * поэтому рисуем свою поверх, чуть шире родной брони. Силуэт у них один.
 */
@SideOnly(Side.CLIENT)
public final class LayerMechArmor implements LayerRenderer<EntityLivingBase> {

    /**
     * Две оболочки: чуть шире родной брони закрывает её снаружи, чуть уже — изнутри,
     * где в вырезе шлема или ворота видна дальняя стенка.
     */
    private static final float[] SHELLS = {0.02F, -0.02F};

    private final RenderLivingBase<?> owner;
    private final ModelBiped[] outer = new ModelBiped[SHELLS.length];
    private final ModelBiped[] legs = new ModelBiped[SHELLS.length];

    private LayerMechArmor(RenderLivingBase<?> owner, java.util.function.Function<Float, ModelBiped> shape) {
        this.owner = owner;
        for (int i = 0; i < SHELLS.length; i++) {
            this.outer[i] = shape.apply(1.0F + SHELLS[i]);
            this.legs[i] = shape.apply(0.5F + SHELLS[i]);
        }
    }

    @SuppressWarnings("unchecked")
    static void attach() {
        for (RenderPlayer render : Minecraft.getMinecraft().getRenderManager().getSkinMap().values()) {
            render.addLayer((LayerRenderer) new LayerMechArmor(render, ModelBiped::new));
        }
        for (java.util.Map.Entry<Class<? extends Entity>, Render<? extends Entity>> entry
                : Minecraft.getMinecraft().getRenderManager().entityRenderMap.entrySet()) {
            if (!(entry.getValue() instanceof RenderLivingBase)) {
                continue;
            }
            RenderLivingBase<EntityLivingBase> render = (RenderLivingBase<EntityLivingBase>) entry.getValue();
            if (EntityZombie.class.isAssignableFrom(entry.getKey())) {
                render.addLayer(new LayerMechArmor(render, size -> new ModelZombie(size, true)));
            } else if (entry.getKey() == EntityArmorStand.class) {
                render.addLayer(new LayerMechArmor(render, ModelArmorStandArmor::new));
            }
        }
    }

    @Override
    public void doRenderLayer(EntityLivingBase wearer, float swing, float swingAmount, float partialTicks,
                              float age, float yaw, float pitch, float scale) {
        for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{EntityEquipmentSlot.CHEST,
                EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET, EntityEquipmentSlot.HEAD}) {
            MechKit kit = MechKit.of(wearer.getItemStackFromSlot(slot));
            if (kit == null || kit.layer == null) {
                continue;
            }
            this.owner.bindTexture(new ResourceLocation(UnboundTech.MODID,
                    "textures/models/armor/mech_" + kit.layer + ".png"));
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            ModelBiped[] shells = slot == EntityEquipmentSlot.LEGS ? this.legs : this.outer;
            for (ModelBiped model : shells) {
                model.setModelAttributes(this.owner.getMainModel());
                model.setLivingAnimations(wearer, swing, swingAmount, partialTicks);
                show(model, slot);
                model.render(wearer, swing, swingAmount, age, yaw, pitch, scale);
            }
            // Свой слой закрывает блеск родной брони: возвращаем его поверх.
            if (wearer.getItemStackFromSlot(slot).hasEffect()) {
                LayerArmorBase.renderEnchantedGlint(this.owner, wearer, shells[0], swing, swingAmount,
                        partialTicks, age, yaw, pitch, scale);
            }
        }
    }

    private static void show(ModelBiped model, EntityEquipmentSlot slot) {
        model.setVisible(false);
        switch (slot) {
            case HEAD:
                model.bipedHead.showModel = true;
                model.bipedHeadwear.showModel = true;
                break;
            case CHEST:
                model.bipedBody.showModel = true;
                model.bipedRightArm.showModel = true;
                model.bipedLeftArm.showModel = true;
                break;
            case LEGS:
                model.bipedBody.showModel = true;
                model.bipedRightLeg.showModel = true;
                model.bipedLeftLeg.showModel = true;
                break;
            default:
                model.bipedRightLeg.showModel = true;
                model.bipedLeftLeg.showModel = true;
                break;
        }
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
