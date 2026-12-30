package unboundtech.common.rift;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import unboundtech.common.UTBlocks;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.blocks.BlockRiftBreaker;
import unboundtech.common.blocks.BlockRiftDevice;
import unboundtech.common.blocks.BlockRiftFacing;
import unboundtech.common.blocks.BlockRiftShutter;
import unboundtech.common.entities.SparkArc;

/**
 * Питание затвора (`docs/design/rift_halls.md` §4): два генератора, потом четыре
 * рубильника в порядке со схемы. Живёт вместе с Разломом, поэтому перезапуск
 * сервера начатого не сбрасывает.
 */
public final class HallPower {

    private static final int BREAKERS = 4;
    private static final float SHOCK = 6.0F;
    private static final double SHOCK_RANGE = 5.0;
    private static final DamageSource SHORT_CIRCUIT =
            new DamageSource("unboundtech.short_circuit").setDamageBypassesArmor();

    private final Rift rift;
    private HallPlan plan;
    /** Какие генераторы работают и сколько рубильников опущено верно. */
    private final boolean[] running = new boolean[2];
    private int step;

    HallPower(Rift rift) {
        this.rift = rift;
    }

    public HallPlan plan() {
        if (this.plan == null) {
            this.plan = new HallPlan(this.rift.origin.toLong(), this.rift.kind, this.rift.plan);
        }
        return this.plan;
    }

    private boolean live() {
        return this.running[0] && this.running[1];
    }

    private boolean open() {
        return this.step >= BREAKERS;
    }

    /** Чертёж ярусов Разлома, которому принадлежит этот блок. */
    @Nullable
    private static HallPower at(World world, BlockPos pos, RiftPlan.Cell cell) {
        for (Rift rift : RiftMap.of(world).all()) {
            if (rift.power != null && rift.touches(pos.getX(), pos.getZ(), pos.getX(), pos.getZ())) {
                HallPlan.Piece piece = rift.power.piece(pos);
                if (piece != null && piece.cell == cell) {
                    return rift.power;
                }
            }
        }
        return null;
    }

    private HallPlan.Piece piece(BlockPos pos) {
        BlockPos at = pos.subtract(this.rift.origin);
        return this.plan().piece(at.getX(), at.getY(), at.getZ());
    }

    private static void say(EntityPlayer player, String key) {
        player.sendStatusMessage(new TextComponentTranslation("unboundtech.message.halls." + key), true);
    }

    private static void sound(World world, BlockPos pos, SoundEvent sound, float volume, float pitch) {
        world.playSound(null, pos, sound, SoundCategory.BLOCKS, volume, pitch);
    }

    // ================= генераторы =================

    public static void crank(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        int stage = state.getValue(BlockRiftDevice.STAGE);
        HallPower power = at(world, pos, RiftPlan.Cell.GENERATOR);
        if (stage == BlockRiftDevice.RUNNING) {
            say(player, "running");
            // После падения сервера блок мог записаться, а Разлом нет: сверяемся с блоком.
            if (power != null && !power.running[power.piece(pos).index]) {
                power.start(world, pos);
            }
            return;
        }
        if (stage == BlockRiftDevice.BLOWN) {
            ItemStack fuse = player.getHeldItemMainhand();
            if (fuse.getItem() != UTItems.mechanistFuse) {
                fuse = player.getHeldItemOffhand();
            }
            if (fuse.getItem() != UTItems.mechanistFuse) {
                say(player, "blown");
                sound(world, pos, SoundEvents.BLOCK_LEVER_CLICK, 0.6F, 0.6F);
                return;
            }
            if (!player.capabilities.isCreativeMode) {
                fuse.shrink(1);
            }
        }
        world.setBlockState(pos, state.withProperty(BlockRiftDevice.STAGE, BlockRiftDevice.RUNNING), 3);
        sound(world, pos, UTSounds.colossusCharge, 0.8F, 1.5F);
        sound(world, pos, SoundEvents.BLOCK_PISTON_EXTEND, 1.0F, 0.6F);
        if (power != null) {
            power.start(world, pos);
            say(player, power.live() ? "live" : "half");
        }
    }

    private void start(World world, BlockPos pos) {
        this.running[this.piece(pos).index] = true;
        RiftMap.of(world).markDirty();
        if (this.live() && !this.open()) {
            this.breakers(world);
        }
    }

    /** Ходит ли игрок по ярусам этого Разлома. */
    boolean holds(Entity entity) {
        BlockPos at = new BlockPos(entity).subtract(this.rift.origin);
        return this.plan().at(at.getX(), at.getY(), at.getZ()) != null;
    }

    // ================= щит =================

    public static void flip(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        HallPower power = at(world, pos, RiftPlan.Cell.BREAKER);
        if (power == null || !power.live()) {
            say(player, "dead");
            sound(world, pos, SoundEvents.BLOCK_LEVER_CLICK, 0.6F, 0.6F);
            return;
        }
        if (state.getValue(BlockRiftBreaker.DOWN) || power.open()) {
            return;
        }
        if (state.getValue(BlockRiftBreaker.SIGN) != power.plan().turn(power.step)) {
            power.step = 0;
            power.breakers(world);
            power.shock(world, pos);
            say(player, "wrong");
        } else {
            power.step++;
            world.setBlockState(pos, state.withProperty(BlockRiftBreaker.DOWN, true), 3);
            sound(world, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 1.0F, 0.7F + 0.12F * power.step);
            if (power.open()) {
                power.release(world);
                say(player, "open");
            }
        }
        RiftMap.of(world).markDirty();
    }

    /** Ставит все рубильники как положено: лампы по напряжению, ручки по счёту. */
    private void breakers(World world) {
        for (HallPlan.Piece piece : this.plan().pieces()) {
            if (piece.cell == RiftPlan.Cell.BREAKER) {
                BlockPos pos = this.rift.origin.add(piece.x, piece.y, piece.z);
                if (world.getBlockState(pos).getBlock() == UTBlocks.riftBreaker) {
                    world.setBlockState(pos, UTBlocks.riftBreaker.getDefaultState()
                            .withProperty(BlockRiftBreaker.SIGN, piece.index)
                            .withProperty(BlockRiftBreaker.LIVE, this.live()), 3);
                }
            }
        }
    }

    private void shock(World world, BlockPos pos) {
        EnumFacing out = this.piece(pos).side;
        Vec3d from = new Vec3d(pos).add(0.5 + out.getXOffset() * 0.7, 0.5, 0.5 + out.getZOffset() * 0.7);
        for (EntityLivingBase near : world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(pos).grow(SHOCK_RANGE))) {
            Vec3d to = SparkArc.middle(near);
            if (near.isEntityAlive() && from.distanceTo(to) <= SHOCK_RANGE
                    && world.rayTraceBlocks(from, to, false, true, false) == null
                    && near.attackEntityFrom(SHORT_CIRCUIT, SHOCK)) {
                SparkArc.flash(world, from, to);
            }
        }
        sound(world, pos, UTSounds.teslaDischarge, 1.2F, 0.8F);
    }

    /** Затвор уходит в пол, ячейка архива отпирается. */
    private void release(World world) {
        BlockPos middle = this.rift.origin.add(0, 2, HallPlan.SHUTTER_Z);
        for (int x = -2; x <= 2; x++) {
            for (int y = 1; y <= HallPlan.SHUTTER_TOP; y++) {
                BlockPos pos = this.rift.origin.add(x, y, HallPlan.SHUTTER_Z);
                if (world.getBlockState(pos).getBlock() == UTBlocks.riftShutter) {
                    ((BlockRiftShutter) UTBlocks.riftShutter).sink(world, pos, HallPlan.SHUTTER_TOP - y);
                }
            }
        }
        for (HallPlan.Piece piece : this.plan().pieces()) {
            if (piece.cell == RiftPlan.Cell.LOCKER) {
                BlockPos pos = this.rift.origin.add(piece.x, piece.y, piece.z);
                IBlockState state = world.getBlockState(pos);
                if (state.getBlock() == UTBlocks.riftLocker) {
                    world.setBlockState(pos, state.withProperty(BlockRiftDevice.STAGE,
                            BlockRiftDevice.READY), 3);
                    sound(world, pos, SoundEvents.BLOCK_IRON_DOOR_OPEN, 1.0F, 0.6F);
                }
            }
        }
        sound(world, middle, UTSounds.colossusSlam, 1.2F, 0.7F);
    }

    // ================= архив =================

    public static void unlock(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        int stage = state.getValue(BlockRiftDevice.STAGE);
        if (stage != BlockRiftDevice.READY) {
            say(player, stage == BlockRiftDevice.EMPTY ? "empty" : "locked");
            sound(world, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE, 0.6F, 0.6F);
            return;
        }
        world.setBlockState(pos, state.withProperty(BlockRiftDevice.STAGE, BlockRiftDevice.EMPTY), 3);
        List<ItemStack> loot = world.getLootTableManager().getLootTableFromLocation(RiftLoot.ARCHIVE)
                .generateLootForPools(world.rand, new LootContext.Builder((WorldServer) world)
                        .withLuck(player.getLuck()).withPlayer(player).build());
        EnumFacing out = state.getValue(BlockRiftFacing.FACING);
        for (ItemStack stack : loot) {
            EntityItem drop = new EntityItem(world, pos.getX() + 0.5 + out.getXOffset() * 0.8,
                    pos.getY() + 0.6, pos.getZ() + 0.5 + out.getZOffset() * 0.8, stack);
            drop.motionX = out.getXOffset() * 0.06 + world.rand.nextGaussian() * 0.03;
            drop.motionZ = out.getZOffset() * 0.06 + world.rand.nextGaussian() * 0.03;
            drop.motionY = 0.2;
            drop.setDefaultPickupDelay();
            world.spawnEntity(drop);
        }
        sound(world, pos, SoundEvents.BLOCK_ENDERCHEST_OPEN, 1.0F, 0.8F);
    }

    // ================= память =================

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("First", this.running[0]);
        tag.setBoolean("Second", this.running[1]);
        tag.setInteger("Step", this.step);
        return tag;
    }

    void read(NBTTagCompound tag) {
        this.running[0] = tag.getBoolean("First");
        this.running[1] = tag.getBoolean("Second");
        this.step = tag.getInteger("Step");
    }
}
