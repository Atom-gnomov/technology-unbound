package unboundtech.client.gui;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileInductionCrucible;

/** Индукционный Тигель: вода, жар и всё, что в нём растворено. */
@SideOnly(Side.CLIENT)
public class GuiInductionCrucible extends GuiMachine {

    public GuiInductionCrucible(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        int water = this.tile.field(TileInductionCrucible.OWN_WATER);
        int heat = this.tile.field(TileInductionCrucible.OWN_HEAT);
        int total = this.tile.field(TileInductionCrucible.OWN_TOTAL);
        this.tube(46, 28, 10, 62, water / (double) TileInductionCrucible.TANK_CAPACITY, 0x3F76E4,
                this.text("water", water, TileInductionCrucible.TANK_CAPACITY));
        this.tube(61, 28, 6, 62, heat / (double) TileInductionCrucible.HEAT_MAX, 0xFF7A26,
                this.text("heat", 100 * heat / TileInductionCrucible.HEAT_MAX));
        this.bar(76, 28, 72, 5, total / (double) TileInductionCrucible.MAX_TAGS,
                total >= TileInductionCrucible.MAX_TAGS ? 0xE0483A : 0xB06CE8,
                this.text("total", total, TileInductionCrucible.MAX_TAGS));
        int kinds = this.tile.field(TileInductionCrucible.OWN_KINDS);
        for (int i = 0; i < TileInductionCrucible.SHOWN; i++) {
            int x = 77 + 18 * (i % 4);
            int y = 38 + 18 * (i / 4);
            if (i == TileInductionCrucible.SHOWN - 1 && kinds > TileInductionCrucible.SHOWN) {
                this.aspect(x, y, null, 0, this.text("more", kinds - i));
                this.label("+" + (kinds - i), x + 2, y + 4, TEXT);
            } else {
                this.aspect(x, y, this.tile.aspectField(TileInductionCrucible.OWN_ASPECTS + 2 * i),
                        this.tile.field(TileInductionCrucible.OWN_ASPECTS + 2 * i + 1));
            }
        }
    }
}
