package unboundtech.common.entities;

import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import unboundtech.compat.ic2.IC2Machines;

/** Ударили по машине: Мастеровые в комнате это слышат. */
public final class ArtisanAlarm {

    @SubscribeEvent
    public void onHit(PlayerInteractEvent.LeftClickBlock event) {
        if (!event.getWorld().isRemote && IC2Machines.stands(event.getWorld(), event.getPos())) {
            EntityMechanistArtisan.alarm(event.getWorld(), event.getPos(), event.getEntityPlayer());
        }
    }
}
