package unboundtech.common.crafting;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapelessOreRecipe;
import thaumcraft.api.IGoggles;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.InfusionRecipe;
import thaumcraft.api.crafting.ShapedArcaneRecipe;
import thaumcraft.common.config.ConfigItems;

/**
 * Очки откровения внутри чужого шлема ({@code goggles_in_helmet.md}). Шлем
 * остаётся собой, на него ставится метка: её же порт вешает на боевой
 * таум-шлем и понимает на любом другом ({@code GogglesHelper}).
 */
public final class GogglesInside {

    public static final String TAG = "goggles";

    /** Простые шлемы: материал не сопротивляется, хватает верстака. */
    public static final Item[] PLAIN = {Items.LEATHER_HELMET, Items.CHAINMAIL_HELMET, Items.IRON_HELMET,
            Items.GOLDEN_HELMET, Items.DIAMOND_HELMET};

    private GogglesInside() {
    }

    public static boolean has(ItemStack helmet) {
        return !helmet.isEmpty() && helmet.hasTagCompound() && helmet.getTagCompound().hasKey(TAG);
    }

    /** Метка стоит, а сам предмет про очки ничего не знает. */
    public static boolean foreign(ItemStack helmet) {
        return has(helmet) && !(helmet.getItem() instanceof IGoggles);
    }

    public static ItemStack put(ItemStack helmet) {
        ItemStack result = helmet.copy();
        result.setCount(1);
        result.setTagInfo(TAG, new NBTTagByte((byte) 1));
        return result;
    }

    public static ItemStack goggles() {
        return new ItemStack(ConfigItems.itemGoggles, 1, OreDictionary.WILDCARD_VALUE);
    }

    private static ItemStack any(Item helmet) {
        return new ItemStack(helmet, 1, OreDictionary.WILDCARD_VALUE);
    }

    /** Шлем в сетке или пустой стек, если очки в нём уже есть. */
    private static ItemStack bare(IInventory grid) {
        for (int i = 0; i < grid.getSizeInventory(); i++) {
            ItemStack stack = grid.getStackInSlot(i);
            if (stack.getItem() instanceof ItemArmor && stack.getItem() != ConfigItems.itemGoggles
                    && ((ItemArmor) stack.getItem()).armorType == EntityEquipmentSlot.HEAD) {
                return has(stack) ? ItemStack.EMPTY : stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Верстак. */
    public static final class Plain extends ShapelessOreRecipe {

        public Plain(ResourceLocation group, Item helmet) {
            super(group, put(new ItemStack(helmet)), any(helmet), goggles());
        }

        @Override
        public boolean matches(InventoryCrafting grid, World world) {
            return super.matches(grid, world) && !bare(grid).isEmpty();
        }

        @Override
        public ItemStack getCraftingResult(InventoryCrafting grid) {
            return put(bare(grid));
        }
    }

    /** Магический верстак. */
    public static final class Arcane extends ShapedArcaneRecipe {

        public Arcane(String research, Item helmet, AspectList vis, Object... shape) {
            super(research, put(new ItemStack(helmet)), vis, shape);
        }

        @Override
        public boolean matches(IInventory grid, World world, EntityPlayer player) {
            return super.matches(grid, world, player) && !bare(grid).isEmpty();
        }

        @Override
        public ItemStack getCraftingResult(IInventory grid) {
            return put(bare(grid));
        }
    }

    /** Наполнение: метку на шлем в центре ставит сама матрица, заряд и чары остаются. */
    public static final class Infused extends InfusionRecipe {

        public Infused(String research, int instability, AspectList aspects, ItemStack helmet,
                       List<ItemStack> parts) {
            super(research, new Object[]{TAG, new NBTTagByte((byte) 1)}, instability, aspects, helmet,
                    parts.toArray(new ItemStack[0]));
        }

        @Override
        public boolean matches(ArrayList<ItemStack> input, ItemStack central, World world, EntityPlayer player) {
            return !has(central) && super.matches(input, central, world, player);
        }
    }
}
