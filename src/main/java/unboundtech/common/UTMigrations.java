package unboundtech.common;

import java.util.function.Consumer;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.datafix.FixTypes;
import net.minecraft.util.datafix.IFixableData;
import net.minecraftforge.common.util.ModFixs;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import unboundtech.UnboundTech;

/**
 * Перенос старых миров: Таум-Генератор стал Эфирным Двигателем, таумиевый
 * ключ — ключом IC2. Здесь предметы и имя тайла; сам блок меняет
 * {@code BlockOldGenerator}, а заряд и направление тайл узнаёт по старому
 * тегу ({@code TileAethericEngine.readState}).
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class UTMigrations {

    private static final ResourceLocation OLD_GENERATOR =
            new ResourceLocation(UnboundTech.MODID, "thaum_generator");
    private static final ResourceLocation OLD_WRENCH =
            new ResourceLocation(UnboundTech.MODID, "thaumium_wrench");

    private UTMigrations() {
    }

    public static void register() {
        ModFixs fixes = FMLCommonHandler.instance().getDataFixer().init(UnboundTech.MODID, 1);
        fixes.registerFix(FixTypes.BLOCK_ENTITY, fix(tag -> {
            if (OLD_GENERATOR.toString().equals(tag.getString("id"))) {
                tag.setString("id", UnboundTech.MODID + ":" + UTBlocks.AETHERIC_ENGINE);
            }
        }));
        // Таумиевый ключ держал 200 применений, ключ IC2 держит 120: износ
        // переносится долей, иначе старый ключ ломался бы с первого раза.
        fixes.registerFix(FixTypes.ITEM_INSTANCE, fix(tag -> {
            if (OLD_WRENCH.toString().equals(tag.getString("id"))) {
                tag.setShort("Damage", (short) (tag.getShort("Damage") * 3 / 5));
            }
        }));
    }

    private static IFixableData fix(Consumer<NBTTagCompound> change) {
        return new IFixableData() {
            @Override
            public int getFixVersion() {
                return 1;
            }

            @Override
            public NBTTagCompound fixTagCompound(NBTTagCompound tag) {
                change.accept(tag);
                return tag;
            }
        };
    }

    @SubscribeEvent
    public static void remapItems(RegistryEvent.MissingMappings<Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<Item> lost : event.getAllMappings()) {
            if (OLD_GENERATOR.equals(lost.key)) {
                lost.remap(Item.getItemFromBlock(UTBlocks.aethericEngine));
            } else if (OLD_WRENCH.equals(lost.key)) {
                Item wrench = ForgeRegistries.ITEMS.getValue(new ResourceLocation("ic2", "wrench"));
                if (wrench != null) {
                    lost.remap(wrench);
                }
            }
        }
    }
}
