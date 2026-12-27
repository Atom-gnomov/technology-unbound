package unboundtech.common.blocks;

import net.minecraft.world.IBlockAccess;
import net.minecraft.client.util.ITooltipFlag;
import javax.annotation.Nullable;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import unboundtech.UnboundTech;
import unboundtech.common.items.ItemCartridge;
import unboundtech.common.tiles.TileMechanistMortar;

/**
 * Мортира Механистов (`mechanist_mortar.md`): орудие, не машина —
 * прочность 6/40, кирка >= 2, рендер целиком TESR (блок невидим).
 *
 * ПКМ патронами — доложить короб; ПКМ — экран; Shift-ПКМ пустой рукой в
 * ручном режиме — взять наводку, иначе строка статуса. Ключ меняет режим,
 * Shift с ключом снимает орудие. Одна мортира на чанк (§4.1).
 */
public class BlockMechanistMortar extends BlockContainer
        implements ic2.api.tile.IWrenchable {

    public BlockMechanistMortar() {
        super(Material.IRON);
        this.setHardness(6.0f);
        this.setResistance(40.0f);
        this.setSoundType(net.minecraft.block.SoundType.METAL);
        this.setHarvestLevel("pickaxe", 2);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileMechanistMortar();
    }

    @Override
    public EnumBlockRenderType getRenderType(IBlockState state) {
        return EnumBlockRenderType.INVISIBLE;   // рисует TESR
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    /** §4.1: одна мортира на чанк — батарея превращает авто в мясорубку. */
    @Override
    public void onBlockPlacedBy(World world, BlockPos pos, IBlockState state,
                                EntityLivingBase placer, ItemStack stack) {
        super.onBlockPlacedBy(world, pos, state, placer, stack);
        if (world.isRemote) {
            return;
        }
        BlockMachineBase.restore(world, pos, stack);
        if (placer instanceof EntityPlayer) {
            ((TileMechanistMortar) world.getTileEntity(pos)).setOwner((EntityPlayer) placer);
        }
        // карта тайлов ЧАНКА, не весь мир (ревью №19a)
        for (TileEntity te : world.getChunk(pos).getTileEntityMap().values()) {
            if (te instanceof TileMechanistMortar && !te.getPos().equals(pos)) {
                ItemStack returned = BlockMachineBase.wrenchDrop(this, world.getTileEntity(pos));
                world.setBlockToAir(pos);
                boolean creative = placer instanceof EntityPlayer
                        && ((EntityPlayer) placer).capabilities.isCreativeMode;
                if (!creative) {   // в креативе предмет не тратился (№19c)
                    net.minecraft.inventory.InventoryHelper.spawnItemStack(world,
                            pos.getX(), pos.getY(), pos.getZ(), returned);
                }
                if (placer instanceof EntityPlayer) {
                    ((EntityPlayer) placer).sendStatusMessage(
                            new TextComponentTranslation(
                            "unboundtech.mortar.one_per_chunk"), true);
                }
                return;
            }
        }
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        TileEntity te = world.getTileEntity(pos);
        if (!(te instanceof TileMechanistMortar)) {
            return false;
        }
        ItemStack held = player.getHeldItem(hand);
        TileMechanistMortar mortar = (TileMechanistMortar) te;
        if (held.getItem() instanceof ItemCartridge) {
            if (!world.isRemote) {
                ItemStack left = mortar.slots().insertItem(0, held, false);
                player.sendStatusMessage(left.getCount() < held.getCount()
                        ? new TextComponentTranslation("unboundtech.mortar.loaded",
                                held.getCount() - left.getCount())
                        : new TextComponentTranslation("unboundtech.mortar.no_room"), true);
                player.setHeldItem(hand, left);
                mortar.holdFire();
            }
            return true;
        }
        if (held.isEmpty() && player.isSneaking() && mortar.isManual()) {
            return world.isRemote || mortar.takeAim(player);
        }
        return BlockMachineBase.use(world, pos, player, hand);
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        BlockMachineBase.dropItems(world, pos);
        super.breakBlock(world, pos, state);
    }

    /** Пока наводчик целится, ЛКМ стреляет, а не ломает орудие: в творческом хватило бы щелчка. */
    @Mod.EventBusSubscriber(modid = UnboundTech.MODID)
    public static final class TriggerGuard {

        private TriggerGuard() {
        }

        @SubscribeEvent
        public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
            TileEntity te = event.getWorld().getTileEntity(event.getPos());
            if (te instanceof TileMechanistMortar
                    && ((TileMechanistMortar) te).isAimedBy(event.getEntityPlayer())) {
                event.setCanceled(true);
            }
        }
    }

    // ================= то же, что у машин на BlockMachineBase =================

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        lines.add(BlockMachineBase.tierLine(TileMechanistMortar.TIER));
    }

    @Override
    public boolean hasComparatorInputOverride(IBlockState state) {
        return true;
    }

    @Override
    public int getComparatorInputOverride(IBlockState state, World world, BlockPos pos) {
        return BlockMachineBase.comparatorLevel(world, pos);
    }

    @Override
    public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) {
        return BlockMachineBase.isWrench(player.getHeldItemMainhand())
                || super.canHarvestBlock(world, pos, player);
    }

    @Override
    public float getPlayerRelativeBlockHardness(IBlockState state, EntityPlayer player,
                                                World world, BlockPos pos) {
        return BlockMachineBase.isWrench(player.getHeldItemMainhand())
                ? BlockMachineBase.wrenchProgress(state.getBlockHardness(world, pos))
                : super.getPlayerRelativeBlockHardness(state, player, world, pos);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state,
                             @Nullable TileEntity te, ItemStack stack) {
        if (BlockMachineBase.isWrench(stack)) {
            spawnAsEntity(world, pos, BlockMachineBase.wrenchDrop(this, te));
        } else {
            super.harvestBlock(world, player, pos, state, te, stack);
        }
    }

    // ================= IWrenchable: ключ циклит режимы =================

    // Правило то же, что у машин с режимами: см. BlockMachineBase.hasModes.

    @Override
    public EnumFacing getFacing(World world, BlockPos pos) {
        return EnumFacing.DOWN;
    }

    @Override
    public boolean setFacing(World world, BlockPos pos, EnumFacing newDirection,
                             EntityPlayer player) {
        TileEntity te = world.getTileEntity(pos);
        return te instanceof TileMechanistMortar && BlockMachineBase.switchMode(world, player,
                "mechanist_mortar", () -> ((TileMechanistMortar) te).cycleMode(player));
    }

    @Override
    public boolean wrenchCanRemove(World world, BlockPos pos, EntityPlayer player) {
        return player == null || player.isSneaking();
    }

    @Override
    public List<ItemStack> getWrenchDrops(World world, BlockPos pos, IBlockState state,
                                          TileEntity te, EntityPlayer player, int fortune) {
        return Collections.singletonList(BlockMachineBase.wrenchDrop(this, te));
    }
}
