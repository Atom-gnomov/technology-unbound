package unboundtech.client.model;

import java.util.Arrays;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Квант-Пустотная броня, облик «Ходячий узел»: в груди живой узел ауры, его
 * поле держит таумиевые плиты на расстоянии от тела. Без заряда узел гаснет,
 * плиты защёлкиваются, нимб ложится воротником.
 *
 * Форма и позы — {@code tools/gen_quantum_armour.py}, здесь только движение.
 */
@SideOnly(Side.CLIENT)
public class ModelQuantVoidArmour extends ModelQuantumArmour {

    private static final float HALO_Y = 29.0F;

    public ModelQuantVoidArmour() {
        super("quant_void");
    }

    @Override
    protected void drawPass(int pass, float scale) {
        int index = 0;
        for (ArmourMesh.Bone bone : this.mesh().bones) {
            index++;
            if (bone.slot != this.slot || !bone.has(pass)) {
                continue;
            }
            boolean still = Arrays.equals(bone.dock, bone.fly);   // поддоспешник, пояс, манжеты
            float e = still ? 0.0F : this.openness((index % 5) * 0.18F);
            float glow = still ? this.openness() : e;
            if (pass != ArmourMesh.SOLID) {
                float breath = bone.name.equals("core") ? 1.0F
                        : 0.90F + 0.10F * wave(this.time * 0.09F + index * 0.7F);
                GlStateManager.color(1.0F, 1.0F, 1.0F, glow * breath);
            }
            boolean onArm = bone.part == 2 || bone.part == 3;
            boolean shoulder = bone.name.startsWith("shoulder");
            this.enterPart(bone.part, onArm && shoulder ? lerp(1.0F, 0.3F, e) : 1.0F, scale);
            this.pose(bone, e, index);
            bone.draw(pass);
            this.leavePart();
        }
    }

    private void pose(ArmourMesh.Bone bone, float e, int index) {
        boolean core = bone.name.equals("core") || bone.name.equals("shell");
        if (bone.name.startsWith("halo")) {
            float spin = MathHelper.wrapDegrees(this.motion.spin);
            GlStateManager.translate(0.0F, HALO_Y, 0.0F);
            GlStateManager.rotate(spin * e, 0.0F, 0.0F, 1.0F);
            GlStateManager.translate(0.0F, -HALO_Y, 0.0F);
        }
        float x = lerp(bone.dock[0], bone.fly[0], e);
        float y = lerp(bone.dock[1], bone.fly[1], e);
        float z = lerp(bone.dock[2], bone.fly[2], e);
        if (e > 0.0F && !core) {
            // Поле дышит, от удара плиты отбрасывает, в присяде поджимает.
            float drift = this.time * 0.07F + index * 1.3F;
            float push = 1.0F + 0.10F * this.motion.hurt - (this.isSneak ? 0.05F : 0.0F);
            float jolt = this.motion.hurt * wave(this.time * 2.6F + index * 2.1F) * 0.7F;
            x = x * lerp(1.0F, push, e) + e * jolt;
            y += e * (0.34F * wave(drift) + jolt * 0.6F);
            z += e * (0.16F * wave(drift * 0.8F + 1.0F) + (z < 0 ? -1 : 1) * this.motion.hurt * 0.9F);
        }
        GlStateManager.translate(x, y, z);
        float rx = lerp(bone.dock[3], bone.fly[3], e);
        float ry = lerp(bone.dock[4], bone.fly[4], e);
        float rz = lerp(bone.dock[5], bone.fly[5], e);
        if (bone.name.startsWith("wing")) {
            // Спинные осколки раскрываются в беге и в полёте.
            float side = bone.name.endsWith("l") ? 1.0F : -1.0F;
            float spread = e * (this.motion.walk * 12.0F + this.motion.air * 34.0F);
            rz += side * spread * (bone.name.charAt(4) == '1' ? 1.5F : 1.0F);
            rx += spread * 0.4F + e * 2.5F * wave(this.time * 0.11F + index);
        } else if (core && e > 0.0F) {
            boolean shell = bone.name.equals("shell");
            rx += e * MathHelper.wrapDegrees(this.motion.idleSpin * (shell ? -1.7F : 2.3F));
            ry += e * MathHelper.wrapDegrees(this.motion.idleSpin * (shell ? 2.1F : -1.4F));
            float beat = 1.0F + e * (0.07F * wave(this.time * 0.16F) + 0.35F * this.motion.hurt);
            GlStateManager.scale(beat, beat, beat);
        } else if (e > 0.0F) {
            rz += e * 1.8F * wave(this.time * 0.05F + index * 0.9F);
            rx += e * 1.4F * wave(this.time * 0.06F + index * 1.7F);
        }
        GlStateManager.rotate(rz, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(ry, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(rx, 1.0F, 0.0F, 0.0F);
    }

    /** Мягкий свет у каждого сегмента нимба и у щели маски. */
    private void haloLight(float e, float scale) {
        int index = 0;
        for (ArmourMesh.Bone bone : this.mesh().bones) {
            index++;
            if (bone.slot == 0 && bone.name.startsWith("halo")) {
                this.enterPart(bone.part, 1.0F, scale);
                this.pose(bone, this.openness((index % 5) * 0.18F), index);
                halo(0.0, 0.0, 0.0, 8.0F, 0.72F, 0.36F, 1.0F, 0.34F * e);
                this.leavePart();
            }
        }
        this.enterPart(0, 1.0F, scale);
        halo(0.0, 28.0, -7.0, 8.5F, 0.80F, 0.55F, 1.0F, 0.34F * e);
        this.leavePart();
    }

    /** Сияние узла и золотые нити поля от него к плитам. */
    @Override
    protected void drawLight(float scale) {
        float e = this.openness();
        if (this.slot == 0) {
            this.haloLight(e, scale);
        }
        if (this.slot != 1) {
            return;
        }
        double[] heart = this.toRoot(1, 1.0F, 0.0, 19.6, lerp(-2.3F, -4.4F, e));
        float beat = 0.85F + 0.15F * wave(this.time * 0.16F);
        this.enterRoot(scale);
        halo(heart[0], heart[1], heart[2], 17.0F * e, 0.62F, 0.30F, 1.0F, 0.55F * e * beat);
        halo(heart[0], heart[1], heart[2], 8.0F * e, 1.0F, 0.86F, 1.0F, 0.70F * e * beat);
        for (int k = -1; k <= 1; k += 2) {
            int arm = k < 0 ? 2 : 3;
            double[] shoulder = this.toRoot(arm, 0.3F, 6.4 * k, 26.4, -2.0);
            double[] wrist = this.toRoot(arm, 1.0F, 10.4 * k, 17.6, -1.8);
            double[] belly = this.toRoot(1, 1.0F, 3.0 * k, 15.4, -4.4);
            float runner = this.time * 0.045F + (k + 1) * 0.25F;
            runner -= (float) Math.floor(runner);
            thread(heart, shoulder, 0.34F, runner, 1.0F, 0.77F, 0.27F, 0.85F * e);
            thread(shoulder, wrist, 0.30F, runner, 1.0F, 0.77F, 0.27F, 0.70F * e);
            thread(heart, belly, 0.30F, runner, 1.0F, 0.77F, 0.27F, 0.85F * e);
        }
        this.leavePart();
    }
}
