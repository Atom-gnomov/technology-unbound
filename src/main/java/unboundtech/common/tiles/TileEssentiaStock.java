package unboundtech.common.tiles;

import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.aspects.IAspectContainer;
import thaumcraft.api.aspects.IEssentiaTransport;

/**
 * Машина с одним запасом эссенции на восемь единиц: либо набирает его из труб,
 * либо отдаёт. Общая часть Фиал-станции и Эссентиальной Горелки.
 */
public abstract class TileEssentiaStock extends TileMachine implements IEssentiaTransport, IAspectContainer {

    /** Ровно один фиал. */
    public static final int BUFFER = 8;
    private static final int SUCTION = 128;
    /** Как часто машина заново смотрит, что лежит за трубами. */
    private static final int LOOK_TICKS = 20;

    protected Aspect held;
    protected int amount;
    /** Какой аспект просим у труб; без него тяги нет. */
    private Aspect wanted;
    /** Когда пришла последняя единица. */
    private long fedAt;

    /** Набирает ли машина эссенцию прямо сейчас. */
    protected abstract boolean taking();

    /** Отдаёт ли она запас трубам. */
    protected abstract boolean giving();

    /** Насколько машине нужен аспект; ноль, если не нужен вовсе. */
    protected abstract int worth(Aspect aspect);

    /** Каждый тик сервера: выбрать, что просить, и взять единицу у соседа. */
    protected final void draw(int every) {
        long time = this.world.getTotalWorldTime() + this.pos.hashCode();
        if (!this.taking()) {
            this.wanted = null;
            return;
        }
        if (time % LOOK_TICKS == 0 || this.held != null) {
            this.wanted = this.held != null ? this.held : this.choose();
        }
        if (this.wanted == null || this.worth(this.wanted) <= 0 || time % every != 0) {
            return;
        }
        for (EnumFacing side : EnumFacing.VALUES) {
            IEssentiaTransport from = EssentiaFlow.neighbour(this.world, this.pos, side);
            EnumFacing remote = side.getOpposite();
            if (from == null || !EssentiaFlow.overpowers(SUCTION, from, remote)) {
                continue;
            }
            for (Aspect aspect : EssentiaFlow.offered(from, remote)) {
                if (aspect == this.wanted && from.takeEssentia(aspect, 1, remote) > 0) {
                    this.held = aspect;
                    this.amount++;
                    this.fedAt = this.world.getTotalWorldTime();
                    this.stockChanged();
                    return;
                }
            }
        }
    }

    /**
     * Просим только то, что и правда лежит за трубами. С тягой «на что угодно»
     * труба забилась бы первым же ненужным аспектом.
     */
    @Nullable
    private Aspect choose() {
        Aspect best = null;
        for (EnumFacing side : EnumFacing.VALUES) {
            Map<Aspect, Integer> beyond = EssentiaFlow.reach(this.world, this.pos, side,
                    new java.util.HashMap<>());
            for (Map.Entry<Aspect, Integer> entry : beyond.entrySet()) {
                Aspect aspect = entry.getKey();
                int worth = this.worth(aspect);
                if (entry.getValue() <= SUCTION && worth > 0 && (best == null || worth > this.worth(best)
                        || worth == this.worth(best) && aspect.getTag().compareTo(best.getTag()) < 0)) {
                    best = aspect;
                }
            }
        }
        return best;
    }

    /** Приходила ли эссенция в последние три секунды. */
    protected final boolean flowing() {
        return this.world.getTotalWorldTime() - this.fedAt < 60;
    }

    /** Условия поменялись: старую просьбу к трубам снимаем сразу. */
    protected final void askAgain() {
        this.wanted = null;
    }

    protected final void spend(int units) {
        this.amount -= units;
        if (this.amount <= 0) {
            this.amount = 0;
            this.held = null;
        }
        this.stockChanged();
    }

    // ================= IEssentiaTransport =================

    @Override
    public boolean isConnectable(EnumFacing face) {
        return face != null;
    }

    @Override
    public boolean canInputFrom(EnumFacing face) {
        return face != null && this.taking();
    }

    @Override
    public boolean canOutputTo(EnumFacing face) {
        return face != null && this.giving();
    }

    @Override
    public void setSuction(Aspect aspect, int amount) {
    }

    @Override
    public Aspect getSuctionType(EnumFacing face) {
        return this.wanted;
    }

    @Override
    public int getSuctionAmount(EnumFacing face) {
        return this.wanted != null && this.taking() ? SUCTION : 0;
    }

    @Override
    public int takeEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (aspect == null || aspect != this.held || amount <= 0 || !this.giving()) {
            return 0;
        }
        this.spend(1);
        return 1;
    }

    @Override
    public int addEssentia(Aspect aspect, int amount, EnumFacing face) {
        int accepted = this.doesContainerAccept(aspect) ? Math.min(amount, BUFFER - this.amount) : 0;
        if (accepted <= 0) {
            return 0;
        }
        this.held = aspect;
        this.amount += accepted;
        this.stockChanged();
        return accepted;
    }

    @Override
    public Aspect getEssentiaType(EnumFacing face) {
        return this.giving() ? this.held : null;
    }

    @Override
    public int getEssentiaAmount(EnumFacing face) {
        return this.giving() ? this.amount : 0;
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    @Override
    public boolean renderExtendedTube() {
        return false;
    }

    // ================= IAspectContainer: очки, големы, фиалы =================

    @Override
    public AspectList getAspects() {
        return this.held == null ? new AspectList() : new AspectList().add(this.held, this.amount);
    }

    @Override
    public void setAspects(AspectList aspects) {
        // Извне запас не подменяют.
    }

    @Override
    public boolean doesContainerAccept(Aspect aspect) {
        return aspect != null && this.taking() && (this.held == null || this.held == aspect)
                && this.worth(aspect) > 0;
    }

    @Override
    public int addToContainer(Aspect aspect, int amount) {
        return amount - this.addEssentia(aspect, amount, null);   // контракт: возвращает остаток
    }

    @Override
    public boolean takeFromContainer(Aspect aspect, int amount) {
        if (!this.giving() || !this.doesContainerContainAmount(aspect, amount)) {
            return false;
        }
        this.spend(amount);
        return true;
    }

    @Override
    public boolean takeFromContainer(AspectList list) {
        Aspect[] kinds = list.getAspects();
        return kinds.length == 1 && kinds[0] != null
                && this.takeFromContainer(kinds[0], list.getAmount(kinds[0]));
    }

    @Override
    public boolean doesContainerContainAmount(Aspect aspect, int amount) {
        return this.containerContains(aspect) >= amount;
    }

    @Override
    public boolean doesContainerContain(AspectList list) {
        for (Aspect aspect : list.getAspects()) {
            if (aspect != null && !this.doesContainerContainAmount(aspect, list.getAmount(aspect))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int containerContains(Aspect aspect) {
        return aspect != null && aspect == this.held ? this.amount : 0;
    }

    // ================= NBT =================

    protected void writeState(NBTTagCompound tag) {
        tag.setString("UTHeld", this.held == null ? "" : this.held.getTag());
        tag.setInteger("UTAmount", this.amount);
    }

    protected void readState(NBTTagCompound tag) {
        this.held = aspectOf(tag.getString("UTHeld"));
        this.amount = this.held == null ? 0 : tag.getInteger("UTAmount");
    }

    @Nullable
    protected static Aspect aspectOf(String key) {
        return key.isEmpty() ? null : Aspect.getAspect(key);
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.readWrenchNBT(tag);
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.writeWrenchNBT(tag);
    }
}
