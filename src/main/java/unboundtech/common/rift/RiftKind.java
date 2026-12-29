package unboundtech.common.rift;

import java.util.Random;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.util.IStringSerializable;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

/** Что делали в этом Разломе (`docs/design/rift_kinds.md` §2). */
public enum RiftKind implements IStringSerializable {

    CIRCUITS("circuits"), CRYSTALS("crystals"), WANDS("wands"), FOUNDRY("foundry"), ARMORY("armory");

    /** Доля Разломов, которые стоят в своей местности. */
    private static final double AT_HOME = 0.6;

    public final String key;

    RiftKind(String key) {
        this.key = key;
    }

    /** Ключ перевода: «Литейный цех», у малого «Малый литейный цех». */
    public String titleKey(boolean small) {
        return "unboundtech.rift." + this.key + (small ? ".small" : "");
    }

    @Override
    public String getName() {
        return this.key;
    }

    public static RiftKind byIndex(int index) {
        return values()[Math.floorMod(index, values().length)];
    }

    @Nullable
    static RiftKind byName(String name) {
        for (RiftKind kind : values()) {
            if (kind.key.equals(name)) {
                return kind;
            }
        }
        return null;
    }

    /** Тип для Разлома в этой местности; {@code random} засеян его местом. */
    static RiftKind pick(Biome biome, Random random) {
        RiftKind home = home(BiomeDictionary.getTypes(biome));
        return random.nextDouble() < AT_HOME ? home
                : byIndex(home.ordinal() + 1 + random.nextInt(values().length - 1));
    }

    private static RiftKind home(Set<Type> land) {
        if (land.contains(Type.SNOWY) || land.contains(Type.COLD)) {
            return CRYSTALS;
        }
        if (land.contains(Type.DRY) || land.contains(Type.MESA) || land.contains(Type.SAVANNA)) {
            return FOUNDRY;
        }
        if (land.contains(Type.MOUNTAIN)) {
            return ARMORY;
        }
        return land.contains(Type.FOREST) || land.contains(Type.JUNGLE) ? WANDS : CIRCUITS;
    }
}
