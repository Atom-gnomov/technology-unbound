package unboundtech.common.radiation;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import unboundtech.UnboundTech;
import unboundtech.common.entities.EntityRadTentacle;

/**
 * Вычёркивает из волны мутантов, которые пропали без смерти: ушли в портал, в свинью
 * ударила молния, сложность стала мирной. То же для щупальца. Выгруженный вместе с чанком остаётся в счёте.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class WaveWatch implements IWorldEventListener {

    private final World world;

    private WaveWatch(World world) {
        this.world = world;
    }

    @SubscribeEvent
    public static void onLoad(WorldEvent.Load event) {
        if (!event.getWorld().isRemote) {
            event.getWorld().addEventListener(new WaveWatch(event.getWorld()));
        }
    }

    @Override
    public void onEntityRemoved(Entity entity) {
        if (entity.isDead && Mutation.is(entity)) {
            RadStorm.of(this.world).fallen(entity.getUniqueID());
        } else if (entity.isDead && entity instanceof EntityRadTentacle) {
            RadStorm.of(this.world).uprooted((WorldServer) this.world, entity.getUniqueID());
        }
    }

    @Override
    public void notifyBlockUpdate(World where, BlockPos pos, IBlockState before, IBlockState after, int flags) {
    }

    @Override
    public void notifyLightSet(BlockPos pos) {
    }

    @Override
    public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
    }

    @Override
    public void playSoundToAllNearExcept(@Nullable EntityPlayer player, SoundEvent sound, SoundCategory category,
                                         double x, double y, double z, float volume, float pitch) {
    }

    @Override
    public void playRecord(SoundEvent sound, BlockPos pos) {
    }

    @Override
    public void spawnParticle(int id, boolean always, double x, double y, double z,
                              double dx, double dy, double dz, int... parameters) {
    }

    @Override
    public void spawnParticle(int id, boolean always, boolean fewer, double x, double y, double z,
                              double dx, double dy, double dz, int... parameters) {
    }

    @Override
    public void onEntityAdded(Entity entity) {
    }

    @Override
    public void broadcastSound(int sound, BlockPos pos, int data) {
    }

    @Override
    public void playEvent(EntityPlayer player, int type, BlockPos pos, int data) {
    }

    @Override
    public void sendBlockBreakProgress(int breaker, BlockPos pos, int progress) {
    }
}
