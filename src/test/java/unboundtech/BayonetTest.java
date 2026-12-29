package unboundtech;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.BeforeClass;
import org.junit.Test;
import unboundtech.common.items.Bayonet;
import unboundtech.common.items.ItemFluxArquebus;

/** Меч на стволе: наследует урон и зачарования, возвращается таким же. */
public class BayonetTest {

    private static ItemStack gun;

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.register();
        gun = new ItemStack(new ItemFluxArquebus(false));
    }

    private static ItemStack sword() {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD, 1, 100);
        sword.addEnchantment(Enchantments.SHARPNESS, 5);
        sword.addEnchantment(Enchantments.UNBREAKING, 3);
        sword.setStackDisplayName("Клинок");
        return sword;
    }

    private static double attribute(ItemStack stack, String name) {
        double sum = 0.0;
        for (AttributeModifier modifier : stack.getAttributeModifiers(EntityEquipmentSlot.MAINHAND).get(name)) {
            sum += modifier.getAmount();
        }
        return sum;
    }

    private static int level(Enchantment enchantment, ItemStack stack) {
        return EnchantmentHelper.getEnchantmentLevel(enchantment, stack);
    }

    @Test
    public void bayonetHitsHarderThanTheSwordAndJustAsFast() {
        String damage = SharedMonsterAttributes.ATTACK_DAMAGE.getName();
        String speed = SharedMonsterAttributes.ATTACK_SPEED.getName();
        ItemStack armed = Bayonet.fix(gun, sword());
        assertEquals(attribute(sword(), damage) + Bayonet.REACH_DAMAGE, attribute(armed, damage), 1e-6);
        assertEquals(attribute(sword(), speed), attribute(armed, speed), 1e-6);
        assertEquals("приклад: 1 + 2", 2.0, attribute(gun, damage), 1e-6);
    }

    @Test
    public void swordComesBackUntouched() {
        assertTrue(ItemStack.areItemStacksEqual(sword(), Bayonet.blade(Bayonet.fix(gun, sword()))));
    }

    /** Прочность с меча не должна достаться аркебузе, а её собственная — пропасть. */
    @Test
    public void onlyBladeEnchantmentsMoveToTheGun() {
        ItemStack mended = gun.copy();
        mended.addEnchantment(Enchantments.MENDING, 1);
        ItemStack armed = Bayonet.fix(mended, sword());
        assertEquals(5, level(Enchantments.SHARPNESS, armed));
        assertEquals(0, level(Enchantments.UNBREAKING, armed));
        ItemStack bare = Bayonet.detach(armed);
        assertEquals(0, level(Enchantments.SHARPNESS, bare));
        assertEquals(1, level(Enchantments.MENDING, bare));
        assertFalse(Bayonet.isFixed(bare));
        assertTrue(ItemStack.areItemStacksEqual(mended, bare));
    }

    @Test
    public void onlySwordsFit() {
        assertTrue(Bayonet.accepts(new ItemStack(Items.WOODEN_SWORD)));
        assertFalse(Bayonet.accepts(new ItemStack(Items.DIAMOND_AXE)));
        assertFalse(Bayonet.accepts(new ItemStack(Items.DIAMOND_PICKAXE)));
        assertFalse(Bayonet.accepts(gun));
        assertFalse(Bayonet.accepts(ItemStack.EMPTY));
    }

    /** Зачарование из удалённого мода игра отдаёт как null. */
    @Test
    public void unknownEnchantmentDoesNotCrash() {
        ItemStack sword = sword();
        NBTTagCompound lost = new NBTTagCompound();
        lost.setShort("id", (short) 32000);
        lost.setShort("lvl", (short) 1);
        sword.getEnchantmentTagList().appendTag(lost);
        ItemStack armed = Bayonet.fix(gun, sword);
        assertEquals(5, level(Enchantments.SHARPNESS, armed));
        assertFalse(Bayonet.isFixed(Bayonet.detach(armed)));
        assertTrue(ItemStack.areItemStacksEqual(sword, Bayonet.blade(armed)));
    }

    /** Алтарь, расходуя аркебузу, оставляет меч на пьедестале. */
    @Test
    public void consumedGunLeavesTheSword() {
        ItemStack armed = Bayonet.fix(gun, sword());
        assertTrue(ItemStack.areItemStacksEqual(sword(), armed.getItem().getContainerItem(armed)));
        assertFalse(gun.getItem().hasContainerItem(gun));
    }
}
