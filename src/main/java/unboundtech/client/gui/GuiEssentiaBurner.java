package unboundtech.client.gui;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileEssentiaBurner;
import unboundtech.energy.EnergyCanon;

/** Горелка: запас слева, пламя посередине, справа весь список топлива с ценами. */
@SideOnly(Side.CLIENT)
public class GuiEssentiaBurner extends GuiMachine {

    public GuiEssentiaBurner(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        Aspect held = this.tile.aspectField(TileEssentiaBurner.OWN_HELD);
        this.aspect(44, 38, held, this.tile.field(TileEssentiaBurner.OWN_AMOUNT),
                held == null ? this.text("input") : this.text("buffer", TileEssentiaBurner.BUFFER));
        Aspect burning = this.tile.aspectField(TileEssentiaBurner.OWN_BURNING);
        int left = this.tile.field(TileEssentiaBurner.OWN_LEFT);
        this.arrow(65, 42, 26, left <= 0 ? 0.0 : 1.0 - left / (double) TileEssentiaBurner.CYCLE_TICKS);
        if (burning != null) {
            this.bar(65, 56, 26, 5, left / (double) TileEssentiaBurner.CYCLE_TICKS, burning.getColor(),
                    this.text("burning", this.tile.field(TileEssentiaBurner.OWN_VALUE)));
        }
        for (int i = 0; i < EnergyCanon.FUELS.length; i++) {
            this.aspect(97 + 20 * (i % 3), 26 + 24 * (i / 3), EnergyCanon.FUELS[i], NO_COUNT,
                    this.text("rate", this.tile.field(TileEssentiaBurner.OWN_RATES + i)));
        }
    }
}
