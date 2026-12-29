package unboundtech.common;

import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import unboundtech.CompatIds;
import unboundtech.module.UTModule;

/**
 * Прибавка к добыче мобов из вещей METS и ASP ({@code docs/design/addon_variants.md}).
 * Обычная добыча от неё не меняется; без аддона строка молчит.
 */
public enum AddonDrops {

    SERVITOR(mets("titanium_casing", 10, 1, 2)),
    TURRET(mets("super_circuit", 5, 1, 1)),
    SPIRIT(asp(1, 25, 1, 1)),
    ARTISAN(mets("titanium_plate", 20, 1, 2)),
    OVERSEER(mets("super_circuit", 25, 1, 1), asp(8, 25, 1, 1)),
    THAUMONAUT(mets("niobium_titanium_plate", 50, 1, 2), asp(6, 50, 1, 3)),
    COLOSSUS(mets("super_iridium_alloy", 100, 1, 1), asp(12, 50, 1, 1));

    private static final class Line {
        private UTModule module;
        private String id;
        private int meta;
        private int percent;
        private int min;
        private int max;
    }

    private final Line[] lines;

    AddonDrops(Line... lines) {
        this.lines = lines;
    }

    private static Line line(UTModule module, String id, int meta, int percent, int min, int max) {
        Line line = new Line();
        line.module = module;
        line.id = id;
        line.meta = meta;
        line.percent = percent;
        line.min = min;
        line.max = max;
        return line;
    }

    private static Line mets(String name, int percent, int min, int max) {
        return line(UTModule.METS, CompatIds.METS + ":" + name, 0, percent, min, max);
    }

    private static Line asp(int meta, int percent, int min, int max) {
        return line(UTModule.ASP, CompatIds.ASP + ":crafting", meta, percent, min, max);
    }

    public void drop(Entity from, Random random) {
        for (Line line : this.lines) {
            if (!line.module.isEnabled() || random.nextInt(100) >= line.percent) {
                continue;
            }
            Item item = Item.getByNameOrId(line.id);
            if (item != null) {
                from.entityDropItem(new ItemStack(item,
                        line.min + random.nextInt(line.max - line.min + 1), line.meta), 0.5F);
            }
        }
    }
}
