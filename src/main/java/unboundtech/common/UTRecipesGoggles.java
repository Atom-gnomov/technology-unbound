package unboundtech.common;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.item.ItemStack;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import unboundtech.CompatIds;
import unboundtech.common.crafting.GogglesInside;
import unboundtech.compat.ModItems;
import unboundtech.compat.ic2.IC2Handles;
import unboundtech.module.UTModule;
import unboundtech.research.UTResearch;

/** Очки в шлемах: чем глуше материал к магии, тем дороже ({@code machine_feedback.md} §6.3). */
public final class UTRecipesGoggles {

    public static GogglesInside.Arcane tempered;
    public static final List<GogglesInside.Infused> INFUSED = new ArrayList<>();

    private UTRecipesGoggles() {
    }

    @SuppressWarnings("unchecked")
    public static void register() {
        tempered = new GogglesInside.Arcane(UTResearch.GOGGLES_IN_HELMET, UTItems.temperedHelmet,
                new AspectList().add(Aspect.AIR, 15).add(Aspect.ORDER, 15).add(Aspect.FIRE, 10),
                " G ", "THT",
                'G', GogglesInside.goggles(), 'T', new ItemStack(UTItems.temperedIngot),
                'H', UTRecipesInfusion.anyCharge(new ItemStack(UTItems.temperedHelmet)));
        ThaumcraftApi.getCraftingRecipes().add(tempered);

        nano(IC2Handles.item("nano_helmet"));
        quantum(IC2Handles.item("quantum_helmet"));
        if (UTModule.ASP.isEnabled()) {
            nano(ModItems.item(CompatIds.ASP, "advancedsolarhelmet"));
            quantum(ModItems.item(CompatIds.ASP, "hybridsolarhelmet"));
            quantum(ModItems.item(CompatIds.ASP, "ultimatesolarhelmet"));
        }
    }

    /** Активная электроника глушит ауру. */
    private static void nano(ItemStack helmet) {
        infuse(helmet, 4, new AspectList().add(Aspect.SENSES, 32).add(Aspect.ENERGY, 24).add(Aspect.AURA, 16),
                GogglesInside.goggles(), new ItemStack(UTItems.thaumNanoweave),
                new ItemStack(UTItems.visCoil), new ItemStack(UTItems.thaumNanoweave));
    }

    /** Силовое поле почти не пропускает вис. */
    private static void quantum(ItemStack helmet) {
        infuse(helmet, 8, new AspectList().add(Aspect.SENSES, 48).add(Aspect.ENERGY, 32)
                        .add(Aspect.AURA, 32).add(Aspect.ELDRITCH, 24),
                GogglesInside.goggles(), new ItemStack(UTItems.visCrystal), new ItemStack(UTItems.visCoil),
                new ItemStack(UTItems.quantVoidPlate), new ItemStack(UTItems.visCoil),
                new ItemStack(UTItems.visCrystal));
    }

    @SuppressWarnings("unchecked")
    private static void infuse(ItemStack helmet, int instability, AspectList aspects, ItemStack... parts) {
        if (helmet.isEmpty()) {
            return;   // о пропаже уже написали IC2Handles и ModItems
        }
        GogglesInside.Infused recipe = new GogglesInside.Infused(UTResearch.GOGGLES_IN_HELMET, instability,
                aspects, UTRecipesInfusion.anyCharge(helmet), Arrays.asList(parts));
        ThaumcraftApi.getCraftingRecipes().add(recipe);
        INFUSED.add(recipe);
    }
}
