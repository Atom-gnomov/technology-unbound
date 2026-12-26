package unboundtech.client.gui;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.tiles.TileMachine;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileThaumGenerator;

/** Таум-Генератор: чем топит узел и что из этого выходит. */
@SideOnly(Side.CLIENT)
public class GuiThaumGenerator extends GuiMachine {

    public GuiThaumGenerator(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        for (int i = 0; i < 2; i++) {
            int now = this.tile.field(TileThaumGenerator.OWN_FUEL + 2 * i);
            int floor = this.tile.field(TileThaumGenerator.OWN_FUEL + 2 * i + 1);
            this.aspect(47, 29 + 22 * i, TileThaumGenerator.fuel(i), now, floor == 0,
                    floor == 0 ? this.text("absent") : this.text("floor", floor));
        }
        boolean working = this.tile.viewState() == TileMachine.WORKING;
        this.arrow(70, 43, 24, working ? this.mc.world.getTotalWorldTime() % 20 / 19.0 : 0);
        this.label("+" + this.tile.field(TileThaumGenerator.OWN_GAIN) + " EU", 99, 44,
                working ? TEXT : DIM);
        int distance = this.tile.field(TileThaumGenerator.OWN_DISTANCE);
        this.label(distance == 0 ? this.text("no_node") : this.text("node", distance), 46, 78, DIM);
    }
}
