package unboundtech.common;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import thaumcraft.common.container.InventoryFake;
import unboundtech.UnboundTech;

/**
 * Рецепты «по две штуки». Таумкрафт до 1.2.8.4 включительно обрезает результат
 * наполнения до одной вещи: пьедестал ограничивает стопку. В событие матрица
 * отдаёт ту самую стопку, что лежит на пьедестале, её и дополняем. Если порт уже
 * исправлен, в стопке две вещи и трогать её не нужно.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class UTInfusionYield {

    private static final int YIELD = 2;

    private UTInfusionYield() {
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!event.player.world.isRemote && event.craftMatrix instanceof InventoryFake
                && event.crafting.getCount() == 1 && comesInPairs(event.crafting)) {
            event.crafting.setCount(YIELD);
        }
    }

    private static boolean comesInPairs(ItemStack stack) {
        Item item = stack.getItem();
        return item == UTItems.iridiumWandCap || item == UTItems.thaumNanoweave
                || item == UTItems.quantVoidPlate || item == UTItems.ichorQuantCloth;
    }
}
