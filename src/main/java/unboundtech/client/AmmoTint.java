package unboundtech.client;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.entities.EntityFluxBullet;

/** Цвет патрона: щели аркебузы, головки ленты, след пули. */
@SideOnly(Side.CLIENT)
final class AmmoTint {

    private AmmoTint() {
    }

    static float[] of(int type) {
        switch (type) {
            case EntityFluxBullet.TYPE_ILLUMINATING:
                return new float[]{1.0F, 1.0F, 0.92F};
            case EntityFluxBullet.TYPE_VIS:
                return new float[]{0.77F, 0.47F, 0.94F};
            case EntityFluxBullet.TYPE_FLUX:
                return new float[]{0.59F, 0.69F, 0.24F};
            case EntityFluxBullet.TYPE_BALL:
                return new float[]{0.72F, 0.72F, 0.78F};
            case EntityFluxBullet.TYPE_SPARK:
                return new float[]{0.35F, 0.89F, 1.0F};
            default:
                return new float[]{1.0F, 0.55F, 0.18F};
        }
    }
}
