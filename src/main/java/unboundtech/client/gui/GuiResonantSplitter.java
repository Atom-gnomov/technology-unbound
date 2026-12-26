package unboundtech.client.gui;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileResonantSplitter;

/** Расщепитель: составной аспект слева, его половины справа. */
@SideOnly(Side.CLIENT)
public class GuiResonantSplitter extends GuiMachine {

    public GuiResonantSplitter(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        Aspect input = this.tile.aspectField(TileResonantSplitter.OWN_INPUT);
        String limit = this.text("buffer", TileResonantSplitter.BUFFER);
        this.aspect(47, 42, input, this.tile.field(TileResonantSplitter.OWN_INPUT + 1),
                input == null ? this.text("input") : limit);
        this.arrow(70, 46, 40, this.tile.field(TileResonantSplitter.OWN_PROGRESS)
                / (double) TileResonantSplitter.CYCLE_TICKS);
        Aspect[] parts = input == null ? null : input.getComponents();
        for (int i = 0; i < 2; i++) {
            Aspect held = this.tile.aspectField(TileResonantSplitter.OWN_OUTPUT + 2 * i);
            boolean soon = held == null && parts != null && parts.length == 2;
            this.aspect(118, 30 + 25 * i, soon ? parts[i] : held,
                    this.tile.field(TileResonantSplitter.OWN_OUTPUT + 2 * i + 1), soon,
                    soon || held == null ? this.text("output") : limit);
        }
    }
}
