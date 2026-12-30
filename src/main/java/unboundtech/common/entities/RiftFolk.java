package unboundtech.common.entities;

import net.minecraft.entity.Entity;

/** Обитатели Разлома: друг друга не бьют, и его ловушки их не трогают. */
public final class RiftFolk {

    private RiftFolk() {
    }

    public static boolean is(Entity entity) {
        return dweller(entity) || entity instanceof EntityFluxColossus
                || entity instanceof EntityPylonCore || entity instanceof EntityTechnoSpirit;
    }

    /** Те, кого Разлом расставляет при постройке. */
    public static boolean dweller(Entity entity) {
        return entity instanceof EntityMechanistServitor || entity instanceof EntityMechanistOverseer
                || entity instanceof EntityMechanistArtisan || entity instanceof EntityThaumonaut
                || entity instanceof EntityRiftTurret
                || entity instanceof EntityTechnoSpirit && ((EntityTechnoSpirit) entity).isNoDespawnRequired();
    }
}
