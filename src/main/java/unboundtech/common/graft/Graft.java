package unboundtech.common.graft;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/**
 * Скрещивание чужих машин с тауматургией ({@code docs/design/addon_grafts.md}).
 * Вещь METS или ASP остаётся собой: заряд, чары и имя прежние, прибавляется
 * только метка. Действие вешается по метке из событий, поэтому классы аддонов
 * здесь не нужны.
 */
public enum Graft {
    HOLLOW_EDGE, SPARK_BARREL, STILL_STRING, VOID_LINING, FLUX_MIRROR, SUN_STILL;

    public static final String TAG = "UTGraft";
    public static final String MUTATED = "UTMutated";

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @Nullable
    public static Graft of(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? null : byId(tag.getString(TAG));
    }

    @Nullable
    static Graft byId(String id) {
        for (Graft graft : values()) {
            if (graft.id().equals(id)) {
                return graft;
            }
        }
        return null;
    }

    public static boolean mutated(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().getBoolean(MUTATED);
    }

    /** Мутировавшая вещь действует в полтора раза сильнее. */
    static float power(ItemStack stack, float base) {
        return mutated(stack) ? base * 1.5F : base;
    }
}
