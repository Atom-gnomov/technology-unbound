package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.nodes.INode;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.gui.AspectIds;
import unboundtech.energy.EnergyCanon;

/**
 * Эфирный Двигатель: EU → вис узла (спека фазы 3а §2).
 *
 * Раз в 20 тиков доливает 1 недостающий вис в ближайший неполный узел за
 * {@link EnergyCanon#EU_PER_NODE_ASPECT_BUY} EU — вчетверо дороже, чем Таум-Генератор
 * платит за тот же вис. Это и есть «второй закон таумодинамики»: связка
 * генератор+двигатель на одном узле всегда убыточна, вечного двигателя нет.
 *
 * Ёмкость узла ({@code aspectsBase}) не трогается сознательно: лечение
 * угасающих узлов — отдельное исследование поздних фаз, здесь узел лишь
 * заполняется до своего собственного потолка.
 */
public class TileAethericEngine extends TileMachine implements ITickable {

    /** Буфер: 5 «порций» ауры, tier 2 (MV, приём до 128 EU/t). */
    public static final double CAPACITY = 40_000.0;
    private static final int TIER = 2;

    private static final int WORK_INTERVAL = 20;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);
    private final NodeCache nodeCache = new NodeCache();

    private int counter;
    private boolean active;

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote) {
            return;
        }
        this.counter++;
        if (this.counter % WORK_INTERVAL != 0) {
            return;
        }

        boolean working = false;
        if (this.sink.canUseEnergy(EnergyCanon.EU_PER_NODE_ASPECT_BUY)) {
            working = this.rechargeOneAspect();
        }
        if (!working) {
            // И без заряда: иначе экран не заметит узел, появившийся рядом.
            this.nodeCache.markStaleIfNodesGone(this.world);
        }
        this.setActive(working);
    }

    /**
     * Доливает единицу случайного недостающего аспекта в первый неполный узел
     * (тот же выбор аспекта, что у естественной регенерации узла).
     *
     * @return true, если вис долит и EU списаны
     */
    private boolean rechargeOneAspect() {
        List<BlockPos> nodes = this.nodeCache.nodes(this.world, this.pos, this.counter);
        for (BlockPos nodePos : nodes) {
            INode node = NodeCache.nodeAt(this.world, nodePos);
            if (node == null) {
                continue;
            }
            Aspect aspect = this.pickMissingAspect(node);
            if (aspect == null) {
                continue;
            }
            // Излишек > 0 означает, что узел всё-таки полон по этому аспекту:
            // ничего не списываем, вис возвращать некуда — он не создавался.
            if (node.addToContainer(aspect, 1) != 0) {
                continue;
            }
            this.sink.useEnergy(EnergyCanon.EU_PER_NODE_ASPECT_BUY);
            NodeCache.syncNode(this.world, nodePos);
            // Нить вис от машины к узлу (обратное направление, §3).
            this.world.addBlockEvent(this.pos, this.getBlockType(),
                    TileThaumGenerator.EVENT_VIS_FLOW,
                    TileThaumGenerator.packOffset(this.pos, nodePos));
            return true;
        }
        return false;
    }

    /** @return случайный аспект, которого узлу недостаёт до его ёмкости. */
    private Aspect pickMissingAspect(INode node) {
        List<Aspect> missing = missing(node);
        return missing.isEmpty() ? null : missing.get(this.world.rand.nextInt(missing.size()));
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

    private void setActive(boolean value) {
        if (this.active == value) {
            return;
        }
        this.active = value;
        BlockMachineBase.setActive(this.world, this.pos, value);
    }

    /** Приём блок-события частиц; сама нить — общий код генератора. */
    @Override
    public boolean receiveClientEvent(int id, int param) {
        if (this.world == null || !this.world.isRemote) {
            return id == TileThaumGenerator.EVENT_VIS_FLOW;
        }
        if (id == TileThaumGenerator.EVENT_VIS_FLOW) {
            TileThaumGenerator.spawnVisThread(this.world, this.pos, param, true);
            return true;
        }
        return super.receiveClientEvent(id, param);
    }

    // ================= экран =================

    /** Собственные поля: чего не хватает (номер, есть, ёмкость), узел целиком, путь. */
    public static final int OWN_MISSING = 0;
    public static final int OWN_NODE = 3;
    public static final int OWN_DISTANCE = 5;

    private static final int NO_NODE = 1;
    private static final int NODES_FULL = 2;
    private static final int SAVING = 3;

    @Override
    public int[] snapshot() {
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
                : this.sink.canUseEnergy(EnergyCanon.EU_PER_NODE_ASPECT_BUY) ? WORKING : SAVING;
        int[] f = fields(6, this.sink.getEnergyStored(), state, EnergyCanon.EU_PER_NODE_ASPECT_BUY);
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
            default: return this.say(TextFormatting.GREEN, "working");
        }
    }

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.sink.writeToNBT(tag);
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.sink.readFromNBT(tag);
    }

    public double getEnergyStored() {
        return this.sink.getEnergyStored();
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        this.active = tag.getBoolean("UTActive");
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        tag.setBoolean("UTActive", this.active);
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
