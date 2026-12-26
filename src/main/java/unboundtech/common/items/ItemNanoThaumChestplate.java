package unboundtech.common.items;

import ic2.api.item.ElectricItem;
import ic2.core.item.armor.jetpack.IJetpack;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Нагрудник со встроенным электрическим джетпаком. Полёт, клавиши и звук ведёт
 * сам IC2 ({@code JetpackHandler}), здесь только числа его электроджетпака.
 * Shift-ПКМ с нагрудником в руке выключает ранец (§9 карточки).
 */
public class ItemNanoThaumChestplate extends ItemNanoThaumArmor implements IJetpack {

    /** Надбавка IC2 к расходу электроджетпака. */
    private static final int EXTRA_DRAIN = 6;
    private static final String TAG_JETPACK_OFF = "UTJetpackOff";

    public ItemNanoThaumChestplate(ArmorMaterial material) {
        super(material, EntityEquipmentSlot.CHEST);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (!player.isSneaking()) {
            return super.onItemRightClick(world, player, hand);
        }
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isRemote) {
            boolean turnOn = !this.isJetpackActive(stack);
            if (turnOn) {
                stack.getTagCompound().removeTag(TAG_JETPACK_OFF);
            } else {
                stack.setTagInfo(TAG_JETPACK_OFF, new NBTTagByte((byte) 1));
            }
            player.sendStatusMessage(new TextComponentTranslation(
                    "unboundtech.message.jetpack_" + (turnOn ? "on" : "off")), true);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        super.addInformation(stack, world, lines, flag);
        lines.add(TextFormatting.DARK_GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.jetpack"));
        if (!this.isJetpackActive(stack)) {
            lines.add(TextFormatting.RED + I18n.translateToLocal("unboundtech.message.jetpack_off"));
        }
    }

    @Override
    public boolean isJetpackActive(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null || !tag.getBoolean(TAG_JETPACK_OFF);
    }

    @Override
    public boolean drainEnergy(ItemStack stack, int amount) {
        return ElectricItem.manager.discharge(stack, amount + EXTRA_DRAIN, Integer.MAX_VALUE, true, false, false) > 0.0;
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
        return charge(stack) / CAPACITY;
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
