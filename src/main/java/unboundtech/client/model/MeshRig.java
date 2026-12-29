package unboundtech.client.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Детали {@link BakedMesh}, подвешенные одна к другой: повернул плечо, и кисть
 * пошла за ним. Точка вращения каждой детали записана в самой сетке.
 */
@SideOnly(Side.CLIENT)
public final class MeshRig {

    public static final class Joint {
        private final BakedMesh.Bone bone;
        private final List<Joint> kids = new ArrayList<>();
        private Joint parent;
        /** Поворот в градусах и сдвиг в вокселях поверх нейтральной позы. */
        public float rx;
        public float ry;
        public float rz;
        public float x;
        public float y;
        public float z;
        public boolean hidden;

        private Joint(BakedMesh.Bone bone) {
            this.bone = bone;
        }

        private void place() {
            float[] at = this.bone.dock;
            float[] from = this.parent == null ? new float[3] : this.parent.bone.dock;
            GlStateManager.translate(at[0] - from[0] + this.x, at[1] - from[1] + this.y,
                    at[2] - from[2] + this.z);
            GlStateManager.rotate(this.rz, 0.0F, 0.0F, 1.0F);
            GlStateManager.rotate(this.ry, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(this.rx, 1.0F, 0.0F, 0.0F);
        }

        /** Ставит матрицу в точку вращения этой детали. Вызывать внутри push и pop. */
        public void enter() {
            if (this.parent != null) {
                this.parent.enter();
            }
            this.place();
        }

        private void draw(int pass) {
            GlStateManager.pushMatrix();
            this.place();
            if (!this.hidden) {
                this.bone.draw(pass);
            }
            for (Joint kid : this.kids) {
                kid.draw(pass);
            }
            GlStateManager.popMatrix();
        }
    }

    public final BakedMesh mesh;
    private final Map<String, Joint> joints = new HashMap<>();
    private final Joint root;

    /** @param tree корень, затем пары «деталь, к чему она крепится» */
    public MeshRig(BakedMesh mesh, String root, String... tree) {
        this.mesh = mesh;
        this.root = this.add(root);
        for (int i = 0; i < tree.length; i += 2) {
            Joint joint = this.add(tree[i]);
            joint.parent = this.joints.get(tree[i + 1]);
            joint.parent.kids.add(joint);
        }
    }

    private Joint add(String name) {
        Joint joint = new Joint(this.mesh.bone(name));
        this.joints.put(name, joint);
        return joint;
    }

    public Joint joint(String name) {
        return this.joints.get(name);
    }

    public void rest() {
        for (Joint joint : this.joints.values()) {
            joint.rx = joint.ry = joint.rz = joint.x = joint.y = joint.z = 0.0F;
            joint.hidden = false;
        }
    }

    public void draw(int pass) {
        this.root.draw(pass);
    }
}
