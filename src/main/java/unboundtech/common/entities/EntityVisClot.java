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

/** Сгусток вис из недоделанного жезла Мастерового: летит медленно, от него можно уйти. */
public class EntityVisClot extends EntityThrowable {

    private static final float SPEED = 0.7F;
    private static final float DAMAGE = 5.0F;
    /** Десять блоков пути. */
    private static final int LIFE = 15;

    public EntityVisClot(World world) {
        super(world);
        this.setSize(0.3F, 0.3F);
    }

    EntityVisClot(World world, EntityLivingBase thrower, Vec3d from, Vec3d way) {
        super(world, thrower);
        this.setSize(0.3F, 0.3F);
        this.ignoreEntity = thrower;   // иначе ваниль пропустит того, кто стоит вплотную
        this.setPosition(from.x, from.y - 0.15, from.z);
        this.shoot(way.x, way.y, way.z, SPEED, 0.0F);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (this.world.isRemote) {
            this.world.spawnParticle(EnumParticleTypes.CRIT_MAGIC, this.posX, this.posY + 0.15,
                    this.posZ, 0.0, 0.0, 0.0);
        } else if (this.ticksExisted > LIFE) {
            this.burst();
        }
    }

    @Override
    protected float getGravityVelocity() {
        return 0.0F;
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        Entity hit = result.entityHit;
        if (this.world.isRemote || hit != null && RiftFolk.is(hit)) {
            return;   // своих облетает
        }
        if (hit != null) {
            hit.attackEntityFrom(new EntityDamageSourceIndirect("mob", this, this.getThrower())
                    .setProjectile(), DAMAGE);
        }
        this.burst();
    }

    private void burst() {
        ((WorldServer) this.world).spawnParticle(EnumParticleTypes.CRIT_MAGIC, this.posX,
                this.posY + 0.15, this.posZ, 12, 0.15, 0.15, 0.15, 0.2);
        this.playSound(SoundEvents.BLOCK_GLASS_BREAK, 0.4F, 1.8F);
        this.setDead();
    }
}
