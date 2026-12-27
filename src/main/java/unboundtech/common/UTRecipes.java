package unboundtech.common;

import net.minecraft.item.ItemStack;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.ShapedArcaneRecipe;
import thaumcraft.common.config.ConfigItems;
import thaumcraft.common.items.ItemResource;
import unboundtech.UTLog;
import unboundtech.compat.ic2.IC2Handles;
import unboundtech.research.UTResearch;

/**
 * Рецепты арканного верстака для машин мода.
 *
 * Корпус — ЗАКАЛЁННЫЙ ТАУМИЙ (`05_objects/tempered_thaumium.md` §2): именно
 * он в каноне корпусной материал моста. Временный обычный таумий с
 * пометкой «фаза 3в» убран вместе с самим названием «таум-сталь», которое
 * канон отменил (карточка §0: рядом с «Таум-слитком» порта оно путалось).
 *
 * Рецепты хранятся в полях — страницы исследований показывают сам объект
 * рецепта, поэтому карта ConfigResearch.recipes не нужна.
 */
public final class UTRecipes {

    /** Меты осколков: 1 = Ignis (огонь), 4 = Ordo (порядок). */
    private static final int SHARD_FIRE = 1;
    private static final int SHARD_ORDER = 4;

    public static ShapedArcaneRecipe aethericEngine;

    private UTRecipes() {
    }

    public static void register() {
        aethericEngine = registerAethericEngine();
    }

    /** Машина из двух: топка генератора IC2 внизу, управляющая схема рядом. */
    private static ShapedArcaneRecipe registerAethericEngine() {
        ItemStack generator = IC2Handles.item("te", "generator");
        ItemStack circuit = IC2Handles.item("crafting", "advanced_circuit");
        if (generator.isEmpty() || circuit.isEmpty()) {
            UTLog.warn("Aetheric Engine recipe skipped: IC2 generator or advanced circuit not found");
            return null;
        }
        return ThaumcraftApi.addArcaneCraftingRecipe(
                UTResearch.AETHERIC_ENGINE,
                new ItemStack(UTBlocks.aethericEngine),
                // 24 виса: вилка T3 по recipe_calibration.md §4 — 20–35.
                new AspectList().add(Aspect.ORDER, 8).add(Aspect.FIRE, 8)
                        .add(Aspect.ENTROPY, 8),
                "TFT",
                "TGT",
                "OCQ",
                'T', temperedThaumium(),
                'F', new ItemStack(ConfigItems.itemShard, 1, SHARD_FIRE),
                'G', generator,
                'O', new ItemStack(ConfigItems.itemShard, 1, SHARD_ORDER),
                'C', circuit,
                'Q', new ItemStack(ConfigItems.itemResource, 1,
                        ItemResource.META_QUICKSILVER));
    }

    /** Корпусной материал моста — закалённый таумий (T2). */
    private static ItemStack temperedThaumium() {
        return new ItemStack(UTItems.temperedIngot);
    }
}
