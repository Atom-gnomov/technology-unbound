package unboundtech.client.pda;

import javax.vecmath.Matrix4f;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms.TransformType;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.apache.commons.lang3.tuple.Pair;
import unboundtech.client.PerspectiveCapture;

/** КПК: в ячейке и на земле плоский значок, в руках у игрока объёмный прибор. */
@SideOnly(Side.CLIENT)
public final class PdaModel extends PerspectiveCapture {

    private final IBakedModel held;

    public PdaModel(IBakedModel flat, IBakedModel held) {
        super(flat);
        this.held = held;
    }

    @Override
    public Pair<? extends IBakedModel, Matrix4f> handlePerspective(TransformType type) {
        return type == TransformType.THIRD_PERSON_RIGHT_HAND || type == TransformType.THIRD_PERSON_LEFT_HAND
                ? this.held.handlePerspective(type) : super.handlePerspective(type);
    }
}
