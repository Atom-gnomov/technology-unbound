package unboundtech.common.radiation;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import thaumcraft.common.lib.research.ResearchManager;
import unboundtech.research.UTResearch;

/** Как далеко зашёл игрок: по записям Таумономикона, от старших к младшим. */
public final class RadTier {

    private RadTier() {
    }

    public static int of(EntityPlayer player) {
        if (knows(player, UTResearch.ASPECT_SYNTHESIZER) || knows(player, UTResearch.QUANT_VOID_ARMOR)
                || knows(player, UTResearch.QUANT_ICHOR_ARMOR)) {
            return 5;
        }
        if (knows(player, UTResearch.VOID_IRIDIUM)) {
            return 4;
        }
        if (knows(player, UTResearch.AETHERIC_ENGINE)) {
            return 3;
        }
        return knows(player, UTResearch.TEMPERED_THAUMIUM) ? 2 : 1;
    }

    /** Самый опытный игрок мира: слабый в отряде сильных расчёт не сбивает. */
    public static int of(World world) {
        int best = 1;
        for (EntityPlayer player : world.playerEntities) {
            best = Math.max(best, of(player));
        }
        return best;
    }

    /** То же, но только среди тех, кому с этим очагом и драться. */
    public static int near(World world, BlockPos at) {
        int best = 1;
        for (EntityPlayer player : world.playerEntities) {
            if (RadStorm.heard(player, at)) {
                best = Math.max(best, of(player));
            }
        }
        return best;
    }

    private static boolean knows(EntityPlayer player, String key) {
        return ResearchManager.isResearchComplete(player, key);
    }
}
