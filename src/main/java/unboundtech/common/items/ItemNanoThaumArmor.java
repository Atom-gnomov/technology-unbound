package unboundtech.common.items;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Нано-Таум (`05_objects/nano_thaum_armor.md`): нано-броня IC2, прошитая
 * закалённым таумием. Числа §5. Каждые 4 000 EU поглощают единицу урона,
 * больше запаса броня не держит. Без заряда остаются только очки брони (§4.1).
 */
public class ItemNanoThaumArmor extends ItemThaumElectricArmor {

    public static final double CAPACITY = 2_000_000.0;
    private static final double ENERGY_PER_DAMAGE = 4_000.0;
    private static final double ABSORPTION = 0.92;
    private static final double TRANSFER_LIMIT = 1_600.0;
    private static final int TIER = 3;
    private static final int VIS_PENALTY = -2;
    /** Ниже этой доли заряда лампы мигают (§8.3). */
    private static final double LOW_CHARGE = 0.2;
    private static final int BLINK_TICKS = 8;

    private ModelBiped modelThick;
    private ModelBiped modelThin;

    public ItemNanoThaumArmor(ArmorMaterial material, EntityEquipmentSlot slot) {
        super(material, slot);
    }

    @Override
    protected double energyPerDamage() {
        return ENERGY_PER_DAMAGE;
    }

    @Override
    protected double absorption() {
        return ABSORPTION;
    }

    @Override
    protected int visDiscount() {
        return VIS_PENALTY;
    }

    @Override
    public double getMaxCharge(ItemStack stack) {
        return CAPACITY;
    }

    @Override
    public int getTier(ItemStack stack) {
        return TIER;
    }

    @Override
    public double getTransferLimit(ItemStack stack) {
        return TRANSFER_LIMIT;
    }

    /** Очки 4/9/7/4 уже даёт атрибут брони; вторая прибавка удвоила бы полоску. */
    @Override
    public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot) {
        return 0;
    }

    /** Штаны бипеда лежат в отдельном файле, как layer_2 у ванили и nano_2 у IC2. */
    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return "unboundtech:textures/models/armor/nano_thaum_armor_"
                + (slot == EntityEquipmentSlot.LEGS ? 2 : 1)
                + (this.lit(stack, entity) ? ".png" : "_off.png");
    }

    /** Горят ли лампы: без заряда темно, на исходе заряда мигают. */
    private boolean lit(ItemStack stack, @Nullable Entity entity) {
        return powered(stack) && (charge(stack) >= LOW_CHARGE * CAPACITY
                || entity == null || entity.ticksExisted / BLINK_TICKS % 2 == 0);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public ModelBiped getArmorModel(EntityLivingBase entity, ItemStack stack,
                                    EntityEquipmentSlot slot, ModelBiped fallback) {
        if (this.modelThick == null) {
            this.modelThick = new unboundtech.client.model.ModelNanoThaumArmor(1.0F);
            this.modelThin = new unboundtech.client.model.ModelNanoThaumArmor(0.5F);
        }
        // Тонкая модель только для поножей: тонкий шлем бьётся со слоем волос скина.
        ModelBiped model = this.armorType == EntityEquipmentSlot.LEGS ? this.modelThin : this.modelThick;
        boolean chest = slot == EntityEquipmentSlot.CHEST;
        boolean legs = slot == EntityEquipmentSlot.LEGS;
        boolean feet = slot == EntityEquipmentSlot.FEET;
        model.bipedHead.showModel = slot == EntityEquipmentSlot.HEAD;
        model.bipedHeadwear.showModel = slot == EntityEquipmentSlot.HEAD;
        model.bipedBody.showModel = chest || legs;
        model.bipedRightArm.showModel = chest;
        model.bipedLeftArm.showModel = chest;
        model.bipedRightLeg.showModel = legs || feet;
        model.bipedLeftLeg.showModel = legs || feet;
        model.isSneak = entity.isSneaking();
        model.isRiding = entity.isRiding();
        model.isChild = entity.isChild();
        ((unboundtech.client.model.ModelNanoThaumArmor) model).prepareSlot(slot,
                lit(stack, entity));
        return model;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        this.addEmptyWarning(stack, lines);
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.absorb"));
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum." + this.armorType.getName()));
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.set"));
        lines.add(TextFormatting.DARK_PURPLE + I18n.translateToLocal("tc.visdiscount") + ": " + VIS_PENALTY + "%");
        super.addInformation(stack, world, lines, flag);
    }
}
