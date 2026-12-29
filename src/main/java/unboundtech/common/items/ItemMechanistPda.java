package unboundtech.common.items;

import ic2.api.item.ElectricItem;
import ic2.api.item.IElectricItem;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.pda.PdaService;
import unboundtech.common.rift.RiftKind;

/**
 * КПК Механистов (`docs/design/mechanist_pda.md`): карта с Разломами. Местность
 * и список присылает {@link PdaService}, сам прибор помнит масштаб и цель.
 */
public class ItemMechanistPda extends Item implements IElectricItem {

    public static final double CAPACITY = 30_000.0;
    /** Столько уходит за секунду работы. */
    private static final double PER_SECOND = 20.0;
    private static final int TIER = 1;
    private static final double TRANSFER_LIMIT = 32.0;
    /** Блоков в одной точке карты: дальний и ближний масштаб. */
    public static final int[] SCALE = {32, 8};

    private static final String ZOOM = "Near";
    private static final String GOAL = "Goal";

    /** Куда ведёт прибор. Записано целиком, чтобы стрелка не ждала сервер. */
    public static final class Goal {
        public final BlockPos origin;
        public final BlockPos entrance;
        public final RiftKind kind;
        public final boolean small;

        public Goal(BlockPos origin, BlockPos entrance, RiftKind kind, boolean small) {
            this.origin = origin;
            this.entrance = entrance;
            this.kind = kind;
            this.small = small;
        }
    }

    public ItemMechanistPda() {
        this.setMaxStackSize(1);
    }

    private static double charge(ItemStack stack) {
        return stack.hasTagCompound() && ElectricItem.manager != null
                ? ElectricItem.manager.getCharge(stack) : 0.0;
    }

    /** Светится ли экран. */
    public static boolean on(ItemStack stack) {
        return stack.getItem() instanceof ItemMechanistPda && charge(stack) >= 1.0;
    }

    /** Заряженный прибор в руках игрока или пустой стек. */
    public static ItemStack held(EntityPlayer player) {
        for (EnumHand hand : EnumHand.values()) {
            if (on(player.getHeldItem(hand))) {
                return player.getHeldItem(hand);
            }
        }
        return ItemStack.EMPTY;
    }

    /** Номер масштаба в {@link #SCALE}. */
    public static int zoom(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().getBoolean(ZOOM) ? 1 : 0;
    }

    public static void setZoom(ItemStack stack, int zoom) {
        stack.setTagInfo(ZOOM, new net.minecraft.nbt.NBTTagByte((byte) (zoom == 1 ? 1 : 0)));
    }

    @Nullable
    public static Goal goal(ItemStack stack) {
        NBTTagCompound tag = stack.getSubCompound(GOAL);
        return tag == null ? null : new Goal(BlockPos.fromLong(tag.getLong("Origin")),
                BlockPos.fromLong(tag.getLong("Entrance")), RiftKind.byIndex(tag.getInteger("Kind")),
                tag.getBoolean("Small"));
    }

    public static void setGoal(ItemStack stack, @Nullable Goal goal) {
        if (goal == null) {
            stack.removeSubCompound(GOAL);
            return;
        }
        NBTTagCompound tag = stack.getOrCreateSubCompound(GOAL);
        tag.setLong("Origin", goal.origin.toLong());
        tag.setLong("Entrance", goal.entrance.toLong());
        tag.setInteger("Kind", goal.kind.ordinal());
        tag.setBoolean("Small", goal.small);
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity holder, int slot, boolean selected) {
        if (world.isRemote || !(holder instanceof EntityPlayerMP) || holder.ticksExisted % 20 != 0) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) holder;
        if (held(player) != stack) {
            return;
        }
        if (!player.capabilities.isCreativeMode) {
            ElectricItem.manager.discharge(stack, PER_SECOND, TIER, true, false, false);
        }
        PdaService.report(player);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (world.isRemote) {
            open(hand);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @SideOnly(Side.CLIENT)
    private static void open(EnumHand hand) {
        net.minecraft.client.Minecraft.getMinecraft().displayGuiScreen(
                new unboundtech.client.gui.GuiMechanistPda(hand));
    }

    /** Заряд меняется каждую секунду, и без этого рука каждый раз «ныряла» бы. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack from, ItemStack to, boolean slotChanged) {
        return slotChanged || from.getItem() != to.getItem();
    }

    /** И блок с прибором в руке не сломался бы никогда: копка каждый раз начиналась бы заново. */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack from, ItemStack to) {
        return from.getItem() != to.getItem();
    }

    // ================= заряд =================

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
        return 1.0 - charge(stack) / CAPACITY;
    }

    @Override
    public int getRGBDurabilityForDisplay(ItemStack stack) {
        return net.minecraft.util.math.MathHelper.hsvToRGB(
                (float) (charge(stack) / CAPACITY) / 3.0F, 1.0F, 1.0F);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines,
                               ITooltipFlag flag) {
        lines.add("§b" + (int) charge(stack) + " / " + (int) CAPACITY + " EU");
        lines.add("§7" + I18n.translateToLocal("unboundtech.tooltip.mechanist_pda"));
        Goal goal = goal(stack);
        if (goal != null) {
            lines.add("§6" + I18n.translateToLocalFormatted("unboundtech.pda.leads",
                    I18n.translateToLocal(goal.kind.titleKey(goal.small))));
        }
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (!this.isInCreativeTab(tab)) {
            return;
        }
        items.add(new ItemStack(this));
        ItemStack full = new ItemStack(this);
        if (ElectricItem.manager != null) {
            ElectricItem.manager.charge(full, CAPACITY, TIER, true, false);
        }
        items.add(full);
    }
}
