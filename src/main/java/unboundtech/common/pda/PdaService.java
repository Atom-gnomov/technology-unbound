package unboundtech.common.pda;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import unboundtech.UnboundTech;
import unboundtech.common.items.ItemMechanistPda;
import unboundtech.common.rift.Rift;
import unboundtech.common.rift.RiftMap;
import unboundtech.config.UTConfig;

/**
 * Сторона сервера: шлёт КПК местность и Разломы. Только тем, у кого заряженный
 * прибор в руках, и только то, что помещается на его экран.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class PdaService {

    /** Дальше этого большой экран прибора не показывает. */
    public static final int RANGE = 2700;
    private static final int CACHE = 512;
    /** Сколько времени тика можно тратить на местность, всем игрокам вместе. */
    private static final long NANOS = 5_000_000L;

    private static final class Plate {
        final int zoom;
        final int x;
        final int z;

        Plate(int zoom, int x, int z) {
            this.zoom = zoom;
            this.x = x;
            this.z = z;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Plate && ((Plate) other).zoom == this.zoom
                    && ((Plate) other).x == this.x && ((Plate) other).z == this.z;
        }

        @Override
        public int hashCode() {
            return (this.x * 31 + this.z) * 31 + this.zoom;
        }
    }

    private static final Map<Plate, short[]> DRAWN = new LinkedHashMap<Plate, short[]>(64, 0.75F, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<Plate, short[]> eldest) {
            return this.size() > CACHE;
        }
    };
    private static final Map<UUID, Set<Plate>> ORDERS = new HashMap<>();

    private PdaService() {
    }

    private static boolean works(EntityPlayerMP player) {
        return player.dimension == 0 && !ItemMechanistPda.held(player).isEmpty();
    }

    /** Раз в секунду, пока прибор в руках. */
    public static void report(EntityPlayerMP player) {
        if (!works(player)) {
            return;
        }
        RiftMap map = RiftMap.of(player.getServerWorld());
        BlockPos from = new BlockPos(player);
        PdaNet.Signals news = new PdaNet.Signals();
        // Без генерации искать нечего, но Разломы, поставленные командой, на карте есть.
        news.waiting = UTConfig.riftEnabled ? map.look(from, RANGE) : 0;
        for (Rift rift : map.all()) {
            BlockPos at = rift.entrance();
            if (Math.max(Math.abs(at.getX() - from.getX()), Math.abs(at.getZ() - from.getZ())) < RANGE * 2
                    || rift.origin.equals(goal(player))) {
                news.all.add(new PdaNet.Signal(rift.origin, at, rift.kind, rift.small, rift.visited,
                        rift.cleared));
            }
        }
        PdaNet.NET.sendTo(news, player);
    }

    private static BlockPos goal(EntityPlayerMP player) {
        ItemMechanistPda.Goal goal = ItemMechanistPda.goal(ItemMechanistPda.held(player));
        return goal == null ? null : goal.origin;
    }

    static void ask(EntityPlayerMP player, PdaNet.Ask message) {
        if (!works(player)) {
            return;
        }
        Set<Plate> orders = ORDERS.computeIfAbsent(player.getUniqueID(), id -> new LinkedHashSet<>());
        int size = PdaNet.TILE * ItemMechanistPda.SCALE[message.zoom];
        for (int i = 0; i + 1 < message.at.length && orders.size() < PdaNet.ASK_LIMIT; i += 2) {
            double dx = (message.at[i] + 0.5) * size - player.posX;
            double dz = (message.at[i + 1] + 0.5) * size - player.posZ;
            if (Math.max(Math.abs(dx), Math.abs(dz)) < 4.5 * size) {
                orders.add(new Plate(message.zoom, message.at[i], message.at[i + 1]));
            }
        }
    }

    static void set(EntityPlayerMP player, PdaNet.Set message) {
        ItemStack stack = player.getHeldItem(message.hand);
        if (!ItemMechanistPda.on(stack)) {
            return;
        }
        ItemMechanistPda.setZoom(stack, message.zoom);
        Rift rift = message.led ? RiftMap.of(player.getServerWorld()).at(message.origin) : null;
        if (rift != null || !message.led) {
            ItemMechanistPda.setGoal(stack, rift == null ? null : new ItemMechanistPda.Goal(
                    rift.origin, rift.entrance(), rift.kind, rift.small));
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ORDERS.isEmpty()
                || !(event.world instanceof WorldServer) || event.world.provider.getDimension() != 0) {
            return;
        }
        long deadline = System.nanoTime() + NANOS;
        WorldServer world = (WorldServer) event.world;
        boolean more = true;
        while (more && System.nanoTime() < deadline) {   // по одной плитке каждому по кругу
            more = false;
            for (Iterator<Map.Entry<UUID, Set<Plate>>> it = ORDERS.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Set<Plate>> order = it.next();
                EntityPlayerMP player = world.getMinecraftServer().getPlayerList()
                        .getPlayerByUUID(order.getKey());
                Iterator<Plate> next = order.getValue().iterator();
                if (player == null || !works(player) || !next.hasNext()) {
                    it.remove();
                    continue;
                }
                Plate plate = next.next();
                next.remove();
                PdaNet.NET.sendTo(new PdaNet.Tile(plate.zoom, plate.x, plate.z,
                        DRAWN.computeIfAbsent(plate, key -> draw(world, key))), player);
                more = true;
                if (System.nanoTime() >= deadline) {
                    break;
                }
            }
        }
    }

    /** Биомы берутся у генератора мира, чанки ради карты не создаются. */
    private static short[] draw(World world, Plate plate) {
        int step = ItemMechanistPda.SCALE[plate.zoom] / 4;   // генератор считает по четыре блока
        int side = (PdaNet.ROW - 1) * step + 1;
        Biome[] biomes = world.getBiomeProvider().getBiomesForGeneration(null,
                (plate.x * PdaNet.TILE - 1) * step, (plate.z * PdaNet.TILE - 1) * step, side, side);
        short[] out = new short[PdaNet.ROW * PdaNet.ROW];
        for (int z = 0; z < PdaNet.ROW; z++) {
            for (int x = 0; x < PdaNet.ROW; x++) {
                out[z * PdaNet.ROW + x] = (short) Biome.getIdForBiome(biomes[z * step * side + x * step]);
            }
        }
        return out;
    }

    /** Другой мир — другая карта: в одиночной игре сервер при выходе не выгружает мод. */
    @SubscribeEvent
    public static void close(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote && event.getWorld().provider.getDimension() == 0) {
            DRAWN.clear();
            ORDERS.clear();
        }
    }
}
