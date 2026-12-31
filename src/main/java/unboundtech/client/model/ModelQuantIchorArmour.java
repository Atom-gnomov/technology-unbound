package unboundtech.client.model;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Квант-Ихорная броня, облик «Превращение»: стоя это закрытая ряса с
 * капюшоном, в полёте полы расходятся, капюшон падает на спину, а наружу
 * выходят белые латы кванта, крылья и пламя.
 *
 * Форму, обе позы, размеры и порядок движения задаёт
 * {@code tools/gen_ichor_armour.py}; здесь их чтение и то, что зависит от
 * носителя: полы идут за ногами, крылья машут.
 */
@SideOnly(Side.CLIENT)
public class ModelQuantIchorArmour extends ModelQuantumArmour {

    private static final float DEGREES = 180.0F / (float) Math.PI;
    /** Мельче этого деталь ещё не показалась. */
    private static final float HIDDEN = 0.05F;
    private static final int FEATHERS = 9;
    /** Сколько тиков в воздухе считаются обычным прыжком. */
    private static final int FALL = 16;
    /** Высота бедра, вокруг которого качаются полы. */
    private static final float HIP = 12.0F;

    /** Что записано в имени детали после черты. */
    private static final class Fold {
        String name;
        final float[] dock = new float[3];
        final float[] fly = new float[3];
        final float[] when = new float[2];
        /** −1 у правой стороны, 1 у левой. */
        int side;
    }

    private final Map<BakedMesh.Bone, Fold> folds = new HashMap<>();
    /** Доля раскрытия текущей детали и её размер. */
    private float share;
    private final float[] size = new float[3];

    public ModelQuantIchorArmour() {
        super("quant_ichor");
    }

    @Override
    protected void meshLoaded() {
        for (BakedMesh.Bone bone : this.mesh().bones) {
            String[] parts = bone.name.split("\\|");
            Fold fold = new Fold();
            fold.name = parts[0];
            fold.side = parts[0].endsWith("r") ? -1 : 1;
            read(parts[1], fold.dock);
            read(parts[2], fold.fly);
            read(parts[3], fold.when);
            this.folds.put(bone, fold);
        }
    }

    private static void read(String text, float[] out) {
        String[] numbers = text.split(",");
        for (int i = 0; i < out.length; i++) {
            out[i] = Float.parseFloat(numbers[i]);
        }
    }

    @Override
    protected void moved(Entity entity, Motion m, float dt) {
        // Прыжок с пары блоков — ещё не полёт, ряса из-за него не распахивается.
        boolean flying = entity instanceof EntityPlayer
                && ((EntityPlayer) entity).capabilities.isFlying;
        boolean up = m.air > 0.5F && (flying || m.airTicks > FALL) && !this.isRiding;
        m.unfold = approach(m.unfold, up ? 1.0F : 0.0F, dt * 0.055F);
    }

    /** Доля пути детали с учётом её очереди; заодно считает размер. */
    private float measure(Fold fold) {
        this.share = smooth((this.motion.unfold - fold.when[0]) / (fold.when[1] - fold.when[0]));
        for (int i = 0; i < 3; i++) {
            this.size[i] = lerp(fold.dock[i], fold.fly[i], this.share);
        }
        return this.share;
    }

    @Override
    protected void drawPass(int pass, float scale) {
        for (BakedMesh.Bone bone : this.mesh().bones) {
            if (bone.slot != this.slot || !bone.has(pass)) {
                continue;
            }
            Fold fold = this.folds.get(bone);
            float t = this.measure(fold);
            if (Math.min(this.size[0], Math.min(this.size[1], this.size[2])) < HIDDEN) {
                continue;
            }
            if (pass != BakedMesh.SOLID) {
                // Перья загораются, пока раскрываются; остальное чуть дышит.
                boolean feather = fold.name.startsWith("wing");
                float beat = 0.92F + 0.08F * wave(this.time * 0.10F + bone.dock[1]);
                GlStateManager.color(1.0F, 1.0F, 1.0F, beat * (feather ? t : 1.0F));
            }
            this.enterPart(bone.part, this.follow(fold, t), scale);
            this.pose(bone, fold, t);
            bone.draw(pass);
            this.leavePart();
        }
    }

    /** Упавший капюшон лежит на спине и за головой не ходит; наплечник отстаёт от руки. */
    private float follow(Fold fold, float t) {
        return fold.name.equals("hood") ? 1.0F - t
                : fold.name.startsWith("shoulder") || fold.name.startsWith("pipes")
                ? lerp(1.0F, 0.45F, smooth(this.motion.unfold)) : 1.0F;
    }

    private void pose(BakedMesh.Bone bone, Fold fold, float t) {
        float rx = lerp(bone.dock[3], bone.fly[3], t);
        float ry = lerp(bone.dock[4], bone.fly[4], t);
        float rz = lerp(bone.dock[5], bone.fly[5], t);
        float swing = this.swing(fold);
        if (swing != 0.0F) {
            // Пола поднимается от бедра вместе с ногой, а не от своего края на поясе.
            GlStateManager.translate(0.0F, HIP, 0.0F);
            GlStateManager.rotate(swing, 1.0F, 0.0F, 0.0F);
            GlStateManager.translate(0.0F, -HIP, 0.0F);
        }
        GlStateManager.translate(lerp(bone.dock[0], bone.fly[0], t),
                lerp(bone.dock[1], bone.fly[1], t), lerp(bone.dock[2], bone.fly[2], t));
        if (fold.name.startsWith("front")) {
            // Пояс в приседе уходит назад дальше ног, иначе колени торчали бы сквозь полу.
            GlStateManager.translate(0.0F, 0.0F, -0.06F * this.stoop());
            rx += 1.3F * this.stoop();
            rz += fold.side * t * 2.5F * wave(this.time * 0.13F + fold.side);
        } else if (fold.name.startsWith("side")) {
            rx += this.stoop();
            rz += fold.side * (Math.abs(swing) * 0.24F
                    + t * 2.5F * wave(this.time * 0.13F + fold.side));
        } else if (fold.name.startsWith("back")) {
            rx += this.stoop() - t * (4.0F + 5.0F * wave(this.time * 0.17F + bone.dock[0]));
        } else if (fold.name.startsWith("wing")) {
            // Крыло машет целиком: вокруг оси у лопатки, концы запаздывают.
            boolean arm = fold.name.startsWith("wingbone");
            int index = arm ? 0 : fold.name.charAt(4) - '0';
            float lag = 0.30F * index / FEATHERS;
            float beat = wave(this.time * 0.16F - lag);
            GlStateManager.rotate(-fold.side * t * (10.0F + 14.0F * beat), 0.0F, 1.0F, 0.0F);
            rz += fold.side * (t * 4.0F * wave(this.time * 0.16F - lag - 0.8F)
                    + this.motion.hurt * t * 6.0F * wave(this.time * 2.2F + index));
        } else if (fold.name.startsWith("jet")) {
            this.size[1] *= 0.86F + 0.22F * Math.abs(wave(this.time * 0.9F + fold.side));
        }
        GlStateManager.rotate(rz, 0.0F, 0.0F, 1.0F);
        GlStateManager.rotate(ry, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(rx, 1.0F, 0.0F, 0.0F);
        GlStateManager.scale(this.size[0], this.size[1], this.size[2]);
    }

    /** Насколько ноги поднимают эту полу: перёд идёт за вынесенной ногой, спина за отставленной. */
    private float swing(Fold fold) {
        float own = this.leg(fold.side);
        float other = this.leg(-fold.side);
        if (fold.name.startsWith("front")) {
            return Math.max(0.0F, Math.max(own, other * 0.6F));
        } else if (fold.name.startsWith("side")) {
            return own * 0.5F;
        } else if (fold.name.startsWith("back")) {
            return Math.min(0.0F, Math.min(own, other * (fold.name.equals("backm") ? 1.0F : 0.6F)));
        }
        return 0.0F;
    }

    /** На сколько градусов нога вынесена вперёд; назад — меньше нуля. */
    private float leg(int side) {
        return -(side < 0 ? this.bipedRightLeg : this.bipedLeftLeg).rotateAngleX * DEGREES;
    }

    /** Корпус в приседе наклонён, а ткань висит отвесно. */
    private float stoop() {
        return this.bipedBody.rotateAngleX * DEGREES;
    }

    /** Ореолы: визор или глаза маски, камень на груди, концы перьев, пламя. */
    @Override
    protected void drawLight(float scale) {
        float f = smooth(this.motion.unfold);
        float beat = 0.8F + 0.2F * wave(this.time * 0.10F);
        if (this.slot == 0) {
            this.enterPart(0, 1.0F, scale);
            halo(0.0, 28.3, -6.4, 8.5F, 0.25F, 0.5F, 1.0F, 0.34F * beat);
            this.leavePart();
        } else if (this.slot == 1) {
            this.enterPart(1, 1.0F, scale);
            halo(0.0, 20.8, -5.6, 6.0F + 5.0F * f, lerp(0.3F, 1.0F, f), lerp(1.0F, 0.78F, f),
                    lerp(0.4F, 0.3F, f), 0.38F * beat);
            this.leavePart();
            this.wingLight(scale);
        } else if (this.slot == 3 && f > 0.4F) {
            for (int side = -1; side <= 1; side += 2) {
                this.enterPart(side < 0 ? 4 : 5, 1.0F, scale);
                halo(2.2 * side, -2.0, 0.6, 9.0F, 1.0F, 0.72F, 0.25F, 0.55F * f * beat);
                this.leavePart();
            }
        }
    }

    private void wingLight(float scale) {
        for (BakedMesh.Bone bone : this.mesh().bones) {
            Fold fold = this.folds.get(bone);
            if (!fold.name.startsWith("wing") || fold.name.startsWith("wingbone")) {
                continue;
            }
            float t = this.measure(fold);
            if (t > 0.05F) {
                float length = 19.0F - 9.0F * (fold.name.charAt(4) - '0') / (FEATHERS - 1.0F);
                this.enterPart(bone.part, 1.0F, scale);
                this.pose(bone, fold, t);
                halo(length * 0.92F, 0.0, 0.0, 5.5F, 1.0F, 0.80F, 0.35F, 0.30F * t);
                this.leavePart();
            }
        }
    }
}
