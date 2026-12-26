package unboundtech.client.gui;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.UTBlocks;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileEssentiaVaultController;

/** Накопитель: занятое место и запасы, а до постройки список частей. */
@SideOnly(Side.CLIENT)
public class GuiVaultController extends GuiMachine {

    public GuiVaultController(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        int total = this.tile.field(TileEssentiaVaultController.OWN_TOTAL);
        int cap = TileEssentiaVaultController.TOTAL_CAP;
        this.bar(46, 27, 102, 9, total / (double) cap, total >= cap ? 0xE0483A : 0x8A55C8,
                this.text("total", total, cap));
        this.labelCentered(total + " / " + cap, 97, 28, 0xFFFFFF);
        if (this.tile.viewState() == TileEssentiaVaultController.NOT_BUILT) {
            this.part(UTBlocks.vaultCasing, 42, "part.casing");
            this.part(UTBlocks.vaultGolemPort, 59, "part.port");
            this.part(UTBlocks.vaultController, 76, "part.controller");
            return;
        }
        int kinds = this.tile.field(TileEssentiaVaultController.OWN_KINDS);
        for (int i = 0; i < TileEssentiaVaultController.SHOWN; i++) {
            int x = 48 + 21 * (i % 5);
            int y = 42 + 18 * (i / 5);
            if (i == TileEssentiaVaultController.SHOWN - 1 && kinds > TileEssentiaVaultController.SHOWN) {
                this.aspect(x, y, null, 0, this.text("more", kinds - i));
                this.label("+" + (kinds - i), x + 2, y + 4, TEXT);
                continue;
            }
            int amount = this.tile.field(TileEssentiaVaultController.OWN_ASPECTS + 2 * i + 1);
            this.aspect(x, y, this.tile.aspectField(TileEssentiaVaultController.OWN_ASPECTS + 2 * i),
                    amount, this.text("limit", TileEssentiaVaultController.PER_ASPECT_CAP));
            if (amount >= TileEssentiaVaultController.PER_ASPECT_CAP) {
                this.warn(x, y);
            }
        }
    }

    private void part(Block block, int y, String key) {
        this.item(new ItemStack(block), 46, y);
        this.label(this.text(key), 66, y + 5, TEXT);
    }
}
