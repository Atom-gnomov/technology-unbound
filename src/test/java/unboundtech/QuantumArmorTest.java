package unboundtech;

import ic2.api.item.ElectricItem;
import ic2.api.item.IElectricItemManager;
import java.lang.reflect.Proxy;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Bootstrap;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraftforge.common.ISpecialArmor;
import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import unboundtech.common.items.ItemQuantIchorArmor;
import unboundtech.common.items.ItemQuantVoidArmor;
import unboundtech.common.items.ItemQuantumHybridArmor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Числа `quantum_hybrid_armour.md` §4 и §5. */
public class QuantumArmorTest {

    private static final EntityEquipmentSlot[] SLOTS = {EntityEquipmentSlot.HEAD,
            EntityEquipmentSlot.CHEST, EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET};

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
                    NBTTagCompound tag = ((ItemStack) args[0]).getTagCompound();
                    double stored = tag == null ? 0.0 : tag.getDouble("charge");
                    if (method.getName().equals("getCharge")) return stored;
                    tag.setDouble("charge", stored - (Double) args[1]);
                    return (Double) args[1];
                });
    }

    @After
    public void restoreManager() {
        ElectricItem.manager = this.oldManager;
    }

    private static ItemQuantumHybridArmor voidPart(EntityEquipmentSlot slot) {
        return new ItemQuantVoidArmor(ItemArmor.ArmorMaterial.DIAMOND, slot);
    }

    private static ItemQuantumHybridArmor ichorPart(EntityEquipmentSlot slot) {
        return new ItemQuantIchorArmor(ItemArmor.ArmorMaterial.DIAMOND, slot);
    }

    private static ItemStack charged(ItemQuantumHybridArmor item, double charge) {
        ItemStack stack = new ItemStack(item);
        stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound().setDouble("charge", charge);
        return stack;
    }

    private static ISpecialArmor.ArmorProperties hit(ItemQuantumHybridArmor item, double charge,
                                                     DamageSource source, double damage) {
        return item.getProperties(null, charged(item, charge), source, damage, 0);
    }

    @Test
    public void bothSetsShouldAbsorbNinetyFivePercent() {
        double voidTotal = 0;
        double ichorTotal = 0;
        for (EntityEquipmentSlot slot : SLOTS) {
            voidTotal += hit(voidPart(slot), 20_000_000, DamageSource.CACTUS, 10).AbsorbRatio;
            ichorTotal += hit(ichorPart(slot), 0, DamageSource.CACTUS, 10).AbsorbRatio;
        }
        assertEquals(0.95, voidTotal, 1e-9);
        assertEquals(0.95, ichorTotal, 1e-9);
    }

    @Test
    public void fullVoidPartShouldHoldThirteenHundredDamage() {
        for (EntityEquipmentSlot slot : SLOTS) {
            assertEquals(1333, hit(voidPart(slot), 20_000_000, DamageSource.CACTUS, 10).AbsorbMax);
            assertEquals(0, hit(voidPart(slot), 0, DamageSource.CACTUS, 10).AbsorbMax);
        }
    }

    /** Очки брони действуют, пока есть заряд; без них комплект слабее нано-брони IC2. */
    @Test
    public void armourPointsShouldFollowTheCharge() {
        for (EntityEquipmentSlot slot : SLOTS) {
            ItemQuantumHybridArmor part = voidPart(slot);
            assertTrue(part.getAttributeModifiers(slot, charged(part, 20_000_000))
                    .containsKey(SharedMonsterAttributes.ARMOR.getName()));
            assertFalse(part.getAttributeModifiers(slot, charged(part, 0))
                    .containsKey(SharedMonsterAttributes.ARMOR.getName()));
            assertEquals(0, part.getArmorDisplay(null, charged(part, 20_000_000), 2));
        }
    }

    @Test
    public void onlyVoidShouldStopMagicAndNothingShouldStopHunger() {
        ItemQuantumHybridArmor dark = voidPart(EntityEquipmentSlot.CHEST);
        ItemQuantumHybridArmor gold = ichorPart(EntityEquipmentSlot.CHEST);
        assertTrue(dark.handleUnblockableDamage(null, ItemStack.EMPTY, DamageSource.MAGIC, 5, 2));
        assertTrue(hit(dark, 20_000_000, DamageSource.MAGIC, 5).AbsorbRatio > 0);
        assertFalse(gold.handleUnblockableDamage(null, ItemStack.EMPTY, DamageSource.MAGIC, 5, 2));
        for (DamageSource source : new DamageSource[]{DamageSource.STARVE, DamageSource.DROWN,
                DamageSource.OUT_OF_WORLD}) {
            assertFalse(dark.handleUnblockableDamage(null, ItemStack.EMPTY, source, 5, 2));
        }
    }

    /** §4.3г: бесконечный заряд не вынимается наружу и не заряжается. */
    @Test
    public void ichorChargeShouldStayInside() {
        ItemStack stack = new ItemStack(ichorPart(EntityEquipmentSlot.CHEST));
        IElectricItemManager manager = ((ItemQuantIchorArmor) stack.getItem()).getManager(stack);
        assertEquals(0.0, manager.discharge(stack, 1000, 4, true, true, false), 0);
        assertEquals(0.0, manager.discharge(stack, 1000, 4, true, false, false), 0);
        assertEquals(0.0, manager.charge(stack, 1000, 4, true, false), 0);
        assertTrue(manager.use(stack, 1.0e9, null));
        assertEquals(manager.getMaxCharge(stack), manager.getCharge(stack), 0);
    }

    @Test
    public void fallingShouldBeFreeForTenBlocks() {
        ItemQuantumHybridArmor boots = voidPart(EntityEquipmentSlot.FEET);
        ItemStack stack = charged(boots, 1_000_000);
        boots.damageArmor(null, stack, DamageSource.FALL, 7, 0);
        assertEquals(1_000_000, ElectricItem.manager.getCharge(stack), 0);
        boots.damageArmor(null, stack, DamageSource.FALL, 9, 0);
        assertEquals(970_000, ElectricItem.manager.getCharge(stack), 0);
        assertEquals(1.0, hit(boots, 1_000_000, DamageSource.FALL, 40).AbsorbRatio, 0);
    }
}
