package unboundtech.common.blocks;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import unboundtech.common.tiles.TileEssentiaBurner;

/** Эссентиальная Горелка: эссенция в EU (`essentia_burner.md`). */
public class BlockEssentiaBurner extends BlockMachineBase {

    public BlockEssentiaBurner() {
        super(TileEssentiaBurner.TIER);
    }

    @Override
    protected int activeLightLevel() {
        return 7;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileEssentiaBurner();
    }
}
