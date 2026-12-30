package unboundtech.common.blocks;

import net.minecraft.block.SoundType;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import unboundtech.common.rift.RiftKind;
import unboundtech.common.rift.RiftWear;

/** Кирпич Разлома: цвет цеха, а поверх него мох или иней. */
public class BlockRiftBrick extends BlockRiftStyled {

    private static final RiftWear[] WEARS = {RiftWear.WHOLE, RiftWear.OVERGROWN, RiftWear.FROZEN};
    public static final PropertyEnum<RiftWear> WEAR = PropertyEnum.create("wear", RiftWear.class, WEARS);

    public BlockRiftBrick() {
        super(SoundType.STONE);
        this.setDefaultState(this.getDefaultState().withProperty(WEAR, RiftWear.WHOLE));
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, KIND, WEAR);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(KIND, RiftKind.byIndex(meta % KINDS))
                .withProperty(WEAR, WEARS[meta / KINDS % WEARS.length]);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        RiftWear wear = state.getValue(WEAR);
        return state.getValue(KIND).ordinal()
                + KINDS * (wear == RiftWear.OVERGROWN ? 1 : wear == RiftWear.FROZEN ? 2 : 0);
    }

    @Override
    public int looks() {
        return KINDS * WEARS.length;
    }

    @Override
    public String look(int meta) {
        RiftWear wear = WEARS[meta / KINDS % WEARS.length];
        return super.look(meta % KINDS) + (wear == RiftWear.WHOLE ? "" : "_" + wear.key);
    }
}
