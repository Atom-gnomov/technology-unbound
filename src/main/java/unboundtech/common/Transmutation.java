package unboundtech.common;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import thaumcraft.common.config.ConfigItems;
import unboundtech.UTLog;
import unboundtech.compat.asp.Transformer;

/**
 * Листы преобразования ({@code template_bench.md}): какие материалы можно
 * записать, сколько EU за них возьмёт преобразователь и почему остальные нельзя.
 * Номер вида равен мете листа, менять порядок нельзя.
 */
public enum Transmutation {

    QUICKSILVER("quicksilver", 500_000, () -> new ItemStack(ConfigItems.itemResource, 1, 3)),
    THAUMIUM(UTItems.ORE_THAUMIUM, 500_000, () -> new ItemStack(ConfigItems.itemResource, 1, 2)),
    TEMPERED(UTItems.ORE_INGOT, 1_000_000, () -> new ItemStack(UTItems.temperedIngot)),
    VOID_METAL("ingotVoid", 9_000_000, () -> new ItemStack(ConfigItems.itemResource, 1, 16));

    /** Приговор образцу; номер от нуля и выше означает вид листа. */
    public static final int UNKNOWN = -1;
    public static final int ICHOR = -2;
    public static final int TREASURE = -3;
    public static final int CRYSTAL = -4;
    public static final int KNOWN = -5;

    private static final String KAMI = "thaumcraft.common.items.tinkerer.kami";
    private static final String KAMI_BLOCKS = "thaumcraft.common.blocks.tinkerer.kami";

    /** Чему преобразователь научился без нас. */
    private static List<ItemStack> known = new ArrayList<>();

    public final int price;
    private final String ore;
    private final Supplier<ItemStack> product;
    private boolean open;

    Transmutation(String ore, int price, Supplier<ItemStack> product) {
        this.ore = ore;
        this.price = price;
        this.product = product;
    }

    public ItemStack product() {
        return this.product.get();
    }

    public ItemStack sheet() {
        return new ItemStack(UTItems.transmutationSheet, 1, this.ordinal());
    }

    /** Лист есть, пока сам ASP не научился делать этот материал. */
    public boolean isOpen() {
        return this.open;
    }

    @Nullable
    public static Transmutation byMeta(int meta) {
        return meta >= 0 && meta < values().length ? values()[meta] : null;
    }

    /** После загрузки ASP: его рецепты уже должны стоять. */
    public static void register() {
        known = Transformer.products();
        for (Transmutation kind : values()) {
            if (knows(kind.product())) {
                UTLog.info("Transmutation sheet {} dropped: the transformer already makes it", kind);
                continue;
            }
            kind.open = Transformer.add(kind.sheet(), kind.price, kind.product());
        }
    }

    private static boolean knows(ItemStack stack) {
        for (ItemStack made : known) {
            if (Transformer.same(made, stack)) {
                return true;
            }
        }
        return false;
    }

    /** Номер листа для образца или причина отказа. */
    public static int judge(ItemStack sample) {
        Item item = sample.getItem();
        if (item == UTItems.ichorQuantCloth || isKami(item)) {
            return ICHOR;
        }
        if (item == UTItems.voidIridium || item == UTItems.colossusHeart) {
            return TREASURE;
        }
        if (item == ConfigItems.itemShard || item == UTItems.syntheticShard || item == UTItems.visCrystal) {
            return CRYSTAL;
        }
        if (knows(sample)) {
            return KNOWN;
        }
        for (Transmutation kind : values()) {
            if (kind.open && kind.matches(sample)) {
                return kind.ordinal();
            }
        }
        return UNKNOWN;
    }

    private boolean matches(ItemStack sample) {
        for (int id : OreDictionary.getOreIDs(sample)) {
            if (OreDictionary.getOreName(id).equals(this.ore)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isKami(Item item) {
        return item.getClass().getName().startsWith(KAMI) || item instanceof ItemBlock
                && ((ItemBlock) item).getBlock().getClass().getName().startsWith(KAMI_BLOCKS);
    }
}
