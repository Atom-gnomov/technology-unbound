package unboundtech.common.items;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

/** Предмет в шести видах, по одному на первичный аспект; порядок как у осколков ТК. */
public class ItemSixAspects extends ItemUTResource {

    public static final int KINDS = 6;

    public ItemSixAspects(String tooltip) {
        super(tooltip);
        this.setHasSubtypes(true);
    }

    @Override
    public String getTranslationKey(ItemStack stack) {
        return super.getTranslationKey() + "." + Math.floorMod(stack.getMetadata(), KINDS);
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        for (int kind = 0; this.isInCreativeTab(tab) && kind < KINDS; kind++) {
            items.add(new ItemStack(this, 1, kind));
        }
    }
}
