package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.items.ItemStackHandler;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.aspects.IAspectContainer;
import thaumcraft.api.aspects.IEssentiaTransport;
import thaumcraft.common.Thaumcraft;
import thaumcraft.common.config.ConfigItems;
import unboundtech.UTLog;
import unboundtech.aspects.Synthesis;
import unboundtech.common.UTSounds;
import unboundtech.common.gui.AspectIds;
import unboundtech.common.gui.MachineSlots;
import unboundtech.energy.EnergyCanon;

/**
 * Аспектный Синтезатор (`aspect_synthesizer.md`): EU → эссенция того аспекта,
 * чей полный фиал лежит в ячейке. Фиал остаётся целым.
 *
 * Цена и длительность растут с числом прималов в разложении аспекта, поэтому
 * на любом аспекте машина берёт в среднем 500 EU за тик. EU списываются разом
 * в конце цикла: прерванный цикл ничего не стоит.
 */
public class TileAspectSynthesizer extends TileMachine
        implements ITickable, IEssentiaTransport, IAspectContainer {

    /** §5. */
    public static final double CAPACITY = EnergyCanon.SYNTHESIZER_CAPACITY;
    public static final int TIER = 4;
    public static final int TICKS_PER_PRIMAL = 40;
    public static final int BUFFER = 8;

    /** Мета полного фиала ({@code ItemEssence}). */
    private static final int PHIAL_FULL = 1;

    /** Об аспекте без формулы пишем в лог один раз за запуск (§10). */
    private static final Set<String> REPORTED = new HashSet<>();

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    private final MachineSlots template = new MachineSlots(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return aspectOf(stack) != null;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            TileAspectSynthesizer.this.templateChanged();
        }
    };

    /** Аспект шаблона и число его прималов; пересчитываются при смене фиала. */
    private Aspect wanted;
    private int primals;

    private Aspect stored;
    private int amount;
    private int progress;
    private double saved;
    /** Состояние, которое видит клиент: по нему горит решётка. */
    private int shown = NO_TEMPLATE;

    // ================= тик =================

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote || this.robbed()) {
            return;
        }
        int state = this.state();
        if (state != this.shown) {
            this.shown = state;
            this.stockChanged();
        }
        if (state == WORKING && ++this.progress >= this.cycleTicks()) {
            this.finish();
        }
        // Буфер IC2 о пополнении не сообщает, и чанк мог не попасть в сохранение.
        if (this.sink.getEnergyStored() != this.saved && this.world.getTotalWorldTime() % 20 == 0) {
            this.saved = this.sink.getEnergyStored();
            this.world.markChunkDirty(this.pos, this);
        }
        this.showWork(state == WORKING);
        this.syncStock();
    }

    private void finish() {
        this.sink.useEnergy(this.price());
        this.progress = 0;
        this.stored = this.wanted;
        this.amount++;
        this.stockChanged();
        this.world.addBlockEvent(this.pos, this.getBlockType(), EVENT_POP, AspectIds.of(this.wanted));
        this.world.playSound(null, this.pos, UTSounds.synthesizerPop, SoundCategory.BLOCKS,
                0.5F, 0.95F + 0.1F * this.world.rand.nextFloat());
    }

    private int cycleTicks() {
        return TICKS_PER_PRIMAL * Math.max(1, this.primals);
    }

    private int price() {
        return EnergyCanon.EU_PER_ESSENTIA_PRIMAL * Math.max(1, this.primals);
    }

    private void templateChanged() {
        this.progress = 0;
        this.wanted = aspectOf(this.getTemplate());
        this.primals = this.wanted == null ? 0
                : Synthesis.primals(this.wanted, EnergyCanon.SYNTHESIS_PRIMAL_LIMIT);
        if (this.world == null || this.world.isRemote) {
            return;
        }
        if (this.primals == Synthesis.UNKNOWN && REPORTED.add(this.wanted.getTag())) {
            UTLog.warn("Aspect Synthesizer: aspect '{}' has no components and is not primal, "
                    + "it cannot be synthesized", this.wanted.getTag());
        }
        this.stockChanged();
    }

    // ================= шаблон =================

    /** Аспект полного фиала; null для всего остального. */
    @Nullable
    private static Aspect aspectOf(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() != ConfigItems.itemEssence
                || stack.getItemDamage() != PHIAL_FULL) {
            return null;
        }
        AspectList list = ConfigItems.itemEssence.getAspects(stack);
        return list == null || list.size() == 0 ? null : list.getAspects()[0];
    }

    @Override
    public ItemStackHandler slots() {
        return this.template;
    }

    @Override
    public int[] slotPlaces() {
        return new int[]{40, 38};
    }

    private ItemStack getTemplate() {
        return this.template.getStackInSlot(0);
    }

    /** Аспект для решётки; null, пока фиала нет. */
    @Nullable
    public Aspect templateAspect() {
        return this.wanted;
    }

    public boolean isShort() {
        return this.shown == SAVING;
    }

    public boolean isWorking() {
        return this.shown == WORKING;
    }

    /** ПКМ полным фиалом: он встаёт на место прежнего, прежний идёт в руки (§9). */
    public boolean swapTemplate(EntityPlayer player, ItemStack held) {
        if (!this.template.isItemValid(0, held)) {
            return false;
        }
        ItemStack old = this.getTemplate();
        this.template.setStackInSlot(0, held.splitStack(1));
        if (!old.isEmpty() && !player.inventory.addItemStackToInventory(old)) {
            player.dropItem(old, false);
        }
        return true;
    }

    /** Что можно набрать в пустой фиал; null, если полного фиала ещё нет. */
    @Nullable
    public Aspect fullPhial() {
        return this.amount >= BUFFER ? this.stored : null;
    }

    // ================= частицы =================

    private static final int EVENT_POP = 3;

    @Override
    public boolean receiveClientEvent(int id, int param) {
        if (id != EVENT_POP) {
            return super.receiveClientEvent(id, param);
        }
        Aspect made = this.world != null && this.world.isRemote ? AspectIds.byId(param) : null;
        if (made != null) {
            for (int i = 0; i < 10; i++) {
                double turn = Math.PI * i / 5.0;
                Thaumcraft.proxy.sparkle(this.pos.getX() + 0.5F + 0.45F * (float) Math.cos(turn),
                        this.pos.getY() + 1.0F, this.pos.getZ() + 0.5F + 0.45F * (float) Math.sin(turn),
                        made.getColor());
            }
        }
        return true;
    }

    // ================= IEssentiaTransport: только отдаёт =================

    @Override
    public boolean isConnectable(EnumFacing face) {
        return face != null;
    }

    @Override
    public boolean canInputFrom(EnumFacing face) {
        return false;
    }

    @Override
    public boolean canOutputTo(EnumFacing face) {
        return face != null;
    }

    @Override
    public void setSuction(Aspect aspect, int amount) {
    }

    @Override
    public Aspect getSuctionType(EnumFacing face) {
        return null;
    }

    @Override
    public int getSuctionAmount(EnumFacing face) {
        return 0;
    }

    @Override
    public int takeEssentia(Aspect aspect, int amount, EnumFacing face) {
        int taken = Math.min(amount, this.containerContains(aspect));
        if (taken <= 0) {
            return 0;
        }
        this.amount -= taken;
        if (this.amount == 0) {
            this.stored = null;
        }
        this.stockChanged();
        return taken;
    }

    @Override
    public int addEssentia(Aspect aspect, int amount, EnumFacing face) {
        return 0;
    }

    @Override
    public Aspect getEssentiaType(EnumFacing face) {
        return this.stored;
    }

    @Override
    public int getEssentiaAmount(EnumFacing face) {
        return this.amount;
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    @Override
    public boolean renderExtendedTube() {
        return false;
    }

    // ================= IAspectContainer: очки и големы =================

    @Override
    public AspectList getAspects() {
        AspectList list = new AspectList();
        if (this.stored != null && this.amount > 0) {
            list.add(this.stored, this.amount);
        }
        return list;
    }

    @Override
    public void setAspects(AspectList aspects) {
        // Извне не заполняется.
    }

    @Override
    public boolean doesContainerAccept(Aspect aspect) {
        return false;
    }

    @Override
    public int addToContainer(Aspect aspect, int amount) {
        return amount;   // контракт контейнера: возвращает остаток
    }

    @Override
    public boolean takeFromContainer(Aspect aspect, int amount) {
        return this.doesContainerContainAmount(aspect, amount)
                && this.takeEssentia(aspect, amount, null) == amount;
    }

    @Override
    public boolean takeFromContainer(AspectList list) {
        if (!this.doesContainerContain(list)) {
            return false;
        }
        for (Aspect aspect : list.getAspects()) {
            if (aspect != null) {
                this.takeFromContainer(aspect, list.getAmount(aspect));
            }
        }
        return true;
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
        return aspect != null && aspect == this.stored ? this.amount : 0;
    }

    @Override
    public int comparatorLevel() {
        return level(this.amount, BUFFER);
    }

    // ================= экран =================

    /** Собственные поля: шаблон, прималы, запас и ход цикла. */
    public static final int OWN_WANTED = 0;
    public static final int OWN_PRIMALS = 1;
    public static final int OWN_STORED = 2;
    public static final int OWN_AMOUNT = 3;
    public static final int OWN_PROGRESS = 4;

    private static final int NO_TEMPLATE = 1;
    private static final int UNKNOWN = 2;
    private static final int FORBIDDEN = 3;
    private static final int TOO_COMPLEX = 4;
    private static final int FULL = 5;
    private static final int FOREIGN = 6;
    private static final int SAVING = 7;

    private int state() {
        if (this.wanted == null) {
            return NO_TEMPLATE;
        }
        if (Synthesis.forbidden(this.wanted)) {
            return FORBIDDEN;
        }
        if (this.primals == Synthesis.UNKNOWN) {
            return UNKNOWN;
        }
        if (this.primals > EnergyCanon.SYNTHESIS_PRIMAL_LIMIT) {
            return TOO_COMPLEX;
        }
        if (this.stored != null && this.stored != this.wanted) {
            return FOREIGN;
        }
        if (this.amount >= BUFFER) {
            return FULL;
        }
        return this.sink.canUseEnergy(this.price()) ? WORKING : SAVING;
    }

    /** Цена показывается только там, где машина вообще возьмётся за аспект. */
    private boolean makes(int state) {
        return state == WORKING || state == SAVING || state == FULL || state == FOREIGN;
    }

    @Override
    public int[] snapshot() {
        int state = this.state();
        int[] f = fields(5, this.sink.getEnergyStored(), state, this.makes(state) ? this.price() : 0);
        f[F_OWN + OWN_WANTED] = AspectIds.of(this.wanted);
        f[F_OWN + OWN_PRIMALS] = this.primals;
        f[F_OWN + OWN_STORED] = AspectIds.of(this.stored);
        f[F_OWN + OWN_AMOUNT] = this.amount;
        f[F_OWN + OWN_PROGRESS] = this.progress;
        return f;
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        Aspect aspect = AspectIds.byId(f[F_OWN + OWN_WANTED]);
        String name = aspect == null ? "" : aspect.getName();
        switch (f[F_STATE]) {
            case NO_TEMPLATE: return this.say(TextFormatting.AQUA, "no_template");
            case UNKNOWN: return this.say(TextFormatting.RED, "unknown", name);
            case FORBIDDEN: return this.say(TextFormatting.RED, "forbidden", name);
            case TOO_COMPLEX: return this.say(TextFormatting.RED, "too_complex", name,
                    f[F_OWN + OWN_PRIMALS] - 1);   // счёт обрывается сразу за пределом
            case FULL: return this.say(TextFormatting.AQUA, "full");
            case FOREIGN: return this.say(TextFormatting.AQUA, "foreign",
                    AspectIds.byId(f[F_OWN + OWN_STORED]) == null ? ""
                            : AspectIds.byId(f[F_OWN + OWN_STORED]).getName());
            case SAVING: return this.say(TextFormatting.YELLOW, "saving", f[0], f[F_PRICE]);
            default: return this.say(TextFormatting.GREEN, "working", name, f[F_PRICE],
                    f[F_OWN + OWN_AMOUNT], BUFFER);
        }
    }

    // ================= ключ и NBT =================

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.sink.writeToNBT(tag);
        this.writeState(tag);
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.sink.readFromNBT(tag);
        this.readState(tag);
        this.stockChanged();
    }

    private void writeState(NBTTagCompound tag) {
        if (!this.getTemplate().isEmpty()) {
            tag.setTag("UTTemplate", this.getTemplate().writeToNBT(new NBTTagCompound()));
        }
        tag.setString("UTStored", this.stored == null ? "" : this.stored.getTag());
        tag.setInteger("UTAmount", this.amount);
        tag.setInteger("UTProgress", this.progress);
    }

    private void readState(NBTTagCompound tag) {
        this.template.setStackInSlot(0, new ItemStack(tag.getCompoundTag("UTTemplate")));
        this.stored = tag.getString("UTStored").isEmpty() ? null
                : Aspect.getAspect(tag.getString("UTStored"));
        this.amount = this.stored == null ? 0 : tag.getInteger("UTAmount");
        this.progress = tag.getInteger("UTProgress");   // смена фиала его обнулила
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        this.readState(tag);
        this.shown = tag.getInteger("UTShown");
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        this.writeState(tag);
        tag.setInteger("UTShown", this.shown);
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
