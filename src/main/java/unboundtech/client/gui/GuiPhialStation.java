package unboundtech.client.gui;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.config.ConfigItems;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TilePhialStation;

/** Фиал-станция: фиал входит слева, эссенция посередине, готовый фиал справа. */
@SideOnly(Side.CLIENT)
public class GuiPhialStation extends GuiMachine {

    public GuiPhialStation(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        boolean drain = this.tile.field(TilePhialStation.OWN_MODE) != 0;
        this.hint(TilePhialStation.SLOT_IN, new ItemStack(ConfigItems.itemEssence, 1, drain ? 1 : 0));
        Aspect held = this.tile.aspectField(TilePhialStation.OWN_HELD);
        Aspect filter = this.tile.aspectField(TilePhialStation.OWN_FILTER);
        this.aspect(68, 26, held, this.tile.field(TilePhialStation.OWN_AMOUNT),
                held == null ? this.text("stock") : this.text("buffer", TilePhialStation.BUFFER));
        this.arrow(56, 46, 42, this.tile.field(TilePhialStation.OWN_PROGRESS)
                / (double) TilePhialStation.CYCLE_TICKS);
        this.button(0, 128, 18, 46, 14, this.text("mode.0"), !drain, this.text("mode.0.help"));
        this.button(1, 128, 34, 46, 14, this.text("mode.1"), drain, this.text("mode.1.help"));
        if (!drain && filter != null) {
            this.button(2, 141, 51, filter, true, this.text("filter.only", filter.getName()),
                    "§7" + this.text("filter.clear"));
        } else if (!drain) {
            this.aspect(143, 53, null, 0, this.text("filter.any"), this.text("filter.help"));
        }
    }
}
