package unboundtech.common.items;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import ic2.api.item.ElectricItem;
import ic2.api.item.IElectricItem;
import ic2.api.item.IHazmatLike;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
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
 * Нано-Таум (`05_objects/nano_thaum_armor.md`): нано-броня IC2, прошитая
 * закалённым таумием. Числа §5. Каждые 4 000 EU поглощают единицу урона,
 * больше запаса броня не держит.
 *
 * Без заряда остаются только очки брони (§4.1). Комплект целиком держит
 * радиацию (§4.5) и злит техно-духов (§4.6, {@code EntityTechnoSpirit}).
 */
public class ItemNanoThaumArmor extends ItemArmor implements IElectricItem, IHazmatLike,
        ISpecialArmor, IGoggles, IRevealer, IRunicArmor, IVisDiscountGear {

    public static final double CAPACITY = 2_000_000.0;
    public static final double ENERGY_PER_DAMAGE = 4_000.0;
    public static final double ABSORPTION = 0.92;
    private static final double TRANSFER_LIMIT = 1_600.0;
    private static final int TIER = 3;
    private static final int RUNIC_CHARGE = 2;
    private static final int VIS_PENALTY = -2;
    private static final int NIGHT_VISION_PERIOD = 20;
    /** Ниже этой доли заряда лампы мигают (§8.3). */
    private static final double LOW_CHARGE = 0.2;
    private static final int BLINK_TICKS = 8;
    private static final UUID KNOCKBACK_ID = UUID.fromString("6f1f0d53-7b1c-4d9e-9a55-3f0c2b7e41aa");

    private ModelBiped modelThick;
    private ModelBiped modelThin;

    public ItemNanoThaumArmor(ArmorMaterial material, EntityEquipmentSlot slot) {
        super(material, 0, slot);
        // Износа нет: вместо прочности заряд.
        this.setMaxDamage(0);
        this.setNoRepair();
    }

    // ---- заряд ----

    /** Менеджер IC2 при чтении навешивает на стек тег, поэтому без тега его не зовём. */
    public static double charge(ItemStack stack) {
        return stack.hasTagCompound() && ElectricItem.manager != null
                ? ElectricItem.manager.getCharge(stack) : 0.0;
    }

    private static boolean powered(ItemStack stack) {
        return charge(stack) >= ENERGY_PER_DAMAGE;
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
        return 1.0 - Math.min(1.0, charge(stack) / CAPACITY);
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (!this.isInCreativeTab(tab)) {
            return;
        }
        items.add(new ItemStack(this));
        if (ElectricItem.manager != null) {
            ItemStack full = new ItemStack(this);
            ElectricItem.manager.charge(full, CAPACITY, Integer.MAX_VALUE, true, false);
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

    /** Падение Forge считает «неблокируемым», без этого ботинки его не увидят. */
    @Override
    public boolean handleUnblockableDamage(EntityLivingBase entity, ItemStack armor,
                                           DamageSource source, double damage, int slot) {
        return this.softensFall(source);
    }

    @Override
    public ArmorProperties getProperties(EntityLivingBase player, ItemStack armor,
                                         DamageSource source, double damage, int slot) {
        // У IC2 здесь ещё множитель 25 от старого Forge: в 1.12 урон приходит без него.
        int limit = (int) (charge(armor) / ENERGY_PER_DAMAGE);
        if (this.softensFall(source)) {
            return new ArmorProperties(10, damage < 8.0 ? 1.0 : ABSORPTION, limit);
        }
        if (source.isUnblockable()) {
            return new ArmorProperties(0, 0.0, 0);
        }
        return new ArmorProperties(0, this.share() * ABSORPTION, limit);
    }

    /** Очки 4/9/7/4 уже даёт атрибут брони; вторая прибавка удвоила бы полоску. */
    @Override
    public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot) {
        return 0;
    }

    @Override
    public void damageArmor(EntityLivingBase entity, ItemStack stack, DamageSource source, int damage, int slot) {
        if (ElectricItem.manager == null) {
            return;
        }
        ElectricItem.manager.discharge(stack, damage * ENERGY_PER_DAMAGE, Integer.MAX_VALUE, true, false, false);
        if (entity != null && entity.world instanceof WorldServer) {
            ((WorldServer) entity.world).spawnParticle(EnumParticleTypes.FIREWORKS_SPARK,
                    entity.posX, entity.posY + entity.height * 0.6, entity.posZ, 2, 0.25, 0.35, 0.25, 0.03);
        }
    }

    @Override
    public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot, ItemStack stack) {
        Multimap<String, AttributeModifier> map = HashMultimap.create(super.getAttributeModifiers(slot, stack));
        if (slot == EntityEquipmentSlot.CHEST && this.armorType == slot) {
            map.put(SharedMonsterAttributes.KNOCKBACK_RESISTANCE.getName(),
                    new AttributeModifier(KNOCKBACK_ID, "Nano-Thaum weight", 1.0, 0));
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
        return VIS_PENALTY;
    }

    @Override
    public boolean showIngamePopups(ItemStack stack, EntityLivingBase player) {
        return this.armorType == EntityEquipmentSlot.HEAD && powered(stack);
    }

    @Override
    public boolean showNodes(ItemStack stack, EntityLivingBase player) {
        return this.armorType == EntityEquipmentSlot.HEAD && powered(stack);
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        if (this.armorType == EntityEquipmentSlot.HEAD && !world.isRemote
                && player.ticksExisted % NIGHT_VISION_PERIOD == 0 && powered(stack)) {
            if (!player.capabilities.isCreativeMode) {
                ElectricItem.manager.discharge(stack, NIGHT_VISION_PERIOD, Integer.MAX_VALUE, true, false, false);
            }
            player.addPotionEffect(new PotionEffect(MobEffects.NIGHT_VISION, 300, 0, true, false));
        }
    }

    // ---- зачарования и вид ----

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

    /** Штаны бипеда лежат в отдельном файле, как layer_2 у ванили и nano_2 у IC2. */
    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return "unboundtech:textures/models/armor/nano_thaum_armor_"
                + (slot == EntityEquipmentSlot.LEGS ? 2 : 1)
                + (lit(stack, entity) ? ".png" : "_off.png");
    }

    /** Горят ли лампы: без заряда темно, на исходе заряда мигают. */
    private static boolean lit(ItemStack stack, @Nullable Entity entity) {
        return powered(stack) && (charge(stack) >= LOW_CHARGE * CAPACITY
                || entity == null || entity.ticksExisted / BLINK_TICKS % 2 == 0);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public ModelBiped getArmorModel(EntityLivingBase entity, ItemStack stack,
                                    EntityEquipmentSlot slot, ModelBiped fallback) {
        if (this.modelThick == null) {
            this.modelThick = new unboundtech.client.model.ModelNanoThaumArmor(1.0F);
            this.modelThin = new unboundtech.client.model.ModelNanoThaumArmor(0.5F);
        }
        // Тонкая модель только для поножей: тонкий шлем бьётся со слоем волос скина.
        ModelBiped model = this.armorType == EntityEquipmentSlot.LEGS ? this.modelThin : this.modelThick;
        boolean chest = slot == EntityEquipmentSlot.CHEST;
        boolean legs = slot == EntityEquipmentSlot.LEGS;
        boolean feet = slot == EntityEquipmentSlot.FEET;
        model.bipedHead.showModel = slot == EntityEquipmentSlot.HEAD;
        model.bipedHeadwear.showModel = slot == EntityEquipmentSlot.HEAD;
        model.bipedBody.showModel = chest || legs;
        model.bipedRightArm.showModel = chest;
        model.bipedLeftArm.showModel = chest;
        model.bipedRightLeg.showModel = legs || feet;
        model.bipedLeftLeg.showModel = legs || feet;
        model.isSneak = entity.isSneaking();
        model.isRiding = entity.isRiding();
        model.isChild = entity.isChild();
        ((unboundtech.client.model.ModelNanoThaumArmor) model).prepareSlot(slot,
                lit(stack, entity));
        return model;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.absorb"));
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum." + this.armorType.getName()));
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.set"));
        lines.add(TextFormatting.DARK_PURPLE + I18n.translateToLocal("tc.visdiscount") + ": " + VIS_PENALTY + "%");
        super.addInformation(stack, world, lines, flag);
    }
}
