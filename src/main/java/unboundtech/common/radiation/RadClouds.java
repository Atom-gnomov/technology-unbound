package unboundtech.common.radiation;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import unboundtech.module.UTModule;

/** Облака радиации. Живут секунды, поэтому перезапуск сервера их просто рассеивает. */
public final class RadClouds {

    private static final Map<World, List<Cloud>> LIVE = new WeakHashMap<>();

    private RadClouds() {
    }

    public static void add(World world, Vec3d at, int radius, int ticks) {
        if (UTModule.RADIATION.isEnabled()) {   // без модуля их некому развеять
            LIVE.computeIfAbsent(world, w -> new ArrayList<>())
                    .add(new Cloud(at, radius, world.getTotalWorldTime() + ticks));
        }
    }

    static void tick(WorldServer world) {
        List<Cloud> clouds = LIVE.get(world);
        if (clouds == null) {
            return;
        }
        long now = world.getTotalWorldTime();
        for (Iterator<Cloud> it = clouds.iterator(); it.hasNext();) {
            Cloud cloud = it.next();
            if (now >= cloud.until) {
                it.remove();
                continue;
            }
            if (now % 4 == 0) {
                // при нуле частиц смещение читается как цвет
                for (int i = 0; i < 5; i++) {
                    double angle = world.rand.nextDouble() * Math.PI * 2.0;
                    double far = Math.sqrt(world.rand.nextDouble()) * cloud.radius;
                    float dark = 0.55F + world.rand.nextFloat() * 0.45F;
                    world.spawnParticle(EnumParticleTypes.REDSTONE, cloud.at.x + Math.cos(angle) * far,
                            cloud.at.y + world.rand.nextDouble() * 1.6, cloud.at.z + Math.sin(angle) * far,
                            0, 0.45 * dark, 0.95 * dark, 0.15 * dark, 1.0);
                }
            }
            if (now % 20 == 0) {
                AxisAlignedBB box = new AxisAlignedBB(cloud.at.x, cloud.at.y, cloud.at.z,
                        cloud.at.x, cloud.at.y, cloud.at.z).grow(cloud.radius, 2.0, cloud.radius);
                for (EntityLivingBase body : world.getEntitiesWithinAABB(EntityLivingBase.class, box)) {
                    if (body.getDistanceSq(cloud.at.x, body.posY, cloud.at.z) <= cloud.radius * cloud.radius) {
                        Radiation.expose(body, 40, RadRules.BITE);
                    }
                }
            }
        }
    }

    private static final class Cloud {
        private final Vec3d at;
        private final int radius;
        private final long until;

        private Cloud(Vec3d at, int radius, long until) {
            this.at = at;
            this.radius = radius;
            this.until = until;
        }
    }
}
