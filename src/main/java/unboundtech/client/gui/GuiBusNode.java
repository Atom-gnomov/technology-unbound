package unboundtech.client.gui;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileBusNode;

/** Шинный Узел: что подключено с каждой стороны и какая эссенция через неё идёт. */
@SideOnly(Side.CLIENT)
public class GuiBusNode extends GuiMachine {

    /** Цвет лампы по виду стороны: пусто, труба, труба без канала, кабель. */
    private static final int[] LAMPS = {0, 1, 3, 1};

    public GuiBusNode(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        for (int side = 0; side < 6; side++) {
            int x = 47 + 53 * (side % 2);
            int y = 28 + 22 * (side / 2);
            int at = TileBusNode.OWN_SIDES + 3 * side;
            int kind = this.tile.field(at);
            int flow = this.tile.field(at + 2);
            String name = this.text("side." + side);
            this.aspect(x, y, this.tile.aspectField(at + 1), NO_COUNT, flow == TileBusNode.FLOW_WAIT,
                    name + ": " + this.text("flow." + flow));
            this.lamp(x + 21, y - 1, LAMPS[kind]);
            this.label(this.text("side." + side + ".short"), x + 31, y - 1,
                    kind == TileBusNode.SIDE_EMPTY ? DIM : TEXT);
            this.label(kind == TileBusNode.SIDE_CABLE ? this.text("line")
                    : kind == TileBusNode.SIDE_EMPTY ? "-"
                    : this.text("flow." + flow + ".short"), x + 21, y + 9, DIM);
            this.tip(x + 20, y - 1, 30, 18, name + ": " + this.text("kind." + kind));
        }
    }
}
