package unboundtech.common.rift;

import java.util.List;
import java.util.Random;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootEntry;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.functions.SetCount;
import net.minecraft.world.storage.loot.functions.SetMetadata;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import unboundtech.CompatIds;
import unboundtech.UnboundTech;
import unboundtech.module.UTModule;

/**
 * Добыча Разлома. Основное лежит в `loot_tables/chests`, сюда вынесены вещи
 * необязательных аддонов: таблица с незнакомым предметом не читается целиком.
 */
public final class RiftLoot {

    public static final ResourceLocation HALL =
            new ResourceLocation(UnboundTech.MODID, "chests/rift_hall");
    public static final ResourceLocation VAULT =
            new ResourceLocation(UnboundTech.MODID, "chests/rift_vault");

    /** Сундуки ярусов: как в преддверии, но без Шунтов, иначе их хватит на пять боёв. */
    private static final ResourceLocation TIER = chest("rift_tier");
    /** Мастерская и ячейка архива на нижнем ярусе. */
    private static final ResourceLocation WORKSHOP = chest("rift_workshop");
    public static final ResourceLocation ARCHIVE = chest("rift_archive");

    static ResourceLocation chest(String name) {
        return new ResourceLocation(UnboundTech.MODID, "chests/" + name);
    }

    /** Сундук своего цеха. */
    public static ResourceLocation store(RiftKind kind) {
        return chest("rift_" + kind.key);
    }

    /** Одна строка из сундука этого цеха: её уносит с собой Мастеровой. */
    public static ItemStack sample(WorldServer world, RiftKind kind, Random random) {
        List<ItemStack> all = world.getLootTableManager().getLootTableFromLocation(store(kind))
                .generateLootForPools(random, new LootContext.Builder(world).build());
        return all.isEmpty() ? ItemStack.EMPTY : all.get(random.nextInt(all.size()));
    }

    private RiftLoot() {
    }

    public static void register() {
        LootTableList.register(HALL);
        LootTableList.register(VAULT);
        LootTableList.register(TIER);
        LootTableList.register(WORKSHOP);
        LootTableList.register(ARCHIVE);
        for (RiftKind kind : RiftKind.values()) {
            LootTableList.register(store(kind));
        }
        for (String room : new String[]{"library", "laboratory", "greenhouse", "reactor"}) {
            LootTableList.register(chest("rift_" + room));
        }
        MinecraftForge.EVENT_BUS.register(new RiftLoot());
    }

    @SubscribeEvent
    public void onLoad(LootTableLoadEvent event) {
        if (VAULT.equals(event.getName())) {
            add(event, "mets", 3, entry(CompatIds.METS, "living_circuit", 0, 3, 1, 2),
                    entry(CompatIds.METS, "nano_living_metal", 0, 3, 1, 2),
                    entry(CompatIds.METS, "super_circuit", 0, 3, 1, 2),
                    entry(CompatIds.METS, "titanium_plate", 0, 5, 2, 6),
                    entry(CompatIds.METS, "niobium_titanium_plate", 0, 4, 1, 4),
                    entry(CompatIds.METS, "super_iridium_alloy", 0, 2, 1, 1),
                    entry(CompatIds.METS, "super_lapotron_crystal", 0, 1, 1, 1));
            add(event, "asp", 1, entry(CompatIds.ASP, "crafting", 0, 4, 1, 3));
        } else if (WORKSHOP.equals(event.getName())) {
            add(event, "mets", 1, entry(CompatIds.METS, "titanium_plate", 0, 5, 1, 4),
                    entry(CompatIds.METS, "super_circuit", 0, 2, 1, 1));
        } else if (store(RiftKind.CIRCUITS).equals(event.getName())) {
            add(event, "mets", 1, entry(CompatIds.METS, "superconducting_cable", 0, 5, 2, 6),
                    entry(CompatIds.METS, "super_circuit", 0, 3, 1, 1),
                    entry(CompatIds.METS, "living_circuit", 0, 1, 1, 1));
        } else if (store(RiftKind.CRYSTALS).equals(event.getName())) {
            add(event, "mets", 1, entry(CompatIds.METS, "lithium_battery", 0, 5, 1, 2),
                    entry(CompatIds.METS, "super_lapotron_crystal", 0, 1, 1, 1));
            add(event, "asp", 1, entry(CompatIds.ASP, "crafting", 0, 5, 1, 2),
                    entry(CompatIds.ASP, "crafting", 6, 3, 1, 3),
                    entry(CompatIds.ASP, "crafting", 4, 1, 1, 1));
        } else if (store(RiftKind.FOUNDRY).equals(event.getName())) {
            add(event, "mets", 1, entry(CompatIds.METS, "titanium_plate", 0, 5, 2, 4),
                    entry(CompatIds.METS, "niobium_titanium_plate", 0, 3, 1, 2),
                    entry(CompatIds.METS, "nano_living_metal", 0, 1, 1, 1));
            add(event, "asp", 1, entry(CompatIds.ASP, "crafting", 7, 4, 1, 2),
                    entry(CompatIds.ASP, "crafting", 2, 3, 1, 1),
                    entry(CompatIds.ASP, "crafting", 8, 1, 1, 1));
        } else if (store(RiftKind.ARMORY).equals(event.getName())) {
            add(event, "mets", 1, entry(CompatIds.METS, "rocket", 0, 4, 2, 6),
                    entry(CompatIds.METS, "titanium_plate", 0, 4, 1, 3));
        }
    }

    private static LootEntry entry(String mod, String name, int meta, int weight, int min, int max) {
        boolean allowed = (CompatIds.METS.equals(mod) ? UTModule.METS : UTModule.ASP).isEnabled();
        Item item = allowed ? Item.getByNameOrId(mod + ":" + name) : null;
        LootCondition[] always = new LootCondition[0];
        SetCount count = new SetCount(always, new RandomValueRange(min, max));
        // С нулём игра ворчит в журнал на каждый предмет, у которого видов нет.
        LootFunction[] steps = meta == 0 ? new LootFunction[]{count}
                : new LootFunction[]{new SetMetadata(always, new RandomValueRange(meta)), count};
        return item == null ? null : new LootEntryItem(item, weight, 0, steps, always, mod + ":" + name + ":" + meta);
    }

    /** Нет аддона или предмета в нём, значит, нет и строки. */
    private static void add(LootTableLoadEvent event, String pool, int rolls, LootEntry... entries) {
        LootEntry[] known = java.util.Arrays.stream(entries)
                .filter(java.util.Objects::nonNull).toArray(LootEntry[]::new);
        if (known.length > 0) {
            event.getTable().addPool(new LootPool(known, new LootCondition[0],
                    new RandomValueRange(rolls), new RandomValueRange(0),
                    UnboundTech.MODID + "_" + pool));
        }
    }
}
