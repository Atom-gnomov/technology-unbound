package unboundtech.common.items;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

/** Алюментум со светящейся плотью: одна ячейка топлива вместо двух, но печь с ним фонит. */
public class ItemDirtyAlumentum extends Item {

    /** Алюментум 6 400 и плоть 1 600: в генераторе IC2 это 20 000 EU, лишнего крафт не даёт. */
    public static final int BURN = 8_000;

    @Override
    public int getItemBurnTime(ItemStack stack) {
        return BURN;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add("§7" + I18n.translateToLocal("unboundtech.tooltip.dirty_alumentum"));
    }
}
