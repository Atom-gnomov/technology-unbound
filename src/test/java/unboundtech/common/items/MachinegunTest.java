package unboundtech.common.items;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.init.Bootstrap;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.junit.BeforeClass;
import org.junit.Test;
import unboundtech.common.entities.EntityFluxBullet;

/** Разброс, нагрев, выбор ленты и вес пулемёта. */
public class MachinegunTest {

    private static final int FIRE = EntityFluxBullet.TYPE_INCENDIARY;
    private static final int VIS = EntityFluxBullet.TYPE_VIS;
    private static final int SPARK = EntityFluxBullet.TYPE_SPARK;

    private static ItemFluxMachinegun gun;

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.register();
        gun = new ItemFluxMachinegun();
    }

    private static ItemStack shot(float heat, long when) {
        ItemStack stack = new ItemStack(gun);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setFloat("UTHeat", heat);
        tag.setLong("UTShot", when);
        stack.setTagCompound(tag);
        return stack;
    }

    @Test
    public void spreadGrowsFromOneDegreeToSix() {
        assertEquals(1.0F, ItemFluxMachinegun.spread(0.0F), 1e-6F);
        assertEquals(6.0F, ItemFluxMachinegun.spread(ItemFluxMachinegun.HEAT_TICKS), 1e-6F);
    }

    @Test
    public void barrelKeepsHeatBetweenShotsAndCoolsInTwoSeconds() {
        ItemStack hot = shot(40.0F, 1000);
        assertEquals("в очереди не остывает", 40.0F,
                ItemFluxMachinegun.heat(hot, 1000 + ItemFluxMachinegun.SHOT_TICKS), 1e-6F);
        assertEquals(20.0F, ItemFluxMachinegun.heat(hot, 1026), 1e-6F);
        assertEquals(0.0F, ItemFluxMachinegun.heat(hot, 1046), 1e-6F);
        assertEquals("метка из другого мира", 0.0F, ItemFluxMachinegun.heat(hot, 5), 1e-6F);
    }

    @Test
    public void emptyGunTakesTheSameBeltFirst() {
        int same = ItemFluxMachinegun.rank(VIS, 0, VIS, 10);
        assertTrue(same < ItemFluxMachinegun.rank(VIS, 0, VIS + 1, 60));
        assertTrue("полная раньше начатой", ItemFluxMachinegun.rank(VIS, 0, VIS, 60) < same);
    }

    @Test
    public void startedBeltGivesWayToTheNextKind() {
        int next = ItemFluxMachinegun.rank(SPARK, 30, FIRE, 60);
        assertTrue("за последним видом идёт первый", next < ItemFluxMachinegun.rank(SPARK, 30, VIS, 60));
        int same = ItemFluxMachinegun.rank(SPARK, 30, SPARK, 60);
        assertTrue("свой вид последним", ItemFluxMachinegun.rank(SPARK, 30, SPARK - 1, 1) < same);
        assertNotEquals(Integer.MAX_VALUE, same);
        assertEquals("менять на такую же незачем", Integer.MAX_VALUE,
                ItemFluxMachinegun.rank(SPARK, 30, SPARK, 30));
    }

    @Test
    public void bothHandsAreSlowedIndependently() {
        String speed = SharedMonsterAttributes.MOVEMENT_SPEED.getName();
        ItemStack stack = new ItemStack(gun);
        AttributeModifier main = stack.getAttributeModifiers(EntityEquipmentSlot.MAINHAND)
                .get(speed).iterator().next();
        AttributeModifier off = stack.getAttributeModifiers(EntityEquipmentSlot.OFFHAND)
                .get(speed).iterator().next();
        assertEquals(-0.3, main.getAmount(), 1e-6);
        assertEquals("умножает, а не вычитает", 2, main.getOperation());
        assertEquals(-0.3, off.getAmount(), 1e-6);
        assertNotEquals(main.getID(), off.getID());
        assertTrue(stack.getAttributeModifiers(EntityEquipmentSlot.HEAD).isEmpty());
    }

    @Test
    public void reloadMarkGoesStale() {
        ItemStack stack = new ItemStack(gun);
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagCompound reload = new NBTTagCompound();
        reload.setLong("start", 100);
        tag.setTag("UTReload", reload);
        stack.setTagCompound(tag);
        assertTrue(ItemFluxMachinegun.isReloading(stack, 130));
        assertFalse(ItemFluxMachinegun.isReloading(stack, 1000));
        assertFalse(ItemFluxMachinegun.isReloading(stack, 0));
    }
}
