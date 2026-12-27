package unboundtech.client.gui;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileAethericEngine;

/** Эфирный Двигатель: что течёт между узлом и сетью и в какую сторону. */
@SideOnly(Side.CLIENT)
public class GuiAethericEngine extends GuiMachine {

    public GuiAethericEngine(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        boolean drawing = this.tile.field(TileAethericEngine.OWN_DRAWING) != 0;
        if (drawing) {
            this.drawFromNode();
        } else {
            this.drawIntoNode();
        }
        this.button(0, 46, 62, 50, 14, this.text("mode.0"), !drawing, this.text("mode.0.help"));
        this.button(1, 99, 62, 50, 14, this.text("mode.1"), drawing, this.text("mode.1.help"));
        int distance = this.tile.field(TileAethericEngine.OWN_DISTANCE);
        this.label(distance == 0 ? this.text("no_node") : this.text("node", distance), 46, 82, DIM);
    }

    private void drawIntoNode() {
        Aspect missing = this.tile.aspectField(TileAethericEngine.OWN_MISSING);
        int price = Math.max(1, this.tile.viewPrice());
        this.arrow(46, 37, 36, this.tile.viewEnergy() / (double) price);
        this.tip(46, 35, 36, 13, this.text("price", price));
        if (missing == null) {
            this.aspect(88, 33, null, 0, this.text("nothing"));
        } else {
            this.aspect(88, 33, missing, this.tile.field(TileAethericEngine.OWN_MISSING + 1),
                    this.text("of", this.tile.field(TileAethericEngine.OWN_MISSING + 2)));
        }
        int held = this.tile.field(TileAethericEngine.OWN_NODE);
        int full = this.tile.field(TileAethericEngine.OWN_NODE + 1);
        this.tube(124, 26, 12, 31, held / (double) Math.max(1, full), 0xB06CE8,
                this.text("node_vis", held, full));
    }

    private void drawFromNode() {
        for (int i = 0; i < 2; i++) {
            int now = this.tile.field(TileAethericEngine.OWN_FUEL + 2 * i);
            int floor = this.tile.field(TileAethericEngine.OWN_FUEL + 2 * i + 1);
            this.aspect(47 + 20 * i, 33, TileAethericEngine.fuel(i), now, floor == 0,
                    floor == 0 ? this.text("absent") : this.text("floor", floor));
        }
        boolean working = TileAethericEngine.isWorking(this.tile.viewState());
        this.arrow(87, 37, 16, working ? this.mc.world.getTotalWorldTime() % 20 / 19.0 : 0);
        this.label("+" + this.tile.field(TileAethericEngine.OWN_GAIN) + " EU", 105, 38,
                working ? TEXT : DIM);
    }
}
