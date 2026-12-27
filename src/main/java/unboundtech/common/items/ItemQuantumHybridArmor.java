package unboundtech.common.items;

import ic2.api.item.IElectricItem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Квант-Гибридная броня (`quantum_hybrid_armour.md`), пока только облик.
 *
 * Внешность выбрал владелец по эскизам (2026-12-26 и 27), роба и шаровары
 * канона (ХФ-8) заменены: Пустотный путь — «Ходячий узел», Ихорный —
 * «Механический змей».
 *
 * ⚠️ Берёт заряд, чтобы были видны оба вида, с током и без него. Защиты,
 * лечения и полёта по канону ещё нет, поэтому предметы скрыты из вкладки.
 */
public class ItemQuantumHybridArmor extends ItemArmor implements IElectricItem {

    private static final double CAPACITY = 20_000_000.0;
    private static final double TRANSFER_LIMIT = 12_000.0;
    private static final int TIER = 4;
    /** Ниже этой доли огни мигают: заряд на исходе. */
    private static final double LOW_CHARGE = 0.1;
    private static final int BLINK_TICKS = 8;

    /** 0 — Пустотный (А), 1 — Ихорный (Б). */
    public final int path;

    /** {@code ModelBiped} в поле безопасен для сервера: {@code ItemArmor} держит такие же. */
    private ModelBiped model;

    public ItemQuantumHybridArmor(ArmorMaterial material, EntityEquipmentSlot slot, int path) {
        super(material, 0, slot);
        this.path = path;
        this.setMaxDamage(0);
        this.setNoRepair();
    }

    @Override
    public boolean canProvideEnergy(ItemStack stack) {
        return false;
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
    public boolean showDurabilityBar(ItemStack stack) {
        return true;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1.0 - Math.min(1.0, ItemNanoThaumArmor.charge(stack) / CAPACITY);
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity,
                                  EntityEquipmentSlot slot, String type) {
        return this.path == 0
                ? "unboundtech:textures/models/armor/quant_void.png"
                : "unboundtech:textures/models/armor/quant_ichor.png";
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ModelBiped getArmorModel(EntityLivingBase entity, ItemStack stack,
                                    EntityEquipmentSlot slot, ModelBiped fallback) {
        if (this.model == null) {
            this.model = this.path == 0
                    ? new unboundtech.client.model.ModelQuantVoidArmour()
                    : new unboundtech.client.model.ModelQuantIchorArmour();
        }
        double charge = ItemNanoThaumArmor.charge(stack);
        boolean lit = charge > LOW_CHARGE * CAPACITY || entity.ticksExisted / BLINK_TICKS % 2 == 0;
        if (this.path == 0) {
            ((unboundtech.client.model.ModelQuantVoidArmour) this.model).prepare(slot, charge > 0, lit);
        } else {
            ((unboundtech.client.model.ModelQuantIchorArmour) this.model).prepare(slot, charge > 0, lit);
        }
        return this.model;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        lines.add((this.path == 0 ? "§5" : "§6") + I18n.translateToLocal(
                "unboundtech.tooltip.quant_" + (this.path == 0 ? "void" : "ichor")));
        lines.add("§8" + I18n.translateToLocal("unboundtech.tooltip.nano_thaum_proto"));
    }
}
