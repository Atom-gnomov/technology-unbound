package unboundtech.client.gui;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.UTItems;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileFluxCondenser;

/** Флюкс-Конденсатор: запас мути и выбор, во что её превращать. */
@SideOnly(Side.CLIENT)
public class GuiFluxCondenser extends GuiMachine {

    public GuiFluxCondenser(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        boolean charge = this.tile.field(TileFluxCondenser.OWN_MODE)
                == TileFluxCondenser.Mode.THICKEN.ordinal();
        int held = this.tile.field(TileFluxCondenser.OWN_ESSENTIA);
        int gain = this.tile.field(TileFluxCondenser.OWN_GAIN);
        this.aspect(47, 33, Aspect.MAGIC, held,
                this.text("buffer", held, TileFluxCondenser.ESSENTIA_BUFFER));
        this.arrow(70, 37, 24, held / (double) (charge ? 4 : 1));
        if (charge) {
            this.item(new ItemStack(UTItems.fluxCharge), 101, 33);
        } else {
            this.label("+" + gain + " EU", 99, 38, TEXT);
        }
        this.button(TileFluxCondenser.Mode.CONDENSE.ordinal(), 46, 64, 50, 14,
                this.text("mode.0"), !charge, this.text("mode.0.help", gain));
        this.button(TileFluxCondenser.Mode.THICKEN.ordinal(), 99, 64, 50, 14,
                this.text("mode.1"), charge, this.text("mode.1.help", gain));
    }
}
