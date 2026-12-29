package unboundtech.client.gui;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.config.ConfigItems;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileAspectSynthesizer;

/** Экран Синтезатора: фиал-шаблон, ход цикла, готовая эссенция и цена. */
@SideOnly(Side.CLIENT)
public class GuiAspectSynthesizer extends GuiMachine {

    public GuiAspectSynthesizer(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        Aspect wanted = this.tile.aspectField(TileAspectSynthesizer.OWN_WANTED);
        Aspect stored = this.tile.aspectField(TileAspectSynthesizer.OWN_STORED);
        int primals = this.tile.field(TileAspectSynthesizer.OWN_PRIMALS);
        int amount = this.tile.field(TileAspectSynthesizer.OWN_AMOUNT);
        int price = this.tile.viewPrice();
        this.hint(0, new ItemStack(ConfigItems.itemEssence, 1, 1));
        this.tip(39, 37, 18, 18, this.text("template"));
        this.arrow(66, 42, 40, price == 0 ? 0.0 : this.tile.field(TileAspectSynthesizer.OWN_PROGRESS)
                / (double) (TileAspectSynthesizer.TICKS_PER_PRIMAL * primals));
        boolean soon = stored == null && price > 0;
        this.aspect(116, 38, soon ? wanted : stored, amount, soon,
                this.text("buffer", TileAspectSynthesizer.BUFFER));
        this.tube(142, 26, 10, 40, amount / (double) TileAspectSynthesizer.BUFFER,
                stored == null ? 0xFFFFFF : stored.getColor(),
                this.text("stock", amount, TileAspectSynthesizer.BUFFER));
        if (price > 0) {
            this.label(this.text("price", price), 36, 62, TEXT);
            this.tip(34, 60, 100, 12, this.text("price.why", primals, price,
                    primals * TileAspectSynthesizer.TICKS_PER_PRIMAL / 20));
        }
    }
}
