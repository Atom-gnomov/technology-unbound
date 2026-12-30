package unboundtech.common;

import java.util.List;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.oredict.OreDictionary;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.crafting.ShapedArcaneRecipe;
import thaumcraft.api.crafting.ShapelessArcaneRecipe;
import thaumcraft.common.config.ConfigItems;
import unboundtech.common.items.ItemSixAspects;

/**
 * Синтетический осколок (`04_systems/ore_processing.md` §3) в рецептах равен
 * природному. Для этого он записан в те же имена орсловаря. Наполнение
 * сверяется с орсловарём само, а арканные рецепты ТК ждут точную вещь, поэтому
 * природный осколок в них заменяется списком из обоих.
 */
public final class SyntheticShards {

    private static final String[] ORES = {
            "shardAir", "shardFire", "shardWater", "shardEarth", "shardOrder", "shardEntropy"};

    private SyntheticShards() {
    }

    public static void registerOres() {
        for (int kind = 0; kind < ItemSixAspects.KINDS; kind++) {
            OreDictionary.registerOre(ORES[kind], new ItemStack(UTItems.syntheticShard, 1, kind));
        }
    }

    /** Звать, когда все рецепты уже зарегистрированы. Возвращает число заменённых мест. */
    public static int openRecipes() {
        int opened = 0;
        for (Object recipe : ThaumcraftApi.getCraftingRecipes()) {
            if (recipe instanceof ShapedArcaneRecipe) {
                Object[] input = ((ShapedArcaneRecipe) recipe).input;
                for (int i = 0; input != null && i < input.length; i++) {
                    List<ItemStack> same = sameAs(input[i]);
                    if (same != null) {
                        input[i] = same;
                        opened++;
                    }
                }
            } else if (recipe instanceof ShapelessArcaneRecipe) {
                @SuppressWarnings("unchecked")
                List<Object> input = (List<Object>) ((ShapelessArcaneRecipe) recipe).getInput();
                for (int i = 0; i < input.size(); i++) {
                    List<ItemStack> same = sameAs(input.get(i));
                    if (same != null) {
                        input.set(i, same);
                        opened++;
                    }
                }
            }
        }
        return opened;
    }

    /** Всё, что годится вместо этого осколка; null, если это не осколок. Природные идут первыми. */
    private static List<ItemStack> sameAs(Object part) {
        if (!(part instanceof ItemStack) || ((ItemStack) part).getItem() != ConfigItems.itemShard) {
            return null;
        }
        int kind = ((ItemStack) part).getMetadata();
        if (kind < ItemSixAspects.KINDS) {
            return OreDictionary.getOres(ORES[kind]);
        }
        if (kind != OreDictionary.WILDCARD_VALUE) {
            return null;   // осколок равновесия синтетического двойника не имеет
        }
        NonNullList<ItemStack> any = NonNullList.create();
        for (int meta = 0; meta <= ItemSixAspects.KINDS; meta++) {
            any.add(new ItemStack(ConfigItems.itemShard, 1, meta));
        }
        for (int meta = 0; meta < ItemSixAspects.KINDS; meta++) {
            any.add(new ItemStack(UTItems.syntheticShard, 1, meta));
        }
        return any;
    }

    /** Что получается, если раздробить синтетический осколок: кварц, а не пыль. */
    public static ItemStack crushed() {
        return new ItemStack(Items.QUARTZ);
    }
}
