package unboundtech.common.items;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import unboundtech.energy.EnergyCanon;

/** Иридиевый стержень жезла (`iridium_wand_components.md` §4.2). */
public class ItemIridiumWandRod extends Item {

    public static final int CAPACITY = 150;

    public ItemIridiumWandRod() {
        this.setMaxStackSize(16);
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        lines.add("§7" + I18n.translateToLocalFormatted(
                "unboundtech.tooltip.iridium_wand_rod.capacity", CAPACITY));
        lines.add("§7" + I18n.translateToLocalFormatted(
                "unboundtech.tooltip.iridium_wand_rod.charge", EnergyCanon.EU_PER_VIS));
    }
}
