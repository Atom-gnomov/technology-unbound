package unboundtech.common.blocks;

import ic2.api.tile.IWrenchable;
import java.util.Collections;
import java.util.List;
import java.util.function.IntSupplier;
import javax.annotation.Nullable;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.block.Block;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.items.ItemStackHandler;
import thaumcraft.common.config.ConfigItems;
import unboundtech.UnboundTech;
import unboundtech.common.gui.UTGuiHandler;
import unboundtech.common.tiles.TileMachine;

/**
 * Общий каркас блока-машины Unbound Technology (шаблон из
 * phase3_converters_spec.md §0.6): горизонтальный FACING + собственный
 * ACTIVE, мета = {@code facing | (active ? 8 : 0)}.
 *
 * Свечение при работе задаётся {@link #activeLightLevel()} — по канону
 * спеки генератор светится слабо (7), пока перерабатывает вис.
 */
public abstract class BlockMachineBase extends BlockContainer implements IWrenchable {

    public static final PropertyDirection FACING = PropertyDirection.create(
            "facing", EnumFacing.Plane.HORIZONTAL);
    public static final PropertyBool ACTIVE = PropertyBool.create("active");

    /** Тир напряжения, который машина держит на входе. */
    private final int tier;

    protected BlockMachineBase(int tier) {
        this(tier, Material.IRON);
    }

    protected BlockMachineBase(int tier, Material material) {
        super(material);
        this.tier = tier;
        this.setHardness(3.0f);
        this.setResistance(15.0f);
        this.setSoundType(net.minecraft.block.SoundType.METAL);
        // Канон карточек: «кирка >= 1». Без этого Material.IRON ломается
        // деревянной киркой с дропом (ForgeHooks.canHarvestBlock уходит в
        // ItemPickaxe.canHarvestBlock, который для IRON верен на любом уровне).
        this.setHarvestLevel("pickaxe", 1);
        this.setDefaultState(this.blockState.getBaseState()
                .withProperty(FACING, EnumFacing.NORTH)
                .withProperty(ACTIVE, Boolean.FALSE));
    }

    /** Уровень света работающей машины (0 — не светится). */
    protected int activeLightLevel() {
        return 0;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, ACTIVE);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState()
                .withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
                .withProperty(ACTIVE, (meta & 8) != 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex()
                | (state.getValue(ACTIVE) ? 8 : 0);
    }

    @Override
    public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
            float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer) {
        // Морда машины смотрит на игрока, как у машин IC2.
        return this.getDefaultState()
                .withProperty(FACING, placer.getHorizontalFacing().getOpposite())
                .withProperty(ACTIVE, Boolean.FALSE);
    }

    @Override
    public IBlockState withRotation(IBlockState state, net.minecraft.util.Rotation rot) {
        return state.withProperty(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, net.minecraft.util.Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }

    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(ACTIVE) ? this.activeLightLevel() : 0;
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.MODEL;
    }

    /**
     * Переключает ACTIVE. Тайл переживает смену состояния сам: {@code Chunk
     * .setBlockState} зовёт {@code breakBlock} и пересоздаёт TileEntity только
     * когда МЕНЯЕТСЯ САМ БЛОК, а у нас блок тот же — меняется лишь свойство.
     *
     * Поэтому здесь НЕТ пляски ванильной печи (сохранить тайл → setBlockState →
     * validate + setTileEntity): печи она нужна лишь потому, что горящая и
     * потухшая печь — два разных блока. Нам она была бы вредна: setTileEntity
     * во время тика тайлов кладёт тайл в {@code addedTileEntityList} повторно,
     * и машина начинает тикать дважды за тик.
     */
    public static void setActive(World world, BlockPos pos, boolean active) {
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockMachineBase)
                || state.getValue(ACTIVE) == active) {
            return;
        }
        world.setBlockState(pos, state.withProperty(ACTIVE, active), 3);
        // Пометить чанк изменённым обязан кто-то: setBlockState этого не делает
        // для тайла, а машина копит EU и флаги в NBT. Без markDirty автосейв
        // (Chunk.needsSaving -> isModified) может не сохранить буфер вовсе.
        net.minecraft.tileentity.TileEntity tile = world.getTileEntity(pos);
        if (tile != null) {
            tile.markDirty();
        }
    }

    @Override
    @Nullable
    public abstract net.minecraft.tileentity.TileEntity createNewTileEntity(World world, int meta);

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(this);
    }

    // ================= экран и строка статуса =================

    /**
     * ПКМ открывает экран машины, что бы ни было в руке (ХФ-7). Shift-ПКМ
     * пустой рукой показывает строку статуса. Таумометр пропускаем: им на
     * машину смотрят, а не открывают её.
     */
    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        return use(world, pos, player, hand);
    }

    static boolean use(World world, BlockPos pos, EntityPlayer player, EnumHand hand) {
        TileEntity tile = world.getTileEntity(pos);
        ItemStack held = player.getHeldItem(hand);
        if (!(tile instanceof TileMachine) || held.getItem() == ConfigItems.itemThaumometer
                || player.isSneaking() && !held.isEmpty()) {
            return false;
        }
        if (world.isRemote) {
            return true;
        }
        if (player.isSneaking()) {
            // Строка над панелью, а не в чат: смотрят её часто.
            player.sendStatusMessage(((TileMachine) tile).statusLine(), true);
        } else {
            player.openGui(UnboundTech.instance, UTGuiHandler.MACHINE,
                    world, pos.getX(), pos.getY(), pos.getZ());
        }
        return true;
    }

    /** Вещи из ячеек выпадают при любой разборке. */
    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        dropItems(world, pos);
        super.breakBlock(world, pos, state);
    }

    static void dropItems(World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        ItemStackHandler slots = tile instanceof TileMachine ? ((TileMachine) tile).slots() : null;
        // Откат отменённой установки: вещь со всем содержимым вернулась игроку.
        if (slots == null || world.restoringBlockSnapshots || ((TileMachine) tile).isPacked()) {
            return;
        }
        for (int slot = 0; slot < slots.getSlots(); slot++) {
            InventoryHelper.spawnItemStack(world, pos.getX(), pos.getY(), pos.getZ(),
                    slots.getStackInSlot(slot));
            slots.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    // ================= подсказка и компаратор =================

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        lines.add(tierLine(this.tier));
    }

    /** Строка о напряжении теми же словами, что у машин IC2. */
    static String tierLine(int tier) {
        return TextFormatting.GRAY
                + I18n.translateToLocalFormatted("ic2.item.tooltip.PowerTier", tier);
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return comparatorLevel(world, pos);
    }

    static int comparatorLevel(World world, BlockPos pos) {
        TileEntity tile = world.getTileEntity(pos);
        return tile instanceof TileMachine ? ((TileMachine) tile).comparatorLevel() : 0;
    }

    // ================= IWrenchable: разборка ключом =================
    //
    // Интерфейс реализует именно БЛОК (все методы принимают World+BlockPos) —
    // проверено по ic2.api.tile.IWrenchable в 2.8.195. Бронзовый ключ IC2 и
    // наш таумиевый работают через него одинаково.

    /**
     * У машин с режимами ключ меняет режим, а Shift с ключом разбирает.
     * Ключ IC2 решает это по грани: нажали на ту, куда машина смотрит, —
     * разберёт, на другую — повернёт. Поэтому такая машина «смотрит» вниз, а
     * разбирать позволяет только с Shift.
     */
    protected boolean hasModes() {
        return false;
    }

    /** Меняет режим по нажатию ключа; с Shift отказывается, и ключ разбирает машину. */
    static boolean switchMode(World world, EntityPlayer player, String machine, IntSupplier next) {
        if (player != null && player.isSneaking()) {
            return false;
        }
        if (!world.isRemote) {
            int mode = next.getAsInt();
            if (player != null) {
                player.sendStatusMessage(new TextComponentTranslation("unboundtech.mode",
                        new TextComponentTranslation("unboundtech.gui." + machine + ".mode." + mode)), true);
            }
        }
        return true;
    }

    @Override
    public EnumFacing getFacing(World world, BlockPos pos) {
        if (this.hasModes()) {
            return EnumFacing.DOWN;
        }
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof BlockMachineBase
                ? state.getValue(FACING) : EnumFacing.NORTH;
    }

    @Override
    public boolean setFacing(World world, BlockPos pos, EnumFacing newDirection,
                             EntityPlayer player) {
        if (newDirection.getAxis() == EnumFacing.Axis.Y) {
            return false;   // машины горизонтальные
        }
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof BlockMachineBase)) {
            return false;
        }
        world.setBlockState(pos, state.withProperty(FACING, newDirection), 3);
        return true;
    }

    @Override
    public boolean wrenchCanRemove(World world, BlockPos pos, EntityPlayer player) {
        return !this.hasModes() || player == null || player.isSneaking();
    }

    /**
     * Дроп при разборке ключом — с сохранённым содержимым в NBT.
     * Кирка, в отличие от ключа, роняет машину пустой (канон §10 карточек).
     */
    @Override
    public List<ItemStack> getWrenchDrops(World world, BlockPos pos, IBlockState state,
                                          TileEntity te, EntityPlayer player, int fortune) {
        return Collections.singletonList(wrenchDrop(this, te));
    }

    // Новый ключ IC2 машины не снимает, а добывает, как кирка камень. Без трёх
    // методов ниже он ломал бы нашу пятнадцать секунд и не оставлял ничего.

    /** Скорость ключа: железный инструмент. */
    private static final float WRENCH_SPEED = 6.0F;

    static boolean isWrench(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem().getToolClasses(stack).contains("wrench");
    }

    /** Старый ключ IC2 снимает машину сам и класса инструмента не называет. */
    static boolean takesWhole(ItemStack stack) {
        return isWrench(stack) || stack.getItem() instanceof ic2.core.item.tool.ItemToolWrench;
    }

    static float wrenchProgress(float hardness) {
        return WRENCH_SPEED / hardness / 30.0F;
    }

    @Override
    public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) {
        return isWrench(player.getHeldItemMainhand()) || super.canHarvestBlock(world, pos, player);
    }

    @Override
    public float getPlayerRelativeBlockHardness(IBlockState state, EntityPlayer player,
                                                World world, BlockPos pos) {
        return isWrench(player.getHeldItemMainhand())
                ? wrenchProgress(state.getBlockHardness(world, pos))
                : super.getPlayerRelativeBlockHardness(state, player, world, pos);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state,
                             @Nullable TileEntity te, ItemStack stack) {
        if (isWrench(stack)) {
            spawnAsEntity(world, pos, wrenchDrop(this, te));
        } else {
            super.harvestBlock(world, player, pos, state, te, stack);
        }
    }

    static ItemStack wrenchDrop(Block block, TileEntity te) {
        ItemStack drop = new ItemStack(block);
        if (te instanceof TileMachine) {
            NBTTagCompound saved = new NBTTagCompound();
            ((TileMachine) te).writeWrenchNBT(saved);
            // Пустая машина ничем не отличается от новой и ложится в ту же стопку.
            NBTTagCompound blank = new NBTTagCompound();
            TileEntity fresh = ((BlockContainer) block).createNewTileEntity(te.getWorld(), 0);
            ((TileMachine) fresh).writeWrenchNBT(blank);
            if (!saved.equals(blank)) {
                NBTTagCompound tag = new NBTTagCompound();
                tag.setTag(WRENCH_TAG, saved);
                drop.setTagCompound(tag);
            }
            if (((TileMachine) te).isPacked()) {
                ((TileMachine) te).clearSlots();   // экран машины ещё может быть открыт
            }
        }
        return drop;
    }

    /** Ключ имени NBT, под которым живёт сохранённое содержимое машины. */
    public static final String WRENCH_TAG = "UTWrench";

    /** Восстанавливает содержимое из «ключевого» дропа при установке. */
    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
                                EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        restore(world, pos, stack);
    }

    static void restore(World world, BlockPos pos, ItemStack stack) {
        if (world.isRemote || stack.getTagCompound() == null
                || !stack.getTagCompound().hasKey(WRENCH_TAG)) {
            return;
        }
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileMachine) {
            ((TileMachine) tile).readWrenchNBT(stack.getTagCompound().getCompoundTag(WRENCH_TAG));
            tile.markDirty();
        }
    }
}
