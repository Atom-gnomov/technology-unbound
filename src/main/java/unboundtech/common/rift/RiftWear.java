package unboundtech.common.rift;

import java.util.Random;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.util.IStringSerializable;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

/** Что стало с Разломом за эти годы (`docs/design/rift_kinds.md` §3а). */
public enum RiftWear implements IStringSerializable {

    WHOLE("whole", 0.04), COLLAPSED("collapsed", 0.45), OVERGROWN("overgrown", 0.3),
    FROZEN("frozen", 0.25);

    public final String key;
    /** Доля погасших ламп. */
    final double dark;

    RiftWear(String key, double dark) {
        this.key = key;
        this.dark = dark;
    }

    @Override
    public String getName() {
        return this.key;
    }

    public static RiftWear byIndex(int index) {
        return values()[Math.floorMod(index, values().length)];
    }

    @Nullable
    static RiftWear byName(String name) {
        for (RiftWear wear : values()) {
            if (wear.key.equals(name)) {
                return wear;
            }
        }
        return null;
    }

    /** В холоде Разлом чаще обледенелый, в лесу и на болоте чаще заросший. */
    static RiftWear pick(Biome biome, Random random) {
        Set<Type> land = BiomeDictionary.getTypes(biome);
        double luck = random.nextDouble();
        if (land.contains(Type.SNOWY) || land.contains(Type.COLD)) {
            return luck < 0.65 ? FROZEN : luck < 0.85 ? COLLAPSED : WHOLE;
        }
        if (land.contains(Type.FOREST) || land.contains(Type.JUNGLE) || land.contains(Type.SWAMP)) {
            return luck < 0.55 ? OVERGROWN : luck < 0.8 ? COLLAPSED : WHOLE;
        }
        return luck < 0.45 ? COLLAPSED : luck < 0.55 ? OVERGROWN : WHOLE;
    }
}
