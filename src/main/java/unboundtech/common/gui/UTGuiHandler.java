package unboundtech.common.gui;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.IGuiHandler;
import unboundtech.common.tiles.TileMachine;

/** Экраны машин (ХФ-7): номер один на всех, экран определяет тайл на позиции. */
public class UTGuiHandler implements IGuiHandler {

    public static final int MACHINE = 0;

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world,
                                      int x, int y, int z) {
        TileEntity tile = world.getTileEntity(new BlockPos(x, y, z));
        return id == MACHINE && tile instanceof TileMachine
                ? new ContainerMachine((TileMachine) tile, player) : null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world,
                                      int x, int y, int z) {
        Object container = this.getServerGuiElement(id, player, world, x, y, z);
        return container == null ? null
                : unboundtech.client.gui.UTGuiFactory.create((ContainerMachine) container);
    }
}
