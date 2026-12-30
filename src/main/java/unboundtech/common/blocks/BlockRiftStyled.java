package unboundtech.common.blocks;

import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import unboundtech.common.rift.RiftKind;

/** Кладка, у которой в каждом цехе свой цвет. Нулевая мета выглядит как в первых версиях. */
public class BlockRiftStyled extends BlockRift {

    public static final PropertyEnum<RiftKind> KIND = PropertyEnum.create("kind", RiftKind.class);
    protected static final int KINDS = RiftKind.values().length;

    public BlockRiftStyled(SoundType sound) {
        super(sound);
        this.setDefaultState(this.blockState.getBaseState().withProperty(KIND, RiftKind.CIRCUITS));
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
        for (int meta = 0; meta < this.looks(); meta++) {
            items.add(new ItemStack(this, 1, meta));
        }
    }

    /** Сколько у блока видов: столько же метаданных и моделей предмета. */
    public int looks() {
        return KINDS;
    }

    /** Имя модели предмета для этой меты. */
    public String look(int meta) {
        String name = this.getRegistryName().getPath();
        RiftKind kind = RiftKind.byIndex(meta);
        return kind == RiftKind.CIRCUITS ? name : name + "_" + kind.key;
    }
}
