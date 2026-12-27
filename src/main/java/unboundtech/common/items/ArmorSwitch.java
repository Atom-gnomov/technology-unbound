package unboundtech.common.items;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

/** Выключатель нагрудника: щелчок в присяде с нагрудником в руке. Без метки на вещи всё включено. */
final class ArmorSwitch {

    static final String JETPACK_OFF = "UTJetpackOff";
    static final String FLIGHT_OFF = "UTFlightOff";

    private ArmorSwitch() {
    }

    static boolean isOn(ItemStack stack, String offTag) {
        return !stack.hasTagCompound() || !stack.getTagCompound().getBoolean(offTag);
    }

    static ActionResult<ItemStack> flip(World world, EntityPlayer player, EnumHand hand,
                                        String offTag, String message) {
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isRemote) {
            boolean turnOn = !isOn(stack, offTag);
            if (turnOn) {
                stack.getTagCompound().removeTag(offTag);
            } else {
                stack.setTagInfo(offTag, new NBTTagByte((byte) 1));
            }
            player.sendStatusMessage(new TextComponentTranslation(
                    message + (turnOn ? "_on" : "_off")), true);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
}
