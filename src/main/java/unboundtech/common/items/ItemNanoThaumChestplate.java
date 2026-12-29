package unboundtech.common.items;

import ic2.api.item.ElectricItem;
import ic2.core.item.armor.jetpack.IJetpack;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.common.config.ConfigBlocks;

/**
 * Нагрудник со встроенным электрическим джетпаком. Полёт, клавиши и звук ведёт
 * сам IC2 ({@code JetpackHandler}), здесь только числа его электроджетпака.
 * Shift-ПКМ с нагрудником в руке выключает ранец (§9 карточки).
 */
public class ItemNanoThaumChestplate extends ItemNanoThaumArmor implements IJetpack {

    /** Флаг на мачте: предмет целиком, чтобы вернуть его таким же. */
    static final String BANNER = "UTBanner";
    /** Счётчик тактов ранца. По нему чужой клиент видит, что ранец работает. */
    static final String BURNS = "UTBurns";
    /** Вымпел среди деревянных устройств Таумкрафта. */
    private static final int THAUM_BANNER_META = 8;

    /** Надбавка IC2 к расходу электроджетпака. */
    private static final int EXTRA_DRAIN = 6;

    public ItemNanoThaumChestplate(ArmorMaterial material) {
        super(material, EntityEquipmentSlot.CHEST);
    }

    /** Обычный флаг с любым узором или вымпел Таумкрафта. */
    public static boolean isBanner(ItemStack stack) {
        return stack.getItem() instanceof ItemBanner
                || stack.getItem() == Item.getItemFromBlock(ConfigBlocks.blockWoodenDevice)
                && stack.getItem() != Items.AIR && stack.getMetadata() == THAUM_BANNER_META;
    }

    public static ItemStack banner(ItemStack chestplate) {
        NBTTagCompound tag = chestplate.getSubCompound(BANNER);
        return tag == null ? ItemStack.EMPTY : new ItemStack(tag);
    }

    /** Нагрудник расходуется в наполнении квант-брони, а флаг остаётся на пьедестале. */
    @Override
    public boolean hasContainerItem(ItemStack stack) {
        return !banner(stack).isEmpty();
    }

    @Override
    public ItemStack getContainerItem(ItemStack stack) {
        return banner(stack);
    }

    /** @param banner пустой стек снимает флаг */
    public static void setBanner(ItemStack chestplate, ItemStack banner) {
        if (banner.isEmpty()) {
            if (chestplate.hasTagCompound()) {
                chestplate.getTagCompound().removeTag(BANNER);
            }
            return;
        }
        ItemStack one = banner.copy();
        one.setCount(1);
        chestplate.setTagInfo(BANNER, one.writeToNBT(new NBTTagCompound()));
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (!player.isSneaking()) {
            return super.onItemRightClick(world, player, hand);
        }
        return ArmorSwitch.flip(world, player, hand, ArmorSwitch.JETPACK_OFF, "unboundtech.message.jetpack");
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        super.addInformation(stack, world, lines, flag);
        lines.add(TextFormatting.DARK_GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.jetpack"));
        ItemStack banner = banner(stack);
        lines.add(banner.isEmpty()
                ? TextFormatting.DARK_GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.banner")
                : TextFormatting.GRAY + I18n.translateToLocalFormatted(
                        "unboundtech.tooltip.nano_thaum.banner_set", banner.getDisplayName()));
        if (!this.isJetpackActive(stack)) {
            lines.add(TextFormatting.RED + I18n.translateToLocal("unboundtech.message.jetpack_off"));
        }
    }

    @Override
    public boolean isJetpackActive(ItemStack stack) {
        return ArmorSwitch.isOn(stack, ArmorSwitch.JETPACK_OFF);
    }

    @Override
    public boolean drainEnergy(ItemStack stack, int amount) {
        if (ElectricItem.manager.discharge(stack, amount + EXTRA_DRAIN, Integer.MAX_VALUE, true, false, false) <= 0.0) {
            return false;
        }
        byte burns = stack.hasTagCompound() ? stack.getTagCompound().getByte(BURNS) : 0;
        stack.setTagInfo(BURNS, new NBTTagByte((byte) (burns + 1)));
        return true;
    }

    @Override
    public float getPower(ItemStack stack) {
        return 0.7F;
    }

    @Override
    public float getDropPercentage(ItemStack stack) {
        return 0.05F;
    }

    @Override
    public double getChargeLevel(ItemStack stack) {
        return this.charge(stack) / CAPACITY;
    }

    @Override
    public float getHoverMultiplier(ItemStack stack, boolean upwards) {
        return 0.1F;
    }

    @Override
    public float getWorldHeightDivisor(ItemStack stack) {
        return 1.28F;
    }
}
