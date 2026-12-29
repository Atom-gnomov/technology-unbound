package unboundtech.common.items;

import com.google.common.collect.Multimap;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.compat.ic2.IC2Handles;

/**
 * Квант-Гибридная броня (`quantum_hybrid_armour.md`), общее у двух путей.
 *
 * Комплект гасит 95 % урона по 15 000 EU за единицу. Очки брони только
 * рисуются в полоске (§4.3а), в расчёт урона они не идут, поэтому пять
 * процентов проходят всегда.
 *
 * Умения квантового костюма (воздух, лечение ядов, бег, прыжок) исполняет сам
 * код IC2: его предметы работают с любой вещью, у которой есть заряд.
 */
public abstract class ItemQuantumHybridArmor extends ItemThaumElectricArmor {

    public static final double CAPACITY = 20_000_000.0;
    private static final double ENERGY_PER_DAMAGE = 15_000.0;
    private static final double ABSORPTION = 0.95;
    private static final double TRANSFER_LIMIT = 12_000.0;
    protected static final int TIER = 4;
    /** Как у квантовых ботинок IC2: первые десять блоков падения бесплатны. */
    private static final int FREE_FALL_DAMAGE = 7;

    /** Часть квантового костюма, чьи умения сохраняет эта; ищется при первой надобности. */
    private Item quantum;

    protected ItemQuantumHybridArmor(ArmorMaterial material, EntityEquipmentSlot slot) {
        super(material, slot);
    }

    @Override
    protected double energyPerDamage() {
        return ENERGY_PER_DAMAGE;
    }

    @Override
    protected double absorption() {
        return ABSORPTION;
    }

    @Override
    public double getMaxCharge(ItemStack stack) {
        return CAPACITY;
    }

    @Override
    public int getTier(ItemStack stack) {
        return TIER;
    }

    @Override
    public double getTransferLimit(ItemStack stack) {
        return TRANSFER_LIMIT;
    }

    @Override
    protected double fallAbsorption(double damage) {
        return 1.0;
    }

    @Override
    public void damageArmor(EntityLivingBase entity, ItemStack stack, DamageSource source, int damage, int slot) {
        int paid = source == DamageSource.FALL ? damage - FREE_FALL_DAMAGE : damage;
        if (paid > 0) {
            super.damageArmor(entity, stack, source, paid, slot);
        }
    }

    /** Полоску рисует атрибут брони, вторая прибавка удвоила бы её. */
    @Override
    public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot) {
        return 0;
    }

    /**
     * Очки 4/9/8/4 действуют, пока есть заряд, и ослабляют то, что прошло мимо
     * поглощения. Так же устроена нано-броня IC2: без очков квантовый комплект
     * пропускал бы больше, чем она.
     */
    @Override
    public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack stack) {
        Multimap<String, AttributeModifier> map = super.getAttributeModifiers(slot, stack);
        if (!this.powered(stack)) {
            map.removeAll(SharedMonsterAttributes.ARMOR.getName());
            map.removeAll(SharedMonsterAttributes.ARMOR_TOUGHNESS.getName());
        }
        return map;
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        boolean head = this.armorType == EntityEquipmentSlot.HEAD;
        // Шлему IC2 клиент не нужен, а ногам нужен: там считается движение.
        if (!head || !world.isRemote) {
            if (head) {
                // Ночное зрение здесь своё, без слепоты на свету: переключатель IC2 держим занятым.
                NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : new NBTTagCompound();
                tag.removeTag("Nightvision");
                tag.setByte("toggleTimer", (byte) 2);
                stack.setTagCompound(tag);
            }
            Item original = this.quantumPart();
            if (original instanceof ItemArmor) {
                original.onArmorTick(world, player, stack);
            }
        }
        super.onArmorTick(world, player, stack);
    }

    private Item quantumPart() {
        if (this.quantum == null) {
            this.quantum = IC2Handles.item("quantum_" + partName(this.armorType)).getItem();
        }
        return this.quantum;
    }

    private static String partName(EntityEquipmentSlot slot) {
        switch (slot) {
            case HEAD: return "helmet";
            case CHEST: return "chestplate";
            case LEGS: return "leggings";
            default: return "boots";
        }
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        this.addEmptyWarning(stack, lines);
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.quant.absorb"));
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.quant." + this.armorType.getName()));
        if (this.armorType == EntityEquipmentSlot.FEET) {
            lines.add(TextFormatting.DARK_GRAY + I18n.translateToLocalFormatted("unboundtech.tooltip.quant.jump",
                    unboundtech.client.IC2Keys.boost()));
        }
        this.addPathInformation(stack, lines);
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.set"));
        lines.add(TextFormatting.DARK_PURPLE + I18n.translateToLocal("tc.visdiscount") + ": " + this.visDiscount() + "%");
        super.addInformation(stack, world, lines, flag);
    }

    @SideOnly(Side.CLIENT)
    protected abstract void addPathInformation(ItemStack stack, List<String> lines);
}
