package unboundtech.common.blocks.wasteland;

import java.util.Random;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import unboundtech.common.UTBlocks;

/** Плита из оплавленного камня, одинарная и двойная. */
public class BlockScorchedSlab extends BlockSlab {

    /** Вид у плиты один, но ванильный предмет-плита без свойства вида не работает. */
    private static final PropertyBool PLAIN = PropertyBool.create("plain");
    /** Состав состояний нужен раньше, чем заполнится поле, поэтому одинарность знает только класс. */
    public static final class Pair extends BlockScorchedSlab {
        @Override
        public boolean isDouble() {
            return true;
        }
    }

    public BlockScorchedSlab() {
        super(Material.ROCK, MapColor.GRAY);
        this.setHardness(1.5F);
        this.setResistance(10.0F);
        this.setSoundType(SoundType.STONE);
        this.setHarvestLevel("pickaxe", 0);
        this.useNeighborBrightness = !this.isDouble();
        IBlockState base = this.blockState.getBaseState().withProperty(PLAIN, true);
        this.setDefaultState(this.isDouble() ? base : base.withProperty(HALF, EnumBlockHalf.BOTTOM));
    }

    @Override
    public boolean isDouble() {
        return false;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return this.isDouble() ? new BlockStateContainer(this, PLAIN) : new BlockStateContainer(this, HALF, PLAIN);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return !this.isDouble() && state.getValue(HALF) == EnumBlockHalf.TOP ? 8 : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.isDouble() ? this.getDefaultState() : this.getDefaultState()
                .withProperty(HALF, (meta & 8) == 0 ? EnumBlockHalf.BOTTOM : EnumBlockHalf.TOP);
    }

    @Override
    public String getTranslationKey(int meta) {
        return this.getTranslationKey();
    }

    @Override
    public IProperty<?> getVariantProperty() {
        return PLAIN;
    }

    @Override
    public Comparable<?> getTypeForItem(ItemStack stack) {
        return true;
    }

    @Override
    public Item getItemDropped(IBlockState state, Random random, int fortune) {
        return Item.getItemFromBlock(UTBlocks.scorchedSlab);
    }

    @Override
    public ItemStack getItem(World world, BlockPos pos, IBlockState state) {
        return new ItemStack(UTBlocks.scorchedSlab);
    }
}
