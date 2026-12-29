package unboundtech.common.world;

import java.util.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import unboundtech.common.rift.Rift;
import unboundtech.common.rift.RiftBuilder;
import unboundtech.common.rift.RiftMap;
import unboundtech.config.UTConfig;

/** Разлом Механистов в горах; место выбирает {@link RiftMap}, строит {@link RiftBuilder}. */
public class WorldGenRift implements IWorldGenerator {

    /** Сколько миллисекунд каждого тика можно тратить на осмотр для КПК. */
    private static final long LOOK_NANOS = 6_000_000L;

    @Override
    public void generate(Random rand, int chunkX, int chunkZ, World world,
                         IChunkGenerator generator, IChunkProvider provider) {
        if (!UTConfig.riftEnabled || world.provider.getDimension() != 0) {
            return;
        }
        RiftMap map = RiftMap.of(world);
        map.approach(world, generator, chunkX, chunkZ);
        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        for (Rift rift : map.all()) {
            RiftBuilder.build(world, rift, x, z, x + 15, z + 15);
        }
    }

    /** Осматривает участки, которые попросил показать чей-то КПК. */
    @SubscribeEvent
    public void tick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.world instanceof WorldServer
                && event.world.provider.getDimension() == 0 && UTConfig.riftEnabled) {
            RiftMap.of(event.world).work(event.world,
                    ((WorldServer) event.world).getChunkProvider().chunkGenerator, LOOK_NANOS);
        }
    }

    /**
     * Озёра и подземелья ваниль ставит на два чанка сразу, поэтому сосед, созданный
     * позже, залил бы готовый зал лавой.
     */
    @SubscribeEvent
    public void populate(PopulateChunkEvent.Populate event) {
        if ((event.getType() == PopulateChunkEvent.Populate.EventType.LAKE
                || event.getType() == PopulateChunkEvent.Populate.EventType.LAVA
                || event.getType() == PopulateChunkEvent.Populate.EventType.DUNGEON)
                && nearRift(event.getWorld(), event.getChunkX(), event.getChunkZ())) {
            event.setResult(Event.Result.DENY);
        }
    }

    /**
     * Родник бьёт из камня в пустоту, а недостроенный зал на краю чанка для него пустота.
     * Ископаемое и колодец ложатся на соседние чанки, не глядя, что там уже построено.
     */
    @SubscribeEvent
    public void decorate(DecorateBiomeEvent.Decorate event) {
        if ((event.getType() == DecorateBiomeEvent.Decorate.EventType.LAKE_WATER
                || event.getType() == DecorateBiomeEvent.Decorate.EventType.LAKE_LAVA
                || event.getType() == DecorateBiomeEvent.Decorate.EventType.FOSSIL
                || event.getType() == DecorateBiomeEvent.Decorate.EventType.DESERT_WELL)
                && nearRift(event.getWorld(), event.getChunkPos().x, event.getChunkPos().z)) {
            event.setResult(Event.Result.DENY);
        }
    }

    private static boolean nearRift(World world, int chunkX, int chunkZ) {
        if (!UTConfig.riftEnabled || world.isRemote || world.provider.getDimension() != 0) {
            return false;
        }
        int x = chunkX * 16;
        int z = chunkZ * 16;
        for (Rift rift : RiftMap.of(world).all()) {
            if (rift.touches(x, z, x + 31, z + 31)) {
                return true;
            }
        }
        return false;
    }
}
