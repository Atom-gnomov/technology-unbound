package unboundtech.common.items;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import thaumcraft.common.items.armor.Hover;

/**
 * Ботинки сохраняют походку Ботинок Путешественника, из которых собраны.
 * Прыжок порт даёт только своему предмету, поэтому он повторён в
 * {@link unboundtech.common.UTNanoThaumHandler}.
 */
public class ItemNanoThaumBoots extends ItemNanoThaumArmor {

    public ItemNanoThaumBoots(ArmorMaterial material) {
        super(material, EntityEquipmentSlot.FEET);
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        Hover.doHover(stack, player, world, 0);
    }
}
