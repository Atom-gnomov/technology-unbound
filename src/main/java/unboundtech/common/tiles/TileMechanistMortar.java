package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.UTSpawnerTagger;
import unboundtech.common.entities.EntityMortarShell;
import unboundtech.common.gui.IMachineButtons;
import unboundtech.common.gui.MachineSlots;
import unboundtech.common.items.ItemCartridge;

/**
 * Мортира Механистов (`mechanist_mortar.md`).
 *
 * <p>Снаряд летит навесом, и перед каждым выстрелом мортира просчитывает дугу
 * до точки по тем же правилам, по которым он полетит: от пологой к крутой, и
 * берёт первую, на пути которой нет блоков. Не нашлось ни одной, значит, цель
 * закрыта, и патроны остаются в коробе.
 *
 * <p>Авто-режим раз в секунду бьёт по самому плотному скоплению врагов и ранит
 * только их. Врага определяют три правила §4.1: чудовище или тот, кто охотится
 * на игрока; скот никогда; игроки только в третьем режиме и кроме хозяина.
 * Порождения спаунера не в счёт.
 *
 * <p>Ручной режим: игрок берёт наводку, ствол идёт за его взглядом, на земле
 * горит круг поражения, взмах руки стреляет. Взмах сервер видит и так, поэтому
 * своего сетевого канала наводке не нужно.
 */
public class TileMechanistMortar extends TileMachine implements ITickable, IMachineButtons {

    public static final int MODE_MANUAL = 0;
    public static final int MODE_AUTO = 1;
    public static final int MODE_AUTO_PVP = 2;
    /** Кнопка «взять наводку» идёт после трёх режимов. */
    public static final int BUTTON_AIM = 3;

    /** §5. */
    public static final double CAPACITY = 20_000.0;
    private static final int TIER = 2;   // MV
    public static final int EU_PER_SHOT = 500;
    public static final int MANUAL_COOLDOWN = 60;
    public static final int AUTO_COOLDOWN = 120;
    public static final int AUTO_RANGE = 32;
    private static final int MANUAL_RANGE = 128;
    private static final int MANUAL_AMMO = 1;
    private static final int AUTO_AMMO = 2;
    private static final int CLEARANCE = 3;

    /** Начальные скорости вверх, от пологой дуги к крутой. */
    private static final double[] ARCS = {0.75, 1.1, 1.6, 2.0, 2.4};
    private static final double AIR_DRAG = 0.99;
    private static final int MAX_FLIGHT = 180;
    private static final double MUZZLE = 1.6;
    /** Ближе снаряд накрыл бы и саму мортиру с наводчиком. */
    private static final double MIN_RANGE = EntityMortarShell.BLAST_RADIUS + 2;
    /** Насколько раньше расчётной точки снаряд может задеть землю. */
    private static final double MISS_ALLOWED = 2.0;
    /** Рывки и отбрасывание в упреждение не идут. */
    private static final double MAX_STEP = 0.35;

    private static final int WATCH_PERIOD = 20;
    /** По скольким скоплениям искать открытую дугу за один осмотр. */
    private static final int TRIES = 6;
    private static final float REST_PITCH = 80.0F;

    /** На сколько блоков наводчик может отойти от мортиры. */
    private static final double GUNNER_REACH = 6.0;
    /** Взмах, которым наводку взяли, выстрелом не считается. */
    private static final int AIM_DELAY = 8;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    private final MachineSlots ammo = new MachineSlots(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof ItemCartridge;
        }

        @Override
        protected void onContentsChanged(int slot) {
            TileMechanistMortar.this.sync();
        }
    };

    private final IItemHandler pipes = this.ammo.forPipes(-1);

    private int mode = MODE_MANUAL;
    private int cooldown;
    private int counter;
    @Nullable
    private UUID owner;

    /** Чем кончился последний осмотр: 0 — врагов нет, 1 — закрыты, 2 — есть в кого стрелять. */
    private int sight;
    private final Map<UUID, Vec3d> seenPlayers = new HashMap<>();

    @Nullable
    private EntityPlayer gunner;
    private int aimTicks;
    private boolean armWasMoving;
    private boolean stoodUp;

    /** Углы ствола для TESR (градусы). */
    private float aimYaw;
    private float aimPitch = REST_PITCH;
    /** Клиентская интерполяция TESR. */
    public float clientYaw;
    public float clientPitch = REST_PITCH;
    public long lastShotTime = -100;

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote) {
            return;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        if (this.gunner != null) {
            this.followGunner();
        } else if (this.mode != MODE_MANUAL && ++this.counter % WATCH_PERIOD == 0) {
            this.watch();
        }
    }

    // ================= баллистика =================

    /** Просчитанный выстрел: скорость вылета и точка падения. */
    private static final class Shot {
        final Vec3d speed;
        final Vec3d impact;

        Shot(Vec3d speed, Vec3d impact) {
            this.speed = speed;
            this.impact = impact;
        }
    }

    private Vec3d muzzle() {
        return new Vec3d(this.pos.getX() + 0.5, this.pos.getY() + MUZZLE, this.pos.getZ() + 0.5);
    }

    /**
     * Дуга до цели, которая движется с постоянной скоростью.
     *
     * @param step сдвиг цели за тик
     * @return null, если далеко или путь закрыт
     */
    @Nullable
    private Shot solve(Vec3d target, Vec3d step) {
        Vec3d muzzle = this.muzzle();
        double height = target.y - muzzle.y;
        for (double rise : ARCS) {
            // Порядок действий как у EntityThrowable: сдвиг, сопротивление, тяжесть.
            // path — путь по горизонтали при начальной скорости 1.
            int flight = 0;
            double path = 0;
            double y = 0;
            double top = 0;
            double up = rise;
            double slow = 1;
            do {
                y += up;
                top = Math.max(top, y);
                path += slow;
                up = up * AIR_DRAG - EntityMortarShell.GRAVITY;
                slow *= AIR_DRAG;
                flight++;
            } while ((up > 0 || y > height) && flight < MAX_FLIGHT);
            Vec3d impact = target.add(step.x * flight, 0, step.z * flight);
            double dx = impact.x - muzzle.x;
            double dz = impact.z - muzzle.z;
            double flat = Math.sqrt(dx * dx + dz * dz) / path;
            // Ниже 45 градусов это уже пушка, а не мортира.
            if (top <= height || flat > rise) {
                continue;
            }
            Vec3d speed = new Vec3d(dx / path, rise, dz / path);
            if (this.moves(muzzle) && this.moves(impact) && this.isOpen(muzzle, speed, impact, flight)) {
                return new Shot(speed, impact);
            }
        }
        return null;
    }

    /** Движутся ли здесь сущности: мир оживляет их, только если прогружен на 32 блока вокруг. */
    private boolean moves(Vec3d at) {
        BlockPos block = new BlockPos(at);
        return this.world.getPersistentChunks().containsKey(new ChunkPos(block))
                || this.world.isAreaLoaded(block, 32);
    }

    /** Долетит ли снаряд до точки, ни во что не врезавшись по дороге. */
    private boolean isOpen(Vec3d from, Vec3d speed, Vec3d impact, int flight) {
        for (int i = 0; i < flight; i++) {
            Vec3d to = from.add(speed);
            if (!this.world.isBlockLoaded(new BlockPos(to))) {
                return false;
            }
            RayTraceResult hit = this.world.rayTraceBlocks(from, to);
            if (hit != null) {
                return hit.hitVec.distanceTo(impact) <= MISS_ALLOWED;
            }
            speed = new Vec3d(speed.x * AIR_DRAG, speed.y * AIR_DRAG - EntityMortarShell.GRAVITY,
                    speed.z * AIR_DRAG);
            from = to;
        }
        return true;
    }

    // ================= авто-режим =================

    /** Раз в секунду: осмотреться и, если орудие готово, ударить. */
    private void watch() {
        List<EntityLivingBase> foes = this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(this.pos).grow(AUTO_RANGE),
                e -> e.isEntityAlive() && isFoe(e, this.mode, this.owner)
                        && e.getDistanceSqToCenter(this.pos) <= AUTO_RANGE * AUTO_RANGE);
        Shot shot = foes.isEmpty() || !this.hasClearance() ? null : this.pickShot(foes);
        this.sight = foes.isEmpty() ? 0 : shot == null ? 1 : 2;
        this.rememberPlayers(foes);
        if (shot != null && this.cooldown <= 0 && this.isLoaded()) {
            this.fire(shot, null);
        } else if (shot == null && this.cooldown <= 0 && this.aimPitch != REST_PITCH) {
            this.aimPitch = REST_PITCH;   // §8: покой — ствол вверх
            this.sync();
        }
    }

    /** Самое плотное скопление, до которого есть открытая дуга; при равенстве ближнее. */
    @Nullable
    private Shot pickShot(List<EntityLivingBase> foes) {
        double radiusSq = EntityMortarShell.BLAST_RADIUS * EntityMortarShell.BLAST_RADIUS;
        Map<EntityLivingBase, Integer> crowd = new HashMap<>();
        for (EntityLivingBase foe : foes) {
            int near = 0;
            for (EntityLivingBase other : foes) {
                if (foe.getDistanceSq(other) <= radiusSq) {
                    near++;
                }
            }
            crowd.put(foe, near);
        }
        foes.sort(Comparator.<EntityLivingBase>comparingInt(e -> -crowd.get(e))
                .thenComparingDouble(e -> e.getDistanceSqToCenter(this.pos)));
        for (EntityLivingBase foe : foes.subList(0, Math.min(TRIES, foes.size()))) {
            Shot shot = this.solve(foe.getPositionVector(), this.stepOf(foe));
            if (shot != null) {
                return shot;
            }
        }
        return null;
    }

    /**
     * Сдвиг за тик. У моба берётся пройденный путь: motionX/Z к этому моменту
     * уже погашены трением почти вдвое. У игрока на сервере прошлая позиция
     * всегда равна текущей, поэтому его мортира помнит сама.
     */
    private Vec3d stepOf(EntityLivingBase foe) {
        double x = foe.posX - foe.prevPosX;
        double z = foe.posZ - foe.prevPosZ;
        if (foe instanceof EntityPlayer) {
            Vec3d was = this.seenPlayers.get(foe.getUniqueID());
            x = was == null ? 0 : (foe.posX - was.x) / WATCH_PERIOD;
            z = was == null ? 0 : (foe.posZ - was.z) / WATCH_PERIOD;
        }
        return new Vec3d(MathHelper.clamp(x, -MAX_STEP, MAX_STEP), 0,
                MathHelper.clamp(z, -MAX_STEP, MAX_STEP));
    }

    private void rememberPlayers(List<EntityLivingBase> foes) {
        this.seenPlayers.clear();
        for (EntityLivingBase foe : foes) {
            if (foe instanceof EntityPlayer) {
                this.seenPlayers.put(foe.getUniqueID(), foe.getPositionVector());
            }
        }
    }

    /** Кого авто-режим считает врагом; по этому же правилу снаряд ранит. */
    public static boolean isFoe(EntityLivingBase e, int mode, @Nullable UUID owner) {
        if (e.getEntityData().getBoolean(UTSpawnerTagger.TAG)) {
            return false;
        }
        if (e instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) e;
            return mode == MODE_AUTO_PVP && !player.isCreative() && !player.isSpectator()
                    && !player.getUniqueID().equals(owner) && player.world.getMinecraftServer() != null
                    && player.world.getMinecraftServer().isPVPEnabled();
        }
        if (e instanceof IEntityOwnable && ((IEntityOwnable) e).getOwnerId() != null) {
            return false;   // §10: прирученные не цели, даже когда дерутся
        }
        if (e instanceof EntityEnderman || e instanceof EntityDragon) {
            return false;   // один телепортируется от снаряда, другому взрыв нипочём
        }
        return e instanceof IMob || e instanceof EntityLiving && !(e instanceof EntityGolem)
                && ((EntityLiving) e).getAttackTarget() instanceof EntityPlayer;
    }

    // ================= ручная наводка =================

    /** Игрок берёт наводку на себя; только в ручном режиме. */
    public boolean takeAim(EntityPlayer player) {
        if (this.mode != MODE_MANUAL) {
            return false;
        }
        if (this.gunner != null && this.gunner != player) {
            this.gunner.sendStatusMessage(this.say(TextFormatting.YELLOW, "aim_taken"), true);
        }
        this.gunner = player;
        this.holdFire();
        this.stoodUp = !player.isSneaking();
        return true;
    }

    /** Взмах руки, которым игрок взял наводку или доложил патроны, ещё не выстрел. */
    public void holdFire() {
        this.aimTicks = 0;
        this.armWasMoving = true;
    }

    public boolean isAimedBy(EntityPlayer player) {
        return this.gunner == player;
    }

    private void followGunner() {
        EntityPlayer player = this.gunner;
        this.aimTicks++;
        this.stoodUp |= !player.isSneaking();
        if (this.mode != MODE_MANUAL || !player.isEntityAlive() || player.world != this.world
                || !this.world.playerEntities.contains(player)
                || player.getDistanceSqToCenter(this.pos) > GUNNER_REACH * GUNNER_REACH
                || this.stoodUp && player.isSneaking()) {
            this.gunner = null;
            this.aimPitch = REST_PITCH;
            this.sync();
            player.sendStatusMessage(this.say(TextFormatting.GRAY, "aim_released"), true);
            return;
        }
        boolean swung = player.isSwingInProgress && !this.armWasMoving && this.aimTicks > AIM_DELAY;
        this.armWasMoving = player.isSwingInProgress;
        if (!swung && this.aimTicks % 4 != 0) {
            return;
        }
        Vec3d point = this.lookedAt(player);
        boolean close = point != null && point.distanceTo(this.muzzle()) < MIN_RANGE;
        Shot shot = point == null || close ? null : this.solve(point, Vec3d.ZERO);
        boolean ready = shot != null && this.cooldown <= 0 && this.hasClearance() && this.isLoaded();
        if (shot != null) {
            this.point(shot);
            this.drawCircle(player, shot.impact, ready);
        }
        if (swung && ready) {
            this.fire(shot, player);
        }
        if (swung || this.aimTicks % 20 == 4) {
            player.sendStatusMessage(this.aimMessage(point, close, shot), true);
        }
    }

    private ITextComponent aimMessage(@Nullable Vec3d point, boolean close, @Nullable Shot shot) {
        int state = this.state();
        if (state != WORKING) {
            return this.status();
        }
        if (point == null) {
            return this.say(TextFormatting.YELLOW, "aim_far");
        }
        if (shot == null) {
            return this.say(TextFormatting.RED, close ? "aim_close" : "aim_blocked");
        }
        return this.say(TextFormatting.GREEN, "aim_ready",
                (int) Math.round(point.distanceTo(this.muzzle())), this.shells().getCount());
    }

    /** Точка, на которую смотрит игрок; null, если там небо или незагруженный мир. */
    @Nullable
    private Vec3d lookedAt(EntityPlayer player) {
        Vec3d from = player.getPositionEyes(1.0F);
        Vec3d look = player.getLookVec();
        Vec3d piece = look.scale(8);
        for (int i = 0; i < MANUAL_RANGE / 8; i++) {
            Vec3d to = from.add(piece);
            if (!this.moves(to)) {
                return null;
            }
            RayTraceResult hit = this.world.rayTraceBlocks(from, to, false, true, false);
            if (hit != null && hit.getBlockPos().equals(this.pos)) {
                // Наводчик стоит за орудием: смотрим сквозь него.
                hit = this.world.rayTraceBlocks(hit.hitVec.add(look.scale(1.8)), to, false, true, false);
            }
            if (hit != null) {
                return hit.hitVec;
            }
            from = to;
        }
        return null;
    }

    /** Круг поражения на земле и столбик над его серединой, заметный издали; видит только наводчик. */
    private void drawCircle(EntityPlayer player, Vec3d center, boolean ready) {
        if (!(player instanceof EntityPlayerMP)) {
            return;
        }
        int points = 20;
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            double x = center.x + EntityMortarShell.BLAST_RADIUS * Math.cos(angle);
            double z = center.z + EntityMortarShell.BLAST_RADIUS * Math.sin(angle);
            this.dust(player, x, this.groundNear(x, center.y, z) + 0.15, z, ready);
        }
        for (int i = 0; i < 6; i++) {
            this.dust(player, center.x, center.y + 0.3 + 0.5 * i, center.z, ready);
        }
    }

    private void dust(EntityPlayer player, double x, double y, double z, boolean ready) {
        // Счётчик 0 превращает разброс в цвет пыли.
        ((WorldServer) this.world).spawnParticle((EntityPlayerMP) player,
                EnumParticleTypes.REDSTONE, true, x, y, z,
                0, ready ? 0.25 : 1.0, ready ? 1.0 : 0.35, 0.15, 1.0);
    }

    /** Верх земли рядом с заданной высотой: на склоне круг ложится по рельефу. */
    private double groundNear(double x, double y, double z) {
        BlockPos at = new BlockPos(x, y + 3, z);
        for (int i = 0; i < 7; i++, at = at.down()) {
            AxisAlignedBB box = this.world.getBlockState(at).getCollisionBoundingBox(this.world, at);
            if (box != null) {
                return at.getY() + box.maxY;
            }
        }
        return y;
    }

    // ================= выстрел =================

    private void fire(Shot shot, @Nullable EntityPlayer player) {
        this.point(shot);
        EntityMortarShell shell = player != null
                ? new EntityMortarShell(this.world, player, this.shellType())
                : new EntityMortarShell(this.world, this.shellType(), this.mode, this.owner);
        Vec3d muzzle = this.muzzle();
        shell.setPosition(muzzle.x, muzzle.y, muzzle.z);
        shell.motionX = shot.speed.x;
        shell.motionY = shot.speed.y;
        shell.motionZ = shot.speed.z;
        this.world.spawnEntity(shell);

        this.sink.useEnergy(EU_PER_SHOT);
        this.ammo.extractItem(0, this.ammoPerShot(), false);
        this.cooldown = this.cooldownTicks();
        this.lastShotTime = this.world.getTotalWorldTime();
        this.sync();

        WorldServer ws = (WorldServer) this.world;
        ws.spawnParticle(EnumParticleTypes.FLAME,
                muzzle.x, muzzle.y + 0.2, muzzle.z, 5, 0.15, 0.1, 0.15, 0.02);
        ws.spawnParticle(EnumParticleTypes.SMOKE_LARGE,
                muzzle.x, muzzle.y + 0.2, muzzle.z, 8, 0.25, 0.15, 0.25, 0.01);
        ws.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL,
                muzzle.x, muzzle.y + 0.4, muzzle.z, 1, 0.0, 0.0, 0.0, 0.0);
        this.world.playSound(null, muzzle.x, muzzle.y, muzzle.z,
                UTSounds.mortarFire, SoundCategory.BLOCKS, 1.5F, 0.5F);
    }

    /** Поворачивает ствол по направлению вылета. */
    private void point(Shot shot) {
        double flat = Math.sqrt(shot.speed.x * shot.speed.x + shot.speed.z * shot.speed.z);
        float yaw = (float) Math.toDegrees(MathHelper.atan2(shot.speed.z, shot.speed.x)) - 90.0F;
        float pitch = (float) Math.toDegrees(MathHelper.atan2(shot.speed.y, flat));
        if (Math.abs(yaw - this.aimYaw) > 1 || Math.abs(pitch - this.aimPitch) > 1) {
            this.aimYaw = yaw;
            this.aimPitch = pitch;
            this.sync();
        }
    }

    private int ammoPerShot() {
        return this.mode == MODE_MANUAL ? MANUAL_AMMO : AUTO_AMMO;
    }

    private int cooldownTicks() {
        return this.mode == MODE_MANUAL ? MANUAL_COOLDOWN : AUTO_COOLDOWN;
    }

    private ItemStack shells() {
        return this.ammo.getStackInSlot(0);
    }

    private int shellType() {
        return ((ItemCartridge) this.shells().getItem()).bulletType;
    }

    /** Есть заряд и патроны на выстрел. */
    private boolean isLoaded() {
        return this.ammo.isItemValid(0, this.shells())
                && this.shells().getCount() >= this.ammoPerShot()
                && this.sink.canUseEnergy(EU_PER_SHOT);
    }

    private boolean hasClearance() {
        for (int i = 1; i <= CLEARANCE; i++) {
            if (!this.world.isAirBlock(this.pos.up(i))) {
                return false;
            }
        }
        return true;
    }

    /** Щели светятся, только когда есть чем стрелять. */
    public boolean ventsLit() {
        return this.isLoaded();
    }

    public int cycleMode(@Nullable EntityPlayer player) {
        this.adopt(player);
        this.setMode((this.mode + 1) % 3);
        return this.mode;
    }

    /** У мортир из прежних версий хозяина нет: им станет первый, кто сменит режим. */
    private void adopt(@Nullable EntityPlayer player) {
        if (this.owner == null && player != null) {
            this.setOwner(player);
        }
    }

    private void setMode(int mode) {
        if (this.mode != mode) {
            this.mode = mode;
            this.sight = 0;
            this.sync();
        }
    }

    public boolean isManual() {
        return this.mode == MODE_MANUAL;
    }

    public void setOwner(EntityPlayer player) {
        this.owner = player.getUniqueID();
        this.markDirty();
    }

    public float getAimYaw() {
        return this.aimYaw;
    }

    public float getAimPitch() {
        return this.aimPitch;
    }

    /** Углы, режим и запас нужны клиенту и без открытого экрана: их рисует TESR. */
    private void sync() {
        if (this.world == null || this.world.isRemote) {
            return;
        }
        this.markDirty();
        IBlockState state = this.world.getBlockState(this.pos);
        this.world.notifyBlockUpdate(this.pos, state, state, 3);
    }

    // ================= экран =================

    /** Собственные поля: режим, перезарядка (осталось, всего), небо над стволом, патронов на выстрел. */
    public static final int OWN_MODE = 0;
    public static final int OWN_COOLDOWN = 1;
    public static final int OWN_COOLDOWN_MAX = 2;
    public static final int OWN_CLEAR = 3;
    public static final int OWN_AMMO = 4;

    private static final int NO_SKY = 1;
    private static final int NO_AMMO = 2;
    private static final int NO_ENERGY = 3;
    private static final int RELOADING = 4;
    private static final int NO_FOES = 5;
    private static final int FOES_HIDDEN = 6;

    private int state() {
        if (!this.hasClearance()) {
            return NO_SKY;
        }
        if (this.shells().getCount() < this.ammoPerShot()) {
            return NO_AMMO;
        }
        if (!this.sink.canUseEnergy(EU_PER_SHOT)) {
            return NO_ENERGY;
        }
        if (this.cooldown > 0) {
            return RELOADING;
        }
        return this.mode == MODE_MANUAL || this.sight == 2 ? WORKING
                : this.sight == 1 ? FOES_HIDDEN : NO_FOES;
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(5, this.sink.getEnergyStored(), this.state(), EU_PER_SHOT);
        f[F_OWN + OWN_MODE] = this.mode;
        f[F_OWN + OWN_COOLDOWN] = this.cooldown;
        f[F_OWN + OWN_COOLDOWN_MAX] = this.cooldownTicks();
        f[F_OWN + OWN_CLEAR] = this.hasClearance() ? 1 : 0;
        f[F_OWN + OWN_AMMO] = this.ammoPerShot();
        return f;
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        switch (f[F_STATE]) {
            case NO_SKY: return this.say(TextFormatting.RED, "no_sky", CLEARANCE);
            case NO_AMMO: return this.say(TextFormatting.AQUA, "no_ammo", f[F_OWN + OWN_AMMO]);
            case NO_ENERGY: return this.say(TextFormatting.YELLOW, "no_energy", EU_PER_SHOT);
            case RELOADING: return this.say(TextFormatting.YELLOW, "reloading",
                    (f[F_OWN + OWN_COOLDOWN] + 19) / 20);
            case NO_FOES: return this.say(TextFormatting.GREEN, "no_foes", AUTO_RANGE);
            case FOES_HIDDEN: return this.say(TextFormatting.YELLOW, "foes_hidden");
            default: return this.say(TextFormatting.GREEN,
                    f[F_OWN + OWN_MODE] == MODE_MANUAL ? "ready_manual" : "firing");
        }
    }

    /** Кнопки экрана: три режима и наводка. */
    @Override
    public boolean onButton(EntityPlayer player, int id) {
        if (id == BUTTON_AIM) {
            if (this.mode != MODE_MANUAL) {
                return false;
            }
            player.closeScreen();
            return this.takeAim(player);
        }
        if (id < MODE_MANUAL || id > MODE_AUTO_PVP) {
            return false;
        }
        this.adopt(player);
        this.setMode(id);
        return true;
    }

    @Override
    public ItemStackHandler slots() {
        return this.ammo;
    }

    @Override
    public int[] slotPlaces() {
        return new int[]{34, 24};
    }

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                || super.hasCapability(capability, facing);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(this.pipes)
                : super.getCapability(capability, facing);
    }

    // ================= NBT =================

    /** Патроны при разборке выпадают рядом (BlockMechanistMortar.breakBlock). */
    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.sink.writeToNBT(tag);
        tag.setInteger("UTMode", this.mode);
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.sink.readFromNBT(tag);
        this.mode = tag.getInteger("UTMode");
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        this.mode = tag.getInteger("UTMode");
        this.cooldown = tag.getInteger("UTCooldown");
        this.aimYaw = tag.getFloat("UTYaw");
        this.aimPitch = tag.hasKey("UTPitch") ? tag.getFloat("UTPitch") : REST_PITCH;
        this.lastShotTime = tag.getLong("UTShot");
        this.owner = tag.hasUniqueId("UTOwner") ? tag.getUniqueId("UTOwner") : null;
        // Раньше короб хранил номер вида и число, а не предмет.
        this.ammo.setStackInSlot(0, tag.getInteger("UTAmmoCount") > 0
                ? new ItemStack(UTItems.cartridgeFor(tag.getInteger("UTAmmoType")),
                        tag.getInteger("UTAmmoCount"))
                : new ItemStack(tag.getCompoundTag("UTAmmo")));
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        tag.setInteger("UTMode", this.mode);
        tag.setInteger("UTCooldown", this.cooldown);
        tag.setFloat("UTYaw", this.aimYaw);
        tag.setFloat("UTPitch", this.aimPitch);
        tag.setLong("UTShot", this.lastShotTime);
        if (this.owner != null) {
            tag.setUniqueId("UTOwner", this.owner);
        }
        if (!this.shells().isEmpty()) {
            tag.setTag("UTAmmo", this.shells().writeToNBT(new NBTTagCompound()));
        }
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

    @Override
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        // тренога и задранный ствол выходят за 1x1x1 (ревью №10)
        return new AxisAlignedBB(this.pos.add(-1, 0, -1), this.pos.add(2, 2, 2));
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
