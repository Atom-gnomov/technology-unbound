package unboundtech.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Какие клавиши игрок назначил умениям IC2: подсказка должна называть настоящую. */
@SideOnly(Side.CLIENT)
public final class IC2Keys {

    private static final String BOOST = "Boost Key";

    private IC2Keys() {
    }

    /** Клавиша ускорения: с ней срабатывает высокий прыжок квантовых ботинок. */
    public static String boost() {
        for (KeyBinding key : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (BOOST.equals(key.getKeyDescription())) {
                return key.getDisplayName();
            }
        }
        return BOOST;
    }
}
