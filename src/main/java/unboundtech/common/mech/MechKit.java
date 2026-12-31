package unboundtech.common.mech;

import ic2.api.item.IC2Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.NonNullList;

/**
 * Механистское исполнение снаряжения IC2 (docs/design/mechanist_gear.md):
 * тот же предмет с меткой. Отличаются только название и вид.
 */
public enum MechKit {

    BRONZE_HELMET("bronze_helmet", "bronze_1"), BRONZE_CHESTPLATE("bronze_chestplate", "bronze_1"),
    BRONZE_LEGGINGS("bronze_leggings", "bronze_2"), BRONZE_BOOTS("bronze_boots", "bronze_1"),
    NANO_HELMET("nano_helmet", "nano_1"), NANO_CHESTPLATE("nano_chestplate", "nano_1"),
    NANO_LEGGINGS("nano_leggings", "nano_2"), NANO_BOOTS("nano_boots", "nano_1"),
    QUANTUM_HELMET("quantum_helmet", "quantum_1"), QUANTUM_CHESTPLATE("quantum_chestplate", "quantum_1"),
    QUANTUM_LEGGINGS("quantum_leggings", "quantum_2"), QUANTUM_BOOTS("quantum_boots", "quantum_1"),
    ALLOY_CHESTPLATE("alloy_chestplate", "alloy_1"),
    BATPACK("batpack", "batpack_1"), LAPPACK("lappack", "lappack_1"),
    JETPACK("jetpack_electric", "jetpack_1"), GOGGLES("nightvision_goggles", "nightvision_1"),
    STATIC_BOOTS("static_boots", "rubber_1"),
    BRONZE_SWORD("bronze_sword", null), CHAINSAW("chainsaw", null),
    NANO_SABER("nano_saber", null), MINING_LASER("mining_laser", null);

    private static final String TAG = "utMech";

    /** Имя предмета IC2; оно же имя значка. */
    public final String id;
    /** Текстура на теле или null, если вещь не надевается. */
    public final String layer;

    MechKit(String id, String layer) {
        this.id = id;
        this.layer = layer;
    }

    /** Разряженная вещь в исполнении механистов; пустой стек, если IC2 её не отдаёт. */
    public ItemStack stack() {
        ItemStack stack = IC2Items.getItem(this.id);
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack made = stack.copy();
        made.setTagInfo(TAG, new NBTTagString(this.id));
        NBTTagCompound display = made.getOrCreateSubCompound("display");
        display.setString("LocName", "unboundtech.mech." + this.id);
        return made;
    }

    /** @return исполнение этого стека или null для обычной вещи. */
    public static MechKit of(ItemStack stack) {
        NBTTagCompound tag = stack.isEmpty() ? null : stack.getTagCompound();
        if (tag == null || !tag.hasKey(TAG)) {
            return null;
        }
        String id = tag.getString(TAG);
        for (MechKit kit : values()) {
            if (kit.id.equals(id)) {
                return kit;
            }
        }
        return null;
    }

    public static void addAll(NonNullList<ItemStack> list) {
        for (MechKit kit : values()) {
            ItemStack stack = kit.stack();
            if (!stack.isEmpty()) {
                list.add(stack);
            }
        }
    }
}
