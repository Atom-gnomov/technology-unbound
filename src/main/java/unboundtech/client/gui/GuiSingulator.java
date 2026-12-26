package unboundtech.client.gui;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileSingulator;

/** Сингулятор: жезл в вилке, шесть запасов и выбор, какой доливать. */
@SideOnly(Side.CLIENT)
public class GuiSingulator extends GuiMachine {

    public GuiSingulator(ContainerMachine container) {
        super(container);
    }

    @Override
    protected String help() {
        return this.text("help", this.tile.viewPrice() / TileSingulator.TICKS_PER_VIS);
    }

    @Override
    protected void drawMachine() {
        int mode = this.tile.field(TileSingulator.OWN_MODE);
        int max = this.tile.field(TileSingulator.OWN_MAX);
        this.button(0, 28, 58, 28, 14, this.text("auto"), mode == 0, this.text("auto.help"));
        for (int i = 0; i < TileSingulator.PRIMALS.length; i++) {
            Aspect primal = TileSingulator.PRIMALS[i];
            int vis = this.tile.field(TileSingulator.OWN_VIS + i);
            int x = 59 + 19 * i;
            this.tube(x + 4, 22, 12, 30, vis / (double) Math.max(1, max), primal.getColor(),
                    primal.getName() + ": " + vis / 100 + " / " + max / 100);
            this.button(i + 1, x, 55, primal, mode == i + 1, this.text("only", primal.getName()));
        }
    }
}
