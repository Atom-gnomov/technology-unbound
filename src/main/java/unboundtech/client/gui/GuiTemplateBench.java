package unboundtech.client.gui;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.Transmutation;
import unboundtech.common.UTItems;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileMachine;
import unboundtech.common.tiles.TileTemplateBench;

/** Стол Шаблонов: бумага и чернильница слева, образец в середине, готовый лист справа. */
@SideOnly(Side.CLIENT)
public class GuiTemplateBench extends GuiMachine {

    public GuiTemplateBench(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        this.hint(TileTemplateBench.SLOT_PAPER, new ItemStack(Items.PAPER));
        this.hint(TileTemplateBench.SLOT_INK, new ItemStack(UTItems.electricScribingTools));
        this.tip(33, 23, 18, 18, this.text("paper"));
        this.tip(33, 47, 18, 18, this.text("ink"));
        this.tip(61, 35, 18, 18, this.text("sample"), "§7" + this.text("sample.help"));
        int progress = this.tile.field(TileTemplateBench.OWN_PROGRESS);
        this.arrow(92, 40, 40, progress / (double) TileTemplateBench.WRITE_TICKS);
        Transmutation kind = Transmutation.byMeta(this.tile.field(TileTemplateBench.OWN_KIND) - 1);
        if (kind != null) {
            this.labelCentered(String.format(java.util.Locale.ROOT, "%,d EU", kind.price).replace(',', ' '),
                    112, 26, TEXT);
            this.tip(84, 24, 56, 11, this.text("price"));
        }
        if (this.tile.viewState() == TileMachine.WORKING) {
            this.button(0, 82, 56, 60, 14, this.text("write"), progress == 0, this.text("write.help"));
        } else {
            this.labelCentered(this.text("write"), 112, 60, 0x5C5850);
        }
    }
}
