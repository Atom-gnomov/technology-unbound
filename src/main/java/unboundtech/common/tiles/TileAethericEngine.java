package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSinkSource;
import ic2.api.energy.tile.IEnergyAcceptor;
import ic2.api.energy.tile.IEnergyEmitter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.chunk.Chunk;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.nodes.INode;
import unboundtech.common.UTBlocks;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.gui.AspectIds;
import unboundtech.common.gui.IMachineButtons;
import unboundtech.energy.EnergyCanon;

/**
 * Эфирный Двигатель: обмен между узлом ауры и сетью EU в обе стороны.
 *
 * «В узел»: раз в 20 тиков доливает единицу недостающего аспекта за
 * {@link EnergyCanon#EU_PER_NODE_ASPECT_BUY} EU, не выше природной ёмкости
 * узла. «Из узла»: раз в 20 тиков берёт единицу Ignis или Potentia и кладёт в
 * запас {@link EnergyCanon#EU_PER_NODE_ASPECT_SELL} EU. Обратный путь вчетверо
 * дешевле прямого («второй закон таумодинамики»), вечного двигателя нет.
 *
 * Пятую часть каждого аспекта машина узлу оставляет, поэтому узел всегда
 * живой. Две машины, берущие вис ближе 16 блоков друг от друга, глушат обе
 * (LORE_RESONANCE_LIMITS), иначе узел обставляли бы кольцом.
 *
 * Раньше направления были двумя блоками; решением владельца от 2026-12-27
 * Таум-Генератор слит сюда. Его тайлы переводит {@code UTMigrations}.
 */
public class TileAethericEngine extends TileMachine implements ITickable, IMachineButtons {

    /** Запас: пять висов вверх или двадцать вниз. */
    public static final double CAPACITY = 40_000.0;
    /** Приём MV, до 128 EU/t. */
    public static final int SINK_TIER = 2;
    /** Выдача LV, до 32 EU/t. */
    private static final int SOURCE_TIER = 1;

    private static final int WORK_INTERVAL = 20;
    private static final int INTERFERENCE_INTERVAL = 100;
    private static final int INTERFERENCE_RADIUS = 16;

    /** Аспект не опускается ниже 20% своей ёмкости в узле. */
    private static final double NODE_FLOOR = 0.2;
    /** Что машина умеет обращать в ток. */
    private static final Aspect[] FUEL_ASPECTS = {Aspect.FIRE, Aspect.ENERGY};

    /**
     * Сколько тиков машина ещё считается работающей после забора вис. Чуть
     * больше срока, за который узел отращивает единицу (600), чтобы на
     * установившемся темпе лицо не мигало и свет не пересчитывался зря.
     */
    private static final int ACTIVE_HOLD_TICKS = 640;

    /** Красная искра отказа, не чаще раза в 100 тиков. */
    private static final int EVENT_FAULT = 2;

    /** Имена, под которыми заряд лежал у прежних двух блоков. */
    private static final String ENERGY_TAG = "IC2BasicSink";
    private static final String OLD_GENERATOR_TAG = "IC2BasicSource";

    /**
     * Для сети EU машина в каждый момент либо приёмник, либо источник. Связи
     * сеть запоминает, поэтому смена направления идёт через перерегистрацию.
     */
    private final BasicSinkSource buffer =
            new BasicSinkSource(this, CAPACITY, SINK_TIER, SOURCE_TIER) {
        @Override
        public boolean acceptsEnergyFrom(IEnergyEmitter emitter, EnumFacing side) {
            return !TileAethericEngine.this.drawing;
        }

        @Override
        public boolean emitsEnergyTo(IEnergyAcceptor receiver, EnumFacing side) {
            return TileAethericEngine.this.drawing;
        }

        @Override
        public double getDemandedEnergy() {
            return TileAethericEngine.this.drawing ? 0.0 : super.getDemandedEnergy();
        }

        @Override
        public double getOfferedEnergy() {
            return TileAethericEngine.this.drawing ? super.getOfferedEnergy() : 0.0;
        }

        @Override
        protected String getNbtTagName() {
            return ENERGY_TAG;
        }
    };
    private final NodeCache nodeCache = new NodeCache();

    /** true — берёт вис из узла и даёт ток, false — тратит ток и доливает узел. */
    private boolean drawing;
    private int counter;
    private int activeHold;
    private boolean active;
    private boolean interfered;

    public boolean isDrawing() {
        return this.drawing;
    }

    @Override
    public void update() {
        this.buffer.update();
        if (this.world == null || this.world.isRemote || this.robbed()) {
            return;
        }
        if (this.counter++ == 0 && this.getBlockType() == UTBlocks.oldGenerator) {
            this.replaceOldGenerator();
            return;
        }
        if (this.drawing && this.counter % INTERFERENCE_INTERVAL == 0) {
            this.checkInterference();
        }
        if (this.counter % WORK_INTERVAL != 0) {
            return;
        }
        boolean working = this.drawing ? this.drawOneVis() : this.restoreOneVis();
        if (!working) {
            // «Взять нечего» и «долить нечего» — штатный режим: мир
            // пересматриваем, только если узел действительно исчез.
            this.nodeCache.markStaleIfNodesGone(this.world);
        }
        if (working) {
            this.activeHold = this.drawing ? ACTIVE_HOLD_TICKS : WORK_INTERVAL;
        } else if (this.activeHold > 0) {
            this.activeHold -= WORK_INTERVAL;
        }
        this.setActive(this.activeHold > 0);
    }

    /** Блок из старого мира уступает место двигателю, заряд переезжает. */
    private void replaceOldGenerator() {
        NBTTagCompound saved = new NBTTagCompound();
        this.writeWrenchNBT(saved);
        this.world.setBlockState(this.pos, UTBlocks.aethericEngine.getDefaultState()
                .withProperty(BlockMachineBase.FACING,
                        this.world.getBlockState(this.pos).getValue(BlockMachineBase.FACING)));
        TileEntity engine = this.world.getTileEntity(this.pos);
        if (engine instanceof TileAethericEngine && engine != this) {
            ((TileAethericEngine) engine).readWrenchNBT(saved);   // и заново входит в сеть EU
        }
    }

    // ================= ток → вис =================

    /** Доливает единицу случайного недостающего аспекта в первый неполный узел. */
    private boolean restoreOneVis() {
        if (!this.buffer.canUseEnergy(EnergyCanon.EU_PER_NODE_ASPECT_BUY)) {
            return false;
        }
        for (BlockPos nodePos : this.nodeCache.nodes(this.world, this.pos, this.counter)) {
            INode node = NodeCache.nodeAt(this.world, nodePos);
            if (node == null) {
                continue;
            }
            List<Aspect> missing = missing(node);
            if (missing.isEmpty()) {
                continue;
            }
            Aspect aspect = missing.get(this.world.rand.nextInt(missing.size()));
            // Излишек > 0 означает, что узел всё-таки полон по этому аспекту:
            // ничего не списываем, вис возвращать некуда — он не создавался.
            if (node.addToContainer(aspect, 1) != 0) {
                continue;
            }
            this.buffer.useEnergy(EnergyCanon.EU_PER_NODE_ASPECT_BUY);
            this.showFlow(nodePos);
            return true;
        }
        return false;
    }

    /** Аспекты, которые узел вообще умеет держать; пустой список ТК отдаёт как {null}. */
    private static Aspect[] base(INode node) {
        AspectList base = node.getAspectsBase();
        return base == null ? new Aspect[0] : base.getAspects();
    }

    private static List<Aspect> missing(INode node) {
        List<Aspect> missing = new ArrayList<>();
        for (Aspect aspect : base(node)) {
            if (aspect != null && NodeCache.amount(node, aspect) < node.getNodeVisBase(aspect)) {
                missing.add(aspect);
            }
        }
        return missing;
    }

    // ================= вис → ток =================

    /** Берёт единицу топлива из первого узла, где её можно взять. */
    private boolean drawOneVis() {
        if (this.interfered || !this.hasRoom()) {
            return false;
        }
        for (BlockPos nodePos : this.nodeCache.nodes(this.world, this.pos, this.counter)) {
            INode node = NodeCache.nodeAt(this.world, nodePos);
            if (node == null) {
                continue;
            }
            for (Aspect aspect : FUEL_ASPECTS) {
                if (NodeCache.amount(node, aspect) - 1 < floor(node, aspect)
                        || !node.takeFromContainer(aspect, 1)) {
                    continue;
                }
                this.buffer.addEnergy(EnergyCanon.EU_PER_NODE_ASPECT_SELL);
                this.showFlow(nodePos);
                return true;
            }
        }
        return false;
    }

    /** Есть ли место под целую единицу вис. */
    private boolean hasRoom() {
        return this.buffer.getEnergyStored() <= CAPACITY - EnergyCanon.EU_PER_NODE_ASPECT_SELL;
    }

    /**
     * Ниже этого уровня узел не трогаем. Минимум 1: у стороннего узла ёмкость
     * аспекта может быть 0, пол выродился бы в ноль, и аспект исчез бы
     * навсегда (узел отращивает только то, что есть в aspectsBase).
     */
    private static int floor(INode node, Aspect aspect) {
        return Math.max(1, (int) Math.ceil(node.getNodeVisBase(aspect) * NODE_FLOOR));
    }

    private void checkInterference() {
        // Полная или заглушенная машина узел не пробует, а исчезнуть он может.
        this.nodeCache.markStaleIfNodesGone(this.world);
        this.interfered = this.hasRivalNearby();
        if (this.interfered) {
            this.world.addBlockEvent(this.pos, this.getBlockType(), EVENT_FAULT, 0);
        }
    }

    /** Идём по тайлам загруженных чанков, а не по 33³ позициям мира. */
    private boolean hasRivalNearby() {
        int radiusSq = INTERFERENCE_RADIUS * INTERFERENCE_RADIUS;
        for (int x = this.pos.getX() - INTERFERENCE_RADIUS >> 4;
                x <= this.pos.getX() + INTERFERENCE_RADIUS >> 4; x++) {
            for (int z = this.pos.getZ() - INTERFERENCE_RADIUS >> 4;
                    z <= this.pos.getZ() + INTERFERENCE_RADIUS >> 4; z++) {
                Chunk chunk = this.world.getChunkProvider().getLoadedChunk(x, z);
                if (chunk == null) {
                    continue;
                }
                for (Map.Entry<BlockPos, TileEntity> entry : chunk.getTileEntityMap().entrySet()) {
                    TileEntity tile = entry.getValue();
                    if (tile != this && tile instanceof TileAethericEngine && !tile.isInvalid()
                            && ((TileAethericEngine) tile).drawing
                            && entry.getKey().distanceSq(this.pos) <= radiusSq) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // ================= направление =================

    /** Меняет направление; заряд остаётся в машине. Возвращает новый режим. */
    public int toggleMode() {
        this.buffer.invalidate();
        this.drawing = !this.drawing;
        this.buffer.onLoad();
        this.activeHold = 0;
        this.interfered = this.drawing && this.hasRivalNearby();
        this.setActive(false);
        this.markDirty();
        IBlockState state = this.world.getBlockState(this.pos);
        this.world.notifyBlockUpdate(this.pos, state, state, 3);
        return this.drawing ? 1 : 0;
    }

    /** Кнопки экрана: 0 — в узел, 1 — из узла. */
    @Override
    public boolean onButton(EntityPlayer player, int id) {
        if (id < 0 || id > 1) {
            return false;
        }
        if (this.drawing != (id == 1)) {
            this.toggleMode();
        }
        return true;
    }

    private void setActive(boolean value) {
        if (this.active == value) {
            return;
        }
        this.active = value;
        BlockMachineBase.setActive(this.world, this.pos, value);
    }

    // ================= частицы =================

    /** Рассылает новый запас узла и рисует нить вис. */
    private void showFlow(BlockPos nodePos) {
        NodeCache.syncNode(this.world, nodePos);
        VisThread.send(this.world, this.pos, nodePos);
    }

    @Override
    public boolean receiveClientEvent(int id, int param) {
        if (this.world == null || !this.world.isRemote) {
            return VisThread.isThread(id) || id == EVENT_FAULT;
        }
        if (VisThread.isThread(id)) {
            VisThread.spawn(this.world, this.pos, id, param, !this.drawing);
            return true;
        }
        if (id == EVENT_FAULT) {
            thaumcraft.common.Thaumcraft.proxy.sparkle(
                    this.pos.getX() + 0.5F, this.pos.getY() + 1.05F, this.pos.getZ() + 0.5F,
                    1.0F, 4, -0.01F);   // type 4 — красная искра
            return true;
        }
        return super.receiveClientEvent(id, param);
    }

    // ================= экран =================

    /** Общие поля: направление и путь до узла. */
    public static final int OWN_DRAWING = 0;
    public static final int OWN_DISTANCE = 1;
    /** В узел: чего не хватает (номер, есть, ёмкость) и вис узла целиком. */
    public static final int OWN_MISSING = 2;
    public static final int OWN_NODE = 5;
    /** Из узла: пары «сейчас, пол» по FUEL_ASPECTS и выручка за единицу. */
    public static final int OWN_FUEL = 7;
    public static final int OWN_GAIN = 11;

    private static final int NO_NODE = 1;
    private static final int NODES_FULL = 2;
    private static final int SAVING = 3;
    private static final int INTERFERED = 4;
    private static final int FULL = 5;
    private static final int NO_FUEL = 6;
    private static final int DRAINED = 7;
    private static final int DRAWING = 8;

    public static Aspect fuel(int index) {
        return FUEL_ASPECTS[index];
    }

    /** Работает ли машина, в какую бы сторону ни шла. */
    public static boolean isWorking(int state) {
        return state == WORKING || state == DRAWING;
    }

    @Override
    public int[] snapshot() {
        int[] f = this.drawing ? this.drawSnapshot() : this.restoreSnapshot();
        f[F_OWN + OWN_DRAWING] = this.drawing ? 1 : 0;
        return f;
    }

    private int[] restoreSnapshot() {
        BlockPos at = null;
        Aspect needed = null;
        for (BlockPos candidate : this.nodeCache.nodes(this.world, this.pos, this.counter)) {
            INode node = NodeCache.nodeAt(this.world, candidate);
            if (node == null) {
                continue;
            }
            Aspect lack = emptiest(node, missing(node));
            if (at == null || lack != null) {
                at = candidate;
                needed = lack;
            }
            if (lack != null) {
                break;
            }
        }
        int state = at == null ? NO_NODE
                : needed == null ? NODES_FULL
                : this.buffer.canUseEnergy(EnergyCanon.EU_PER_NODE_ASPECT_BUY) ? WORKING : SAVING;
        int[] f = fields(12, this.buffer.getEnergyStored(), state, EnergyCanon.EU_PER_NODE_ASPECT_BUY);
        if (at != null) {
            INode node = NodeCache.nodeAt(this.world, at);
            f[F_OWN + OWN_MISSING] = AspectIds.of(needed);
            if (needed != null) {
                f[F_OWN + OWN_MISSING + 1] = NodeCache.amount(node, needed);
                f[F_OWN + OWN_MISSING + 2] = node.getNodeVisBase(needed);
            }
            for (Aspect aspect : base(node)) {
                if (aspect != null) {
                    int cap = node.getNodeVisBase(aspect);
                    f[F_OWN + OWN_NODE] += Math.min(cap, NodeCache.amount(node, aspect));
                    f[F_OWN + OWN_NODE + 1] += cap;
                }
            }
            f[F_OWN + OWN_DISTANCE] = NodeCache.distance(this.pos, at);
        }
        return f;
    }

    /** Аспект, которого в узле не хватает сильнее всего. */
    private static Aspect emptiest(INode node, List<Aspect> missing) {
        Aspect worst = null;
        int gap = 0;
        for (Aspect aspect : missing) {
            int lack = node.getNodeVisBase(aspect) - NodeCache.amount(node, aspect);
            if (lack > gap) {
                gap = lack;
                worst = aspect;
            }
        }
        return worst;
    }

    private int[] drawSnapshot() {
        BlockPos at = this.sourceNode();
        INode node = at == null ? null : NodeCache.nodeAt(this.world, at);
        int[] f = fields(12, this.buffer.getEnergyStored(), this.drawState(node), 0);
        if (node != null) {
            for (int i = 0; i < FUEL_ASPECTS.length; i++) {
                int amount = NodeCache.amount(node, FUEL_ASPECTS[i]);
                boolean present = amount > 0 || node.getNodeVisBase(FUEL_ASPECTS[i]) > 0;
                f[F_OWN + OWN_FUEL + 2 * i] = amount;
                f[F_OWN + OWN_FUEL + 2 * i + 1] = present ? floor(node, FUEL_ASPECTS[i]) : 0;
            }
            f[F_OWN + OWN_DISTANCE] = NodeCache.distance(this.pos, at);
        }
        f[F_OWN + OWN_GAIN] = EnergyCanon.EU_PER_NODE_ASPECT_SELL;
        return f;
    }

    /** Узел, из которого машина будет брать: первый с топливом, иначе первый живой. */
    @Nullable
    private BlockPos sourceNode() {
        BlockPos any = null;
        for (BlockPos at : this.nodeCache.nodes(this.world, this.pos, this.counter)) {
            INode node = NodeCache.nodeAt(this.world, at);
            if (node == null) {
                continue;
            }
            for (Aspect aspect : FUEL_ASPECTS) {
                if (NodeCache.amount(node, aspect) - 1 >= floor(node, aspect)) {
                    return at;
                }
            }
            if (any == null || !hasFuel(NodeCache.nodeAt(this.world, any)) && hasFuel(node)) {
                any = at;
            }
        }
        return any;
    }

    /** Есть ли в узле топливо вообще, пусть и вычерпанное до пола. */
    private static boolean hasFuel(INode node) {
        for (Aspect aspect : FUEL_ASPECTS) {
            if (node.getNodeVisBase(aspect) > 0 || NodeCache.amount(node, aspect) > 0) {
                return true;
            }
        }
        return false;
    }

    private int drawState(@Nullable INode node) {
        if (this.interfered) {
            return INTERFERED;
        }
        if (!this.hasRoom()) {
            return FULL;
        }
        if (node == null) {
            return NO_NODE;
        }
        if (this.activeHold > 0) {
            return DRAWING;
        }
        return hasFuel(node) ? DRAINED : NO_FUEL;
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        switch (f[F_STATE]) {
            case NO_NODE: return this.say(TextFormatting.RED, "no_node", NodeCache.RADIUS);
            case NODES_FULL: return this.say(TextFormatting.AQUA, "nodes_full");
            case SAVING: return this.say(TextFormatting.YELLOW, "saving");
            case INTERFERED: return this.say(TextFormatting.RED, "interfered", INTERFERENCE_RADIUS);
            case FULL: return this.say(TextFormatting.AQUA, "full");
            case NO_FUEL: return this.say(TextFormatting.RED, "no_fuel");
            case DRAINED: return this.say(TextFormatting.YELLOW, "drained");
            case DRAWING: return this.say(TextFormatting.GREEN, "drawing");
            default: return this.say(TextFormatting.GREEN, "working");
        }
    }

    // ================= NBT =================

    private void writeState(NBTTagCompound tag) {
        this.buffer.writeToNBT(tag);
        tag.setBoolean("UTDrawing", this.drawing);
        tag.setBoolean("UTInterfered", this.interfered);
    }

    private void readState(NBTTagCompound tag) {
        boolean was = this.drawing;
        if (tag.hasKey(OLD_GENERATOR_TAG)) {   // бывший Таум-Генератор
            this.buffer.setEnergyStored(tag.getCompoundTag(OLD_GENERATOR_TAG).getDouble("energy"));
            this.drawing = true;
        } else {
            this.buffer.readFromNBT(tag);
            this.drawing = tag.getBoolean("UTDrawing");
        }
        this.interfered = tag.getBoolean("UTInterfered");
        if (was != this.drawing && this.world != null && this.world.isRemote) {
            this.world.markBlockRangeForRenderUpdate(this.pos, this.pos);
        }
    }

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.writeState(tag);
    }

    /** Блок уже стоит и мог войти в сеть EU, поэтому входит в неё заново. */
    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.buffer.invalidate();
        this.readState(tag);
        this.buffer.onLoad();
        IBlockState state = this.world.getBlockState(this.pos);
        this.world.notifyBlockUpdate(this.pos, state, state, 3);
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.readState(tag);
        this.active = tag.getBoolean("UTActive");
        this.activeHold = tag.getInteger("UTActiveHold");
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.writeState(tag);
        tag.setBoolean("UTActive", this.active);
        tag.setInteger("UTActiveHold", this.activeHold);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        this.buffer.onLoad();
    }

    @Override
    public void invalidate() {
        this.buffer.invalidate();
        super.invalidate();
    }

    @Override
    public void onChunkUnload() {
        this.buffer.onChunkUnload();
        super.onChunkUnload();
    }
}
