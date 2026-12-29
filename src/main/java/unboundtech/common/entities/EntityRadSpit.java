package unboundtech.common.entities;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import unboundtech.common.radiation.Mutation;
import unboundtech.common.radiation.Radiation;
import unboundtech.common.radiation.TentacleRules;

/** Плевок Рад-Щупальца: ком слизи по дуге. Блоков не портит. */
public class EntityRadSpit extends EntityThrowable {

    private static final double SPEED = 0.6;
    private static final float FALL = 0.05F;
    private static final int LIFE = 60;

    public EntityRadSpit(World world) {
        super(world);
        this.setSize(0.4F, 0.4F);
    }

    EntityRadSpit(World world, EntityLivingBase thrower, Vec3d from, Vec3d to) {
        super(world, thrower);
        this.setSize(0.4F, 0.4F);
        this.ignoreEntity = thrower;
        this.setPosition(from.x, from.y, from.z);
        Vec3d way = to.subtract(from);
        double flat = Math.sqrt(way.x * way.x + way.z * way.z);
        double time = Math.max(6.0, flat / SPEED);   // вплотную тоже летит дугой, а не гвоздём в пол
        this.motionX = way.x / time;
        this.motionY = way.y / time + FALL * time / 2.0;
        this.motionZ = way.z / time;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (this.world.isRemote) {
            this.world.spawnParticle(EnumParticleTypes.REDSTONE, this.posX, this.posY + 0.2, this.posZ, 0.4, 0.95, 0.15);
        } else if (this.ticksExisted > LIFE) {
            this.setDead();
        }
    }

    @Override
    protected float getGravityVelocity() {
        return FALL;
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        Entity hit = result.entityHit;
        if (this.world.isRemote || hit != null && (Mutation.is(hit) || hit instanceof EntityRadTentacle)) {
            return;   // своих облетает
        }
        // картины и рамки не трогает; от сложности урон зависит так же, как у хлыста
        if (hit instanceof EntityLivingBase && hit.attackEntityFrom(new EntityDamageSourceIndirect("mob", this,
                this.getThrower()).setProjectile().setDifficultyScaled(), TentacleRules.SPIT_DAMAGE)) {
            Radiation.expose((EntityLivingBase) hit, TentacleRules.SPIT_DOSE, TentacleRules.SPIT_DOSE);
        }
        ((WorldServer) this.world).spawnParticle(EnumParticleTypes.SLIME, this.posX, this.posY + 0.2, this.posZ,
                14, 0.25, 0.15, 0.25, 0.05);
        this.playSound(SoundEvents.ENTITY_SLIME_SQUISH, 0.8F, 0.7F);
        this.setDead();
    }
}
