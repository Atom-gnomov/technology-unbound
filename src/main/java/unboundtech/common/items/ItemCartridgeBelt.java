package unboundtech.common.items;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.IItemPropertyGetter;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.UnboundTech;
import unboundtech.common.UTItems;
import unboundtech.common.entities.EntityFluxBullet;

/**
 * Патронная лента (`cartridges.md` §4.3): 60 патронов одного вида, собирает
 * только Патронная Линия, стреляет только Пулемёт. Обратно в патроны не
 * разбирается (§12.2). Недострелянная помнит остаток.
 */
public class ItemCartridgeBelt extends Item {

    public static final int SIZE = 60;

    private static final String TAG_TYPE = "UTType";
    private static final String TAG_LEFT = "UTLeft";

    public ItemCartridgeBelt() {
        this.setMaxStackSize(1);
        this.addPropertyOverride(new ResourceLocation(UnboundTech.MODID, "type"),
                new IItemPropertyGetter() {
                    @Override
                    @SideOnly(Side.CLIENT)
                    public float apply(ItemStack stack, @Nullable World world,
                                       @Nullable EntityLivingBase holder) {
                        return type(stack);
                    }
                });
    }

    public static ItemStack of(int bulletType) {
        return of(bulletType, SIZE);
    }

    public static ItemStack of(int bulletType, int left) {
        ItemStack stack = new ItemStack(UTItems.cartridgeBelt);
        stack.setTagInfo(TAG_TYPE, new NBTTagInt(bulletType));
        if (left < SIZE) {
            stack.setTagInfo(TAG_LEFT, new NBTTagInt(left));
        }
        return stack;
    }

    public static int type(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound().getInteger(TAG_TYPE) : 0;
    }

    /** Сколько патронов осталось в ленте. */
    public static int left(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().hasKey(TAG_LEFT)
                ? stack.getTagCompound().getInteger(TAG_LEFT) : SIZE;
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (this.isInCreativeTab(tab)) {
            for (int type = 0; type < EntityFluxBullet.TYPES; type++) {
                items.add(of(type));
            }
        }
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        return I18n.translateToLocal("item.unboundtech.cartridge_belt."
                + ItemCartridge.key(type(stack)) + ".name");
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return left(stack) < SIZE;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1.0 - left(stack) / (double) SIZE;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        lines.add("§7" + I18n.translateToLocalFormatted("unboundtech.tooltip.belt_left",
                left(stack), SIZE));
        lines.add("§7" + I18n.translateToLocal("unboundtech.tooltip.belt."
                + ItemCartridge.key(type(stack))));
        lines.add("§8" + I18n.translateToLocal("unboundtech.tooltip.cartridge_belt"));
    }
}
