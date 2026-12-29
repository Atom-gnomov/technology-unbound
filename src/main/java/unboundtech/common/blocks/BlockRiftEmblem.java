package unboundtech.common.blocks;

import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import unboundtech.common.rift.RiftKind;

/** Знак цеха над воротами Разлома: по нему видно, что здесь делали. */
public class BlockRiftEmblem extends BlockRift {

    public static final PropertyEnum<RiftKind> KIND = PropertyEnum.create("kind", RiftKind.class);

    public BlockRiftEmblem() {
        super(SoundType.METAL);
        this.setDefaultState(this.blockState.getBaseState().withProperty(KIND, RiftKind.CIRCUITS));
        this.glowing(0.6F);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, KIND);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(KIND, RiftKind.byIndex(meta));
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(KIND).ordinal();
    }

    @Override
    public int damageDropped(IBlockState state) {
        return this.getMetaFromState(state);
    }

    @Override
    public void getSubBlocks(CreativeTabs tab, NonNullList<ItemStack> items) {
        for (RiftKind kind : RiftKind.values()) {
            items.add(new ItemStack(this, 1, kind.ordinal()));
        }
    }
}
