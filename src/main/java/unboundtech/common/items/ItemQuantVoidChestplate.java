package unboundtech.common.items;

import ic2.api.item.ElectricItem;
import ic2.core.item.armor.jetpack.IJetpack;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Пустотный нагрудник сохраняет ранец квантового: броня не должна уметь
 * меньше той, из которой собрана. Свободного полёта у этого пути нет (§4.1).
 */
public class ItemQuantVoidChestplate extends ItemQuantVoidArmor implements IJetpack {

    /** Надбавка IC2 к расходу ранца. */
    private static final int EXTRA_DRAIN = 6;

    public ItemQuantVoidChestplate(ArmorMaterial material) {
        super(material, EntityEquipmentSlot.CHEST);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        return player.isSneaking()
                ? ArmorSwitch.flip(world, player, hand, ArmorSwitch.JETPACK_OFF, "unboundtech.message.jetpack")
                : super.onItemRightClick(world, player, hand);
    }

    @SideOnly(Side.CLIENT)
    @Override
    protected void addPathInformation(ItemStack stack, List<String> lines) {
        super.addPathInformation(stack, lines);
        lines.add(TextFormatting.DARK_GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.jetpack"));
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
        return ElectricItem.manager.discharge(stack, amount + EXTRA_DRAIN, Integer.MAX_VALUE, true, false, false) > 0.0;
    }

    @Override
    public float getPower(ItemStack stack) {
        return 1.0F;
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
        return 0.9F;
    }
}
