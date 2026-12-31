package unboundtech.common.items;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import ic2.api.item.ElectricItem;
import ic2.api.item.IElectricItem;
import ic2.api.item.IHazmatLike;
import java.util.List;
import java.util.UUID;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ISpecialArmor;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.IGoggles;
import thaumcraft.api.IRunicArmor;
import thaumcraft.api.IVisDiscountGear;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.nodes.IRevealer;

/**
 * Электрическая броня с таумической прошивкой: общее у Нано-Таума и обоих
 * квантовых комплектов. Урон гасится за счёт заряда, износа нет, шлем видит
 * узлы и даёт ночное зрение, нагрудник не даёт сбить с ног, полный комплект
 * держит радиацию и злит техно-духов ({@code EntityTechnoSpirit}).
 */
public abstract class ItemThaumElectricArmor extends ItemArmor implements IElectricItem, IHazmatLike,
        ISpecialArmor, IGoggles, IRevealer, IRunicArmor, IVisDiscountGear {

    private static final int RUNIC_CHARGE = 2;
    private static final int NIGHT_VISION_PERIOD = 20;
    private static final UUID KNOCKBACK_ID = UUID.fromString("6f1f0d53-7b1c-4d9e-9a55-3f0c2b7e41aa");

    protected ItemThaumElectricArmor(ArmorMaterial material, EntityEquipmentSlot slot) {
        super(material, 0, slot);
        // Износа нет: вместо прочности заряд.
        this.setMaxDamage(0);
        this.setNoRepair();
    }

    /** Сколько EU стоит единица поглощённого урона. */
    protected abstract double energyPerDamage();

    /** Доля урона, которую гасит полный комплект. */
    protected abstract double absorption();

    /** Отрицательное число: в этой броне вис тратится сильнее. */
    protected abstract int visDiscount();

    // ---- заряд ----

    /** Менеджер IC2 при чтении навешивает на стек тег, поэтому без тега его не зовём. */
    protected double charge(ItemStack stack) {
        return stack.hasTagCompound() && ElectricItem.manager != null
                ? ElectricItem.manager.getCharge(stack) : 0.0;
    }

    protected final boolean powered(ItemStack stack) {
        return this.charge(stack) >= this.energyPerDamage();
    }

    /** Без заряда броня молча не делает ничего, поэтому подсказка говорит об этом прямо. */
    @SideOnly(Side.CLIENT)
    protected final void addEmptyWarning(ItemStack stack, List<String> lines) {
        if (!this.powered(stack)) {
            lines.add(TextFormatting.RED + I18n.translateToLocal("unboundtech.tooltip.electric.empty"));
        }
    }

    @Override
    public boolean canProvideEnergy(ItemStack stack) {
        return false;
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return true;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1.0 - Math.min(1.0, this.charge(stack) / this.getMaxCharge(stack));
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (!this.isInCreativeTab(tab)) {
            return;
        }
        items.add(new ItemStack(this));
        if (ElectricItem.manager != null) {
            ItemStack full = new ItemStack(this);
            ElectricItem.manager.charge(full, this.getMaxCharge(full), Integer.MAX_VALUE, true, false);
            items.add(full);
        }
    }

    // ---- защита ----

    private double share() {
        switch (this.armorType) {
            case CHEST: return 0.40;
            case LEGS: return 0.30;
            default: return 0.15;
        }
    }

    private boolean softensFall(DamageSource source) {
        return this.armorType == EntityEquipmentSlot.FEET && source == DamageSource.FALL;
    }

    /** Доля падения, которую гасят ботинки. */
    protected double fallAbsorption(double damage) {
        return damage < 8.0 ? 1.0 : this.absorption();
    }

    /** Гасится ли удар, для которого обычная броня не существует. */
    protected boolean stopsPiercing(DamageSource source) {
        return false;
    }

    /** Падение Forge считает «неблокируемым», без этого ботинки его не увидят. */
    @Override
    public boolean handleUnblockableDamage(EntityLivingBase entity, ItemStack armor,
                                           DamageSource source, double damage, int slot) {
        return this.softensFall(source) || this.stopsPiercing(source);
    }

    @Override
    public ArmorProperties getProperties(EntityLivingBase player, ItemStack armor,
                                         DamageSource source, double damage, int slot) {
        // У IC2 здесь ещё множитель 25 от старого Forge: в 1.12 урон приходит без него.
        int limit = (int) (this.charge(armor) / this.energyPerDamage());
        if (this.softensFall(source)) {
            return new ArmorProperties(10, this.fallAbsorption(damage), limit);
        }
        if (source.isUnblockable() && !this.stopsPiercing(source)) {
            return new ArmorProperties(0, 0.0, 0);
        }
        return new ArmorProperties(0, this.share() * this.absorption(), limit);
    }

    @Override
    public void damageArmor(EntityLivingBase entity, ItemStack stack, DamageSource source, int damage, int slot) {
        if (ElectricItem.manager == null) {
            return;
        }
        ElectricItem.manager.discharge(stack, damage * this.energyPerDamage(), Integer.MAX_VALUE, true, false, false);
        if (entity != null && entity.world instanceof WorldServer) {
            ((WorldServer) entity.world).spawnParticle(this.hitParticle(),
                    entity.posX, entity.posY + entity.height * 0.6, entity.posZ, 2, 0.25, 0.35, 0.25, 0.03);
        }
    }

    protected EnumParticleTypes hitParticle() {
        return EnumParticleTypes.FIREWORKS_SPARK;
    }

    @Override
    public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack stack) {
        Multimap<String, AttributeModifier> map = HashMultimap.create(super.getAttributeModifiers(slot, stack));
        if (slot == EntityEquipmentSlot.CHEST && this.armorType == slot) {
            map.put(SharedMonsterAttributes.KNOCKBACK_RESISTANCE.getName(),
                    new AttributeModifier(KNOCKBACK_ID, "Thaumic weight", 1.0, 0));
        }
        return map;
    }

    /** Радиацию держит только полный комплект: IC2 сам проверяет все четыре слота. */
    @Override
    public boolean addsProtection(EntityLivingBase entity, EntityEquipmentSlot slot, ItemStack stack) {
        return true;
    }

    // ---- тауматургия ----

    @Override
    public int getRunicCharge(ItemStack stack) {
        return RUNIC_CHARGE;
    }

    @Override
    public int getVisDiscount(ItemStack stack, EntityPlayer player, Aspect aspect) {
        return this.visDiscount();
    }

    @Override
    public boolean showIngamePopups(ItemStack stack, EntityLivingBase player) {
        return this.armorType == EntityEquipmentSlot.HEAD && this.powered(stack);
    }

    @Override
    public boolean showNodes(ItemStack stack, EntityLivingBase player) {
        return this.armorType == EntityEquipmentSlot.HEAD && this.powered(stack);
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        if (this.armorType == EntityEquipmentSlot.HEAD && !world.isRemote
                && player.ticksExisted % NIGHT_VISION_PERIOD == 0 && this.powered(stack)
                && this.nightVisionOn(stack)) {
            if (!player.capabilities.isCreativeMode) {
                ElectricItem.manager.discharge(stack, NIGHT_VISION_PERIOD, Integer.MAX_VALUE, true, false, false);
            }
            player.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION, 300, 0, true, false));
        }
    }

    /** Включено ли ночное зрение шлема; выключатель есть не у всех. */
    protected boolean nightVisionOn(ItemStack stack) {
        return true;
    }

    // ---- зачарования ----

    /** Ванильная проверка требует прочности, которой у нас нет. */
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return true;
    }

    @Override
    public boolean getIsRepairable(ItemStack toRepair, ItemStack repair) {
        return false;
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.EPIC;
    }
}
