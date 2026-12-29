package unboundtech.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Лучи Дезинтегратора: белая черта на три тика, на месте цели пыль стягивается в точку. */
@SideOnly(Side.CLIENT)
public final class BeamView {

    private static final float BEAM_TICKS = 3.0F;
    private static final float DUST_TICKS = 16.0F;
    private static final int GRAINS = 44;
    private static final List<Beam> BEAMS = new ArrayList<>();

    private BeamView() {
    }

    private static final class Beam {
        World world;
        long born;
        Vec3d from;
        Vec3d to;
        boolean gone;
    }

    public static void add(Vec3d from, Vec3d to, boolean gone) {
        Beam beam = new Beam();
        beam.world = net.minecraft.client.Minecraft.getMinecraft().world;
        if (beam.world == null) {
            return;
        }
        beam.born = beam.world.getTotalWorldTime();
        beam.from = from;
        beam.to = to;
        beam.gone = gone;
        BEAMS.add(beam);
    }

    static void draw(Entity eye, float partial) {
        if (BEAMS.isEmpty()) {
            return;
        }
        long now = eye.world.getTotalWorldTime();
        BEAMS.removeIf(beam -> beam.world != eye.world || now < beam.born - 40
                || now - beam.born > (beam.gone ? DUST_TICKS : BEAM_TICKS));
        if (BEAMS.isEmpty()) {
            return;
        }
        Vec3d origin = new Vec3d(
                eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * partial,
                eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * partial,
                eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * partial);
        GlStateManager.pushMatrix();
        RiftLight.begin();
        RiftLight.shine();
        for (Beam beam : BEAMS) {
            float age = Math.max(0.0F, now - beam.born + partial);
            Vec3d from = beam.from.subtract(origin);
            Vec3d to = beam.to.subtract(origin);
            if (age < BEAM_TICKS) {
                float fade = 1.0F - age / BEAM_TICKS * 0.7F;
                Vec3d camera = RiftLight.eye(0.0, 0.0, 0.0);
                RiftLight.beam(from, to, camera, 0.5, 0xBFE8FF, 0.55F * fade);
                RiftLight.beam(from, to, camera, 0.2, 0xFFFFFF, fade);
                RiftLight.beam(from, to, camera, 0.08, 0xFFFFFF, fade);
                RiftLight.halo(from.x, from.y, from.z, 0.7F, 0xE8F6FF, 0.8F * fade);
                RiftLight.halo(to.x, to.y, to.z, 1.4F, 0xFFFFFF, 0.9F * fade);
            }
            if (beam.gone && age < DUST_TICKS) {
                dust(to, age / DUST_TICKS, beam.born);
            }
        }
        RiftLight.end();
        GlStateManager.popMatrix();
    }

    /** Крупинки сначала чуть расходятся, потом втягиваются внутрь. */
    private static void dust(Vec3d at, float t, long seed) {
        java.util.Random random = new java.util.Random(seed);
        float spread = t < 0.25F ? 0.7F + 0.3F * RiftLight.ease(t, 0.0F, 0.25F)
                : 1.0F - RiftLight.ease(t, 0.25F, 1.0F);
        for (int i = 0; i < GRAINS; i++) {
            double x = random.nextGaussian() * 0.32;
            double y = random.nextGaussian() * 0.5;
            double z = random.nextGaussian() * 0.32;
            float size = 0.10F + 0.12F * random.nextFloat();
            double turn = t * 2.4;
            RiftLight.halo(at.x + (x * Math.cos(turn) - z * Math.sin(turn)) * spread, at.y + y * spread,
                    at.z + (x * Math.sin(turn) + z * Math.cos(turn)) * spread,
                    size, 0xFFFFFF, 0.95F * Math.min(1.0F, 4.0F * (1.0F - t)));
        }
        RiftLight.halo(at.x, at.y, at.z, 1.5F * spread + 0.1F, 0xD8F0FF, 0.35F * (1.0F - t));
    }
}
