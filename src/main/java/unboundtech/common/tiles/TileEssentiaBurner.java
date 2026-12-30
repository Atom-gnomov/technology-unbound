package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSource;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.gui.AspectIds;
import unboundtech.energy.EnergyCanon;

/**
 * Эссентиальная Горелка (`05_objects/essentia_burner.md`): единица горючего
 * аспекта за секунду превращается в EU. Чем аспект «горючее», тем он дороже:
 * курсы в {@link EnergyCanon#burnValue}. Остальное машина не просит и не берёт.
 */
public class TileEssentiaBurner extends TileEssentiaStock implements ITickable {

    public static final int CAPACITY = 10_000;
    public static final int TIER = 1;
    /** Сколько горит одна единица. */
    public static final int CYCLE_TICKS = 20;

    private static final int NO_FUEL = 1;
    private static final int FULL = 2;
    private static final int REDSTONE = 3;

    private static final int EVENT_FLAME = 3;

    private final BasicSource source = new BasicSource(this, CAPACITY, TIER);
    /** Что горит сейчас и сколько ещё осталось гореть. */
    private Aspect burning;
    private int left;

    @Override
    public void update() {
        this.source.update();
        if (this.world == null || this.world.isRemote || this.robbed()) {
            return;
        }
        this.draw(5);
        this.syncStock();
        if (this.left <= 0 && this.state() == WORKING) {
            this.burning = this.held;
            this.left = CYCLE_TICKS;
            this.spend(1);
            this.world.addBlockEvent(this.pos, this.getBlockType(), EVENT_FLAME, AspectIds.of(this.burning));
        }
        boolean lit = this.left > 0;
        if (lit && --this.left == 0) {
            this.source.addEnergy(EnergyCanon.burnValue(this.burning));
            this.burning = null;
            this.markDirty();
        }
        this.showWork(lit);
    }

    private int state() {
        if (this.left > 0) {
            return WORKING;
        }
        if (this.world.isBlockPowered(this.pos)) {
            return REDSTONE;
        }
        if (this.held == null) {
            return this.hasRoom(1) ? NO_FUEL : FULL;
        }
        return this.hasRoom(EnergyCanon.burnValue(this.held)) ? WORKING : FULL;
    }

    /** Сжигаем, только если весь заряд поместится. */
    private boolean hasRoom(int eu) {
        return this.source.getEnergyStored() + eu <= CAPACITY;
    }

    @Override
    protected boolean taking() {
        return this.amount < BUFFER && !this.world.isBlockPowered(this.pos) && this.hasRoom(1);
    }

    @Override
    protected boolean giving() {
        return false;
    }

    @Override
    protected int worth(Aspect aspect) {
        return EnergyCanon.burnValue(aspect);
    }

    // ================= пламя =================

    @Override
    public boolean receiveClientEvent(int id, int param) {
        if (id != EVENT_FLAME) {
            return super.receiveClientEvent(id, param);
        }
        Aspect aspect = AspectIds.byId(param);
        if (this.world != null && this.world.isRemote && aspect != null) {
            EnumFacing front = this.world.getBlockState(this.pos).getValue(BlockMachineBase.FACING);
            double x = this.pos.getX() + 0.5 + front.getXOffset() * 0.56;
            double z = this.pos.getZ() + 0.5 + front.getZOffset() * 0.56;
            for (int i = 0; i < 3; i++) {   // цветом видно, чем машина питается
                double shift = (this.world.rand.nextDouble() - 0.5) * 0.5;
                thaumcraft.common.Thaumcraft.proxy.sparkle((float) (x + front.getZOffset() * shift),
                        (float) (this.pos.getY() + 0.35 + 0.1 * i), (float) (z + front.getXOffset() * shift),
                        aspect.getColor());
            }
            this.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, this.pos.getX() + 0.5,
                    this.pos.getY() + 1.05, this.pos.getZ() + 0.5, 0.0, 0.02, 0.0);
        }
        return true;
    }

    // ================= экран =================

    public static final int OWN_HELD = 0;
    public static final int OWN_AMOUNT = 1;
    public static final int OWN_BURNING = 2;
    public static final int OWN_LEFT = 3;
    public static final int OWN_VALUE = 4;
    /** Курсы по порядку {@link EnergyCanon#FUELS}: настройки сервера клиенту не видны. */
    public static final int OWN_RATES = 5;

    @Override
    public int[] snapshot() {
        Aspect[] fuels = EnergyCanon.FUELS;
        int[] f = fields(OWN_RATES + fuels.length, this.source.getEnergyStored(), this.state(), 0);
        f[F_OWN + OWN_HELD] = AspectIds.of(this.held);
        f[F_OWN + OWN_AMOUNT] = this.amount;
        f[F_OWN + OWN_BURNING] = AspectIds.of(this.burning);
        f[F_OWN + OWN_LEFT] = this.left;
        f[F_OWN + OWN_VALUE] = EnergyCanon.burnValue(this.burning != null ? this.burning : this.held);
        for (int i = 0; i < fuels.length; i++) {
            f[F_OWN + OWN_RATES + i] = EnergyCanon.burnValue(fuels[i]);
        }
        return f;
    }

    @Override
    public int energyCapacity() {
        return CAPACITY;
    }

    @Override
    public int comparatorLevel() {
        return level(this.amount, BUFFER);
    }

    @Override
    protected ITextComponent describe(int[] f) {
        switch (f[F_STATE]) {
            case NO_FUEL: return this.say(TextFormatting.AQUA, "no_fuel");
            case FULL: return this.say(TextFormatting.AQUA, "full");
            case REDSTONE: return this.say(TextFormatting.RED, "redstone");
            default: return this.say(TextFormatting.GREEN, "working", f[F_OWN + OWN_VALUE]);
        }
    }

    // ================= NBT =================

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.source.writeToNBT(tag);
        this.writeState(tag);
        tag.setString("UTBurning", this.burning == null ? "" : this.burning.getTag());
        tag.setInteger("UTLeft", this.left);
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.source.readFromNBT(tag);
        this.readState(tag);
        this.burning = aspectOf(tag.getString("UTBurning"));
        this.left = this.burning == null ? 0 : tag.getInteger("UTLeft");
    }

    @Override
    public void invalidate() {
        this.source.invalidate();
        super.invalidate();
    }

    @Override
    public void onChunkUnload() {
        this.source.onChunkUnload();
        super.onChunkUnload();
    }
}
