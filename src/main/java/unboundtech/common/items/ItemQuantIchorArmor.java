package unboundtech.common.items;

import ic2.api.item.IElectricItemManager;
import ic2.api.item.ISpecialElectricItem;
import java.util.List;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Квант-Ихорный путь (§4.2), облик «Механический змей»: заряд не кончается,
 * нагрудник даёт полёт, полный комплект защищает от Искажения
 * ({@code UTQuantArmorHandler}).
 *
 * Наружу заряд не отдаётся (§4.3г), иначе броня стала бы вечным двигателем.
 */
public class ItemQuantIchorArmor extends ItemQuantumHybridArmor implements ISpecialElectricItem {

    private static final int VIS_PENALTY = -6;
    private static final IElectricItemManager ENDLESS = new Endless();

    /** {@code ModelBiped} в поле безопасен для сервера: {@code ItemArmor} держит такие же. */
    private ModelBiped model;

    public ItemQuantIchorArmor(ArmorMaterial material, EntityEquipmentSlot slot) {
        super(material, slot);
    }

    @Override
    protected int visDiscount() {
        return VIS_PENALTY;
    }

    @Override
    public IElectricItemManager getManager(ItemStack stack) {
        return ENDLESS;
    }

    @Override
    protected double charge(ItemStack stack) {
        return CAPACITY;
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return false;
    }

    /** Пустой такая броня не бывает, вторая запись в списке не нужна. */
    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (this.isInCreativeTab(tab)) {
            items.add(new ItemStack(this));
        }
    }

    /** Даёт ли этот нагрудник полёт прямо сейчас. */
    public static boolean grantsFlight(ItemStack chest) {
        return chest.getItem() instanceof ItemQuantIchorArmor
                && ((ItemQuantIchorArmor) chest.getItem()).armorType == EntityEquipmentSlot.CHEST
                && ArmorSwitch.isOn(chest, ArmorSwitch.FLIGHT_OFF)
                && thaumcraft.common.config.Config.tinkererEnableFlight;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        return this.armorType == EntityEquipmentSlot.CHEST && player.isSneaking()
                ? ArmorSwitch.flip(world, player, hand, ArmorSwitch.FLIGHT_OFF, "unboundtech.message.flight")
                : super.onItemRightClick(world, player, hand);
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return "unboundtech:textures/models/armor/quant_ichor.png";
    }

    @SideOnly(Side.CLIENT)
    @Override
    public ModelBiped getArmorModel(EntityLivingBase entity, ItemStack stack,
                                    EntityEquipmentSlot slot, ModelBiped fallback) {
        if (this.model == null) {
            this.model = new unboundtech.client.model.ModelQuantIchorArmour();
        }
        ((unboundtech.client.model.ModelQuantIchorArmour) this.model).prepare(slot, true, true);
        return this.model;
    }

    @SideOnly(Side.CLIENT)
    @Override
    protected void addPathInformation(ItemStack stack, List<String> lines) {
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.quant_ichor.warp"));
        if (this.armorType == EntityEquipmentSlot.CHEST) {
            lines.add(TextFormatting.DARK_GRAY + I18n.translateToLocal("unboundtech.tooltip.quant_ichor.takeoff"));
            lines.add(TextFormatting.DARK_GRAY + I18n.translateToLocal("unboundtech.tooltip.quant_ichor.flight"));
            if (!ArmorSwitch.isOn(stack, ArmorSwitch.FLIGHT_OFF)) {
                lines.add(TextFormatting.RED + I18n.translateToLocal("unboundtech.message.flight_off"));
            }
        }
    }

    /** Заряд, который броня тратит сама и которого не видит никто другой. */
    private static final class Endless implements IElectricItemManager {

        @Override
        public double charge(ItemStack stack, double amount, int tier, boolean ignoreLimit, boolean simulate) {
            return 0.0;
        }

        @Override
        public double discharge(ItemStack stack, double amount, int tier, boolean ignoreLimit,
                                boolean externally, boolean simulate) {
            return 0.0;
        }

        @Override
        public double getCharge(ItemStack stack) {
            return CAPACITY;
        }

        @Override
        public double getMaxCharge(ItemStack stack) {
            return CAPACITY;
        }

        @Override
        public boolean canUse(ItemStack stack, double amount) {
            return true;
        }

        @Override
        public boolean use(ItemStack stack, double amount, EntityLivingBase entity) {
            return true;
        }

        @Override
        public void chargeFromArmor(ItemStack stack, EntityLivingBase entity) {
        }

        @Override
        public String getToolTip(ItemStack stack) {
            return "\u221E EU";
        }

        @Override
        public int getTier(ItemStack stack) {
            return TIER;
        }
    }
}
