package unboundtech.common.items;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;

/**
 * Сердце Колосса (`colossus_heart.md`): падает с каждого Флюкс-Колосса и ничем
 * не заменяется. Поэтому на земле его не берут ни огонь, ни кактус, ни взрыв,
 * и само оно не исчезает.
 */
public class ItemColossusHeart extends Item {

    public ItemColossusHeart() {
        this.setMaxStackSize(1);
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public int getEntityLifespan(ItemStack stack, World world) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean onEntityItemUpdate(EntityItem item) {
        if (!item.world.isRemote && !item.getIsInvulnerable()) {
            item.setEntityInvulnerable(true);
        }
        item.extinguish();
        return false;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        lines.add("§7" + I18n.translateToLocal("unboundtech.tooltip.colossus_heart"));
    }
}
