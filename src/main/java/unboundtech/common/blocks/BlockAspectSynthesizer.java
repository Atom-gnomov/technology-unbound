package unboundtech.common.blocks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.config.ConfigItems;
import unboundtech.common.tiles.TileAspectSynthesizer;

/** Аспектный Синтезатор: куб с короной из четырёх стержней, один на чанк. */
public class BlockAspectSynthesizer extends BlockMachineBase {

    private static final int PHIAL_EMPTY = 0;
    private static final int PHIAL_FULL = 1;

    public BlockAspectSynthesizer() {
        super(TileAspectSynthesizer.TIER);
        this.setHardness(5.0f);
        this.setResistance(30.0f);
        this.setHarvestLevel("pickaxe", 2);
    }

    @Override
    protected int activeLightLevel() {
        return 12;
    }

    /** Корона выше корпуса, между стержнями видно соседей. */
    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileAspectSynthesizer();
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand,
                                    EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getHeldItem(hand);
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileAspectSynthesizer && held.getItem() == ConfigItems.itemEssence
                && !player.isSneaking()) {
            TileAspectSynthesizer synthesizer = (TileAspectSynthesizer) tile;
            if (held.getItemDamage() == PHIAL_FULL) {
                return world.isRemote || synthesizer.swapTemplate(player, held);
            }
            Aspect ready = synthesizer.fullPhial();
            if (held.getItemDamage() == PHIAL_EMPTY && ready != null) {
                if (!world.isRemote) {
                    fill(synthesizer, ready, player, held);
                }
                return true;
            }
        }
        return super.onBlockActivated(world, pos, state, player, hand, facing, hitX, hitY, hitZ);
    }

    /** Пустой фиал набирается прямо из машины, как из банки. */
    private static void fill(TileAspectSynthesizer synthesizer, Aspect aspect,
                             EntityPlayer player, ItemStack held) {
        synthesizer.takeFromContainer(aspect, TileAspectSynthesizer.BUFFER);
        ItemStack phial = new ItemStack(ConfigItems.itemEssence, 1, PHIAL_FULL);
        ConfigItems.itemEssence.setAspects(phial,
                new AspectList().add(aspect, TileAspectSynthesizer.BUFFER));
        held.shrink(1);
        if (!player.inventory.addItemStackToInventory(phial)) {
            player.dropItem(phial, false);
        }
    }

    // Ключ уносит фиал внутри блока, поэтому рядом он выпадать не должен.

    @Override
    public boolean removedByPlayer(IBlockState state, World world, BlockPos pos,
                                   EntityPlayer player, boolean willHarvest) {
        TileEntity tile = world.getTileEntity(pos);
        if (willHarvest && takesWhole(player.getHeldItemMainhand())
                && tile instanceof TileAspectSynthesizer) {
            ((TileAspectSynthesizer) tile).pack();
        }
        return super.removedByPlayer(state, world, pos, player, willHarvest);
    }
}
