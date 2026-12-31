package unboundtech.common.items;

import net.minecraft.init.MobEffects;
import net.minecraft.util.text.TextComponentTranslation;
import ic2.core.IC2;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Нано-Таум (`05_objects/nano_thaum_armor.md`): нано-броня IC2, прошитая
 * закалённым таумием. Числа §5. Каждые 4 000 EU поглощают единицу урона,
 * больше запаса броня не держит. Без заряда остаются только очки брони (§4.1).
 */
public class ItemNanoThaumArmor extends ItemThaumElectricArmor {

    public static final double CAPACITY = 2_000_000.0;
    private static final double ENERGY_PER_DAMAGE = 4_000.0;
    private static final double ABSORPTION = 0.92;
    private static final double TRANSFER_LIMIT = 1_600.0;
    private static final int TIER = 3;
    private static final int VIS_PENALTY = -2;
    /** Ниже этой доли заряда лампы мигают (§8.3). */
    private static final double LOW_CHARGE = 0.2;
    private static final int BLINK_TICKS = 8;

    /** Метка шлема: ПНВ выключен и поднят на лоб. Без метки включён. */
    private static final String NV_OFF = "UTNvOff";
    private static final String NV_WAIT = "UTNvWait";
    private static final int NV_PAUSE = 10;

    /** Метка поножей: сабля лежит в инвентаре, но не в руке. Чужой клиент инвентаря не видит. */
    private static final String SABRE = "UTSabre";
    private static final int SABRE_PERIOD = 10;

    /** {@code ModelBiped} в поле безопасен для сервера: {@code ItemArmor} держит такие же. */
    private ModelBiped model;

    public ItemNanoThaumArmor(ArmorMaterial material, EntityEquipmentSlot slot) {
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
    protected int visDiscount() {
        return VIS_PENALTY;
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

    /** Очки 4/9/7/4 уже даёт атрибут брони; вторая прибавка удвоила бы полоску. */
    @Override
    public int getArmorDisplay(EntityPlayer player, ItemStack armor, int slot) {
        return 0;
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EntityEquipmentSlot slot, String type) {
        return "unboundtech:textures/models/armor/nano_thaum_armor.png";
    }

    // ---- ножны ----

    /** Клинки, которым подходят ножны: нано-сабля IC2, в том числе с Вис-Кромкой. */
    private static boolean fitsScabbard(ItemStack stack) {
        return "ic2:nano_saber".equals(String.valueOf(stack.getItem().getRegistryName()));
    }

    private static boolean inHand(EntityLivingBase entity) {
        return fitsScabbard(entity.getHeldItemMainhand()) || fitsScabbard(entity.getHeldItemOffhand());
    }

    private static boolean carriesSabre(EntityPlayer player) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (!stack.isEmpty() && fitsScabbard(stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onArmorTick(World world, EntityPlayer player, ItemStack stack) {
        if (this.armorType == EntityEquipmentSlot.HEAD && !world.isRemote) {
            switchNightVision(player, stack);
        }
        super.onArmorTick(world, player, stack);
        if (this.armorType == EntityEquipmentSlot.LEGS && !world.isRemote
                && player.ticksExisted % SABRE_PERIOD == 0) {
            boolean has = carriesSabre(player);
            boolean marked = stack.hasTagCompound() && stack.getTagCompound().hasKey(SABRE);
            if (has && !marked) {
                stack.setTagInfo(SABRE, new NBTTagByte((byte) 1));
            } else if (!has && marked) {
                stack.getTagCompound().removeTag(SABRE);
            }
        }
    }

    @Override
    protected boolean nightVisionOn(ItemStack stack) {
        return ArmorSwitch.isOn(stack, NV_OFF);
    }

    /** Те же клавиши, что у ПНВ нано-шлема IC2: Alt и клавиша смены режима. */
    private static void switchNightVision(EntityPlayer player, ItemStack stack) {
        NBTTagCompound tag = stack.hasTagCompound() ? stack.getTagCompound() : null;
        byte wait = tag == null ? 0 : tag.getByte(NV_WAIT);
        if (wait > 0) {
            tag.setByte(NV_WAIT, (byte) (wait - 1));
            return;
        }
        if (!IC2.keyboard.isAltKeyDown(player) || !IC2.keyboard.isModeSwitchKeyDown(player)) {
            return;
        }
        boolean turnOn = !ArmorSwitch.isOn(stack, NV_OFF);
        if (turnOn) {
            tag.removeTag(NV_OFF);
        } else {
            stack.setTagInfo(NV_OFF, new NBTTagByte((byte) 1));
            player.removePotionEffect(MobEffects.NIGHT_VISION);   // иначе горит ещё четверть минуты
        }
        stack.setTagInfo(NV_WAIT, new NBTTagByte((byte) NV_PAUSE));
        player.sendStatusMessage(new TextComponentTranslation(
                "unboundtech.message.nv_" + (turnOn ? "on" : "off")), true);
    }

    // ---- облик ----

    /** Горят ли лампы: без заряда темно, на исходе заряда мигают. */
    private boolean lit(ItemStack stack, @Nullable Entity entity) {
        return powered(stack) && (charge(stack) >= LOW_CHARGE * CAPACITY
                || entity == null || entity.ticksExisted / BLINK_TICKS % 2 == 0);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public ModelBiped getArmorModel(EntityLivingBase entity, ItemStack stack,
                                    EntityEquipmentSlot slot, ModelBiped fallback) {
        if (this.model == null) {
            this.model = new unboundtech.client.model.ModelNanoThaumArmor();
        }
        NBTTagCompound tag = stack.getTagCompound();
        ((unboundtech.client.model.ModelNanoThaumArmor) this.model).prepare(slot, this.powered(stack),
                this.lit(stack, entity),
                this.nightVisionOn(stack),
                ArmorSwitch.isOn(stack, ArmorSwitch.JETPACK_OFF),
                entity instanceof EntityPlayer && tag != null && tag.hasKey(SABRE) && !inHand(entity),
                tag == null ? 0 : tag.getByte(ItemNanoThaumChestplate.BURNS),
                tag != null && tag.hasKey(ItemNanoThaumChestplate.BANNER)
                        ? tag.getCompoundTag(ItemNanoThaumChestplate.BANNER) : null);
        return this.model;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        this.addEmptyWarning(stack, lines);
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.absorb"));
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum." + this.armorType.getName()));
        if (this.armorType == EntityEquipmentSlot.HEAD) {
            lines.add(TextFormatting.GRAY + net.minecraft.client.resources.I18n.format(
                    "unboundtech.tooltip.nano_thaum.nv", unboundtech.client.IC2Keys.alt(),
                    unboundtech.client.IC2Keys.mode()));
        }
        lines.add(TextFormatting.GRAY + I18n.translateToLocal("unboundtech.tooltip.nano_thaum.set"));
        lines.add(TextFormatting.DARK_PURPLE + I18n.translateToLocal("tc.visdiscount") + ": " + VIS_PENALTY + "%");
        super.addInformation(stack, world, lines, flag);
    }
}
