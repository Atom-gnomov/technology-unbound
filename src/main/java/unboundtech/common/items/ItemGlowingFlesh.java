package unboundtech.common.items;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import unboundtech.common.radiation.RadRules;
import unboundtech.common.radiation.Radiation;

/** Светящаяся плоть мутантов: топливо, сырьё для центрифуги и очень плохой обед. */
public class ItemGlowingFlesh extends ItemFood {

    /** Генератор IC2 снимает 2.5 EU с тика горения: выходит 4 000 EU. */
    private static final int BURN = 1_600;

    public ItemGlowingFlesh() {
        super(4, 0.1F, false);
    }

    @Override
    protected void onFoodEaten(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote) {
            Radiation.swallow(player, RadRules.FLESH_EATEN);
        }
    }

    @Override
    public int getItemBurnTime(ItemStack stack) {
        return BURN;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add("§7" + I18n.translateToLocal("unboundtech.tooltip.glowing_flesh"));
    }
}
