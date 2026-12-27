package unboundtech.client.model;

import java.nio.FloatBuffer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Квант-Ихорная броня, облик «Механический змей»: на квантовый доспех намотан
 * змей из плит кванта, внутри бежит ихор, хвост кончается штекером.
 *
 * Стоя змей обвивает ноги и смотрит через плечо туда же, куда носитель. На
 * бегу кольца поднимаются к поясу, чтобы не мешать ногам. В воздухе змей
 * кусает свой штекер и крутится кольцом за спиной. Без заряда голова
 * свисает с плеча и огни погашены.
 *
 * Детали змея в сетке стоят вокруг нуля и смотрят в -z; по кривой их
 * расставляет {@link #layBody}.
 */
@SideOnly(Side.CLIENT)
public class ModelQuantIchorArmour extends ModelQuantumArmour {

    /** Сколько позвонков; точек на одну больше. */
    private static final int LINKS = 30;
    /** Длина и толщина позвонка в сетке. */
    private static final double LINK_LENGTH = 3.28;
    private static final double LINK_WIDTH = 3.0;
    /** Точек в черновой кривой, из которой берутся равные шаги. */
    private static final int DRAFT = 96;
    /** Доля пути, занятая кольцами вокруг ног; остальное идёт по спине к плечу. */
    private static final double COILS = 0.62;
    private static final double RING = 13.4;
    private static final double RING_Y = 20.0;
    private static final double RING_Z = 7.4;

    /** Путь по спине через правое плечо: под током и без него. */
    private static final double[][] AWAKE = {{5.6, 13.4, 5.2}, {1.2, 16.4, 6.8}, {-3.8, 20.6, 7.0},
            {-6.6, 26.2, 6.6}, {-7.6, 32.0, 4.4}, {-7.4, 36.0, 1.0}, {-6.8, 37.2, -2.6}};
    private static final double[][] ASLEEP = {{5.6, 13.4, 5.2}, {1.2, 16.4, 6.8}, {-3.8, 21.0, 6.9},
            {-6.8, 26.0, 5.6}, {-7.6, 28.6, 1.6}, {-7.4, 27.2, -3.4}, {-6.8, 23.4, -6.2}};

    private final double[][] points = new double[LINKS + 1][3];
    private final double[][] ups = new double[LINKS + 1][3];
    private final FloatBuffer matrix = GLAllocation.createDirectFloatBuffer(16);
    private double linkLength;

    private final ArmourMesh.Bone[] vertebra = new ArmourMesh.Bone[2];
    private ArmourMesh.Bone tail;
    private ArmourMesh.Bone skull;
    private ArmourMesh.Bone jaw;
    private final ArmourMesh.Bone[] hood = new ArmourMesh.Bone[2];

    public ModelQuantIchorArmour() {
        super("quant_ichor");
    }

    @Override
    protected void meshLoaded() {
        this.vertebra[0] = this.mesh().bone("vertebra0");
        this.vertebra[1] = this.mesh().bone("vertebra1");
        this.tail = this.mesh().bone("tail");
        this.skull = this.mesh().bone("skull");
        this.jaw = this.mesh().bone("jaw");
        this.hood[0] = this.mesh().bone("hood_r");
        this.hood[1] = this.mesh().bone("hood_l");
    }

    @Override
    protected void drawPass(int pass, float scale) {
        if (pass != ArmourMesh.SOLID) {
            GlStateManager.color(1.0F, 1.0F, 1.0F,
                    this.openness() * (0.92F + 0.08F * wave(this.time * 0.10F)));
        }
        for (ArmourMesh.Bone bone : this.mesh().bones) {
            if (bone.slot == this.slot && bone.part < 7 && bone.has(pass)) {
                this.enterPart(bone.part, 1.0F, scale);
                bone.draw(pass);
                this.leavePart();
            }
        }
        if (this.slot == 1) {
            if (pass == ArmourMesh.SOLID) {
                this.layBody();
            }
            this.enterRoot(scale);
            this.drawSnake(pass);
            this.leavePart();
        }
    }

    // ================= змей =================

    private static double turn(double degrees) {
        return Math.toRadians(degrees);
    }

    /** Раскладывает точки тела и их «верх» для текущего мига. */
    private void layBody() {
        float e = smooth(this.openness());
        float air = smooth(this.motion.air) * e;
        float walk = smooth(this.motion.walk) * e * (1.0F - air);
        boolean seated = this.isRiding;
        double[][] draft = new double[DRAFT + 1][];
        for (int i = 0; i <= DRAFT; i++) {
            draft[i] = this.wrapped(i / (double) DRAFT, e, seated ? 1.0F : walk);
        }
        double[] at = new double[DRAFT + 1];
        for (int i = 1; i <= DRAFT; i++) {
            at[i] = at[i - 1] + distance(draft[i - 1], draft[i]);
        }
        double spin = Math.toRadians(this.time * 4.0);
        int seg = 0;
        for (int i = 0; i <= LINKS; i++) {
            double want = at[DRAFT] * i / LINKS;
            while (seg < DRAFT - 1 && at[seg + 1] < want) {
                seg++;
            }
            double t = (want - at[seg]) / Math.max(1.0E-6, at[seg + 1] - at[seg]);
            double[] p = this.points[i];
            double[] up = this.ups[i];
            for (int c = 0; c < 3; c++) {
                p[c] = draft[seg][c] + (draft[seg + 1][c] - draft[seg][c]) * t;
            }
            // «Верх» смотрит от оси тела, на спине назад.
            double back = smooth((float) (p[1] - 13.0) / 6.0F);
            up[0] = p[0] * (1.0 - back);
            up[1] = 0.25 * back;
            up[2] = p[2] * (1.0 - back) + 6.0 * back;
            if (air > 0.0F) {
                double a = turn(118.0) + turn(328.0) * i / LINKS + spin;
                double r = RING + 0.35 * Math.sin(this.time * 0.2 + i * 0.6);
                double rx = Math.cos(a);
                double ry = Math.sin(a);
                p[0] += (r * rx - p[0]) * air;
                p[1] += (RING_Y + r * ry - p[1]) * air;
                p[2] += (RING_Z + 0.6 * Math.sin(2.0 * a) - p[2]) * air;
                up[0] += (6.0 * rx - up[0]) * air;
                up[1] += (6.0 * ry - up[1]) * air;
                up[2] += -up[2] * air;
            }
        }
        this.linkLength = 0.0;
        for (int i = 0; i < LINKS; i++) {
            this.linkLength += distance(this.points[i], this.points[i + 1]) / LINKS;
        }
    }

    /** Точка пути вокруг тела, s от хвоста к голове; уже с наклоном корпуса. */
    private double[] wrapped(double s, float e, float walk) {
        double[] p;
        double ripple = e * Math.sin(this.time * 0.09 - s * 16.0);
        if (s < COILS) {
            p = this.coil(s / COILS, walk);
            p[1] += 0.25 * ripple;
        } else {
            double u = (s - COILS) / (1.0 - COILS) * AWAKE.length;
            double[] start = this.coil(1.0, walk);
            int seg = Math.min(AWAKE.length - 1, (int) u);
            p = new double[3];
            for (int c = 0; c < 3; c++) {
                p[c] = spline(this.via(seg - 2, c, e, start), this.via(seg - 1, c, e, start),
                        this.via(seg, c, e, start), this.via(seg + 1, c, e, start), u - seg);
            }
            double free = smooth((float) (u - 3.0) / 3.0F);
            p[0] += free * 0.55 * e * Math.sin(this.time * 0.05);
            p[1] += free * 0.40 * e * Math.sin(this.time * 0.08);
            p[0] += 0.18 * ripple;
        }
        return this.bend(p);
    }

    private double via(int index, int axis, float e, double[] start) {
        if (index < 0) {
            return start[axis];
        }
        int i = Math.min(index, AWAKE.length - 1);
        return ASLEEP[i][axis] + (AWAKE[i][axis] - ASLEEP[i][axis]) * e;
    }

    /** Кольца: стоя вокруг голеней и бёдер, на бегу одним широким витком у пояса. */
    private double[] coil(double u, float walk) {
        double a = turn(lerp(120.0F + 640.0F * (float) u, 380.0F + 380.0F * (float) u, walk));
        double wide = 10.8 - 4.6 * smooth((float) (u - 0.75) * 4.0F);
        double r = lerp(5.9F + 0.9F * (float) u, (float) wide, walk);
        double y = lerp(1.9F + 9.6F * (float) u, 12.6F + 1.4F * (float) u, walk)
                + walk * 1.1 * Math.sin(a * 2.0 + this.time * 0.22) * (1.0 - u);
        return new double[]{r * Math.cos(a), y, r * 0.95 * Math.sin(a)};
    }

    private static double spline(double a, double b, double c, double d, double t) {
        return 0.5 * (2.0 * b + (c - a) * t + (2.0 * a - 5.0 * b + 4.0 * c - d) * t * t
                + (3.0 * b - a - 3.0 * c + d) * t * t * t);
    }

    /** Кто присел или замахнулся, тот гнётся в поясе: верх змея идёт с торсом, низ с ногами. */
    private double[] bend(double[] p) {
        double[] top = this.toRoot(1, 1.0F, p[0], p[1], p[2]);
        double w = smooth((float) (p[1] - 10.0) / 5.0F);
        double lift = 12.0 - this.bipedRightLeg.rotationPointY;
        double shift = this.bipedRightLeg.rotationPointZ;
        return new double[]{p[0] + (top[0] - p[0]) * w,
                p[1] + lift + (top[1] - p[1] - lift) * w,
                p[2] + shift + (top[2] - p[2] - shift) * w};
    }

    private static double distance(double[] a, double[] b) {
        double x = a[0] - b[0];
        double y = a[1] - b[1];
        double z = a[2] - b[2];
        return Math.sqrt(x * x + y * y + z * z);
    }

    private void drawSnake(int pass) {
        float e = this.openness();
        for (int i = 0; i < LINKS; i++) {
            double s = i / (double) LINKS;
            double width = (1.35 + 1.65 * Math.min(1.0, s * 2.8)) * (s > 0.93 ? 0.92 : 1.0);
            if (pass != ArmourMesh.SOLID) {
                // Ихор гонит волной от хвоста к голове.
                float pulse = 0.74F + 0.26F * wave(this.time * 0.28F - i * 0.75F);
                GlStateManager.color(1.0F, 1.0F, 1.0F, e * pulse);
            }
            double[] p = this.points[i];
            double[] q = this.points[i + 1];
            this.place(p, new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]}, this.ups[i],
                    width / LINK_WIDTH, this.linkLength / LINK_LENGTH, pass, this.vertebra[i & 1]);
            if (i == 0) {
                this.place(p, new double[]{q[0] - p[0], q[1] - p[1], q[2] - p[2]}, this.ups[i],
                        0.9, 0.9, pass, this.tail);
            }
        }
        if (pass != ArmourMesh.SOLID) {
            GlStateManager.color(1.0F, 1.0F, 1.0F, e);
        }
        this.drawHead(pass, e);
    }

    /** Голова смотрит туда же, куда носитель; в кольце держит в пасти хвост. */
    private void drawHead(int pass, float e) {
        float air = smooth(this.motion.air) * smooth(e);
        double[] neck = this.points[LINKS];
        double[] prev = this.points[LINKS - 1];
        double yaw = this.bipedHead.rotateAngleY + 0.12 * Math.sin(this.time * 0.045);
        double pitch = this.bipedHead.rotateAngleX + 0.10 * Math.sin(this.time * 0.07);
        double[] look = {-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch)};
        double[] along = {neck[0] - prev[0], neck[1] - prev[1], neck[2] - prev[2]};
        double length = Math.max(1.0E-6, Math.sqrt(along[0] * along[0] + along[1] * along[1] + along[2] * along[2]));
        double free = smooth(e) * (1.0 - air);   // спит или в кольце — голова продолжает тело
        double[] ahead = new double[3];
        double[] up = new double[3];
        for (int c = 0; c < 3; c++) {
            ahead[c] = along[c] / length + (look[c] - along[c] / length) * free;
            up[c] = this.ups[LINKS][c] / 6.0 * (1.0 - free) + (c == 1 ? free : 0.0);
        }
        this.place(neck, ahead, up, 1.0, 1.0, pass, this.skull);
        this.open(neck, ahead, up);
        // Капюшон раздувается от тревоги, пасть щёлкает вместе с ударом хозяина.
        float flare = 6.0F * wave(this.time * 0.06F) + 26.0F * this.motion.hurt;
        for (int side = 0; side < 2; side++) {
            GlStateManager.pushMatrix();
            GlStateManager.rotate((side == 0 ? -1 : 1) * flare * e, 0.0F, 1.0F, 0.0F);
            this.hood[side].draw(pass);
            GlStateManager.popMatrix();
        }
        float bite = MathHelper.sin(this.swingProgress * (float) Math.PI);
        float gape = e * (4.0F + 3.0F * wave(this.time * 0.05F) + 34.0F * bite
                + 20.0F * this.motion.hurt) + 26.0F * air;
        GlStateManager.translate(this.jaw.dock[0], this.jaw.dock[1], this.jaw.dock[2]);
        GlStateManager.rotate(-gape, 1.0F, 0.0F, 0.0F);
        this.jaw.draw(pass);
        GlStateManager.popMatrix();
    }

    private void place(double[] at, double[] ahead, double[] up, double width, double length,
                       int pass, ArmourMesh.Bone bone) {
        if (!bone.has(pass)) {
            return;
        }
        this.open(at, ahead, up);
        GlStateManager.scale(width, width, length);
        bone.draw(pass);
        GlStateManager.popMatrix();
    }

    /** Кладёт матрицу: -z вдоль тела, y по «верху»; снять {@code popMatrix}. */
    private void open(double[] at, double[] ahead, double[] up) {
        double[] z = unit(-ahead[0], -ahead[1], -ahead[2]);
        double[] x = unit(up[1] * z[2] - up[2] * z[1], up[2] * z[0] - up[0] * z[2],
                up[0] * z[1] - up[1] * z[0]);
        this.matrix.clear();
        this.matrix.put((float) x[0]).put((float) x[1]).put((float) x[2]).put(0.0F);
        this.matrix.put((float) (z[1] * x[2] - z[2] * x[1])).put((float) (z[2] * x[0] - z[0] * x[2]))
                .put((float) (z[0] * x[1] - z[1] * x[0])).put(0.0F);
        this.matrix.put((float) z[0]).put((float) z[1]).put((float) z[2]).put(0.0F);
        this.matrix.put((float) at[0]).put((float) at[1]).put((float) at[2]).put(1.0F);
        this.matrix.flip();
        GlStateManager.pushMatrix();
        GL11.glMultMatrix(this.matrix);
    }

    private static double[] unit(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        return length < 1.0E-6 ? new double[]{1.0, 0.0, 0.0}
                : new double[]{x / length, y / length, z / length};
    }

    /** Ореолы: самоцвет на груди, глаза змея, искры тока по замкнутому кольцу. */
    @Override
    protected void drawLight(float scale) {
        float e = this.openness();
        float beat = 0.8F + 0.2F * wave(this.time * 0.10F);
        if (this.slot == 0) {
            this.enterPart(0, 1.0F, scale);
            halo(0.0, 28.3, -5.8, 9.0F, 0.25F, 0.5F, 1.0F, 0.40F * e * beat);
            this.leavePart();
        }
        if (this.slot != 1) {
            return;
        }
        this.enterPart(1, 1.0F, scale);
        halo(0.0, 20.6, -3.9, 8.0F, 0.3F, 1.0F, 0.35F, 0.42F * e * beat);
        this.leavePart();
        this.enterRoot(scale);
        double[] head = this.points[LINKS];
        halo(head[0], head[1] + 1.0, head[2], 11.0F, 1.0F, 0.65F, 0.2F, 0.35F * e);
        float air = smooth(this.motion.air) * e;
        if (air > 0.05F) {
            for (int i = 0; i < 6; i++) {
                double[] p = this.points[(int) (this.time * 0.7F + i * LINKS / 6.0F) % LINKS];
                halo(p[0], p[1], p[2], 6.5F, 1.0F, 0.85F, 0.45F, 0.6F * air);
            }
        }
        this.leavePart();
    }
}
