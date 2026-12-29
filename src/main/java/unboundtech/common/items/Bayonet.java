package unboundtech.common.items;

import com.google.common.collect.Multimap;
import java.util.Map;
import java.util.Set;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.items.ItemHandlerHelper;
import unboundtech.UnboundTech;

/**
 * Штык (`bayonet_arquebus.md`): чужой меч лежит в NBT аркебузы целиком и
 * возвращается таким же. От него берутся урон, скорость удара и зачарования;
 * собственные действия клинка не вызываются, поэтому он не изнашивается и не
 * тратит заряд.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class Bayonet {

    private static final String TAG = "UTBayonet";
    private static final String TAG_STABS = "UTStabs";
    /** §4.2: прибавка за длинное древко. */
    public static final double REACH_DAMAGE = 2.0;
    /** §5: единица прочности аркебузы за столько ударов. */
    static final int STABS_PER_WEAR = 4;

    private Bayonet() {
    }

    /** Любой меч, в том числе чужой, который лишь называет себя мечом. Пила IC2 ещё и топор. */
    public static boolean accepts(ItemStack stack) {
        // Клинок на стволе бил бы на пять блоков при десяти патронах в запасе.
        if (stack.isEmpty() || stack.getItem() instanceof ItemFluxArquebus
                || stack.getItem() instanceof ItemIchorIridiumBlade) {
            return false;
        }
        Set<String> classes = stack.getItem().getToolClasses(stack);
        return stack.getItem() instanceof ItemSword || classes.contains("sword")
                && !classes.contains("axe") && !classes.contains("pickaxe");
    }

    /** Стоит ли штык. Меч из удалённого мода не восстановить, но крепление занято. */
    public static boolean isFixed(ItemStack gun) {
        return gun.hasTagCompound() && gun.getTagCompound().hasKey(TAG);
    }

    public static ItemStack blade(ItemStack gun) {
        return isFixed(gun) ? new ItemStack(gun.getTagCompound().getCompoundTag(TAG)) : ItemStack.EMPTY;
    }

    /** Аркебуза с этим мечом на стволе. */
    public static ItemStack fix(ItemStack gun, ItemStack blade) {
        ItemStack result = gun.copy();
        result.setCount(1);
        ItemStack single = blade.copy();
        single.setCount(1);
        result.setTagInfo(TAG, single.writeToNBT(new NBTTagCompound()));
        Map<Enchantment, Integer> all = EnchantmentHelper.getEnchantments(result);
        for (Map.Entry<Enchantment, Integer> entry : EnchantmentHelper.getEnchantments(single).entrySet()) {
            if (isForBlade(entry.getKey())) {
                all.put(entry.getKey(), entry.getValue());
            }
        }
        EnchantmentHelper.setEnchantments(all, result);
        return result;
    }

    /** Та же аркебуза без меча. */
    public static ItemStack detach(ItemStack gun) {
        ItemStack result = gun.copy();
        result.setCount(1);
        if (isFixed(gun)) {
            Map<Enchantment, Integer> own = EnchantmentHelper.getEnchantments(result);
            own.keySet().removeIf(Bayonet::isForBlade);
            EnchantmentHelper.setEnchantments(own, result);
            result.getTagCompound().removeTag(TAG);
            result.getTagCompound().removeTag(TAG_STABS);
        }
        return result;
    }

    /**
     * Зачарования для удара. На саму аркебузу их не наложить, поэтому при снятии
     * все такие уходят вместе с мечом, а её собственные остаются. Зачарование из
     * удалённого мода приходит как null.
     */
    private static boolean isForBlade(Enchantment enchantment) {
        return enchantment != null && enchantment.type == EnumEnchantmentType.WEAPON;
    }

    /** Урон и скорость удара меча; прочие его свойства сюда не попадают. */
    static void addStrike(ItemStack gun, Multimap<String, AttributeModifier> to) {
        Multimap<String, AttributeModifier> from =
                blade(gun).getAttributeModifiers(EntityEquipmentSlot.MAINHAND);
        String damage = SharedMonsterAttributes.ATTACK_DAMAGE.getName();
        String speed = SharedMonsterAttributes.ATTACK_SPEED.getName();
        to.putAll(speed, from.get(speed));
        boolean lengthened = false;
        for (AttributeModifier modifier : from.get(damage)) {
            if (!lengthened && modifier.getOperation() == 0) {
                modifier = new AttributeModifier(modifier.getID(), modifier.getName(),
                        modifier.getAmount() + REACH_DAMAGE, 0);
                lengthened = true;
            }
            to.put(damage, modifier);
        }
    }

    /** Удар штыком: каждый четвёртый стоит аркебузе единицу прочности. */
    static void strike(ItemStack gun, EntityLivingBase holder) {
        int stabs = (gun.getTagCompound().getInteger(TAG_STABS) + 1) % STABS_PER_WEAR;
        gun.getTagCompound().setInteger(TAG_STABS, stabs);
        if (stabs == 0) {
            wear(gun, holder);
        }
    }

    /**
     * Износ аркебузы. Сломавшись, она роняет меч на землю: руку, из которой
     * исчез предмет, игра следом очищает, и положенное туда пропало бы.
     */
    static void wear(ItemStack gun, EntityLivingBase holder) {
        ItemStack blade = blade(gun);
        gun.damageItem(1, holder);
        if (gun.isEmpty() && !blade.isEmpty() && !holder.world.isRemote) {
            holder.entityDropItem(blade, 0.5F);
        }
    }

    /**
     * Наковальня расходует второй ствол; меч с аркебузы и лента из пулемёта
     * достаются игроку. Запретить само соединение нельзя: при отмене в ячейке
     * остаётся прежний результат.
     */
    @SubscribeEvent
    public static void onAnvil(AnvilRepairEvent event) {
        if (!event.getEntityPlayer().world.isRemote) {
            ItemStack spent = event.getIngredientInput();
            ItemHandlerHelper.giveItemToPlayer(event.getEntityPlayer(), blade(spent));
            ItemHandlerHelper.giveItemToPlayer(event.getEntityPlayer(), ItemFluxMachinegun.belt(spent));
        }
    }
}
