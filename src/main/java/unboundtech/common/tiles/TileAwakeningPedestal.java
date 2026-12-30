package unboundtech.common.tiles;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import thaumcraft.common.lib.research.ResearchManager;
import unboundtech.common.UTBlocks;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.blocks.BlockRift;
import unboundtech.common.entities.EntityFluxColossus;
import unboundtech.common.entities.EntityFluxPuddle;
import unboundtech.common.entities.EntityMechanistServitor;
import unboundtech.common.entities.EntityPylonCore;
import unboundtech.common.rift.Arena;
import unboundtech.common.rift.ColossusRules;
import unboundtech.common.rift.Rift;
import unboundtech.common.rift.RiftBuilder;
import unboundtech.common.rift.RiftMap;
import unboundtech.common.rift.RiftPlan;
import unboundtech.config.UTConfig;
import unboundtech.research.UTResearch;

/**
 * Пьедестал Пробуждения ведёт всю арену: хранит Искры, будит Колосса, следит,
 * что на арене ещё есть кому драться, рушит потолок и всё восстанавливает.
 *
 * <p>Искры сгорают только со смертью Колосса (`flux_colossus.md` §4.2б). Кто
 * погиб или ушёл, найдёт их здесь же и сможет разбудить его сразу.
 */
public class TileAwakeningPedestal extends TileEntity implements ITickable {

    public static final int SPARKS = 3;

    private static final int ASLEEP = 0;
    private static final int WAKING = 1;
    private static final int FIGHT = 2;
    /** Колосс убит: пьедестал остывает. */
    private static final int SPENT = 3;

    private static final int DAY = 24_000;
    /** Сколько арена ждёт, что игрок вернётся. */
    private static final int PATIENCE = 200;
    /** Сколько ждёт самого Колосса: выброшенный за стены, он возвращается сам. */
    private static final int LOST = 40;
    private static final double NOTICE = 48.0;
    /** Полторы минуты до центра и ещё немного, чтобы выбраться. */
    private static final int COLLAPSE = 1_800;
    private static final int LAST_CHANCE = 300;
    private static final double SAFE_CORE = 3.0;
    private static final int GARRISON = 2;

    private int stage = ASLEEP;
    private int sparks;
    private int ticks;
    private int deserted;
    private int crumbled;
    private long readyAt;
    /** Проверена ли арена: озеро или шахта могли задеть её при создании мира. */
    private boolean settled;
    /** Остались ли дыры там, где при починке кто-то стоял. */
    private boolean ragged;
    private int missing;

    @Nullable
    private Arena arena;
    @Nullable
    private List<BlockPos> falling;

    private Arena arena() {
        if (this.arena == null) {
            this.arena = new Arena(this.world, this.pos);
        }
        return this.arena;
    }

    public Arena arenaFor(EntityFluxColossus colossus) {
        return this.arena();
    }

    /** Сколько Искр видно на пьедестале. */
    public int sparks() {
        return this.sparks;
    }

    public boolean fighting() {
        return this.stage == WAKING || this.stage == FIGHT;
    }

    // ================= игрок =================

    public void touch(EntityPlayer player) {
        if (!this.arena().loaded() || !this.arena().built()) {
            say(player, "ruined");
        } else if (this.stage == SPENT) {
            say(player, "cooling", Math.max(1, (this.readyAt - this.world.getTotalWorldTime()
                    + DAY - 1) / DAY));
        } else if (this.fighting()) {
            say(player, "awake");
        } else if (this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            say(player, "peaceful");   // игроку там ничто не повредит, и бой не бой
        } else if (this.sparks < SPARKS && this.insert(player)) {
            if (this.sparks == SPARKS) {
                this.wake();
            }
        } else if (this.sparks > 0 && player.isSneaking()) {
            this.sparks--;
            this.sync();
            net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(player,
                    new ItemStack(UTItems.chargedSpark));
        } else if (this.sparks == SPARKS) {
            this.wake();
        } else {
            say(player, "sparks", SPARKS - this.sparks);
        }
    }

    private boolean insert(EntityPlayer player) {
        ItemStack held = player.getHeldItem(EnumHand.MAIN_HAND);
        if (held.getItem() != UTItems.chargedSpark) {
            return false;
        }
        if (!player.capabilities.isCreativeMode) {
            held.shrink(1);
        }
        this.sparks++;
        this.sound(UTSounds.teslaDischarge, 0.6F, 0.8F + 0.2F * this.sparks);
        this.sync();
        return true;
    }

    private static void say(EntityPlayer player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation(
                "unboundtech.message.rift." + key, args), true);
    }

    // ================= ход боя =================

    @Override
    public void update() {
        if (this.world.isRemote) {
            return;
        }
        this.ticks++;
        if (this.fighting()) {
            this.fight();
        } else if (this.ticks % 20 == 0 && this.world.isAnyPlayerWithinRangeAt(this.pos.getX(),
                this.pos.getY(), this.pos.getZ(), NOTICE) && this.arena().loaded()
                && this.arena().built()) {
            this.keep();
        }
    }

    /** Пока боя нет: всё ли на месте и не остыл ли пьедестал. */
    private void keep() {
        Arena at = this.arena();
        Rift rift = at.rift();
        if (this.stage == SPENT) {   // победа, одержанная ещё до появления карты Разломов
            RiftMap.of(this.world).mark(rift, true);
        }
        if (rift != null && rift.plain) {
            RiftBuilder.furnish(this.world, rift);
            RiftMap.of(this.world).markDirty();
        }
        if (this.stage == SPENT && this.world.getTotalWorldTime() >= this.readyAt) {
            this.stage = ASLEEP;
            this.settled = false;
            for (EntityPylonCore core : at.cores()) {
                if (core != null) {
                    core.setDead();   // новые катушки приходят с полным запасом
                }
            }
        }
        if (!this.settled) {
            this.settled = true;
            this.ragged = !at.repair(this.stage == ASLEEP);
            this.garrison(true);
            this.markDirty();
        } else if (this.ragged) {
            this.ragged = !at.repair(this.stage == ASLEEP);
        }
        EntityPylonCore[] cores = at.cores();
        for (int i = 0; i < cores.length; i++) {
            if (cores[i] == null) {
                this.world.spawnEntity(new EntityPylonCore(at, i, this.pos));
            }
        }
        if (this.stage == ASLEEP && this.colossus() == null) {
            this.world.spawnEntity(new EntityFluxColossus(at, this.pos));
        }
        for (EntityPlayer player : at.explorers()) {
            RiftMap.of(this.world).mark(at.rift(), false);
            ResearchManager.addResearch(player, UTResearch.DUNGEON_MECHANIST_RIFT);
        }
    }

    /** В преддверии прибираются двое сервиторов; собранные наспех замены ничего не роняют. */
    private void garrison(boolean stocked) {
        for (int i = this.arena().inhabitants(EntityMechanistServitor.class).size(); i < GARRISON; i++) {
            this.servitor(i == 0 ? -2.5 : 2.5, 29.0, stocked);
        }
    }

    public EntityMechanistServitor servitor(double x, double z, boolean stocked) {
        EntityMechanistServitor servitor = new EntityMechanistServitor(this.world);
        Vec3d at = this.arena().floor(x, z);
        servitor.setPositionAndRotation(at.x, at.y, at.z, x > 0 ? 90.0F : -90.0F, 0.0F);
        servitor.settle(this.pos);
        servitor.stock(stocked);
        this.world.spawnEntity(servitor);
        return servitor;
    }

    /** Колосс этой арены; лишних, если такие нашлись, убирает. */
    @Nullable
    private EntityFluxColossus colossus() {
        EntityFluxColossus found = null;
        for (EntityFluxColossus next : this.arena().inhabitants(EntityFluxColossus.class)) {
            if (!next.isEntityAlive()) {
                continue;   // прежний ещё падает
            } else if (found == null) {
                found = next;
            } else {
                next.setDead();
            }
        }
        return found;
    }

    private void wake() {
        this.keep();
        EntityFluxColossus colossus = this.colossus();
        if (colossus == null) {
            return;
        }
        for (EntityPylonCore core : this.arena().cores()) {
            if (core != null) {
                core.restore();
            }
        }
        this.arena().repair(true);
        this.falling = null;
        this.crumbled = 0;
        this.deserted = 0;
        this.missing = 0;
        this.ticks = 0;
        this.stage = WAKING;
        colossus.wake();
        this.sync();
        for (EntityPlayer player : this.arena().visitors()) {
            say(player, "waking");
        }
    }

    private void fight() {
        this.deserted = this.arena().visitors().isEmpty() ? this.deserted + 1 : 0;
        if (!this.arena().loaded()) {
            return;   // край арены выгружен; бой кончится, когда она загрузится вновь
        }
        EntityFluxColossus colossus = this.colossus();
        this.missing = colossus == null ? this.missing + 1 : 0;
        if (colossus == null && this.missing <= LOST) {
            return;
        }
        if (colossus == null || colossus.asleep() || this.deserted > PATIENCE
                || this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            this.lose(colossus);
            return;
        }
        if (this.stage == WAKING) {
            this.shedMound(colossus);
            if (this.ticks >= EntityFluxColossus.WAKE_TICKS) {
                this.stage = FIGHT;
                this.ticks = 0;
                this.sync();
            }
        } else if (colossus.inAgony() && colossus.isEntityAlive()) {
            this.collapse(colossus);
        }
    }

    /** Курган осыпается слой за слоем, пока Колосс из него встаёт. */
    private void shedMound(EntityFluxColossus colossus) {
        List<BlockPos> mound = this.arena().mound();
        int from = 40;
        int span = EntityFluxColossus.WAKE_TICKS - 60;
        int before = mound.size() * Math.max(0, Math.min(span, this.ticks - from - 1)) / span;
        int now = mound.size() * Math.max(0, Math.min(span, this.ticks - from)) / span;
        for (BlockPos at : mound.subList(before, now)) {
            if (this.world.getBlockState(at).getBlock() == UTBlocks.riftScrap) {
                this.world.destroyBlock(at, false);
            }
        }
        if (this.ticks % 40 == 0) {
            colossus.playSound(SoundEvents.ENTITY_IRONGOLEM_STEP, 2.0F, 0.5F);
        }
    }

    // ================= обвал =================

    private List<BlockPos> ceiling() {
        List<BlockPos> cells = new ArrayList<>();
        List<double[]> order = new ArrayList<>();
        Random random = new Random(this.pos.toLong());
        for (int x = -RiftPlan.RADIUS; x <= RiftPlan.RADIUS; x++) {
            for (int z = -RiftPlan.RADIUS; z <= RiftPlan.RADIUS; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r >= SAFE_CORE && RiftPlan.at(x, 1, z) == RiftPlan.Cell.AIR
                        || r >= SAFE_CORE && RiftPlan.at(x, 1, z) == RiftPlan.Cell.SCRAP) {
                    order.add(new double[]{r + random.nextGaussian(), x, z, RiftPlan.ceiling(r) + 1});
                }
            }
        }
        order.sort(Comparator.comparingDouble(next -> -next[0]));
        for (double[] next : order) {
            cells.add(this.arena().at((int) next[1], (int) next[3], (int) next[2]));
        }
        return cells;
    }

    private void collapse(EntityFluxColossus colossus) {
        if (this.falling == null) {
            this.falling = this.ceiling();
            this.ticks = Math.max(0, this.crumbled * COLLAPSE / this.falling.size());
        }
        int due = Math.min(this.falling.size(), this.falling.size() * this.ticks / COLLAPSE);
        for (; this.crumbled < due; this.crumbled++) {
            BlockPos from = this.falling.get(this.crumbled);
            this.drop(from, true);
            int ahead = this.crumbled + this.falling.size() * 30 / COLLAPSE;
            if (ahead < this.falling.size()) {
                this.dust(this.falling.get(ahead));   // за полторы секунды сыплется пыль
            }
            if (this.crumbled >= 24) {   // второй камень ложится на первый
                this.drop(this.falling.get(this.crumbled - 24), false);
            }
        }
        if (this.ticks % 60 == 0) {
            this.world.playSound(null, this.pos, SoundEvents.ENTITY_GENERIC_EXPLODE,
                    SoundCategory.BLOCKS, 0.7F, 0.4F);
        }
        if (this.ticks > COLLAPSE + LAST_CHANCE) {
            this.lose(colossus);
        }
    }

    private void drop(BlockPos from, boolean first) {
        IBlockState brick = unboundtech.common.rift.RiftDress.brick(this.world, this.pos);
        if (first && !BlockRift.isRubble(this.world, from)) {
            return;   // этот кусок потолка игрок уже вынул
        }
        EntityFallingBlock stone = new EntityFallingBlock(this.world, from.getX() + 0.5,
                from.getY(), from.getZ() + 0.5, brick);
        NBTTagCompound tag = stone.writeToNBT(new NBTTagCompound());
        tag.setBoolean("HurtEntities", true);
        tag.setFloat("FallHurtAmount", 1.0F);
        tag.setInteger("FallHurtMax", 8);
        tag.setBoolean("DropItem", false);
        tag.setInteger("Time", first ? 0 : 1);
        stone.readFromNBT(tag);
        this.world.spawnEntity(stone);
    }

    private void dust(BlockPos from) {
        ((WorldServer) this.world).spawnParticle(EnumParticleTypes.BLOCK_DUST, from.getX() + 0.5,
                from.getY() - 0.1, from.getZ() + 0.5, 6, 0.3, 0.0, 0.3, 0.02,
                net.minecraft.block.Block.getStateId(
                        unboundtech.common.rift.RiftDress.brick(this.world, this.pos)));
    }

    // ================= исход =================

    private void lose(@Nullable EntityFluxColossus colossus) {
        if (colossus != null) {
            colossus.sleep();
        }
        this.stage = ASLEEP;
        this.tidy(true);
    }

    /** Колосс убит: Искры сгорели, пьедестал остывает. */
    public void won(EntityFluxColossus colossus) {
        this.sparks = 0;
        this.stage = SPENT;
        this.readyAt = this.world.getTotalWorldTime() + (long) UTConfig.riftCooldownDays * DAY;
        RiftMap.of(this.world).mark(this.arena().rift(), true);
        for (EntityPlayer player : this.arena().visitors()) {
            ResearchManager.addResearch(player, UTResearch.DUNGEON_MECHANIST_RIFT);
            ResearchManager.addResearch(player, "@" + UTResearch.BOSS_FLUX_COLOSSUS);
        }
        this.tidy(false);
    }

    /** Снимает следы боя. Шунты возвращаются владельцу: они лежат у своих пилонов. */
    private void tidy(boolean mound) {
        Arena at = this.arena();
        this.falling = null;
        this.crumbled = 0;
        this.ticks = 0;
        for (EntityMechanistServitor servitor : at.inhabitants(EntityMechanistServitor.class)) {
            servitor.setDead();
        }
        for (EntityFluxPuddle puddle : at.inhabitants(EntityFluxPuddle.class)) {
            puddle.setDead();
        }
        for (EntityFallingBlock stone : at.inhabitants(EntityFallingBlock.class)) {
            stone.setDead();
        }
        for (EntityPylonCore core : at.cores()) {
            if (core != null) {
                core.releaseShunt();
                if (mound) {
                    core.restore();
                } else {
                    core.burnOut();
                }
            }
        }
        this.ragged = !at.repair(mound);
        if (mound) {
            this.garrison(false);
        }
        this.sync();
    }

    /** Вещь, которую нельзя потерять, пока игрок бежит обратно: лежит бессрочно. */
    public static void leave(World world, Vec3d at, ItemStack stack) {
        EntityItem item = new EntityItem(world, at.x, at.y, at.z, stack);
        NBTTagCompound tag = item.writeToNBT(new NBTTagCompound());
        tag.setShort("Age", Short.MIN_VALUE);
        item.readFromNBT(tag);
        item.motionX = item.motionZ = 0.0;
        item.setDefaultPickupDelay();
        world.spawnEntity(item);
    }

    private void sound(net.minecraft.util.SoundEvent sound, float volume, float pitch) {
        this.world.playSound(null, this.pos, sound, SoundCategory.BLOCKS, volume, pitch);
    }

    // ================= хранение =================

    private void sync() {
        this.markDirty();
        IBlockState state = this.world.getBlockState(this.pos);
        this.world.notifyBlockUpdate(this.pos, state, state, 2);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("Stage", this.stage);
        tag.setInteger("Sparks", this.sparks);
        tag.setLong("ReadyAt", this.readyAt);
        tag.setBoolean("Settled", this.settled);
        return tag;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.stage = tag.getInteger("Stage");
        this.sparks = tag.getInteger("Sparks");
        this.readyAt = tag.getLong("ReadyAt");
        this.settled = tag.getBoolean("Settled");
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return this.writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 0, this.getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity packet) {
        this.readFromNBT(packet.getNbtCompound());
    }
}
