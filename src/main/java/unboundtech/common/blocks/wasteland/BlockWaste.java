package unboundtech.common.blocks.wasteland;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;

/** Простой блок Пустошей: пепельная земля, оплавленный камень, шлак, пепельный кирпич. */
public class BlockWaste extends Block {

    public BlockWaste(Material material, MapColor colour, SoundType sound, String tool, float hard, float tough) {
        super(material, colour);
        this.setSoundType(sound);
        this.setHardness(hard);
        this.setResistance(tough);
        this.setHarvestLevel(tool, 0);
    }
}
