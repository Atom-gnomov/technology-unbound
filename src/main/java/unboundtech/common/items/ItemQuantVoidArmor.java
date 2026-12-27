package unboundtech.common.items;

import ic2.api.item.ElectricItem;
import java.util.List;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.IWarpingGear;

/**
 * Квант-Пустотный путь (§4.1), облик «Ходячий узел»: лечит носителя, держит
 * удары, пробивающие обычную броню, и даёт единицу Искажения за каждую часть.
 * Износа у брони нет вовсе, поэтому отдельной самопочинке чинить нечего.
 */
public class ItemQuantVoidArmor extends ItemQuantumHybridArmor implements IWarpingGear {

    private static final int VIS_PENALTY = -4;
    private static final int WARP = 1;
    private static final int HEAL_PERIOD = 20;
    private static final double HEAL_COST = 100.0;
    /** Ниже этой доли огни мигают: заряд на исходе. */
    private static final double LOW_CHARGE = 0.1;
    private static final int BLINK_TICKS = 8;

    /** {@code ModelBiped} в поле безопасен для сервера: {@code ItemArmor} держит такие же. */
    private ModelBiped model;

    public ItemQuantVoidArmor(ArmorMaterial material, EntityEquipmentSlot slot) {
        super(material, slot);
    }

    @Override
    protected int visDiscount() {
        return VIS_PENALTY;
    }

    @Override
    public int getWarp(ItemStack stack, EntityPlayer player) {
        return WARP;
    }

    /** Чужой удар или заклинание, идущие мимо брони. Голод, удушье и бездна не в счёт. */
    @Override
    protected boolean stopsPiercing(DamageSource source) {
        return source.isUnblockable() && !source.isDamageAbsolute() && !source.canHarmInCreative()
                && (source.isMagicDamage() || source.getTrueSource() != null);
    }

    @Override
    protected EnumParticleTypes hitParticle() {
        return EnumParticleTypes.SPELL_WITCH;
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        super.onArmorTick(world, player, stack);
        if (this.armorType == EntityEquipmentSlot.CHEST && !world.isRemote
                && player.ticksExisted % HEAL_PERIOD == 0 && player.getHealth() > 0.0F
                && player.getHealth() < player.getMaxHealth()
                && ElectricItem.manager.canUse(stack, HEAL_COST)) {
            ElectricItem.manager.discharge(stack, HEAL_COST, Integer.MAX_VALUE, true, false, false);
            player.heal(1.0F);
        }
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return "unboundtech:textures/models/armor/quant_void.png";
    }

    @SideOnly(Side.CLIENT)
    @Override
    public ModelBiped getArmorModel(EntityLivingBase entity, ItemStack stack,
                                    EntityEquipmentSlot slot, ModelBiped fallback) {
        if (this.model == null) {
            this.model = new unboundtech.client.model.ModelQuantVoidArmour();
        }
        double charge = this.charge(stack);
        ((unboundtech.client.model.ModelQuantVoidArmour) this.model).prepare(slot, this.powered(stack),
                charge > LOW_CHARGE * CAPACITY || entity.ticksExisted / BLINK_TICKS % 2 == 0);
        return this.model;
    }

    @SideOnly(Side.CLIENT)
    @Override
    protected void addPathInformation(ItemStack stack, List<String> lines) {
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.quant_void.pierce"));
        if (this.armorType == EntityEquipmentSlot.CHEST) {
            lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.quant_void.heal"));
        }
    }
}
