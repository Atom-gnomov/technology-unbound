package unboundtech.common.tiles;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import javax.annotation.Nullable;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import thaumcraft.api.ThaumcraftApiHelper;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.aspects.IAspectContainer;
import thaumcraft.api.aspects.IEssentiaTransport;
import thaumcraft.common.tiles.TileTube;
import thaumcraft.common.tiles.TileTubeFilter;
import thaumcraft.common.tiles.TileTubeOneway;
import thaumcraft.common.tiles.TileTubeRestrict;

/** Общие правила обмена эссенцией с соседями: те же, что у труб и банок ТК. */
final class EssentiaFlow {

    private static final Aspect[] NOTHING = new Aspect[0];
    /** Сильнее этого в ТК не тянет никто, поэтому дальше искать незачем. */
    private static final int REACH = 128;
    /** Предохранитель для очень больших сетей. */
    private static final int CELLS = 2048;

    private EssentiaFlow() {
    }

    /** Сосед по эссенции с этой стороны. Выгруженный чанк ради него не поднимаем. */
    @Nullable
    static IEssentiaTransport neighbour(World world, BlockPos pos, EnumFacing side) {
        if (!world.isBlockLoaded(pos.offset(side))) {
            return null;
        }
        TileEntity tile = ThaumcraftApiHelper.getConnectableTile(world,
                pos.getX(), pos.getY(), pos.getZ(), side);
        return tile instanceof IEssentiaTransport ? (IEssentiaTransport) tile : null;
    }

    /**
     * Что показать соседу из запаса с несколькими аспектами: то, что он просит,
     * а если ему всё равно, то первое по порядку. Показывай мы всегда первое,
     * труба с тягой на Ignis так и стояла бы перед чужим Aer.
     */
    @Nullable
    static Aspect offer(World world, BlockPos pos, @Nullable EnumFacing side,
                        AspectList held, Aspect[] order) {
        if (side != null && world != null) {
            IEssentiaTransport asking = neighbour(world, pos, side);
            Aspect wanted = asking == null ? null : asking.getSuctionType(side.getOpposite());
            if (wanted != null && held.getAmount(wanted) > 0) {
                return wanted;
            }
        }
        return order.length == 0 ? null : order[0];
    }

    /** Что есть у соседа: хранилище показывает все аспекты, труба только текущий. */
    static Aspect[] offered(IEssentiaTransport from, EnumFacing remote) {
        if (!from.canOutputTo(remote) || from.getEssentiaAmount(remote) <= 0) {
            return NOTHING;
        }
        // Труба-фильтр тоже контейнер, но показывает в нём свой ярлык, а не запас.
        AspectList list = from instanceof IAspectContainer && !(from instanceof TileTube)
                ? ((IAspectContainer) from).getAspects() : null;
        if (list != null) {
            return list.visSize() <= 0 ? NOTHING : list.getAspectsSorted();
        }
        Aspect only = from.getEssentiaType(remote);
        return only == null ? NOTHING : new Aspect[]{only};
    }

    /** Шаг обхода труб: откуда, куда и что тяга потеряла по дороге. */
    private static final class Step implements Comparable<Step> {

        final BlockPos from;
        final EnumFacing side;
        final Aspect label;
        final int times;
        final int plus;

        Step(BlockPos from, EnumFacing side, Aspect label, int times, int plus) {
            this.from = from;
            this.side = side;
            this.label = label;
            this.times = times;
            this.plus = plus;
        }

        @Override
        public int compareTo(Step other) {
            return this.plus != other.plus ? Integer.compare(this.plus, other.plus)
                    : Integer.compare(this.times, other.times);
        }
    }

    /**
     * До каких аспектов можно дотянуться через эту сторону и какая тяга для
     * этого нужна здесь: каждая труба ослабляет её на единицу, сужающая вдвое,
     * а банка с биркой меньше чем за 64 не отдаст. Просить то, на что тяги не
     * хватит, нельзя: труба замерла бы, не пропуская и остальное.
     *
     * @param lying сюда попадает то, что застряло в самих трубах
     */
    static Map<Aspect, Integer> reach(World world, BlockPos pos, EnumFacing side, Map<Aspect, Integer> lying) {
        Map<Aspect, Integer> found = new HashMap<>();
        // Для каждой клетки и ярлыка: наименьшее ослабление среди уже пройденных путей.
        Map<BlockPos, Map<Aspect, Integer>> seen = new HashMap<>();
        PriorityQueue<Step> queue = new PriorityQueue<>();
        queue.add(new Step(pos, side, null, 1, 0));
        while (!queue.isEmpty() && seen.size() < CELLS) {
            Step step = queue.poll();
            BlockPos at = step.from.offset(step.side);
            EnumFacing remote = step.side.getOpposite();
            Map<Aspect, Integer> known = seen.getOrDefault(at, Collections.emptyMap());
            if (at.equals(pos) || known.getOrDefault(step.label, REACH) <= step.times
                    || known.getOrDefault(null, REACH) <= step.times) {
                continue;
            }
            IEssentiaTransport next = neighbour(world, step.from, step.side);
            if (next == null) {
                continue;
            }
            seen.computeIfAbsent(at, key -> new HashMap<>()).put(step.label, step.times);
            // Закрытый клапан и односторонняя труба, которая смотрит не к нам.
            if (!next.canOutputTo(remote)
                    || next instanceof TileTubeOneway && ((TileTube) next).facing != step.side) {
                continue;
            }
            boolean tube = next instanceof TileTube;
            int here = tube ? 1 : Math.max(next.getSuctionAmount(remote) + 1, next.getMinimumSuction());
            for (Aspect aspect : offered(next, remote)) {
                if (step.label == null || step.label == aspect) {
                    found.merge(aspect, here * step.times + step.plus, Math::min);
                    if (tube) {
                        lying.merge(aspect, step.times + step.plus, Math::min);
                    }
                }
            }
            // Буфер ТК тянет сам по себе, нашу тягу дальше не передаёт.
            if (!tube) {
                continue;
            }
            Aspect label = next instanceof TileTubeFilter ? ((TileTubeFilter) next).aspectFilter : null;
            // Занятая труба передаёт дальше только просьбу о том, что в ней лежит.
            if (label == null && next.getEssentiaAmount(remote) > 0) {
                label = next.getEssentiaType(remote);
            }
            if (label != null && step.label != null && label != step.label) {
                continue;
            }
            boolean narrow = next instanceof TileTubeRestrict;
            int times = narrow ? step.times * 2 : step.times;
            int plus = narrow ? step.plus : step.plus + step.times;
            if (times + plus > REACH) {
                continue;
            }
            for (EnumFacing onward : EnumFacing.VALUES) {
                if (onward != remote && next.isConnectable(onward)) {
                    queue.add(new Step(at, onward, label == null ? step.label : label, times, plus));
                }
            }
        }
        return found;
    }

    /** Хватает ли тяги, чтобы сосед отдал эссенцию (правило труб ТК). */
    static boolean overpowers(int suction, IEssentiaTransport from, EnumFacing remote) {
        return suction > from.getSuctionAmount(remote) && suction >= from.getMinimumSuction();
    }
}
