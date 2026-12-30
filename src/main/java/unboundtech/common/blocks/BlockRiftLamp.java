package unboundtech.common.blocks;

import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import unboundtech.common.rift.RiftKind;

/** Лампа Механистов; за столько лет некоторые погасли. */
public class BlockRiftLamp extends BlockRiftStyled {

    public static final PropertyBool LIT = PropertyBool.create("lit");
    private static final int DARK = 8;

    public BlockRiftLamp() {
        super(SoundType.METAL);
        this.setDefaultState(this.getDefaultState().withProperty(LIT, true));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, KIND, LIT);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(KIND, RiftKind.byIndex((meta & 7) % KINDS))
                .withProperty(LIT, (meta & DARK) == 0);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(KIND).ordinal() | (state.getValue(LIT) ? 0 : DARK);
    }

    /** Погасшую лампу забрать можно, в руках она снова обычная. */
    @Override
    public int damageDropped(IBlockState state) {
        return state.getValue(KIND).ordinal();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getLightValue(IBlockState state) {
        return state.getValue(LIT) ? 13 : 0;
    }
}
