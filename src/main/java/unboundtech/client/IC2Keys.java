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
        return named(BOOST);
    }

    public static String alt() {
        return named("ALT Key");
    }

    /** Клавиша смены режима: ею переключают ПНВ. */
    public static String mode() {
        return named("Mode Switch Key");
    }

    private static String named(String description) {
        for (KeyBinding key : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (description.equals(key.getKeyDescription())) {
                return key.getDisplayName();
            }
        }
        return description;
    }
}
