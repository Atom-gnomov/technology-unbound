package unboundtech.common.blocks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.config.ConfigItems;
import unboundtech.common.tiles.TileBusNode;
import unboundtech.common.tiles.TileEssentiaVaultController;

/**
 * Контроллер Накопителя (`essentia_vault.md`): лицо библиотеки — окно,
 * индикаторная полоса, ПКМ-статус и фиал (§9).
 */
public class BlockVaultController extends BlockMachineBase {

    public BlockVaultController() {
        super(TileEssentiaVaultController.TIER);
    }

    private static final int PHIAL_EMPTY = 0;
    private static final int PHIAL_FULL = 1;
    private static final int PHIAL_AMOUNT = 8;

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEssentiaVaultController();
    }

    @Override
    public void onBlockAdded(World world, BlockPos pos, IBlockState state) {
        super.onBlockAdded(world, pos, state);
        TileBusNode.lineChanged();
    }

    @Override
    public void breakBlock(World world, BlockPos pos, IBlockState state) {
        super.breakBlock(world, pos, state);
        TileBusNode.lineChanged();
    }

    /** ПКМ пустым фиалом — 8 единиц первого по алфавиту аспекта (§9). */
    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getHeldItem(hand);
        if (held.isEmpty() || held.getItem() != ConfigItems.itemEssence
                || held.getItemDamage() != PHIAL_EMPTY) {
            return super.onBlockActivated(world, pos, state, player, hand,
                    facing, hitX, hitY, hitZ);
        }
        if (world.isRemote) {
            return true;
        }
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof TileEssentiaVaultController)) {
            return false;
        }
        TileEssentiaVaultController vault = (TileEssentiaVaultController) tile;
        Aspect aspect = vault.firstAspect(PHIAL_AMOUNT);
        if (aspect == null || !vault.takeFromContainer(aspect, PHIAL_AMOUNT)) {
            player.sendStatusMessage(new TextComponentTranslation(
                        "unboundtech.message.vault_no_phial"), true);
            return true;
        }
        ItemStack phial = new ItemStack(ConfigItems.itemEssence, 1, PHIAL_FULL);
        ConfigItems.itemEssence.setAspects(phial,
                new AspectList().add(aspect, PHIAL_AMOUNT));
        held.shrink(1);
        if (!player.inventory.addItemStackToInventory(phial)) {
            player.dropItem(phial, false);
        }
        return true;
    }
}
