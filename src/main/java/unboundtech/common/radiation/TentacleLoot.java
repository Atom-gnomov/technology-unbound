package unboundtech.common.radiation;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import thaumcraft.common.config.ConfigItems;
import thaumcraft.common.items.ItemResource;
import unboundtech.common.UTItems;
import unboundtech.compat.ic2.IC2Handles;

/** Что роняет Рад-Щупальце каждого тира. Тот же список показывают очки. */
public final class TentacleLoot {

    public static final class Line {
        public final ItemStack stack;
        public final int min;
        public final int max;

        private Line(ItemStack stack, int min, int max) {
            this.stack = stack;
            this.min = min;
            this.max = max;
        }
    }

    private static List<List<Line>> tiers;

    private TentacleLoot() {
    }

    public static List<Line> of(int tier) {
        if (tiers == null) {
            tiers = fill();
        }
        return tiers.get(MathHelper.clamp(tier, 1, tiers.size()) - 1);
    }

    private static List<List<Line>> fill() {
        List<List<Line>> all = new ArrayList<>();
        all.add(tier(line(new ItemStack(Items.IRON_INGOT), 3, 5), line(IC2Handles.item("ingot", "copper"), 3, 5),
                line(new ItemStack(ConfigItems.itemShard), 1, 2), line(new ItemStack(Items.COAL), 8, 8)));
        all.add(tier(line(new ItemStack(UTItems.temperedIngot), 1, 2), line(IC2Handles.item("plate", "iron"), 4, 6),
                line(new ItemStack(ConfigItems.itemResource, 1, ItemResource.META_NITOR), 1, 1)));
        all.add(tier(line(new ItemStack(UTItems.chargedSpark), 1, 2), line(new ItemStack(ConfigItems.itemShard), 2, 4),
                line(IC2Handles.item("crafting", "carbon_fibre"), 2, 2)));
        all.add(tier(line(IC2Handles.item("misc_resource", "iridium_ore"), 1, 2),
                line(new ItemStack(UTItems.cartridgeVis), 8, 8),
                line(new ItemStack(ConfigItems.itemResource, 1, ItemResource.META_VOID_INGOT), 1, 1)));
        all.add(tier(line(new ItemStack(UTItems.voidIridium), 1, 1), line(IC2Handles.item("crafting", "iridium"), 2, 3),
                line(new ItemStack(UTItems.cartridgeBelt), 1, 1)));
        return all;
    }

    private static Line line(ItemStack stack, int min, int max) {
        return new Line(stack, min, max);
    }

    private static List<Line> tier(Line... lines) {
        List<Line> known = new ArrayList<>();
        for (Line line : lines) {
            if (!line.stack.isEmpty()) {   // IC2 другой версии: без этой вещи обойдёмся
                known.add(line);
            }
        }
        return known;
    }

    public static List<ItemStack> roll(int tier, float share, Random random) {
        List<ItemStack> out = new ArrayList<>();
        for (Line line : of(tier)) {
            int count = TentacleRules.portion(line.min + random.nextInt(line.max - line.min + 1), share,
                    random.nextFloat());
            boolean shard = line.stack.getItem() == ConfigItems.itemShard;
            for (int left = count; left > 0;) {
                int size = shard ? 1 : Math.min(left, line.stack.getMaxStackSize());
                ItemStack stack = line.stack.copy();
                stack.setCount(size);
                if (shard) {
                    stack.setItemDamage(random.nextInt(6));   // каждый осколок своего аспекта
                }
                out.add(stack);
                left -= size;
            }
        }
        return out;
    }
}
