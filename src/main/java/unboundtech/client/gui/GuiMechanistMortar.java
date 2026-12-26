package unboundtech.client.gui;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.UTItems;
import unboundtech.common.entities.EntityFluxBullet;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileMechanistMortar;

/** Мортира: патроны, перезарядка, режим и ручная наводка. */
@SideOnly(Side.CLIENT)
public class GuiMechanistMortar extends GuiMachine {

    public GuiMechanistMortar(ContainerMachine container) {
        super(container);
    }

    @Override
    protected void drawMachine() {
        int mode = this.tile.field(TileMechanistMortar.OWN_MODE);
        int left = this.tile.field(TileMechanistMortar.OWN_COOLDOWN);
        int full = Math.max(1, this.tile.field(TileMechanistMortar.OWN_COOLDOWN_MAX));
        this.hint(0, new ItemStack(UTItems.cartridgeFor(EntityFluxBullet.TYPE_BALL)));
        this.tip(34, 24, 16, 16, this.text("ammo"));
        this.label(this.text("per_shot", this.tile.field(TileMechanistMortar.OWN_AMMO)), 58, 22, DIM);
        this.bar(58, 34, 112, 5, 1 - left / (double) full, left > 0 ? 0xE0A030 : 0x5CC850,
                this.text(left > 0 ? "reloading" : "reloaded"));
        for (int i = 0; i < 3; i++) {
            this.button(i, 28 + 49 * i, 45, 46, 14, this.text("mode." + i), mode == i,
                    this.text("mode." + i + ".help"));
        }
        if (mode == TileMechanistMortar.MODE_MANUAL) {
            this.button(TileMechanistMortar.BUTTON_AIM, 28, 62, 95, 14, this.text("aim"), false,
                    this.text("aim.help"));
        }
        boolean clear = this.tile.field(TileMechanistMortar.OWN_CLEAR) != 0;
        this.lamp(129, 65, clear ? 1 : 3);
        this.label(this.text("sky"), 140, 65, DIM);
        this.tip(128, 62, 46, 14, this.text(clear ? "sky.clear" : "sky.blocked"));
    }
}
