package unboundtech.client.gui;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileAethericEngine;

/** Эфирный Двигатель: какого аспекта ждёт узел и сколько до следующего виса. */
@SideOnly(Side.CLIENT)
public class GuiAethericEngine extends GuiMachine {

    public GuiAethericEngine(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        Aspect missing = this.tile.aspectField(TileAethericEngine.OWN_MISSING);
        int price = Math.max(1, this.tile.viewPrice());
        this.arrow(46, 38, 36, this.tile.viewEnergy() / (double) price);
        this.tip(46, 36, 36, 13, this.text("price", price));
        if (missing == null) {
            this.aspect(88, 34, null, 0, this.text("nothing"));
        } else {
            this.aspect(88, 34, missing, this.tile.field(TileAethericEngine.OWN_MISSING + 1),
                    this.text("of", this.tile.field(TileAethericEngine.OWN_MISSING + 2)));
        }
        int held = this.tile.field(TileAethericEngine.OWN_NODE);
        int full = this.tile.field(TileAethericEngine.OWN_NODE + 1);
        this.tube(124, 28, 12, 42, held / (double) Math.max(1, full), 0xB06CE8,
                this.text("node_vis", held, full));
        int distance = this.tile.field(TileAethericEngine.OWN_DISTANCE);
        this.label(distance == 0 ? this.text("no_node") : this.text("node", distance), 46, 78, DIM);
    }
}
