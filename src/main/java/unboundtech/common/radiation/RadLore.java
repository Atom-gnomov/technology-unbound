package unboundtech.common.radiation;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import thaumcraft.common.lib.research.ResearchManager;
import unboundtech.research.UTResearch;

/** Записи о радиации открываются по факту: что пережил, о том и можно написать. */
public final class RadLore {

    private static final String KILLS = "UTMutantKills";
    private static final int ENOUGH = 10;

    private RadLore() {
    }

    static void storm(EntityPlayer player) {
        hint(player, UTResearch.LORE_RAD_STORM);
    }

    static void wastes(EntityPlayer player) {
        storm(player);   // без этой записи следующая повисла бы без родителя
        hint(player, UTResearch.LORE_ROTTING_WASTES);
    }

    /** Мутант убит; смерть самого игрока счёт не обнуляет. */
    static void mutant(EntityPlayer player) {
        NBTTagCompound kept = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        int kills = kept.getInteger(KILLS) + 1;
        if (kills > ENOUGH) {
            return;
        }
        kept.setInteger(KILLS, kills);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, kept);
        if (kills == ENOUGH) {
            fauna(player);
        }
    }

    public static void tentacle(EntityPlayer player) {
        fauna(player);
        hint(player, UTResearch.LORE_RAD_TENTACLE);
    }

    private static void fauna(EntityPlayer player) {
        storm(player);
        hint(player, UTResearch.LORE_RAD_FAUNA);
    }

    /** Подсказка с «@» показывает скрытую запись в книге, изучать её всё равно надо. */
    private static void hint(EntityPlayer player, String key) {
        ResearchManager.addResearch(player, "@" + key);
    }
}
