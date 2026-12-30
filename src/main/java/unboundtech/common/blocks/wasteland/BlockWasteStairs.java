package unboundtech.common.blocks.wasteland;

import net.minecraft.block.BlockStairs;
import net.minecraft.block.state.IBlockState;

/** Ступени из оплавленного камня. */
public class BlockWasteStairs extends BlockStairs {

    public BlockWasteStairs(IBlockState of) {
        super(of);
        this.useNeighborBrightness = true;
    }
}
