package unboundtech.client;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import thaumcraft.api.aspects.Aspect;
import unboundtech.UnboundTech;
import unboundtech.common.tiles.TileAspectSynthesizer;

/** Решётка Синтезатора цвета аспекта и огоньки, которые стягиваются в корону. */
@SideOnly(Side.CLIENT)
public class TESRAspectSynthesizer extends TileEntitySpecialRenderer<TileAspectSynthesizer> {

    private static final ResourceLocation LATTICE = new ResourceLocation(UnboundTech.MODID,
            "textures/models/aspect_synthesizer_lattice.png");
    private static final int SHORT_OF_POWER = 0xFFD23C;
    /** Корпус ниже полного куба: над ним корона. */
    private static final double TOP = 0.75;
    private static final double LIFT = 0.003;
    private static final int WISPS = 7;

    static void register() {
        ClientRegistry.bindTileEntitySpecialRenderer(TileAspectSynthesizer.class,
                new TESRAspectSynthesizer());
    }

    @Override
    public void render(TileAspectSynthesizer tile, double x, double y, double z,
                       float partialTicks, int destroyStage, float alpha) {
        Aspect aspect = tile.templateAspect();
        if (aspect == null || tile.getWorld() == null || !tile.isWorking() && !tile.isShort()) {
            return;
        }
        float time = tile.getWorld().getTotalWorldTime() % 24000L + partialTicks;
        boolean working = tile.isWorking();
        // Нехватка мощности мигает раз в секунду (§8).
        float light = working ? 0.85F + 0.15F * MathHelper.sin(time * 0.15F)
                : (int) (time / 10.0F) % 2 == 0 ? 0.9F : 0.1F;
        int rgb = working ? bright(aspect.getColor()) : SHORT_OF_POWER;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        RiftLight.begin();
        RiftLight.bind(LATTICE);
        RiftLight.tint(rgb, light);
        lattice();
        if (working) {
            RiftLight.shine();
            this.wisps(time, rgb);
        }
        RiftLight.end();
        GlStateManager.popMatrix();
    }

    /** Почти чёрные аспекты на тёмной решётке не видны, поэтому их цвет поднимаем. */
    private static int bright(int rgb) {
        int top = Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
        if (top >= 150) {
            return rgb;
        }
        int lift = 150 - top;
        return Math.min(255, (rgb >> 16 & 255) + lift) << 16
                | Math.min(255, (rgb >> 8 & 255) + lift) << 8 | Math.min(255, (rgb & 255) + lift);
    }

    private static void lattice() {
        double low = -LIFT;
        double high = 1.0 + LIFT;
        GlStateManager.glBegin(GL11.GL_QUADS);
        side(low, low, high, low);
        side(high, low, high, high);
        side(high, high, low, high);
        side(low, high, low, low);
        vertex(0.5, 0.0, 0.0, TOP + LIFT, 0.0);
        vertex(0.5, 1.0, 0.0, TOP + LIFT, 1.0);
        vertex(1.0, 1.0, 1.0, TOP + LIFT, 1.0);
        vertex(1.0, 0.0, 1.0, TOP + LIFT, 0.0);
        GlStateManager.glEnd();
    }

    private static void side(double x0, double z0, double x1, double z1) {
        vertex(0.5, 1.0, x0, 0.0, z0);
        vertex(0.0, 1.0, x1, 0.0, z1);
        vertex(0.0, 0.25, x1, TOP, z1);
        vertex(0.5, 0.25, x0, TOP, z0);
    }

    private static void vertex(double u, double v, double x, double y, double z) {
        GL11.glTexCoord2d(u, v);
        GL11.glVertex3d(x, y, z);
    }

    private void wisps(float time, int rgb) {
        for (int i = 0; i < WISPS; i++) {
            float age = (time / 34.0F + (float) i / WISPS) % 1.0F;
            double turn = i * 2.4 + age * 3.6 + (int) (time / 34.0F + (float) i / WISPS) * 1.7;
            double radius = 0.95 * (1.0 - age * age);
            double height = TOP + 0.15 + (0.55 - 0.16 * (i % 4)) * (1.0 - age);
            RiftLight.halo(0.5 + radius * Math.cos(turn), height, 0.5 + radius * Math.sin(turn),
                    0.10F + 0.10F * age, rgb, Math.min(1.0F, 4.0F * age) * 0.9F);
        }
        RiftLight.halo(0.5, TOP + 0.14, 0.5, 0.5F + 0.08F * MathHelper.sin(time * 0.3F), rgb, 0.8F);
        RiftLight.halo(0.5, TOP + 0.14, 0.5, 0.18F, 0xFFFFFF, 0.8F);
    }
}
