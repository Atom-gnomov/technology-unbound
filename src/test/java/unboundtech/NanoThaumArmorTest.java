package unboundtech;


import ic2.api.item.ElectricItem;
import ic2.api.item.IElectricItemManager;
import java.lang.reflect.Proxy;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.ISpecialArmor;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import thaumcraft.api.aspects.AspectList;
import unboundtech.common.crafting.RecipeArmorBanner;
import unboundtech.common.crafting.RecipeUpgradeInfusion;
import unboundtech.common.items.ItemNanoThaumArmor;
import unboundtech.common.items.ItemNanoThaumChestplate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NanoThaumArmorTest {
    private IElectricItemManager oldManager;

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.register();
    }

    /** Заряд в NBT «charge», как у настоящего менеджера IC2. */
    @Before
    public void fakeManager() {
        this.oldManager = ElectricItem.manager;
        ElectricItem.manager = (IElectricItemManager) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{IElectricItemManager.class}, (proxy, method, args) -> {
                    ItemStack stack = (ItemStack) args[0];
                    double stored = stack.hasTagCompound() ? stack.getTagCompound().getDouble("charge") : 0.0;
                    if (method.getName().equals("getCharge")) return stored;
                    double sign = method.getName().equals("charge") ? 1.0 : -1.0;
                    if (!stack.hasTagCompound()) stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
                    stack.getTagCompound().setDouble("charge", Math.max(0.0, stored + sign * (Double) args[1]));
                    return (Double) args[1];
                });
    }

    @After
    public void restoreManager() {
        ElectricItem.manager = this.oldManager;
    }

    private static ItemNanoThaumArmor armor(EntityEquipmentSlot slot) {
        return new ItemNanoThaumArmor(ItemArmor.ArmorMaterial.DIAMOND, slot);
    }

    private static ISpecialArmor.ArmorProperties hit(ItemNanoThaumArmor item, double charge, DamageSource source, double damage) {
        ItemStack stack = new ItemStack(item);
        if (charge > 0) ElectricItem.manager.charge(stack, charge, 3, true, false);
        return item.getProperties(null, stack, source, damage, 0);
    }

    @Test
    public void fullSetShouldAbsorbNinetyTwoPercent() {
        double total = 0;
        for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{EntityEquipmentSlot.HEAD,
                EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET}) {
            total += hit(armor(slot), 2_000_000, DamageSource.CACTUS, 10).AbsorbRatio;
        }
        assertEquals(0.92, total, 1e-9);
    }

    /** 4 000 EU за единицу урона: полная часть держит 500 единиц, пустая ни одной. */
    @Test
    public void absorbedDamageShouldBeLimitedByCharge() {
        for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{EntityEquipmentSlot.HEAD,
                EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET}) {
            assertEquals(500, hit(armor(slot), 2_000_000, DamageSource.CACTUS, 10).AbsorbMax);
            assertEquals(1, hit(armor(slot), 4_000, DamageSource.CACTUS, 10).AbsorbMax);
        }
        assertEquals(500, hit(armor(EntityEquipmentSlot.FEET), 2_000_000, DamageSource.FALL, 20).AbsorbMax);
        assertEquals(0, hit(armor(EntityEquipmentSlot.FEET), 0, DamageSource.FALL, 20).AbsorbMax);
    }

    @Test
    public void emptyArmorShouldAbsorbNothingAndUnblockableShouldPass() {
        assertEquals(0, hit(armor(EntityEquipmentSlot.CHEST), 0, DamageSource.CACTUS, 10).AbsorbMax);
        assertEquals(0.0, hit(armor(EntityEquipmentSlot.CHEST), 2_000_000, DamageSource.MAGIC, 10).AbsorbRatio, 0);
    }

    @Test
    public void onlyBootsShouldHandleFalling() {
        assertEquals(1.0, hit(armor(EntityEquipmentSlot.FEET), 2_000_000, DamageSource.FALL, 5).AbsorbRatio, 0);
        assertTrue(armor(EntityEquipmentSlot.FEET).handleUnblockableDamage(null, ItemStack.EMPTY, DamageSource.FALL, 5, 0));
        assertFalse(armor(EntityEquipmentSlot.LEGS).handleUnblockableDamage(null, ItemStack.EMPTY, DamageSource.FALL, 5, 1));
    }

    @Test
    public void damageShouldCostFourThousandPerPoint() {
        ItemNanoThaumArmor item = armor(EntityEquipmentSlot.CHEST);
        ItemStack stack = new ItemStack(item);
        ElectricItem.manager.charge(stack, 100_000, 3, true, false);
        item.damageArmor(null, stack, DamageSource.CACTUS, 5, 2);
        assertEquals(80_000, ElectricItem.manager.getCharge(stack), 0);
    }

    private static InventoryCrafting grid(ItemStack... stacks) {
        InventoryCrafting inv = new InventoryCrafting(new Container() {
            @Override
            public boolean canInteractWith(EntityPlayer player) {
                return true;
            }
        }, 3, 3);
        for (int i = 0; i < stacks.length; i++) {
            inv.setInventorySlotContents(i, stacks[i]);
        }
        return inv;
    }

    /** Флаг ставится, меняется с возвратом старого и снимается; заряд и узор целы. */
    @Test
    public void bannerShouldAttachSwapAndComeBack() {
        RecipeArmorBanner recipe = new RecipeArmorBanner();
        ItemStack chest = new ItemStack(new ItemNanoThaumChestplate(ItemArmor.ArmorMaterial.DIAMOND));
        ElectricItem.manager.charge(chest, 700_000, 3, true, false);
        NBTTagList patterns = new NBTTagList();
        NBTTagCompound cross = new NBTTagCompound();
        cross.setString("Pattern", "cr");
        cross.setInteger("Color", 14);
        patterns.appendTag(cross);
        ItemStack red = ItemBanner.makeBanner(EnumDyeColor.RED, patterns);
        ItemStack blue = ItemBanner.makeBanner(EnumDyeColor.BLUE, null);
        blue.setCount(5);

        assertFalse(recipe.matches(grid(chest), null));
        assertFalse(recipe.matches(grid(red), null));
        assertFalse(recipe.matches(grid(chest, red, blue), null));
        assertFalse(recipe.matches(grid(chest, red, new ItemStack(Items.STICK)), null));
        assertTrue(recipe.matches(grid(red, chest), null));

        ItemStack flagged = recipe.getCraftingResult(grid(red, chest));
        assertTrue(ItemStack.areItemStacksEqual(red, ItemNanoThaumChestplate.banner(flagged)));
        assertEquals(700_000, ElectricItem.manager.getCharge(flagged), 0);
        assertTrue(recipe.getRemainingItems(grid(red, chest)).get(1).isEmpty());

        assertTrue(flagged.getItem().hasContainerItem(flagged));
        assertFalse(chest.getItem().hasContainerItem(chest));

        ItemStack swapped = recipe.getCraftingResult(grid(flagged, blue));
        assertEquals(1, ItemNanoThaumChestplate.banner(swapped).getCount());
        assertTrue(ItemStack.areItemStacksEqual(red, recipe.getRemainingItems(grid(flagged, blue)).get(0)));

        ItemStack bare = recipe.getCraftingResult(grid(flagged));
        assertTrue(ItemNanoThaumChestplate.banner(bare).isEmpty());
        assertEquals(700_000, ElectricItem.manager.getCharge(bare), 0);
        assertTrue(ItemStack.areItemStacksEqual(red, recipe.getRemainingItems(grid(flagged)).get(0)));
    }

    @Test
    public void infusionShouldKeepEnchantmentsNameAndCharge() {
        RecipeUpgradeInfusion recipe = new RecipeUpgradeInfusion("X", new ItemStack(armor(EntityEquipmentSlot.HEAD)), 6,
                new AspectList(), new ItemStack(Items.IRON_HELMET, 1, Short.MAX_VALUE), new ItemStack[0]);
        ItemStack central = new ItemStack(Items.IRON_HELMET);
        central.addEnchantment(Enchantments.PROTECTION, 4);
        central.setStackDisplayName("Шлем");
        ElectricItem.manager.charge(central, 700_000, 3, true, false);
        central.getTagCompound().setByte("RS.HARDEN", (byte) 3);
        ItemStack out = (ItemStack) recipe.getRecipeOutput(central);
        assertEquals(4, EnchantmentHelper.getEnchantmentLevel(Enchantments.PROTECTION, out));
        assertEquals("Шлем", out.getDisplayName());
        assertEquals(3, out.getTagCompound().getByte("RS.HARDEN"));
        assertEquals(700_000, ElectricItem.manager.getCharge(out), 0);
        assertFalse(((ItemStack) recipe.getRecipeOutput()).hasTagCompound());
    }
}
