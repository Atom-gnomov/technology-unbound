package unboundtech.common.entities;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import unboundtech.common.radiation.Mutation;
import unboundtech.common.radiation.RadClouds;
import unboundtech.common.radiation.RadRules;
import unboundtech.common.radiation.Radiation;

/** Сгусток Фокуса Распада. */
public class EntityDecayBolt extends EntityThrowable {

    public static final float SPEED = 1.2F;
    private static final double REACH = 24.0;
    private static final float DAMAGE = 4.0F;
    private static final int SICKNESS = 400;
    private static final int LIFE = 60;

    private Vec3d from;
    private int potency;
    private boolean dust;
    private boolean downpour;

    public EntityDecayBolt(World world) {
        super(world);
        this.setSize(0.3F, 0.3F);
    }

    public EntityDecayBolt(World world, EntityLivingBase thrower, int potency, boolean dust, boolean downpour) {
        super(world, thrower);
        this.setSize(0.3F, 0.3F);
        this.from = this.getPositionVector();
        this.potency = potency;
        this.dust = dust;
        this.downpour = downpour;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (this.world.isRemote) {
            this.world.spawnParticle(EnumParticleTypes.REDSTONE, this.posX, this.posY + 0.15, this.posZ, 0.4, 0.95, 0.15);
        } else if (!this.isDead && (this.ticksExisted > LIFE
                || this.from != null && this.from.squareDistanceTo(this.posX, this.from.y, this.posZ) > REACH * REACH)) {
            this.burst(this.getPositionVector());
        }
    }

    @Override
    protected float getGravityVelocity() {
        return 0.03F;
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (this.world.isRemote) {
            return;
        }
        if (!this.dust && result.entityHit instanceof EntityLivingBase) {
            EntityLivingBase body = (EntityLivingBase) result.entityHit;
            float damage = DAMAGE + this.potency;
            if (immune(body) || this.downpour && Radiation.shielded(body)) {
                damage *= 2.0F;
            }
            if (body.attackEntityFrom(DamageSource.causeThrownDamage(this, this.getThrower()), damage)) {
                Radiation.expose(body, SICKNESS, SICKNESS);
            }
        }
        this.burst(result.hitVec);
    }

    /** Порождения радиации: облучить их нельзя, остаётся только бить. */
    private static boolean immune(Entity body) {
        return Mutation.is(body) || body instanceof EntityRadTentacle;
    }

    private void burst(Vec3d at) {
        if (this.dust) {
            RadClouds.add(this.world, at, RadRules.CLOUD_RADIUS, RadRules.SPORES);
        }
        ((WorldServer) this.world).spawnParticle(EnumParticleTypes.SLIME, at.x, at.y + 0.1, at.z,
                12, 0.2, 0.15, 0.2, 0.05);
        this.playSound(SoundEvents.BLOCK_LAVA_EXTINGUISH, 0.4F, 1.4F);
        this.setDead();
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setByte("Potency", (byte) this.potency);
        tag.setBoolean("Dust", this.dust);
        tag.setBoolean("Downpour", this.downpour);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        this.potency = tag.getByte("Potency");
        this.dust = tag.getBoolean("Dust");
        this.downpour = tag.getBoolean("Downpour");
    }
}
