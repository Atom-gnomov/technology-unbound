package unboundtech.common.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import unboundtech.common.tiles.TileMachine;

/**
 * Машина, которой в чанке место только одна. Отказ до установки: вещь остаётся
 * в руке, и отмена установки чужим модом не удваивает содержимое.
 */
public class ItemBlockOnePerChunk extends ItemBlock {

    private final Class<? extends TileMachine> kind;
    private final String refusal;

    public ItemBlockOnePerChunk(Block block, Class<? extends TileMachine> kind, String refusal) {
        super(block);
        this.kind = kind;
        this.refusal = refusal;
    }

    @Override
    public boolean placeBlockAt(ItemStack stack, EntityPlayer player, World world, BlockPos pos,
                                EnumFacing side, float hitX, float hitY, float hitZ,
                                IBlockState state) {
        // карта тайлов чанка, не весь мир
        for (TileEntity other : world.getChunk(pos).getTileEntityMap().values()) {
            if (this.kind.isInstance(other) && !other.isInvalid()) {
                if (!world.isRemote && player != null) {
                    player.sendStatusMessage(new TextComponentTranslation(this.refusal), true);
                }
                return false;
            }
        }
        return super.placeBlockAt(stack, player, world, pos, side, hitX, hitY, hitZ, state);
    }
}
