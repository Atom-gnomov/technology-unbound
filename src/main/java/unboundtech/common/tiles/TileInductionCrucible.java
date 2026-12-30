package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTank;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fml.common.FMLCommonHandler;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.aspects.IAspectContainer;
import thaumcraft.api.aspects.IEssentiaTransport;
import thaumcraft.api.crafting.CrucibleRecipe;
import thaumcraft.common.Thaumcraft;
import thaumcraft.common.container.InventoryFake;
import thaumcraft.common.entities.EntitySpecialItem;
import thaumcraft.common.lib.TCSounds;
import thaumcraft.common.lib.crafting.ThaumcraftCraftingManager;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.gui.AspectIds;

/**
 * Индукционный Тигель (`05_objects/induction_crucible.md`): родной тигель,
 * у которого за 20 EU/t сняты четыре наказания (§4.1):
 *
 *  - греется сам — не нужен огонь/лава/нитор снизу;
 *  - хранимое НЕ распадается: ни {@code drain(2)}, ни {@code remove},
 *    ни случайного компонента — что положили, то и лежит;
 *  - переполнение — вежливый отказ (предмет отскакивает), флюкса нет;
 *  - остатки сливаются в трубы/банки/фиалы, а не только на пол.
 *
 * Рецепты — общий реестр ТК ({@code findMatchingCrucibleRecipe}): всё, что
 * варится в родном тигле, варится и здесь. Своих рецептов блок не вводит.
 * Механика обработки предмета списана с {@code TileCrucible} порта
 * (attemptSmelt), а не по памяти.
 */
public class TileInductionCrucible extends TileMachine
        implements ITickable, IAspectContainer, IEssentiaTransport {

    /** §5: буфер 10 000 EU, вход LV. */
    public static final double CAPACITY = 10_000.0;
    public static final int TIER = 1;
    /** §5: 20 EU/t пока горячий; 0 в простое и при редстоуне. */
    public static final int EU_PER_TICK = 20;
    /** §5: ёмкость 100 аспектов суммарно — как у родного тигля. */
    public static final int MAX_TAGS = 100;
    /** §5: бак 1 000 мБ, 50 мБ на рецепт — как у родного тигля. */
    public static final int TANK_CAPACITY = 1000;
    public static final int WATER_PER_CRAFT = 50;
    /** §5: до рабочей температуры за 100 тиков (+2/тик до 200). */
    public static final int HEAT_MAX = 200;
    /** Остыв до этого, чаша перестаёт кипеть; у родного тигля порог тот же. */
    private static final int HEAT_BOIL = 150;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);
    private final FluidTank tank = new FluidTank(TANK_CAPACITY) {
        @Override
        public boolean canFillFluidType(FluidStack stack) {
            return stack != null && stack.getFluid() == FluidRegistry.WATER;
        }

        @Override
        protected void onContentsChanged() {
            syncTile();
        }
    };

    private AspectList aspects = new AspectList();
    private int heat;
    private boolean active;

    // ================= тик =================

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null) {
            return;
        }
        if (this.world.isRemote) {
            this.clientEffects();
            return;
        }
        if (this.robbed()) {
            return;
        }
        boolean heated = !this.world.isBlockPowered(this.pos)
                && this.tank.getFluidAmount() > 0
                && this.sink.canUseEnergy(EU_PER_TICK);
        if (heated) {
            // Обод греет воду изнутри (§3): ток уходит каждый тик нагрева
            // и удержания; в простое и при редстоуне потребление — ноль.
            this.sink.useEnergy(EU_PER_TICK);
            if (this.heat < HEAT_MAX) {
                this.heat += 2;
            }
        } else if (this.heat > 0) {
            this.heat--;
        }
        // Закипает на полном жаре, а гаснет позже: на слабом токе жар
        // колеблется, и без запаса чаша то принимала бы вещи, то нет.
        this.setActive(this.heat >= HEAT_MAX || this.active && this.heat > HEAT_BOIL);
    }

    /** Рабочая температура: чаша принимает предметы. */
    public boolean isHot() {
        return this.active;
    }

    private void setActive(boolean value) {
        if (this.active == value) {
            return;
        }
        this.active = value;
        BlockMachineBase.setActive(this.world, this.pos, value);
    }

    // ================= обработка предметов (списано с TileCrucible) =================

    public void attemptSmelt(EntityItem entity) {
        boolean bubble = false;
        boolean crafted = false;
        ItemStack item = entity.getItem();
        String username = entity.getThrower();
        if (username == null || username.isEmpty()) {
            NBTTagCompound data = entity.getEntityData();
            if (data.hasKey("thrower")) {
                username = data.getString("thrower");
            }
        }

        int stacksize = item.getCount();
        for (int a = 0; a < item.getCount(); ++a) {
            if (stacksize <= 0) {
                break;
            }
            CrucibleRecipe rc = ThaumcraftCraftingManager
                    .findMatchingCrucibleRecipe(username, this.aspects, item);
            if (rc != null && this.tank.getFluidAmount() > 0) {
                ItemStack out = rc.getRecipeOutput().copy();
                EntityPlayer p = this.world.getPlayerEntityByName(username);
                if (p != null) {
                    FMLCommonHandler.instance().firePlayerCraftingEvent(
                            p, out, new InventoryFake(new ItemStack[]{item}));
                }
                this.aspects = rc.removeMatching(this.aspects);
                this.tank.drain(WATER_PER_CRAFT, true);
                this.ejectItem(out);
                crafted = true;
                --stacksize;
                continue;
            }

            AspectList ot = ThaumcraftCraftingManager.getObjectTags(item);
            ot = ThaumcraftCraftingManager.getBonusTags(item, ot);
            if (ot == null || ot.size() == 0) {
                // Предмет без аспектов: отскок, как у родного тигля.
                this.bounce(entity);
                break;
            }
            int incoming = 0;
            for (Aspect tag : ot.getAspects()) {
                incoming += ot.getAmount(tag);
            }
            if (this.tagAmount() + incoming > MAX_TAGS) {
                // §4.2: вежливый отказ вместо spill() — тем же звуком и
                // импульсом, каким тигель отвергает предметы без аспектов.
                // Флюкса нет, а растворённое до отказа спишется со стопки ниже.
                this.bounce(entity);
                break;
            }
            for (Aspect tag : ot.getAspects()) {
                this.aspects.add(tag, ot.getAmount(tag));
            }
            bubble = true;
            --stacksize;
        }

        if (bubble) {
            this.world.playSound(null, this.pos, TCSounds.BUBBLE,
                    SoundCategory.BLOCKS, 0.2f,
                    1.0f + this.world.rand.nextFloat() * 0.4f);
        }
        if (crafted) {
            this.world.playSound(null, this.pos, TCSounds.BUBBLE,
                    SoundCategory.BLOCKS, 0.25f, 1.2f);
        }
        if (bubble || crafted) {
            this.syncTile();
        }
        if (stacksize <= 0) {
            entity.setDead();
        } else {
            item.setCount(stacksize);
            entity.setItem(item);
        }
        this.markDirty();
    }

    /** Отскок предмета: звук и импульс родного тигля (без урона предмету). */
    private void bounce(EntityItem entity) {
        entity.motionY = 0.35f;
        entity.motionX = (this.world.rand.nextFloat() - this.world.rand.nextFloat()) * 0.2f;
        entity.motionZ = (this.world.rand.nextFloat() - this.world.rand.nextFloat()) * 0.2f;
        this.world.playSound(null, this.pos, SoundEvents.ENTITY_ITEM_PICKUP,
                SoundCategory.BLOCKS, 0.2f,
                (this.world.rand.nextFloat() - this.world.rand.nextFloat()) * 0.7f + 1.0f);
    }

    /** Выброс результата рецепта — EntitySpecialItem, как у порта. */
    private void ejectItem(ItemStack items) {
        boolean first = true;
        while (items.getCount() > 0) {
            ItemStack spitout = items.copy();
            if (spitout.getCount() > spitout.getMaxStackSize()) {
                spitout.setCount(spitout.getMaxStackSize());
            }
            items.shrink(spitout.getCount());
            EntitySpecialItem drop = new EntitySpecialItem(this.world,
                    this.pos.getX() + 0.5f, this.pos.getY() + 0.71f,
                    this.pos.getZ() + 0.5f, spitout);
            drop.motionY = 0.25f;
            if (!first) {
                drop.motionX = (this.world.rand.nextFloat() - this.world.rand.nextFloat()) * 0.01f;
                drop.motionZ = (this.world.rand.nextFloat() - this.world.rand.nextFloat()) * 0.01f;
            }
            this.world.spawnEntity(drop);
            first = false;
        }
    }

    public int tagAmount() {
        int total = 0;
        for (Aspect tag : this.aspects.getAspects()) {
            total += this.aspects.getAmount(tag);
        }
        return total;
    }

    /**
     * Аспекты по алфавиту тегов — §4.3: слив в алфавитном порядке, то же
     * правило, что у шины, чтобы поведение везде было предсказуемым.
     */
    public Aspect[] sortedAspects() {
        // пустой AspectList ТК4 отдаёт {null}, а не пустой массив
        if (this.aspects.size() == 0) {
            return new Aspect[0];
        }
        Aspect[] list = this.aspects.getAspects();
        Arrays.sort(list, Comparator.comparing(Aspect::getTag));
        return list;
    }

    /** Первый по алфавиту аспект с запасом (для фиала). */
    public Aspect firstAspect(int atLeast) {
        for (Aspect aspect : this.sortedAspects()) {
            if (this.aspects.getAmount(aspect) >= atLeast) {
                return aspect;
            }
        }
        return null;
    }

    public boolean hasWater() {
        return this.tank.getFluidAmount() > 0;
    }

    public FluidTank getTank() {
        return this.tank;
    }

    // ================= частицы =================

    /** Штатные пузырьки и цветной пар ТК (§8) + редкие фиолетовые искры. */
    private void clientEffects() {
        if (!this.active || this.tank.getFluidAmount() <= 0) {
            return;
        }
        Thaumcraft.proxy.crucibleFroth(this.world,
                this.pos.getX() + 0.2f + this.world.rand.nextFloat() * 0.6f,
                this.pos.getY() + 0.75f,
                this.pos.getZ() + 0.2f + this.world.rand.nextFloat() * 0.6f);
        if (this.world.rand.nextInt(6) == 0 && this.aspects.size() > 0) {
            Aspect a = this.aspects.getAspects()[
                    this.world.rand.nextInt(this.aspects.size())];
            java.awt.Color c = new java.awt.Color(a.getColor() - 16777216);
            Thaumcraft.proxy.crucibleBubble(this.world,
                    this.pos.getX() + 0.2f + this.world.rand.nextFloat() * 0.6f,
                    this.pos.getY() + 0.78f,
                    this.pos.getZ() + 0.2f + this.world.rand.nextFloat() * 0.6f,
                    c.getRed() / 255.0f, c.getGreen() / 255.0f, c.getBlue() / 255.0f);
        }
        if (this.world.rand.nextInt(20) == 0) {
            // искра вдоль индукционного обода
            Thaumcraft.proxy.sparkle(
                    this.pos.getX() + this.world.rand.nextFloat(),
                    this.pos.getY() + 0.8f,
                    this.pos.getZ() + this.world.rand.nextFloat(),
                    0xC9A9F5);
        }
    }

    private void syncTile() {
        this.markDirty();
        if (this.world != null && !this.world.isRemote) {
            net.minecraft.block.state.IBlockState state = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, state, state, 3);
        }
    }

    // ================= вода: capability =================

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY
                || super.hasCapability(capability, facing);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) {
            return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(this.tank);
        }
        return super.getCapability(capability, facing);
    }

    // ================= IEssentiaTransport: только слив (§4.3) =================

    @Override
    public boolean isConnectable(EnumFacing face) {
        return face != EnumFacing.UP;   // сверху кидают предметы
    }

    @Override
    public boolean canInputFrom(EnumFacing face) {
        return false;   // эссенцию тигель производит, а не принимает
    }

    @Override
    public boolean canOutputTo(EnumFacing face) {
        return face != EnumFacing.UP;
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
        return 0;   // сам ничего не тянет — потребители тянут из него
    }

    @Override
    public int takeEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (face == EnumFacing.UP || aspect == null || amount <= 0) {
            return 0;
        }
        int taken = Math.min(amount, this.aspects.getAmount(aspect));
        if (taken <= 0) {
            return 0;
        }
        this.aspects.remove(aspect, taken);
        this.syncTile();
        return taken;
    }

    @Override
    public int addEssentia(Aspect aspect, int amount, EnumFacing face) {
        return 0;
    }

    @Override
    public Aspect getEssentiaType(EnumFacing face) {
        return EssentiaFlow.offer(this.world, this.pos, face, this.aspects, this.sortedAspects());
    }

    @Override
    public int getEssentiaAmount(EnumFacing face) {
        Aspect offered = this.getEssentiaType(face);
        return offered == null ? 0 : this.aspects.getAmount(offered);
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    @Override
    public boolean renderExtendedTube() {
        return false;
    }

    // ================= IAspectContainer (голем видит контейнер, §4.3) =================

    @Override
    public AspectList getAspects() {
        return this.aspects;
    }

    @Override
    public void setAspects(AspectList list) {
        this.aspects = list == null ? new AspectList() : list.copy();
        this.syncTile();
    }

    @Override
    public boolean doesContainerAccept(Aspect aspect) {
        return false;   // заполняется только предметами сверху
    }

    @Override
    public int addToContainer(Aspect aspect, int amount) {
        return amount;  // контракт: возвращает ОСТАТОК — не принимаем ничего
    }

    @Override
    public boolean takeFromContainer(Aspect aspect, int amount) {
        if (aspect == null || amount <= 0
                || this.aspects.getAmount(aspect) < amount) {
            return false;
        }
        this.aspects.remove(aspect, amount);
        this.syncTile();
        return true;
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
        return this.aspects.getAmount(aspect) >= amount;
    }

    @Override
    public boolean doesContainerContain(AspectList list) {
        for (Aspect aspect : list.getAspects()) {
            if (aspect != null
                    && !this.doesContainerContainAmount(aspect, list.getAmount(aspect))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int containerContains(Aspect aspect) {
        return this.aspects.getAmount(aspect);
    }

    // ================= экран =================

    /** Сколько аспектов помещается в сетку экрана. */
    public static final int SHOWN = 12;

    /** Собственные поля: жар, вода, сумма, число видов и пары «номер, количество». */
    public static final int OWN_HEAT = 0;
    public static final int OWN_WATER = 1;
    public static final int OWN_TOTAL = 2;
    public static final int OWN_KINDS = 3;
    public static final int OWN_ASPECTS = 4;

    private static final int REDSTONE = 1;
    private static final int NO_WATER = 2;
    private static final int NO_ENERGY = 3;
    private static final int HEATING = 4;
    private static final int FULL = 5;

    private int state() {
        if (this.world.isBlockPowered(this.pos)) {
            return REDSTONE;
        }
        if (this.tank.getFluidAmount() <= 0) {
            return NO_WATER;
        }
        if (!this.sink.canUseEnergy(EU_PER_TICK)) {
            return NO_ENERGY;
        }
        if (!this.isHot()) {
            return HEATING;
        }
        return this.tagAmount() >= MAX_TAGS ? FULL : WORKING;
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(OWN_ASPECTS + 2 * SHOWN, this.sink.getEnergyStored(), this.state(), 0);
        Aspect[] held = this.sortedAspects();
        f[F_OWN + OWN_HEAT] = this.heat;
        f[F_OWN + OWN_WATER] = this.tank.getFluidAmount();
        f[F_OWN + OWN_TOTAL] = this.tagAmount();
        f[F_OWN + OWN_KINDS] = held.length;
        for (int i = 0; i < SHOWN && i < held.length; i++) {
            f[F_OWN + OWN_ASPECTS + 2 * i] = AspectIds.of(held[i]);
            f[F_OWN + OWN_ASPECTS + 2 * i + 1] = this.aspects.getAmount(held[i]);
        }
        return f;
    }

    @Override
    public int comparatorLevel() {
        return level(this.tagAmount(), MAX_TAGS);
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        switch (f[F_STATE]) {
            case REDSTONE: return this.say(TextFormatting.RED, "redstone");
            case NO_WATER: return this.say(TextFormatting.RED, "no_water");
            case NO_ENERGY: return this.say(TextFormatting.YELLOW, "no_energy", EU_PER_TICK);
            case HEATING: return this.say(TextFormatting.YELLOW, "heating",
                    100 * f[F_OWN + OWN_HEAT] / HEAT_MAX);
            case FULL: return this.say(TextFormatting.RED, "full");
            default: return this.say(TextFormatting.GREEN, "working");
        }
    }

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        // §10: разборка ключом сохраняет всё — аспекты, воду, EU, нагрев.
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
        tag.setInteger("UTHeat", this.heat);
        this.tank.writeToNBT(tag);
        this.aspects.writeToNBT(tag);
    }

    private void readState(NBTTagCompound tag) {
        this.heat = tag.getInteger("UTHeat");
        this.tank.readFromNBT(tag);
        this.aspects.readFromNBT(tag);
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        this.readState(tag);
        this.active = tag.getBoolean("UTActive");
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        this.writeState(tag);
        tag.setBoolean("UTActive", this.active);
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        NBTTagCompound tag = super.getUpdateTag();
        this.writeCustomNBT(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(NBTTagCompound tag) {
        super.handleUpdateTag(tag);
        this.readCustomNBT(tag);
    }

    // ================= жизненный цикл IC2-синка =================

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
