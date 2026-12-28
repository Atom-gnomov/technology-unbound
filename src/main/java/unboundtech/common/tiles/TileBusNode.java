package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.IAspectContainer;
import thaumcraft.api.aspects.IEssentiaTransport;
import thaumcraft.common.tiles.TileArcaneBoreBase;
import thaumcraft.common.tiles.TileArcaneFurnaceNozzle;
import thaumcraft.common.tiles.TileArcaneLampFertility;
import thaumcraft.common.tiles.TileArcaneLampGrowth;
import thaumcraft.common.tiles.TileCentrifuge;
import thaumcraft.common.tiles.TileEssentiaCrystalizer;
import thaumcraft.common.tiles.TileJarFillable;
import thaumcraft.common.tiles.TileTube;
import thaumcraft.common.tiles.TileTubeBuffer;
import thaumcraft.common.tiles.tinkerer.TileRepairer;
import unboundtech.common.blocks.BlockEssentiaConduit;
import unboundtech.common.gui.AspectIds;

/**
 * Шинный Узел (`05_objects/bus_node.md`): передаёт эссенцию нескольких труб
 * по одному кабелю за плату током.
 *
 * Устройство (§4):
 *  - до 5 сторон под трубы, один канал на трубу;
 *  - направление читается по ТЯГЕ соседей, как у труб ТК (правильный
 *    прецедент §4.1). Своей тяги у узла нет: он передаёт дальше чужую, на
 *    единицу слабее, и только на то, что за трубой действительно есть;
 *  - единица уходит прямо к тому, кто тянет сильнее всех: запас в канале
 *    запирал бы трубу, как только спрос сменился;
 *  - накопитель на линии тянет как у себя в порту и отдаёт тем, кто просит
 *    сильнее него;
 *  - линия — кабели ({@link BlockEssentiaConduit}); пропускная способность
 *    линии = минимальный тир кабеля на пути; каналов меньше, чем труб —
 *    лишние стороны не обслуживаются (🔴 в статусе);
 *  - перекачка — 20 EU за доставленную единицу, платит отправитель;
 *  - порядок обслуживания строго алфавитный по тегу аспекта (§4.2).
 */
public class TileBusNode extends TileMachine
        implements ITickable, IEssentiaTransport {

    /** §5: буфер 4 000 EU, вход LV. */
    public static final double CAPACITY = 4_000.0;
    public static final int TIER = 1;
    /** §5: 20 EU за перекачанную единицу. */
    public static final int EU_PER_UNIT = 20;
    /** Сколько держит буфер эссенции ТК. */
    private static final int TUBE_BUFFER = 8;
    /** Сколько эссенции сторона примет от того, кто кладёт её сам. */
    private static final int CHANNEL_BUFFER = 8;
    /** §4: обслуживание раз в 10 тиков. */
    public static final int SERVICE_TICKS = 10;
    /** §5: до 5 сторон под трубы. */
    public static final int MAX_PIPE_SIDES = 5;

    private static final int NETWORK_REFRESH_TICKS = 100;
    /** Раз во столько тиков узел заново смотрит, что лежит за трубами. */
    private static final int LOOK_TICKS = 40;
    private static final int NETWORK_LIMIT = 512;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    /**
     * Запас по сторонам света. Обычно пуст: здесь ждут единица для ламп и
     * сопел, которые забирают её сами, единица, от которой получатель
     * отказался в последний миг, и остаток из старых миров.
     */
    private final Aspect[] bufAspect = new Aspect[6];
    private final int[] bufAmount = new int[6];

    /** Чего и как сильно узел просит через каждую сторону. */
    private final Aspect[] pullAspect = new Aspect[6];
    private final int[] pullAmount = new int[6];
    /** Что лежит за трубой каждой стороны и какая тяга нужна, чтобы это взять. */
    private final List<Map<Aspect, Integer>> beyond = new ArrayList<>();
    /** То же, но только о застрявшем в самих трубах. */
    private final List<Map<Aspect, Integer>> lying = new ArrayList<>();

    /** Для экрана: что прошло через сторону последним, куда и когда. */
    private final Aspect[] movedAspect = new Aspect[6];
    private final int[] movedFlow = new int[6];
    private final long[] movedAt = new long[6];

    /** Растёт при любой правке линий: узлы сразу перечитывают свою. */
    private static int lineEdits;

    private int seenEdits;
    private EnumFacing[] served = new EnumFacing[0];
    private int counter;
    private int pipeCount;
    private int lineChannels;
    private List<BlockPos> endpoints = new ArrayList<>();
    private int networkAge = NETWORK_REFRESH_TICKS;

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote) {
            return;
        }
        this.counter++;
        this.networkAge++;
        if (this.counter % SERVICE_TICKS != 0) {
            return;
        }
        if (this.networkAge >= NETWORK_REFRESH_TICKS || this.seenEdits != lineEdits) {
            this.refreshNetwork();
        }
        this.served = this.servedSides();
        if (this.beyond.isEmpty() || this.counter % LOOK_TICKS == 0) {
            this.lookBeyond();
        }
        List<Outlet> asking = this.sink.canUseEnergy(EU_PER_UNIT)
                ? this.outlets() : java.util.Collections.<Outlet>emptyList();
        this.passSuction(asking);
        for (EnumFacing side : EnumFacing.VALUES) {
            this.emptyStock(side, asking);
        }
        for (EnumFacing side : this.served) {
            this.carryFrom(side, asking);
        }
        for (Outlet outlet : asking) {
            if (outlet.node == this) {
                this.drawFromVaults(outlet);
            }
        }
    }

    // ================= тяга =================

    /** Тот, кто просит эссенцию: труба или машина у одного из узлов либо накопитель. */
    private static final class Outlet {

        final int pull;
        /** Что просит; null — берёт любой аспект. */
        final Aspect type;
        final TileBusNode node;
        final EnumFacing side;
        final TileEssentiaVaultController vault;
        /** Уже получил своё в этот проход, а нужно ли ещё, станет ясно к следующему. */
        private boolean fed;

        Outlet(int pull, Aspect type, TileBusNode node, EnumFacing side, TileEssentiaVaultController vault) {
            this.pull = pull;
            this.type = type;
            this.node = node;
            this.side = side;
            this.vault = vault;
        }

        boolean wants(Aspect aspect) {
            return this.vault != null ? this.vault.busHasRoom(aspect)
                    : (this.type == null || this.type == aspect) && this.node.accepts(this.side, aspect);
        }

        /** В накопителе осталось место только для того, что уже едет по трубам. */
        boolean nearlyFull(Aspect aspect) {
            return this.vault != null && this.vault.isNearlyFull(aspect);
        }

        /** Примет ли прямо сейчас: занятая труба просит, но места в ней нет. */
        boolean ready() {
            if (this.vault != null) {
                return true;
            }
            IEssentiaTransport to = this.node.neighbour(this.side);
            // Занятые машины продолжают просить, но взять ничего не могут.
            if (this.fed || to instanceof TileCentrifuge && ((TileCentrifuge) to).aspectIn != null
                    || to instanceof TileEssentiaCrystalizer && ((TileEssentiaCrystalizer) to).aspect != null) {
                return false;
            }
            if (to instanceof TileTubeBuffer) {
                return ((TileTubeBuffer) to).aspects.visSize() < TUBE_BUFFER;
            }
            return helpsItself(to) ? this.node.bufAmount[this.side.getIndex()] <= 0
                    : !(to instanceof TileTube) || to.getEssentiaAmount(this.side.getOpposite()) <= 0;
        }

        boolean give(Aspect aspect) {
            if (this.vault != null) {
                return this.vault.busInsert(aspect);
            }
            if (!this.node.giveOut(this.side, aspect)) {
                return false;
            }
            this.fed = !(this.node.neighbour(this.side) instanceof TileJarFillable);
            return true;
        }
    }

    /** Лампы, сопло печи, бур и ремонтный стол забирают эссенцию сами, а положить в них нельзя. */
    private static boolean helpsItself(IEssentiaTransport to) {
        return to instanceof TileArcaneLampGrowth || to instanceof TileArcaneLampFertility
                || to instanceof TileArcaneFurnaceNozzle || to instanceof TileArcaneBoreBase
                || to instanceof TileRepairer;
    }

    /** Кто просит любой аспект, но берёт не всякий: ради него тянуть чужое нельзя. */
    private boolean accepts(EnumFacing side, Aspect aspect) {
        IEssentiaTransport to = this.neighbour(side);
        if (to instanceof TileCentrifuge) {
            return !aspect.isPrimal();
        }
        return !(to instanceof TileResonantSplitter || to instanceof TileVaultGolemPort)
                || ((IAspectContainer) to).doesContainerAccept(aspect);
    }

    private boolean giveOut(EnumFacing side, Aspect aspect) {
        IEssentiaTransport to = this.neighbour(side);
        if (helpsItself(to)) {
            if (this.bufAmount[side.getIndex()] > 0) {
                return false;
            }
            this.bufAspect[side.getIndex()] = aspect;
            this.bufAmount[side.getIndex()] = 1;
            this.markDirty();
        } else if (to == null || to.addEssentia(aspect, 1, side.getOpposite()) <= 0) {
            return false;
        }
        this.moved(side, aspect, FLOW_OUT);
        return true;
    }

    private void moved(EnumFacing side, Aspect aspect, int flow) {
        this.movedAspect[side.getIndex()] = aspect;
        this.movedFlow[side.getIndex()] = flow;
        this.movedAt[side.getIndex()] = this.world.getTotalWorldTime();
    }

    private IEssentiaTransport neighbour(EnumFacing side) {
        return EssentiaFlow.neighbour(this.world, this.pos, side);
    }

    private void lookBeyond() {
        this.beyond.clear();
        this.lying.clear();
        List<EnumFacing> pipes = java.util.Arrays.asList(this.served);
        for (EnumFacing side : EnumFacing.VALUES) {
            Map<Aspect, Integer> stuck = new java.util.HashMap<>();
            this.lying.add(stuck);
            this.beyond.add(pipes.contains(side) ? EssentiaFlow.reach(this.world, this.pos, side, stuck)
                    : java.util.Collections.<Aspect, Integer>emptyMap());
        }
    }

    /** Просит через каждую трубу то из лежащего за ней, что нужнее всего остальным. */
    private void passSuction(List<Outlet> asking) {
        for (EnumFacing side : EnumFacing.VALUES) {
            Aspect best = null;
            int pull = 1;
            for (Map.Entry<Aspect, Integer> entry : this.beyond.get(side.getIndex()).entrySet()) {
                Aspect aspect = entry.getKey();
                List<Outlet> takers = this.strongest(asking, aspect, side);
                int wanted = takers.isEmpty() ? 0 : takers.get(0).pull;
                if (wanted > 0 && takers.get(0).nearlyFull(aspect)) {
                    // Добираем только застрявшее в трубах: дальше ближайшей занятой
                    // трубы такая тяга не дотянется. Источник того же аспекта, который
                    // стоит ближе неё, продолжит отдавать, здесь тягой не помочь.
                    Integer stuck = this.lying.get(side.getIndex()).get(aspect);
                    wanted = stuck == null ? 0 : Math.min(wanted, stuck + 1);
                }
                // На это тяги не хватит, а просьба заперла бы трубу для остального.
                if (wanted - 1 < entry.getValue()) {
                    continue;
                }
                // Поровну — первым идёт аспект, который раньше по алфавиту (§4.2).
                if (wanted > pull || best != null && wanted == pull
                        && aspect.getTag().compareTo(best.getTag()) < 0) {
                    best = aspect;
                    pull = wanted;
                }
            }
            this.pullAspect[side.getIndex()] = best;
            this.pullAmount[side.getIndex()] = pull - 1;
        }
    }

    /** Все, кто на шине просит эссенцию; самые жадные первыми. */
    private List<Outlet> outlets() {
        List<Outlet> all = new ArrayList<>();
        this.addOutlets(all);
        for (BlockPos at : this.endpoints) {
            TileEntity te = this.endpoint(at);
            if (te instanceof TileBusNode) {
                ((TileBusNode) te).addOutlets(all);
            } else if (te instanceof TileEssentiaVaultController) {
                all.add(new Outlet(TileEssentiaVaultController.SUCTION, null, null, null,
                        (TileEssentiaVaultController) te));
            }
        }
        all.sort((a, b) -> Integer.compare(b.pull, a.pull));
        return all;
    }

    private void addOutlets(List<Outlet> all) {
        for (EnumFacing side : this.served) {
            IEssentiaTransport to = this.neighbour(side);
            EnumFacing remote = side.getOpposite();
            int pull = to == null || !to.canInputFrom(remote) && !helpsItself(to) ? 0 : to.getSuctionAmount(remote);
            // Труба с тягой не больше нашей лишь отражает нашу же просьбу.
            if (pull > (to instanceof TileTube ? this.pullAmount[side.getIndex()] : 0)) {
                all.add(new Outlet(pull, to.getSuctionType(remote), this, side, null));
            }
        }
    }

    /**
     * Кто из просящих тянет аспект сильнее всех. Остальные ждут, как и в трубах
     * ТК: иначе взятое с большой силой, например из банки с биркой, доставалось
     * бы слабому накопителю. Обратно в сторону-источник {@code except} не отдаём.
     * Почти полный накопитель получает, только если больше отдать некому.
     */
    private List<Outlet> strongest(List<Outlet> sorted, Aspect aspect, EnumFacing except) {
        List<Outlet> best = this.strongest(sorted, aspect, except, false);
        return best.isEmpty() ? this.strongest(sorted, aspect, except, true) : best;
    }

    private List<Outlet> strongest(List<Outlet> sorted, Aspect aspect, EnumFacing except, boolean nearlyFull) {
        List<Outlet> best = new ArrayList<>();
        for (Outlet outlet : sorted) {
            if (outlet.nearlyFull(aspect) == nearlyFull && (outlet.node != this || outlet.side != except)
                    && (best.isEmpty() || outlet.pull == best.get(0).pull) && outlet.wants(aspect)) {
                best.add(outlet);
            }
        }
        return best;
    }

    /** Конец линии; из выгруженного чанка не отвечает никто. */
    private TileEntity endpoint(BlockPos at) {
        TileEntity te = this.world.isBlockLoaded(at) ? this.world.getTileEntity(at) : null;
        return te == this ? null : te;
    }

    /**
     * Стороны с трубами, по алфавиту имён сторон — детерминизм §4.2;
     * обслуживаются первые {@code lineChannels} (и не больше пяти).
     */
    private EnumFacing[] servedSides() {
        List<EnumFacing> pipes = new ArrayList<>();
        for (EnumFacing side : EnumFacing.VALUES) {
            if (this.isPipe(side)) {
                pipes.add(side);
            }
        }
        pipes.sort(java.util.Comparator.comparing(EnumFacing::getName));
        this.pipeCount = pipes.size();
        int cap = Math.min(MAX_PIPE_SIDES, this.lineChannels);
        if (pipes.size() > cap) {
            pipes = pipes.subList(0, Math.max(0, cap));
        }
        return pipes.toArray(new EnumFacing[0]);
    }

    /** Труба — сосед-транспорт, не принадлежащий самой шине. */
    private boolean isPipe(EnumFacing side) {
        return !BlockEssentiaConduit.joins(this.world, this.pos.offset(side))
                && this.neighbour(side) != null;
    }

    // ================= перекачка =================

    private static boolean deliver(Aspect aspect, List<Outlet> takers) {
        for (Outlet taker : takers) {
            if (taker.ready() && taker.give(aspect)) {
                return true;
            }
        }
        return false;
    }

    /** Раздаёт то, что лежит в самом узле. */
    private void emptyStock(EnumFacing side, List<Outlet> asking) {
        int idx = side.getIndex();
        Aspect aspect = this.bufAspect[idx];
        // §4: нет EU — перекачка встаёт, запас сохраняется
        if (aspect == null || this.bufAmount[idx] <= 0 || !this.sink.canUseEnergy(EU_PER_UNIT)) {
            return;
        }
        IEssentiaTransport to = this.neighbour(side);
        if (helpsItself(to) && to.getSuctionType(side.getOpposite()) == aspect
                || !deliver(aspect, this.strongest(asking, aspect, side))) {
            return;
        }
        this.sink.useEnergy(EU_PER_UNIT);
        if (--this.bufAmount[idx] <= 0) {
            this.bufAspect[idx] = null;
        }
        this.markDirty();
    }

    /** Куда положить единицу, если её никто не примет; -1 — некуда. */
    private int stockFor(Aspect aspect, EnumFacing side) {
        int spare = -1;
        for (EnumFacing at : EnumFacing.VALUES) {
            int idx = at.getIndex();
            boolean free = this.bufAmount[idx] <= 0
                    || this.bufAspect[idx] == aspect && this.bufAmount[idx] < CHANNEL_BUFFER;
            if (free && (at == side || spare < 0) && !helpsItself(this.neighbour(at))) {
                spare = idx;
            }
        }
        return spare;
    }

    /** Единица из трубы или хранилища сразу к самому сильному потребителю. */
    private void carryFrom(EnumFacing side, List<Outlet> asking) {
        IEssentiaTransport from = this.neighbour(side);
        EnumFacing remote = side.getOpposite();
        if (from == null || !this.sink.canUseEnergy(EU_PER_UNIT)
                || !EssentiaFlow.overpowers(this.getSuctionAmount(side), from, remote)) {
            return;
        }
        // Хранилище показывает весь запас, но сила нашей тяги рассчитана на один аспект.
        boolean store = from instanceof IAspectContainer && !(from instanceof TileTube);
        for (Aspect aspect : EssentiaFlow.offered(from, remote)) {
            if (store && aspect != this.pullAspect[side.getIndex()]) {
                continue;
            }
            List<Outlet> takers = this.strongest(asking, aspect, side);
            int spare = this.stockFor(aspect, side);
            // Сначала берём, потом отдаём: сосед может отказать, и отданное взялось бы из ниоткуда.
            if (spare < 0 || takers.stream().noneMatch(Outlet::ready)
                    || from.takeEssentia(aspect, 1, remote) <= 0) {
                continue;
            }
            this.sink.useEnergy(EU_PER_UNIT);
            this.moved(side, aspect, FLOW_IN);
            if (!deliver(aspect, takers)) {
                this.bufAspect[spare] = aspect;
                this.bufAmount[spare]++;
            }
            this.markDirty();
            return;
        }
    }

    /** Просят сильнее, чем тянет накопитель, — он отдаёт, и сам платит за выдачу. */
    private void drawFromVaults(Outlet asking) {
        if (asking.pull <= TileEssentiaVaultController.SUCTION || !asking.ready()
                || !this.sink.canUseEnergy(EU_PER_UNIT)) {
            return;
        }
        for (BlockPos at : this.endpoints) {
            TileEntity te = this.endpoint(at);
            if (!(te instanceof TileEssentiaVaultController)) {
                continue;
            }
            TileEssentiaVaultController vault = (TileEssentiaVaultController) te;
            for (Aspect aspect : vault.sortedAspects()) {
                if (asking.wants(aspect) && vault.canGive(1) && asking.give(aspect)) {
                    vault.takeEssentia(aspect, 1, null);
                    return;
                }
            }
        }
    }

    /**
     * Обход линии: BFS по кабелям от узла; конечные точки — чужие узлы и
     * контроллеры накопителей, пропускная способность — минимальный тир
     * кабеля на линии (§4 кабеля).
     */
    private void refreshNetwork() {
        this.networkAge = 0;
        this.seenEdits = lineEdits;
        this.endpoints = new ArrayList<>();
        this.lineChannels = 0;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        int minChannels = Integer.MAX_VALUE;
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos at = this.pos.offset(side);
            if (this.world.isBlockLoaded(at)
                    && this.world.getBlockState(at).getBlock() instanceof BlockEssentiaConduit) {
                queue.add(at);
            }
        }
        while (!queue.isEmpty() && seen.size() < NETWORK_LIMIT) {
            BlockPos at = queue.poll();
            if (!seen.add(at)) {
                continue;
            }
            net.minecraft.block.Block block = this.world.getBlockState(at).getBlock();
            if (block instanceof BlockEssentiaConduit) {
                minChannels = Math.min(minChannels,
                        ((BlockEssentiaConduit) block).channels);
                for (EnumFacing side : EnumFacing.VALUES) {
                    BlockPos next = at.offset(side);
                    if (!seen.contains(next)
                            && BlockEssentiaConduit.joins(this.world, next)) {
                        queue.add(next);
                    }
                }
            } else if (!at.equals(this.pos)) {
                TileEntity te = this.world.getTileEntity(at);
                if (te instanceof TileBusNode
                        || te instanceof TileEssentiaVaultController) {
                    this.endpoints.add(at);
                }
            }
        }
        this.lineChannels = minChannels == Integer.MAX_VALUE ? 0 : minChannels;
    }

    /** Поставили или сломали кабель, узел либо накопитель. */
    public static void lineChanged() {
        lineEdits++;
    }

    // ================= IEssentiaTransport: сторона труб =================

    @Override
    public boolean isConnectable(EnumFacing face) {
        return face != null;
    }

    @Override
    public boolean canInputFrom(EnumFacing face) {
        return true;
    }

    @Override
    public boolean canOutputTo(EnumFacing face) {
        return true;
    }

    @Override
    public void setSuction(Aspect aspect, int amount) {
    }

    @Override
    public Aspect getSuctionType(EnumFacing face) {
        if (face == null) {
            return null;
        }
        int idx = face.getIndex();
        // Ремонтный стол смотрит не на то, что лежит у соседа, а на то, что сосед просит.
        return this.pullAspect[idx] == null && this.bufAmount[idx] > 0
                ? this.bufAspect[idx] : this.pullAspect[idx];
    }

    @Override
    public int getSuctionAmount(EnumFacing face) {
        return face == null ? 0 : this.pullAmount[face.getIndex()];
    }

    @Override
    public int takeEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (face == null) {
            return 0;
        }
        int idx = face.getIndex();
        if (this.bufAspect[idx] != aspect || this.bufAmount[idx] <= 0) {
            return 0;
        }
        int taken = Math.min(amount, this.bufAmount[idx]);
        this.bufAmount[idx] -= taken;
        if (this.bufAmount[idx] <= 0) {
            this.bufAspect[idx] = null;
        }
        this.markDirty();
        return taken;
    }

    @Override
    public int addEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (face == null || aspect == null || amount <= 0) {
            return 0;
        }
        int idx = face.getIndex();
        if (this.bufAspect[idx] != null && this.bufAspect[idx] != aspect
                && this.bufAmount[idx] > 0) {
            return 0;
        }
        int accepted = Math.min(amount, CHANNEL_BUFFER - this.bufAmount[idx]);
        if (accepted <= 0) {
            return 0;
        }
        this.bufAspect[idx] = aspect;
        this.bufAmount[idx] += accepted;
        this.markDirty();
        return accepted;
    }

    @Override
    public Aspect getEssentiaType(EnumFacing face) {
        return face == null ? null : this.bufAspect[face.getIndex()];
    }

    @Override
    public int getEssentiaAmount(EnumFacing face) {
        return face == null ? 0 : this.bufAmount[face.getIndex()];
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    @Override
    public boolean renderExtendedTube() {
        return false;
    }

    // ================= экран =================

    /** Собственные поля: трубы, каналы, концы линии и тройки «вид, аспект, движение» по сторонам. */
    public static final int OWN_PIPES = 0;
    public static final int OWN_CHANNELS = 1;
    public static final int OWN_ENDS = 2;
    public static final int OWN_SIDES = 3;

    /** Что стоит с этой стороны узла. */
    public static final int SIDE_EMPTY = 0;
    public static final int SIDE_PIPE = 1;
    public static final int SIDE_IDLE_PIPE = 2;
    public static final int SIDE_CABLE = 3;

    /** Что происходит с эссенцией на этой стороне. */
    public static final int FLOW_NONE = 0;
    public static final int FLOW_IN = 1;
    public static final int FLOW_OUT = 2;
    public static final int FLOW_WAIT = 3;
    /** Столько тиков экран ещё показывает прошедшую единицу. */
    private static final int FLOW_SHOWN = 60;

    private static final int NO_CABLE = 1;
    private static final int NO_PIPES = 2;
    private static final int FEW_CHANNELS = 3;
    private static final int NO_ENDS = 4;
    private static final int NO_ENERGY = 5;

    /** Сколько труб узел обслужит на этой линии. */
    private int channels() {
        return Math.min(MAX_PIPE_SIDES, this.lineChannels);
    }

    private int state() {
        if (this.lineChannels <= 0) {
            return NO_CABLE;
        }
        if (this.pipeCount <= 0) {
            return NO_PIPES;
        }
        if (!this.sink.canUseEnergy(EU_PER_UNIT)) {
            return NO_ENERGY;
        }
        if (this.endpoints.isEmpty()) {
            return NO_ENDS;
        }
        return this.pipeCount > this.channels() ? FEW_CHANNELS : WORKING;
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(OWN_SIDES + 18, this.sink.getEnergyStored(), this.state(), 0);
        f[F_OWN + OWN_PIPES] = this.pipeCount;
        f[F_OWN + OWN_CHANNELS] = this.channels();
        f[F_OWN + OWN_ENDS] = this.endpoints.size();
        List<EnumFacing> served = java.util.Arrays.asList(this.served);
        for (EnumFacing side : EnumFacing.VALUES) {
            int at = F_OWN + OWN_SIDES + 3 * side.getIndex();
            f[at] = BlockEssentiaConduit.joins(this.world, this.pos.offset(side)) ? SIDE_CABLE
                    : !this.isPipe(side) ? SIDE_EMPTY
                    : served.contains(side) ? SIDE_PIPE : SIDE_IDLE_PIPE;
            int idx = side.getIndex();
            boolean fresh = this.movedAspect[idx] != null
                    && this.world.getTotalWorldTime() - this.movedAt[idx] <= FLOW_SHOWN;
            Aspect waiting = this.pullAspect[idx] != null ? this.pullAspect[idx] : this.bufAspect[idx];
            f[at + 1] = AspectIds.of(fresh ? this.movedAspect[idx] : waiting);
            f[at + 2] = fresh ? this.movedFlow[idx] : waiting != null ? FLOW_WAIT : FLOW_NONE;
        }
        return f;
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        switch (f[F_STATE]) {
            case NO_CABLE: return this.say(TextFormatting.RED, "no_cable");
            case NO_PIPES: return this.say(TextFormatting.AQUA, "no_pipes");
            case FEW_CHANNELS: return this.say(TextFormatting.RED, "few_channels",
                    f[F_OWN + OWN_PIPES], f[F_OWN + OWN_CHANNELS]);
            case NO_ENDS: return this.say(TextFormatting.RED, "no_ends");
            case NO_ENERGY: return this.say(TextFormatting.YELLOW, "no_energy", EU_PER_UNIT);
            default: return this.say(TextFormatting.GREEN, "working",
                    f[F_OWN + OWN_PIPES], f[F_OWN + OWN_ENDS]);
        }
    }

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.sink.writeToNBT(tag);
        this.writeState(tag);
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.sink.readFromNBT(tag);
        this.readState(tag);
    }

    // ================= NBT =================

    private void writeState(NBTTagCompound tag) {
        for (int i = 0; i < 6; i++) {
            tag.setString("UTBufA" + i,
                    this.bufAspect[i] == null ? "" : this.bufAspect[i].getTag());
            tag.setInteger("UTBufN" + i, this.bufAmount[i]);
        }
    }

    private void readState(NBTTagCompound tag) {
        for (int i = 0; i < 6; i++) {
            String key = tag.getString("UTBufA" + i);
            this.bufAspect[i] = key.isEmpty() ? null : Aspect.getAspect(key);
            this.bufAmount[i] = this.bufAspect[i] == null ? 0
                    : tag.getInteger("UTBufN" + i);
        }
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        this.readState(tag);
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        this.writeState(tag);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        this.sink.onLoad();
    }

    @Override
    public void invalidate() {
        this.sink.invalidate();
        super.invalidate();
    }

    @Override
    public void onChunkUnload() {
        this.sink.onChunkUnload();
        super.onChunkUnload();
    }
}
