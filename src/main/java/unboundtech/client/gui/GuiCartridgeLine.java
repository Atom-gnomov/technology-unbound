package unboundtech.client.gui;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.UTItems;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileCartridgeLine;

/** Патронная Линия: гильзы и сырьё слева, готовое справа. */
@SideOnly(Side.CLIENT)
public class GuiCartridgeLine extends GuiMachine {

    public GuiCartridgeLine(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        boolean belt = this.tile.field(TileCartridgeLine.OWN_MODE) != 0;
        this.hint(TileCartridgeLine.SLOT_CASING, new ItemStack(UTItems.casing));
        this.hint(TileCartridgeLine.SLOT_RAW, new ItemStack(Items.IRON_NUGGET));
        this.tip(34, 48, 16, 16, this.text("raw"), "§7" + this.text("raw.kinds"));
        this.tip(34, 24, 16, 16, this.text("casings"));
        this.arrow(60, 40, 40, this.tile.field(TileCartridgeLine.OWN_PROGRESS)
                / (double) TileCartridgeLine.cycleTicks(
                        this.tile.field(TileCartridgeLine.OWN_BATCH)));
        if (belt) {
            int filled = this.tile.field(TileCartridgeLine.OWN_BELT);
            this.bar(60, 54, 38, 5, filled / (double) TileCartridgeLine.BELT_SIZE, 0xC79A3E,
                    this.text("belt", filled, TileCartridgeLine.BELT_SIZE));
        }
        this.button(0, 128, 24, 46, 14, this.text("mode.0"), !belt, this.text("mode.0.help"));
        this.button(1, 128, 42, 46, 14, this.text("mode.1"), belt, this.text("mode.1.help"));
    }
}
