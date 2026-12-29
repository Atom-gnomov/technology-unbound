package unboundtech.common.entities;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import unboundtech.common.UTBlocks;
import unboundtech.common.UTSounds;
import unboundtech.common.rift.Arena;
import unboundtech.common.rift.ColossusRules;
import unboundtech.common.rift.RiftPlan;
import unboundtech.common.rift.WornPower;
import unboundtech.common.tiles.TileAwakeningPedestal;

/**
 * Что Колосс делает в бою (`flux_colossus.md` §4.2). Действие одно за раз, у
 * каждого есть замах, по которому видно, что будет дальше.
 */
public final class ColossusFight {

    public static final byte IDLE = 0;
    /** Кулак-пресс: конус перед собой. */
    public static final byte FIST = 1;
    /** Магнитная тяга: от неё прячутся за столбами пилона. */
    public static final byte PULL = 2;
    /** ЭМИ-волна: забирает заряд брони и инструментов себе в щит. */
    public static final byte PULSE = 3;
    /** Зовёт сервиторов из ниш. */
    public static final byte CALL = 4;
    /** Плюёт сгустком флюкса. */
    public static final byte SPIT = 5;

    /** Замах и полная длина каждого действия, в тиках. */
    public static final int[] WINDUP = {0, 20, 20, 20, 20, 12};
    private static final int[] LENGTH = {0, 32, 64, 34, 32, 22};

    private static final float FIST_DAMAGE = 12.0F;
    private static final double FIST_REACH = 3.0;
    private static final double PULL_RANGE = 26.0;
    private static final double PULL_FORCE = 0.16;
    private static final double PULL_LIMIT = 0.95;
    public static final double PULSE_RANGE = 8.0;
    public static final int VEIN_WARNING = 30;
    private static final float VEIN_DAMAGE = 6.0F;
    private static final int BOLT_WARNING = 20;
    private static final float BOLT_DAMAGE = 5.0F;
    private static final double BOLT_RADIUS = 1.6;
    /** Сколько терпит цель, до которой не дотянуться, прежде чем притянуть её. */
    private static final int OUT_OF_REACH = 120;

    private final EntityFluxColossus body;
    private final Random rand = new Random();
    private final List<Bolt> bolts = new ArrayList<>();

    private int fist;
    private int pull;
    private int pulse;
    private int call;
    private int spit;
    private int veins;
    private int unreached;
    private int ticks;

    private static final class Bolt {
        final Vec3d at;
        int left = BOLT_WARNING;

        Bolt(Vec3d at) {
            this.at = at;
        }
    }

    ColossusFight(EntityFluxColossus body) {
        this.body = body;
        this.reset();
    }

    void reset() {
        this.fist = 20;
        this.pull = 200;
        this.pulse = 100;
        this.call = 60;
        this.spit = 100;
        this.veins = 60;
        this.unreached = 0;
        this.bolts.clear();
    }

    void tick(Arena arena) {
        this.ticks++;
        this.fist--;
        this.pull--;
        this.call--;
        int phase = this.body.inAgony() ? 3 : ColossusRules.phase(this.body.livePylons());
        List<EntityPlayer> foes = arena.fighters();
        if (phase == 2) {
            this.pulse--;
            this.spit--;
            this.veins(arena, foes);
        } else if (this.body.hotVeins() != 0) {
            this.body.heatVeins(0);
        }
        if (phase == 3) {
            this.lightning(arena, foes);
        }
        EntityPlayer target = this.target(foes);
        this.body.setAttackTarget(target);
        if (this.body.action() != IDLE) {
            if (target != null && this.body.action() != FIST) {   // кулак бьёт туда, куда занесён
                this.turnTo(target);
            }
            this.perform(arena, foes);
        } else if (target != null) {
            this.choose(arena, target, phase);
        } else {
            this.body.getNavigator().clearPath();
        }
    }

    @Nullable
    private EntityPlayer target(List<EntityPlayer> foes) {
        EntityPlayer offender = this.body.offender();
        if (offender != null && foes.contains(offender)) {
            return offender;
        }
        EntityPlayer best = null;
        for (EntityPlayer next : foes) {
            if (best == null || this.body.getDistanceSq(next) < this.body.getDistanceSq(best)) {
                best = next;
            }
        }
        return best;
    }

    private void choose(Arena arena, EntityPlayer target, int phase) {
        boolean near = this.inReach(target, 0.0);
        this.unreached = near ? 0 : this.unreached + 1;
        if (phase == 2 && this.pulse <= 0) {
            this.pulse = 300;
            this.begin(PULSE);
        } else if (phase < 3 && this.call <= 0 && this.helpers(arena) > 0) {
            this.call = 600;
            this.begin(CALL);
        } else if (!near && (this.pull <= 0 || this.unreached > OUT_OF_REACH) && this.sees(target)) {
            this.pull = 400;
            this.unreached = 0;
            this.begin(PULL);
        } else if (phase == 2 && this.spit <= 0) {
            this.spit = 160;
            this.begin(SPIT);
        } else if (near && this.fist <= 0) {
            this.fist = phase == 3 ? 44 : 60;
            this.begin(FIST);
            this.face(target);
        } else {
            this.approach(target, near);
        }
    }

    private void begin(byte action) {
        this.body.act(action);
        this.body.getNavigator().clearPath();
        this.body.playSound(action == FIST ? UTSounds.colossusBreath : UTSounds.colossusCharge,
                3.0F, action == PULSE ? 1.3F : action == PULL ? 0.8F : 1.0F);
    }

    private void approach(EntityPlayer target, boolean near) {
        this.body.getLookHelper().setLookPositionWithEntity(target, 12.0F, 30.0F);
        if (near) {
            this.body.getNavigator().clearPath();
            this.turnTo(target);
        } else if (this.ticks % 10 == 0 || this.body.getNavigator().noPath()) {
            Path path = this.body.getNavigator().getPathToEntityLiving(target);
            if (path != null) {
                this.body.getNavigator().setPath(path, 1.0);
            }
        }
    }

    private void face(EntityLivingBase target) {
        float yaw = (float) Math.toDegrees(MathHelper.atan2(target.posZ - this.body.posZ,
                target.posX - this.body.posX)) - 90.0F;
        this.body.rotationYaw = this.body.renderYawOffset = this.body.rotationYawHead = yaw;
    }

    private void turnTo(EntityLivingBase target) {
        float yaw = (float) Math.toDegrees(MathHelper.atan2(target.posZ - this.body.posZ,
                target.posX - this.body.posX)) - 90.0F;
        float turn = MathHelper.clamp(MathHelper.wrapDegrees(yaw - this.body.rotationYaw), -12.0F, 12.0F);
        this.body.rotationYaw = this.body.renderYawOffset = this.body.rotationYaw + turn;
    }

    // ================= действия =================

    private void perform(Arena arena, List<EntityPlayer> foes) {
        byte action = this.body.action();
        int now = this.body.actionTicks;
        if (action == PULL) {
            if (now >= WINDUP[PULL] && now < LENGTH[PULL] - 4) {
                this.pull(foes);
            }
        } else if (now == WINDUP[action]) {
            switch (action) {
                case FIST: this.slam(); break;
                case PULSE: this.pulse(foes); break;
                case CALL: this.call(arena, foes); break;
                default: this.spit(arena, foes); break;
            }
        }
        if (now >= LENGTH[action]) {
            this.body.act(IDLE);
        }
    }

    private boolean inReach(EntityLivingBase target, double slack) {
        double x = target.posX - this.body.posX;
        double z = target.posZ - this.body.posZ;
        return Math.sqrt(x * x + z * z) - (this.body.width + target.width) / 2.0
                <= FIST_REACH - slack && target.posY < this.body.posY + 4.5
                && target.posY > this.body.posY - 2.0;
    }

    /** §4.2: урон 12, конус в три блока перед ним. */
    private void slam() {
        Vec3d ahead = Vec3d.fromPitchYaw(0.0F, this.body.renderYawOffset);
        for (EntityLivingBase next : this.body.world.getEntitiesWithinAABB(EntityLivingBase.class,
                this.body.getEntityBoundingBox().grow(FIST_REACH + 0.5, 0.5, FIST_REACH + 0.5),
                next -> !(next instanceof net.minecraft.entity.monster.IMob)
                        && !(next instanceof EntityPylonCore) && this.inReach(next, 0.0))) {
            Vec3d to = new Vec3d(next.posX - this.body.posX, 0.0, next.posZ - this.body.posZ);
            if (to.length() > this.body.width / 2.0 && to.normalize().dotProduct(ahead) < 0.4) {
                continue;
            }
            if (next.attackEntityFrom(DamageSource.causeMobDamage(this.body), FIST_DAMAGE)) {
                next.knockBack(this.body, 1.2F, -to.x, -to.z);
                next.velocityChanged = true;
            }
        }
        Vec3d spot = this.body.getPositionVector().add(ahead.scale(2.6));
        ((WorldServer) this.body.world).spawnParticle(EnumParticleTypes.BLOCK_CRACK, spot.x,
                spot.y + 0.1, spot.z, 60, 1.2, 0.1, 1.2, 0.15,
                net.minecraft.block.Block.getStateId(UTBlocks.riftTile.getDefaultState()));
        this.body.playSound(UTSounds.colossusSlam, 3.0F, 1.0F);
    }

    private Vec3d chest() {
        return this.body.getPositionVector().add(0.0, 2.8, 0.0);
    }

    private boolean sees(EntityLivingBase target) {
        return target.getDistance(this.body) <= PULL_RANGE && this.body.world.rayTraceBlocks(
                this.chest(), target.getPositionEyes(1.0F), false, true, false) == null;
    }

    private void pull(List<EntityPlayer> foes) {
        for (EntityPlayer next : foes) {
            Vec3d way = this.chest().subtract(next.getPositionVector().add(0.0, 1.0, 0.0));
            if (way.length() < 3.0 || !this.sees(next)) {
                continue;
            }
            Vec3d push = way.normalize().scale(PULL_FORCE);
            next.motionX = MathHelper.clamp(next.motionX + push.x, -PULL_LIMIT, PULL_LIMIT);
            next.motionZ = MathHelper.clamp(next.motionZ + push.z, -PULL_LIMIT, PULL_LIMIT);
            next.motionY = MathHelper.clamp(next.motionY + push.y, -PULL_LIMIT, 0.25);
            next.velocityChanged = true;
            next.fallDistance = 0.0F;
            if (this.body.actionTicks % 8 == 0) {
                SparkArc.flash(this.body.world, this.chest(), SparkArc.middle(next));
            }
        }
        this.fist = Math.min(this.fist, 4);
    }

    /** §4.2а: до 100 000 EU за волну на всех, 5 000 EU дают очко щита. */
    private void pulse(List<EntityPlayer> foes) {
        foes.removeIf(next -> next.getDistance(this.body) > PULSE_RANGE + this.body.width / 2.0);
        double taken = 0.0;
        for (int i = 0; i < foes.size(); i++) {
            double share = (ColossusRules.PULSE_EU - taken) / (foes.size() - i);
            double got = WornPower.drain(foes.get(i), share);
            if (got > 0.0) {
                SparkArc.flash(this.body.world, SparkArc.middle(foes.get(i)), this.chest());
                taken += got;
            }
        }
        if (taken > 0.0) {
            this.body.setShield(ColossusRules.shieldAfterPulse(this.body.shield(), taken));
        }
        this.body.playSound(UTSounds.teslaDischarge, 3.0F, 0.5F);
    }

    private int helpers(Arena arena) {
        return ColossusRules.reinforcements(arena.fighters().size(),
                arena.inhabitants(EntityMechanistServitor.class).size());
    }

    private void call(Arena arena, List<EntityPlayer> foes) {
        if (!(this.body.world.getTileEntity(this.body.pedestal()) instanceof TileAwakeningPedestal)) {
            return;
        }
        TileAwakeningPedestal keeper = (TileAwakeningPedestal)
                this.body.world.getTileEntity(this.body.pedestal());
        int side = this.rand.nextBoolean() ? 1 : -1;
        for (int i = this.helpers(arena); i > 0; i--, side = -side) {
            EntityMechanistServitor servitor = keeper.servitor(side * (RiftPlan.DOCK_X + 1.5),
                    (this.rand.nextInt(3) - 1) * 0.8, false);
            if (!foes.isEmpty()) {   // позванный знает, зачем пришёл, хоть и видит недалеко
                servitor.setAttackTarget(foes.get(this.rand.nextInt(foes.size())));
            }
        }
        this.body.playSound(SoundEvents.BLOCK_IRON_DOOR_OPEN, 3.0F, 0.6F);
    }

    private void spit(Arena arena, List<EntityPlayer> foes) {
        for (EntityPlayer next : foes) {
            Vec3d at = arena.fromCentre(next).add(next.motionX * 10.0, 0.0, next.motionZ * 10.0);
            double r = Math.max(1.0, Math.sqrt(at.x * at.x + at.z * at.z) / (RiftPlan.RADIUS - 2.0));
            this.body.world.spawnEntity(new EntityFluxPuddle(this.body.world, this.chest(),
                    arena.floor(at.x / r, at.z / r)));
        }
        this.body.playSound(SoundEvents.ENTITY_SLIME_SQUISH, 2.5F, 0.5F);
    }

    // ================= арена =================

    static DamageSource discharge(EntityLivingBase by) {
        return new EntityDamageSource("unboundtech.rift_discharge", by) {
            /** Бьёт снизу или сверху, поэтому поднятый щит не помогает. */
            @Nullable
            @Override
            public Vec3d getDamageLocation() {
                return null;
            }
        };
    }

    /** Голодный узел точит «пустотой» по единице; пустота под миром и команда бьют иначе. */
    static boolean nibble(EntityLivingBase body, DamageSource source, float amount) {
        return source == DamageSource.OUT_OF_WORLD && amount < 1000.0F && body.posY > -64.0;
    }

    /** Куски жил загораются за полторы секунды до разряда. */
    private void veins(Arena arena, List<EntityPlayer> foes) {
        if (--this.veins == VEIN_WARNING) {
            int mask = 0;
            for (EntityPlayer foe : foes) {
                mask |= 1 << this.nearestVein(arena.fromCentre(foe));
            }
            for (int i = 0; i < 6; i++) {
                mask |= 1 << this.rand.nextInt(RiftPlan.VEINS.size());
            }
            this.body.heatVeins(mask);
        } else if (this.veins <= 0) {
            this.veins = 90;
            int mask = this.body.hotVeins();
            this.body.heatVeins(0);
            boolean struck = false;
            for (EntityPlayer foe : foes) {
                Vec3d at = arena.fromCentre(foe);
                int under = RiftPlan.veinAt(MathHelper.floor(at.x + 0.5), MathHelper.floor(at.z + 0.5));
                if (under >= 0 && (mask >> under & 1) != 0 && at.y < 0.6) {
                    struck |= foe.attackEntityFrom(discharge(this.body), VEIN_DAMAGE);
                }
            }
            this.body.world.playSound(null, this.body.posX, this.body.posY, this.body.posZ,
                    UTSounds.teslaDischarge, net.minecraft.util.SoundCategory.HOSTILE,
                    struck ? 2.5F : 1.5F, 0.8F);
        }
    }

    private int nearestVein(Vec3d at) {
        int best = 0;
        double distance = Double.MAX_VALUE;
        for (int i = 0; i < RiftPlan.VEINS.size(); i++) {
            for (int[] cell : RiftPlan.VEINS.get(i)) {
                double d = (cell[0] - at.x) * (cell[0] - at.x) + (cell[1] - at.z) * (cell[1] - at.z);
                if (d < distance) {
                    distance = d;
                    best = i;
                }
            }
        }
        return best;
    }

    /** Третья фаза: молнии бьют куда попало, но место секунду искрит. */
    private void lightning(Arena arena, List<EntityPlayer> foes) {
        World world = this.body.world;
        if (this.ticks % 16 == 0 && !foes.isEmpty()) {
            Vec3d near = arena.fromCentre(foes.get(this.rand.nextInt(foes.size())));
            double x = near.x + this.rand.nextGaussian() * 4.0;
            double z = near.z + this.rand.nextGaussian() * 4.0;
            if (Math.sqrt(x * x + z * z) < RiftPlan.RADIUS - 1.0) {
                this.bolts.add(new Bolt(arena.floor(x, z)));
            }
        }
        for (Iterator<Bolt> it = this.bolts.iterator(); it.hasNext(); ) {
            Bolt bolt = it.next();
            if (--bolt.left > 0) {
                if (bolt.left % 3 == 0) {
                    ((WorldServer) world).spawnParticle(EnumParticleTypes.CRIT_MAGIC, bolt.at.x,
                            bolt.at.y + 0.1, bolt.at.z, 5, 0.6, 0.05, 0.6, 0.05);
                }
                continue;
            }
            it.remove();
            Vec3d from = arena.fromCentre(this.body);
            double r = Math.sqrt(from.x * from.x + from.z * from.z);
            SparkArc.flash(world, bolt.at.add(this.rand.nextGaussian(),
                    RiftPlan.ceiling(Math.min(r, 19.0)) - 0.5, this.rand.nextGaussian()), bolt.at);
            world.playSound(null, bolt.at.x, bolt.at.y, bolt.at.z, UTSounds.teslaDischarge,
                    net.minecraft.util.SoundCategory.HOSTILE, 1.5F, 1.0F + this.rand.nextFloat() * 0.3F);
            for (EntityPlayer foe : foes) {
                double x = foe.posX - bolt.at.x;
                double z = foe.posZ - bolt.at.z;
                if (x * x + z * z < BOLT_RADIUS * BOLT_RADIUS) {
                    foe.attackEntityFrom(discharge(this.body), BOLT_DAMAGE);
                }
            }
        }
    }
}
