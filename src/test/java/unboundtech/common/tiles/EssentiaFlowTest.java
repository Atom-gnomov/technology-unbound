package unboundtech.common.tiles;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.init.Bootstrap;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.tiles.TileJarFillable;
import thaumcraft.common.tiles.TileTube;
import thaumcraft.common.tiles.TileTubeOneway;
import thaumcraft.common.tiles.TileTubeRestrict;

/** Какая тяга нужна узлу, чтобы дотянуться до банки за трубами. */
public class EssentiaFlowTest {

    private static final BlockPos NODE = BlockPos.ORIGIN;
    private static final Map<BlockPos, TileEntity> TILES = new HashMap<>();
    private static World world;

    /** Мир из одних блоков-сущностей; конструктор обходим, ему нужно сохранение. */
    private abstract static class TileWorld extends World {

        private TileWorld() {
            super(null, null, null, null, false);
        }
    }

    private static final class FakeWorld extends TileWorld {

        @Override
        public TileEntity getTileEntity(BlockPos pos) {
            return TILES.get(pos);
        }

        @Override
        public boolean isBlockLoaded(BlockPos pos) {
            return true;
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return null;
        }

        @Override
        protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            return true;
        }
    }

    @BeforeClass
    public static void bootstrap() throws Exception {
        Bootstrap.register();
        Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        world = (World) ((sun.misc.Unsafe) field.get(null)).allocateInstance(FakeWorld.class);
    }

    @Before
    public void clear() {
        TILES.clear();
    }

    private static <T extends TileEntity> T put(int x, int y, T tile) {
        tile.setPos(new BlockPos(x, y, 0));
        TILES.put(tile.getPos(), tile);
        return tile;
    }

    /** Банка стоит под трубой: сбоку она не подключается. */
    private static void jar(int x, Aspect aspect, int amount, Aspect label) {
        TileJarFillable jar = put(x, -1, new TileJarFillable());
        jar.aspect = aspect;
        jar.amount = amount;
        jar.aspectFilter = label;
    }

    private static Map<Aspect, Integer> east() {
        return EssentiaFlow.reach(world, NODE, EnumFacing.EAST, new HashMap<>());
    }

    @Test
    public void labelledJarNeedsItsOwnPullPlusTheTube() {
        put(1, 0, new TileTube());
        jar(1, Aspect.AIR, 64, Aspect.AIR);
        assertEquals(Collections.singletonMap(Aspect.AIR, 65), east());
    }

    @Test
    public void everyTubeCostsOneAndTheRestrictedOneHalves() {
        put(1, 0, new TileTubeRestrict());
        put(2, 0, new TileTube());
        jar(2, Aspect.EARTH, 64, Aspect.EARTH);
        // (130 / 2) - 1 = 64
        assertEquals(Collections.singletonMap(Aspect.EARTH, 130), east());
    }

    @Test
    public void emptyJarIsNotWorthAsking() {
        put(1, 0, new TileTube());
        jar(1, null, 0, Aspect.AIR);
        assertTrue(east().isEmpty());
    }

    @Test
    public void onewayTubeLetsThroughOnlyTowardsTheNode() {
        TileTube tube = put(1, 0, new TileTubeOneway());
        jar(1, Aspect.FIRE, 10, null);
        tube.facing = EnumFacing.EAST;
        assertTrue(east().containsKey(Aspect.FIRE));
        tube.facing = EnumFacing.WEST;
        assertTrue(east().isEmpty());
    }

    /** Кольцо труб не должно ни зациклить обход, ни спрятать короткий путь. */
    @Test
    public void shortestWayWinsInALoop() {
        for (int x = 1; x <= 6; x++) {
            put(x, 0, new TileTube());
            put(x, 1, new TileTube());
        }
        jar(6, Aspect.WATER, 64, Aspect.WATER);
        assertEquals(Integer.valueOf(64 + 6), east().get(Aspect.WATER));
    }

    /** Короткая дорога через сужающую трубу требует больше тяги, чем обход. */
    @Test
    public void wayAroundTheRestrictedTubeIsFound() {
        put(1, 0, new TileTube());
        put(2, 0, new TileTubeRestrict());
        put(3, 0, new TileTube());
        for (int x = 1; x <= 3; x++) {
            put(x, 1, new TileTube());
        }
        jar(3, Aspect.WATER, 64, Aspect.WATER);
        assertEquals(Integer.valueOf(64 + 5), east().get(Aspect.WATER));
    }

    /** Через занятую трубу просьба о другом аспекте не пройдёт: просить надо то, что в ней лежит. */
    @Test
    public void occupiedTubeHidesEverythingElse() {
        put(1, 0, new TileTube());
        TileTube busy = put(2, 0, new TileTube());
        busy.addEssentia(Aspect.FIRE, 1, EnumFacing.EAST);
        put(3, 0, new TileTube());
        jar(3, Aspect.AIR, 64, null);
        Map<Aspect, Integer> lying = new HashMap<>();
        assertEquals(Collections.singletonMap(Aspect.FIRE, 2),
                EssentiaFlow.reach(world, NODE, EnumFacing.EAST, lying));
        assertEquals(Collections.singletonMap(Aspect.FIRE, 2), lying);
        busy.takeEssentia(Aspect.FIRE, 1, EnumFacing.WEST);
        assertEquals(Collections.singleton(Aspect.AIR), east().keySet());
    }
}
