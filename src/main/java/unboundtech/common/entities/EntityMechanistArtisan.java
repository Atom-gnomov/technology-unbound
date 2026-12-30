package unboundtech.common.entities;

import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import thaumcraft.common.lib.research.ResearchManager;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.rift.RiftKind;
import unboundtech.common.rift.RiftLoot;
import unboundtech.common.rift.RiftMap;
import unboundtech.compat.ic2.IC2Handles;
import unboundtech.compat.ic2.IC2Machines;
import unboundtech.research.UTResearch;

/**
 * Мастеровой (`mechanist_artisan.md`): сервитор ростом с человека. Пока никого не
 * видит, работает у своей машины, а дерётся тем же инструментом, что и работает.
 */
public class EntityMechanistArtisan extends EntityCreature implements IMob {

    /** Стоит у машины и работает. */
    public static final byte WORK = 0;
    /** Идёт к своему месту или остался без машины. */
    public static final byte WAIT = 1;
    public static final byte HUNT = 2;
    public static final byte STRIKE = 3;
    /** Чинит сервитора. */
    public static final byte MEND = 4;

    /** Один заход работы; на этом тике инструмент касается машины. */
    public static final int WORK_CYCLE = 40;
    public static final int WORK_TOUCH = 17;
    public static final int MEND_TICKS = 24;

    private static final double SIGHT = 12.0;
    private static final double BEHIND = 5.0;
    private static final double SNEAKING = 2.5;
    /** Дальше от своего места не уходит. */
    private static final double LEASH = 8.0;
    /** Зал малого Разлома вместе с проходом до лестницы. */
    private static final double DEN = 13.0;
    /** Так далеко слышно, что ударили машину или кого-то из своих. */
    private static final double ALARM = 16.0;
    private static final int MEMORY = 100;
    private static final int MEND_EVERY = 200;
    private static final double MEND_REACH = 3.5;
    private static final float MEND_HEALTH = 4.0F;
    private static final double THEFT = 2_000.0;

    private static final DataParameter<Byte> ACTION =
            EntityDataManager.createKey(EntityMechanistArtisan.class, DataSerializers.BYTE);
    private static final DataParameter<Integer> KIND =
            EntityDataManager.createKey(EntityMechanistArtisan.class, DataSerializers.VARINT);
    /** Куда повёрнут у машины и при ударе: сам клиент корпус так быстро не довернёт. */
    private static final DataParameter<Float> COURSE =
            EntityDataManager.createKey(EntityMechanistArtisan.class, DataSerializers.FLOAT);

    /** Где он стоит, когда работает; {@code null}, пока не огляделся. */
    @Nullable
    private BlockPos post;
    @Nullable
    private BlockPos bench;
    /** Плита в центре малого Разлома, если он из бригады. */
    @Nullable
    private BlockPos den;
    @Nullable
    private EntityLivingBase foe;
    /** Сколько тиков не видит того, за кем гонится. */
    private int lost;
    private Vec3d aim = Vec3d.ZERO;
    private int rest;
    private int mend = 40;
    /** Сколько длится нынешнее действие; клиент считает сам. */
    public int actionTicks;

    public EntityMechanistArtisan(World world) {
        super(world);
        this.setSize(0.7F, 1.95F);
        this.experienceValue = 10;
        this.stepHeight = 1.0F;
        this.enablePersistence();
    }

    /** Мастеровой этого цеха на рабочем месте: машина стоит с указанной стороны. */
    public static EntityMechanistArtisan at(World world, RiftKind kind, BlockPos post, EnumFacing side,
                                            @Nullable BlockPos den) {
        EntityMechanistArtisan artisan = new EntityMechanistArtisan(world);
        artisan.dataManager.set(KIND, kind.ordinal());
        artisan.post = post;
        artisan.bench = post.offset(side);
        artisan.den = den;
        artisan.setLocationAndAngles(post.getX() + 0.5, post.getY(), post.getZ() + 0.5,
                side.getHorizontalAngle(), 0.0F);
        artisan.face(side.getHorizontalAngle());
        return artisan;
    }

    /** Вызванный яйцом достаётся случайному цеху. */
    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, @Nullable IEntityLivingData data) {
        this.dataManager.set(KIND, this.rand.nextInt(RiftKind.values().length));
        this.dataManager.set(ACTION, WAIT);
        return super.onInitialSpawn(difficulty, data);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(ACTION, WORK);
        this.dataManager.register(KIND, 0);
        this.dataManager.register(COURSE, 0.0F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(40.0);
        this.getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(6.0);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.23);
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(20.0);
        this.getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.5);
    }

    public byte action() {
        return this.dataManager.get(ACTION);
    }

    public RiftKind kind() {
        return RiftKind.byIndex(this.dataManager.get(KIND));
    }

    public ArtisanTool tool() {
        return ArtisanTool.of(this.kind());
    }

    public float course() {
        return this.dataManager.get(COURSE);
    }

    private void begin(byte action) {
        this.dataManager.set(ACTION, action);
        this.actionTicks = 0;
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> key) {
        super.notifyDataManagerChange(key);
        if (ACTION.equals(key) && this.world.isRemote) {
            this.actionTicks = 0;
        }
    }

    // ================= кого он замечает =================

    private static boolean prey(@Nullable Entity who) {
        return who instanceof EntityLivingBase && who.isEntityAlive() && !(who instanceof EntityPlayer
                && (((EntityPlayer) who).isSpectator() || ((EntityPlayer) who).isCreative()));
    }

    /** Занятый работой видит только перед собой, а сзади слышит шаги. */
    private boolean notices(EntityPlayer player) {
        double far = this.getDistance(player);
        if (far > SIGHT || !prey(player) || !this.canEntityBeSeen(player)) {
            return false;
        }
        if (player.isInvisible() && this.foe == null) {
            return far < SNEAKING;
        }
        boolean ahead = Math.abs(MathHelper.wrapDegrees(this.towards(player.posX, player.posZ)
                - this.rotationYawHead)) < 80.0F;
        return ahead || this.foe != null || far < (player.isSneaking() ? SNEAKING : BEHIND);
    }

    private void watch() {
        if (this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            this.foe = null;
            return;
        }
        if (this.foe != null) {
            this.lost = this.canEntityBeSeen(this.foe) ? 0 : this.lost + 1;
            if (!prey(this.foe) || this.foe.world != this.world || this.lost > MEMORY
                    || this.getDistance(this.foe) > SIGHT * 2.0) {
                this.foe = null;
            }
        }
        if (this.ticksExisted % 5 != 0) {
            return;
        }
        EntityPlayer near = null;
        for (EntityPlayer player : this.world.getEntitiesWithinAABB(EntityPlayer.class,
                this.getEntityBoundingBox().grow(SIGHT, 4.0, SIGHT), this::notices)) {
            if (near == null || player.getDistanceSq(this) < near.getDistanceSq(this)) {
                near = player;
            }
        }
        if (near != null && near != this.foe && (this.foe == null
                || near.getDistanceSq(this) < this.foe.getDistanceSq(this) * 0.5)) {
            this.anger(near);
        }
    }

    private void anger(EntityLivingBase who) {
        if (!prey(who) || this.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            return;
        }
        this.foe = who;
        this.lost = 0;
        if (this.action() == WORK || this.action() == WAIT) {
            this.begin(HUNT);
            this.playSound(UTSounds.colossusBreath, 0.5F, 1.9F);
        }
        if (this.den != null && who instanceof EntityPlayer) {
            RiftMap.of(this.world).mark(RiftMap.of(this.world).at(this.den), false);
            ResearchManager.addResearch((EntityPlayer) who, UTResearch.DUNGEON_MECHANIST_RIFT);
        }
    }

    /** Поднимает всех, кто работает в этой комнате и видит обидчика. */
    public static void alarm(World world, BlockPos around, EntityLivingBase who) {
        for (EntityMechanistArtisan next : world.getEntitiesWithinAABB(EntityMechanistArtisan.class,
                new AxisAlignedBB(around).grow(ALARM, 3.0, ALARM))) {
            if (next.foe == null && next.canEntityBeSeen(who)) {
                next.anger(who);
            }
        }
    }

    // ================= работа =================

    @Override
    protected void updateAITasks() {
        super.updateAITasks();
        if (this.post == null) {
            if (!this.onGround) {   // вызванный яйцом ещё падает
                return;
            }
            this.post = new BlockPos(this);
        }
        this.actionTicks++;
        this.rest--;
        this.mend--;
        this.watch();
        this.setAttackTarget(this.foe);
        if (this.ticksExisted % 10 == 0 && this.bench != null && this.world.isBlockLoaded(this.bench)
                && !IC2Machines.stands(this.world, this.bench)) {
            this.robbed();
        }
        if (this.action() == STRIKE) {
            this.strike();
        } else if (this.action() == MEND) {
            this.mending();
        } else if (this.foe != null) {
            this.hunt(this.foe);
        } else {
            this.work();
        }
    }

    private void work() {
        if (this.action() == HUNT) {
            this.stop();
            this.begin(WAIT);
        }
        if (this.startMending()) {
            return;
        }
        double dx = this.post.getX() + 0.5 - this.posX;
        double dz = this.post.getZ() + 0.5 - this.posZ;
        double off = dx * dx + dz * dz;
        if (off > 0.06 || Math.abs(this.post.getY() - this.posY) > 0.6) {   // мог влезть на машину
            if (this.action() == WORK && off > 0.4) {
                this.begin(WAIT);
            }
            if (off > 2.5) {
                if (this.ticksExisted % 20 == 0) {
                    this.getNavigator().tryMoveToXYZ(this.post.getX() + 0.5, this.post.getY(),
                            this.post.getZ() + 0.5, 0.8);
                }
            } else {   // последний шаг сам: путь кончается, не доходя до середины клетки
                this.getNavigator().clearPath();
                this.getMoveHelper().setMoveTo(this.post.getX() + 0.5, this.post.getY(),
                        this.post.getZ() + 0.5, 0.6);
            }
            return;
        }
        this.stop();
        if (this.bench == null) {
            return;
        }
        this.face(this.towards(this.bench.getX() + 0.5, this.bench.getZ() + 0.5));
        if (this.action() != WORK) {
            this.begin(WORK);
        }
    }

    /** Машину унесли: сердится на того, кто рядом, и ищет себе другую. */
    private void robbed() {
        BlockPos was = this.bench;
        this.bench = null;
        EntityPlayer thief = this.world.getClosestPlayer(was.getX() + 0.5, was.getY() + 0.5,
                was.getZ() + 0.5, LEASH, player -> prey(player) && this.canEntityBeSeen(player));
        if (thief != null) {
            this.anger(thief);
        }
        double near = Double.MAX_VALUE;
        for (BlockPos next : BlockPos.getAllInBox(was.add(-5, 0, -5), was.add(5, 0, 5))) {
            double far = next.distanceSq(was);
            if (far >= near || !IC2Machines.stands(this.world, next)) {
                continue;
            }
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                BlockPos stand = next.offset(side);
                if (this.roomy(stand) && this.vacant(stand)) {
                    near = far;
                    this.bench = next;
                    this.post = stand;
                    break;
                }
            }
        }
        if (this.action() == WORK) {
            this.begin(WAIT);
        }
    }

    private boolean vacant(BlockPos stand) {
        return this.world.getEntitiesWithinAABB(EntityMechanistArtisan.class,
                new AxisAlignedBB(stand).grow(LEASH), next -> next != this && stand.equals(next.post))
                .isEmpty();
    }

    /** Можно ли здесь стоять в полный рост. */
    private boolean roomy(BlockPos at) {
        return !this.world.getBlockState(at).getMaterial().blocksMovement()
                && !this.world.getBlockState(at.up()).getMaterial().blocksMovement()
                && this.world.getBlockState(at.down()).getMaterial().blocksMovement();
    }

    // ================= починка сервиторов =================

    @Nullable
    private EntityMechanistServitor patient(double reach) {
        List<EntityMechanistServitor> hurt = this.world.getEntitiesWithinAABB(
                EntityMechanistServitor.class, this.getEntityBoundingBox().grow(reach, 1.0, reach),
                next -> next.isEntityAlive() && next.getHealth() < next.getMaxHealth()
                        && next.getDistance(this) < reach && this.canEntityBeSeen(next));
        return hurt.stream().min(Comparator.comparing(EntityLivingBase::getHealth)).orElse(null);
    }

    private boolean startMending() {
        if (this.mend > 0 || this.ticksExisted % 5 != 0 || this.patient(MEND_REACH) == null) {
            return false;
        }
        this.stop();
        this.begin(MEND);
        this.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.25F, 1.8F);
        return true;
    }

    private void mending() {
        this.stop();
        EntityMechanistServitor patient = this.patient(MEND_REACH + 1.0);
        if (patient != null && this.actionTicks < MEND_TICKS) {
            this.face(this.towards(patient.posX, patient.posZ));
            return;
        }
        if (patient != null) {
            patient.heal(MEND_HEALTH);
            this.playSound(SoundEvents.BLOCK_ANVIL_USE, 0.25F, 1.8F);
            ((WorldServer) this.world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, patient.posX,
                    patient.posY + 0.6, patient.posZ, 8, 0.4, 0.3, 0.4, 0.0);
        }
        this.mend = MEND_EVERY;
        this.begin(this.foe == null ? WAIT : HUNT);
    }

    // ================= бой =================

    /** В малом Разломе ходит по всему залу, в большом не отходит далеко от своего места. */
    private boolean near(EntityLivingBase foe) {
        BlockPos home = this.den != null ? this.den : this.post;
        double dx = foe.posX - home.getX() - 0.5;
        double dz = foe.posZ - home.getZ() - 0.5;
        double reach = this.den != null ? DEN : LEASH + 1.5;
        return dx * dx + dz * dz < reach * reach && Math.abs(foe.posY - this.posY) < 2.0;
    }

    private void hunt(EntityLivingBase foe) {
        if (this.action() != HUNT) {
            this.begin(HUNT);
        }
        ArtisanTool tool = this.tool();
        boolean seen = this.lost == 0;
        double dx = foe.posX - this.posX;
        double dz = foe.posZ - this.posZ;
        double away = Math.sqrt(dx * dx + dz * dz) - foe.width / 2.0;
        boolean level = Math.abs(foe.posY - this.posY) < (tool.ranged ? 6.0 : 1.8);
        if (seen) {
            this.getLookHelper().setLookPositionWithEntity(foe, 20.0F, 30.0F);
        }
        if (seen && level && this.rest <= 0 && this.onGround && away < tool.reach - 0.7) {
            this.stop();
            this.aim = SparkArc.middle(foe);
            this.begin(STRIKE);
            this.warn(tool);
            return;
        }
        if (this.startMending()) {
            return;
        }
        if (seen && level && away < (tool.ranged ? tool.reach - 3.0 : 1.2)) {   // ближе незачем
            this.stop();
            this.face(this.towards(foe.posX, foe.posZ));
        } else if (this.near(foe)) {
            if (this.ticksExisted % 5 == 0 || this.getNavigator().noPath()) {
                this.getNavigator().tryMoveToEntityLiving(foe, 1.0);
            }
        } else if (seen && !(tool.ranged && level && away < tool.reach - 0.7)) {
            this.hide(foe);
        } else if (tool.ranged) {
            this.stop();
        }
    }

    /** Достать не может, а его достают: уходит туда, где его не видно. */
    private void hide(EntityLivingBase from) {
        if (this.ticksExisted % 20 != 0) {
            return;
        }
        Vec3d eyes = from.getPositionEyes(1.0F);
        BlockPos best = null;
        double near = Double.MAX_VALUE;
        int reach = (int) LEASH - 1;
        for (BlockPos next : BlockPos.getAllInBox(this.post.add(-reach, 0, -reach),
                this.post.add(reach, 0, reach))) {
            double far = next.distanceSqToCenter(this.posX, this.posY, this.posZ);
            if (far < near && this.roomy(next) && this.covered(eyes, next, 0.5)
                    && this.covered(eyes, next, 1.7)) {
                near = far;
                best = next;
            }
        }
        if (best == null) {
            best = this.post;
        }
        this.getNavigator().tryMoveToXYZ(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 1.2);
    }

    private boolean covered(Vec3d eyes, BlockPos at, double up) {
        return this.world.rayTraceBlocks(eyes, new Vec3d(at.getX() + 0.5, at.getY() + up,
                at.getZ() + 0.5), false, true, false) != null;
    }

    private float towards(double x, double z) {
        return (float) Math.toDegrees(MathHelper.atan2(z - this.posZ, x - this.posX)) - 90.0F;
    }

    private void face(float yaw) {
        this.rotationYaw = this.rotationYawHead = this.renderYawOffset = yaw;
        this.dataManager.set(COURSE, yaw);
    }

    private void stop() {
        this.getNavigator().clearPath();
        this.motionX = this.motionZ = 0.0;
        this.setMoveForward(0.0F);
        this.setAIMoveSpeed(0.0F);
    }

    /** Откуда считается удар: грудь, а не рука, иначе у стены он начинался бы внутри неё. */
    private Vec3d chest() {
        return new Vec3d(this.posX, this.posY + 1.3, this.posZ);
    }

    private void strike() {
        ArtisanTool tool = this.tool();
        this.stop();
        if (this.actionTicks < tool.hit - ArtisanTool.LOCK && this.foe != null && this.lost == 0) {
            this.aim = SparkArc.middle(this.foe);
        }
        this.face(this.towards(this.aim.x, this.aim.z));
        if (this.actionTicks == tool.hit) {
            switch (tool) {
                case IRON: this.solder(); break;
                case DRILL: this.drill(); break;
                case WAND: this.cast(); break;
                case LADLE: this.splash(); break;
                default: this.fire();
            }
        }
        if (this.actionTicks >= tool.end) {
            this.rest = tool.rest;
            this.begin(HUNT);
        }
    }

    private void warn(ArtisanTool tool) {
        switch (tool) {
            case DRILL: this.playSound(SoundEvents.BLOCK_PISTON_EXTEND, 0.7F, 1.5F); break;
            case LADLE: this.playSound(SoundEvents.ITEM_BUCKET_FILL_LAVA, 0.9F, 0.8F); break;
            case SHOTGUN: this.playSound(SoundEvents.BLOCK_IRON_TRAPDOOR_OPEN, 0.7F, 1.6F); break;
            default: this.playSound(UTSounds.singulatorCharge, 0.35F, tool == ArtisanTool.IRON ? 1.9F : 1.5F);
        }
    }

    /** Все, кого достаёт инструмент, ближний первым. */
    private List<EntityLivingBase> struck(ArtisanTool tool) {
        Vec3d way = Vec3d.fromPitchYaw(0.0F, this.course());
        List<EntityLivingBase> all = this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                this.getEntityBoundingBox().grow(tool.reach, 0.6, tool.reach), next -> {
                    if (next == this || this.isOnSameTeam(next) || !prey(next)) {
                        return false;
                    }
                    double dx = next.posX - this.posX;
                    double dz = next.posZ - this.posZ;
                    return tool.reaches(dx * way.x + dz * way.z, dx * way.z - dz * way.x, next.width)
                            && this.canEntityBeSeen(next);
                });
        all.sort(Comparator.comparingDouble(this::getDistanceSq));
        return all;
    }

    private void solder() {
        for (EntityLivingBase body : this.struck(ArtisanTool.IRON)) {
            if (EntityMechanistServitor.zap(this, body, 5.0F, THEFT)) {
                break;
            }
        }
        this.playSound(UTSounds.teslaDischarge, 0.5F, 1.8F);
    }

    private void drill() {
        for (EntityLivingBase body : this.struck(ArtisanTool.DRILL)) {
            if (body.attackEntityFrom(DamageSource.causeMobDamage(this), 6.0F)) {
                body.knockBack(this, 0.7F, this.posX - body.posX, this.posZ - body.posZ);
            }
        }
        Vec3d at = this.getPositionVector().add(Vec3d.fromPitchYaw(0.0F, this.course()).scale(1.5));
        ((WorldServer) this.world).spawnParticle(EnumParticleTypes.BLOCK_CRACK, at.x, at.y + 0.1, at.z,
                30, 0.7, 0.1, 0.7, 0.1, Block.getStateId(this.world.getBlockState(new BlockPos(at).down())));
        this.playSound(UTSounds.colossusSlam, 0.6F, 1.9F);
    }

    private void splash() {
        DamageSource metal = new EntityDamageSource("unboundtech.ladle", this).setFireDamage();
        for (EntityLivingBase body : this.struck(ArtisanTool.LADLE)) {
            if (body.attackEntityFrom(metal, 4.0F)) {
                body.setFire(4);
            }
        }
        for (int turn = -40; turn <= 40; turn += 20) {
            Vec3d at = this.getPositionVector().add(Vec3d.fromPitchYaw(0.0F, this.course() + turn).scale(2.0));
            ((WorldServer) this.world).spawnParticle(EnumParticleTypes.LAVA, at.x, at.y + 0.4, at.z,
                    2, 0.4, 0.2, 0.4, 0.0);
        }
        this.playSound(SoundEvents.ITEM_BUCKET_EMPTY_LAVA, 1.0F, 0.9F);
    }

    /** Куда он целился, когда направление уже не менялось. */
    private Vec3d shot() {
        Vec3d way = this.aim.subtract(this.chest());
        return way.length() < 0.1 ? Vec3d.fromPitchYaw(0.0F, this.course()) : way.normalize();
    }

    private void cast() {
        Vec3d way = this.shot();
        this.world.spawnEntity(new EntityVisClot(this.world, this, this.chest().add(way.scale(0.4)), way));
        this.playSound(SoundEvents.ENTITY_SHULKER_SHOOT, 0.8F, 1.5F);
    }

    private void fire() {
        Vec3d from = this.chest();
        Vec3d way = this.shot();
        Vec3d to = from.add(way.scale(ArtisanTool.SHOTGUN.reach));
        RayTraceResult wall = this.world.rayTraceBlocks(from, to, false, true, false);
        if (wall != null) {
            to = wall.hitVec;
        }
        Vec3d end = to;
        EntityLivingBase first = null;
        for (EntityLivingBase body : this.world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(from.x, from.y, from.z, to.x, to.y, to.z).grow(1.0), next -> next != this && prey(next)
                        && !this.isOnSameTeam(next) && (next.getEntityBoundingBox().grow(0.25).contains(from)
                        || next.getEntityBoundingBox().grow(0.25).calculateIntercept(from, end) != null))) {
            if (first == null || body.getDistanceSq(this) < first.getDistanceSq(this)) {
                first = body;
            }
        }
        if (first != null) {
            first.attackEntityFrom(new EntityDamageSource("mob", this).setProjectile(), 6.0F);
            to = SparkArc.middle(first);
        }
        WorldServer server = (WorldServer) this.world;
        Vec3d right = Vec3d.fromPitchYaw(0.0F, this.course() + 90.0F);
        Vec3d muzzle = from.add(right.scale(0.35)).add(way.scale(1.2));
        server.spawnParticle(EnumParticleTypes.SMOKE_LARGE, muzzle.x, muzzle.y, muzzle.z, 6, 0.1, 0.1, 0.1, 0.02);
        double length = to.subtract(from).length();
        for (double far = 1.4; far < length; far += 0.8) {
            Vec3d at = from.add(way.scale(far));
            server.spawnParticle(EnumParticleTypes.CRIT, at.x, at.y, at.z, 2, 0.08, 0.08, 0.08, 0.05);
        }
        this.playSound(UTSounds.arquebusShot, 0.9F, 1.35F);
    }

    // ================= урон и смерть =================

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        Entity by = source.getTrueSource();
        if (by != null && by != this && this.isOnSameTeam(by)) {
            return false;
        }
        boolean hurt = super.attackEntityFrom(source, amount);
        if (hurt && !this.world.isRemote && by instanceof EntityLivingBase && by != this) {
            if (this.action() == MEND) {   // от ударов бросает чинить
                this.mend = MEND_EVERY / 4;
                this.begin(HUNT);
            }
            if (this.foe == null || by instanceof EntityPlayer) {
                this.anger((EntityLivingBase) by);
            }
            alarm(this.world, new BlockPos(this), (EntityLivingBase) by);
        }
        return hurt;
    }

    /** Уведённый порталом или пойманный сачком оставил бы свой Разлом запечатанным навсегда. */
    @Override
    public boolean isNonBoss() {
        return false;
    }

    @Override
    public void onDeath(DamageSource cause) {
        super.onDeath(cause);
        if (!this.world.isRemote && this.den != null) {
            RiftMap.of(this.world).fell(RiftMap.of(this.world).at(this.den));
        }
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int looting) {
        this.drop(IC2Handles.item("plate", "iron"), 1 + this.rand.nextInt(3 + looting));
        unboundtech.common.AddonDrops.ARTISAN.drop(this, this.rand);
        if (this.rand.nextInt(4) == 0) {
            this.drop(IC2Handles.item("crafting", "circuit"), 1);
        }
        if (this.rand.nextInt(10) == 0) {
            this.entityDropItem(new ItemStack(UTItems.chargedSpark), 0.0F);
        }
        if (this.rand.nextInt(100) < 15) {
            ItemStack ware = RiftLoot.sample((WorldServer) this.world, this.kind(), this.rand);
            if (!ware.isEmpty()) {
                this.entityDropItem(ware, 0.0F);
            }
        }
    }

    private void drop(ItemStack stack, int count) {
        if (!stack.isEmpty()) {
            stack.setCount(count);
            this.entityDropItem(stack, 0.0F);
        }
    }

    // ================= вид и звук =================

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (!this.world.isRemote) {
            return;
        }
        this.actionTicks++;
        byte action = this.action();
        if (action == WORK || action == STRIKE || action == MEND) {
            this.rotationYaw = this.rotationYawHead = this.renderYawOffset = this.course();
        }
        if (action == WORK && this.actionTicks % WORK_CYCLE == WORK_TOUCH && this.isEntityAlive()) {
            this.toil();
        } else if (action == MEND && this.actionTicks % 3 == 0) {
            this.spark(EnumParticleTypes.CRIT_MAGIC, 2, 1.0, 0.7);
        }
    }

    /** Искры и стук у машины; слышно их раньше, чем видно самого. */
    private void toil() {
        switch (this.tool()) {
            case IRON:
                this.spark(EnumParticleTypes.CRIT_MAGIC, 4, 0.8, 1.0);
                this.spark(EnumParticleTypes.SMOKE_NORMAL, 2, 0.8, 1.05);
                this.knock(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.12F, 2.0F);
                break;
            case DRILL:
                this.spark(EnumParticleTypes.CRIT, 8, 0.8, 0.9);
                this.knock(SoundEvents.BLOCK_STONE_HIT, 0.7F, 0.7F);
                break;
            case WAND:
                this.spark(EnumParticleTypes.ENCHANTMENT_TABLE, 6, 0.8, 1.1);
                this.knock(SoundEvents.BLOCK_WOOD_HIT, 0.6F, 1.4F);
                break;
            case LADLE:
                this.spark(EnumParticleTypes.LAVA, 1, 0.8, 1.05);
                this.knock(SoundEvents.BLOCK_LAVA_POP, 0.6F, 0.8F);
                break;
            default:
                this.spark(EnumParticleTypes.CRIT, 5, 0.8, 1.0);
                this.knock(SoundEvents.BLOCK_ANVIL_PLACE, 0.1F, 1.8F);
        }
    }

    private void knock(SoundEvent sound, float volume, float pitch) {
        this.world.playSound(this.posX, this.posY + 1.0, this.posZ, sound, this.getSoundCategory(),
                volume, pitch + this.rand.nextFloat() * 0.1F, false);
    }

    private void spark(EnumParticleTypes type, int count, double ahead, double up) {
        Vec3d way = Vec3d.fromPitchYaw(0.0F, this.course()).scale(ahead);
        for (int i = 0; i < count; i++) {
            this.world.spawnParticle(type, this.posX + way.x + this.rand.nextGaussian() * 0.12,
                    this.posY + up, this.posZ + way.z + this.rand.nextGaussian() * 0.12,
                    this.rand.nextGaussian() * 0.05, 0.08, this.rand.nextGaussian() * 0.05);
        }
    }

    @Override
    public boolean isOnSameTeam(Entity other) {
        return RiftFolk.is(other) || super.isOnSameTeam(other);
    }

    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        return effect.getPotion() != MobEffects.POISON && super.isPotionApplicable(effect);
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public float getEyeHeight() {
        return 1.75F;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_ZOMBIE_ATTACK_IRON_DOOR;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_IRONGOLEM_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, Block block) {
        this.playSound(SoundEvents.ENTITY_IRONGOLEM_STEP, 0.35F, 1.3F);
    }

    @Override
    protected float getSoundVolume() {
        return 0.5F;
    }

    @Override
    protected float getSoundPitch() {
        return 1.2F + this.rand.nextFloat() * 0.2F;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("Kind", this.kind().ordinal());
        write(tag, "Post", this.post);
        write(tag, "Bench", this.bench);
        write(tag, "Den", this.den);
        tag.setInteger("Mend", this.mend);
    }

    private static void write(NBTTagCompound tag, String key, @Nullable BlockPos pos) {
        if (pos != null) {
            tag.setLong(key, pos.toLong());
        }
    }

    @Nullable
    private static BlockPos read(NBTTagCompound tag, String key) {
        return tag.hasKey(key) ? BlockPos.fromLong(tag.getLong(key)) : null;
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.dataManager.set(KIND, RiftKind.byIndex(tag.getInteger("Kind")).ordinal());
        this.post = read(tag, "Post");
        this.bench = read(tag, "Bench");
        this.den = read(tag, "Den");
        this.mend = tag.getInteger("Mend");
        this.begin(WAIT);
    }
}
