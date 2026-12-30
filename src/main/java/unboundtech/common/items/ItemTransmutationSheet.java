package unboundtech.common.items;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import unboundtech.common.Transmutation;

/** Лист преобразования ({@code template_bench.md}): вид материала записан в мете. */
public class ItemTransmutationSheet extends Item {

    public ItemTransmutationSheet() {
        this.setMaxStackSize(16);
        this.setHasSubtypes(true);
    }

    @Override
    public String getTranslationKey(ItemStack stack) {
        Transmutation kind = Transmutation.byMeta(stack.getMetadata());
        return super.getTranslationKey() + "." + (kind == null ? 0 : kind.ordinal());
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        Transmutation kind = Transmutation.byMeta(stack.getMetadata());
        if (kind != null) {
            lines.add("§7" + I18n.translateToLocalFormatted("unboundtech.tooltip.transmutation_sheet",
                    kind.product().getDisplayName()));
            lines.add("§b" + I18n.translateToLocalFormatted("unboundtech.tooltip.transmutation_sheet.price",
                    String.format(java.util.Locale.ROOT, "%,d", kind.price).replace(',', ' ')));
        }
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        for (Transmutation kind : Transmutation.values()) {
            if (this.isInCreativeTab(tab) && kind.isOpen()) {
                items.add(new ItemStack(this, 1, kind.ordinal()));
            }
        }
    }
}
