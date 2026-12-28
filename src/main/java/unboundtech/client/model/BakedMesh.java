package unboundtech.client.model;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import unboundtech.UTLog;
import unboundtech.UnboundTech;

/**
 * Сетка из файла: броня из {@code tools/gen_quantum_armour.py}, пулемёт из
 * {@code tools/gen_machinegun.py}. Деталь — жёсткий кусок; у брони у неё две
 * позы, без заряда и с зарядом, и там единица — воксель, y вверх, ступни в
 * нуле, перёд смотрит в -z.
 */
@SideOnly(Side.CLIENT)
public final class BakedMesh {

    /** Проходы: обычный, свечение поверх него, полупрозрачное сияние. */
    public static final int SOLID = 0;
    public static final int GLOW = 1;
    static final int GHOST = 2;

    private static final int MAGIC = 0x55544D31;

    public static final class Bone {
        String name;
        /** 0 шлем, 1 нагрудник, 2 поножи, 3 ботинки. */
        int slot;
        /** Часть тела: 0 голова, 1 торс, 2–3 руки, 4–5 ноги, 6 шея, 7 — ставит сама модель. */
        int part;
        /** Место и поворот (градусы вокруг x, y, z). */
        final float[] dock = new float[6];
        final float[] fly = new float[6];
        private final int[] lists = {-1, -1, -1};

        /** Пусто ли в этом проходе; рисует деталь там, где сейчас стоит матрица. */
        public boolean draw(int pass) {
            if (this.lists[pass] < 0) {
                return false;
            }
            GlStateManager.callList(this.lists[pass]);
            return true;
        }

        boolean has(int pass) {
            return this.lists[pass] >= 0;
        }
    }

    final List<Bone> bones = new ArrayList<>();
    public final ResourceLocation texture;
    public final ResourceLocation glow;

    /** Пути внутри {@code models} и {@code textures/models}, без расширения. */
    public BakedMesh(String mesh, String atlas) {
        this.texture = new ResourceLocation(UnboundTech.MODID, "textures/models/" + atlas + ".png");
        this.glow = new ResourceLocation(UnboundTech.MODID,
                "textures/models/" + atlas + "_glow.png");
        ResourceLocation file = new ResourceLocation(UnboundTech.MODID, "models/" + mesh + ".bin");
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                Minecraft.getMinecraft().getResourceManager().getResource(file).getInputStream()))) {
            if (in.readInt() != MAGIC) {
                throw new IOException("not a mesh");
            }
            for (int left = in.readInt(); left > 0; left--) {
                this.bones.add(read(in));
            }
        } catch (IOException e) {
            UTLog.warn("Mesh {} is unreadable, the model will be invisible: {}",
                    file, e.toString());
        }
    }

    public Bone bone(String name) {
        for (Bone bone : this.bones) {
            if (bone.name.equals(name)) {
                return bone;
            }
        }
        return new Bone();   // сетка не прочиталась: рисовать нечего
    }

    private static Bone read(DataInputStream in) throws IOException {
        Bone bone = new Bone();
        bone.name = in.readUTF();
        bone.slot = in.readByte();
        bone.part = in.readByte();
        for (int i = 0; i < 6; i++) {
            bone.dock[i] = in.readFloat();
        }
        for (int i = 0; i < 6; i++) {
            bone.fly[i] = in.readFloat();
        }
        for (int pass = 0; pass < 3; pass++) {
            int quads = in.readInt();
            if (quads == 0) {
                continue;
            }
            bone.lists[pass] = GLAllocation.generateDisplayLists(1);
            GlStateManager.glNewList(bone.lists[pass], GL11.GL_COMPILE);
            GlStateManager.glBegin(GL11.GL_QUADS);
            float[] q = new float[19];
            for (int i = 0; i < quads; i++) {
                for (int j = 0; j < q.length; j++) {
                    q[j] = in.readFloat();
                }
                GL11.glNormal3f(q[12], q[13], q[14]);
                for (int corner = 0; corner < 4; corner++) {
                    GL11.glTexCoord2f(q[corner == 1 || corner == 2 ? 17 : 15],
                            q[corner >= 2 ? 18 : 16]);
                    GL11.glVertex3f(q[corner * 3], q[corner * 3 + 1], q[corner * 3 + 2]);
                }
            }
            GlStateManager.glEnd();
            GlStateManager.glEndList();
        }
        return bone;
    }
}
