package unboundtech.common.entities;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import unboundtech.common.radiation.RadClouds;
import unboundtech.common.radiation.RadRules;

/** Брошенный Споровый мешок. */
public class EntitySporeSac extends EntityThrowable {

    public EntitySporeSac(World world) {
        super(world);
    }

    public EntitySporeSac(World world, EntityLivingBase thrower) {
        super(world, thrower);
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (!this.world.isRemote) {
            this.playSound(SoundEvents.ENTITY_SLIME_ATTACK, 1.0F, 0.6F);
            RadClouds.add(this.world, result.hitVec, RadRules.CLOUD_RADIUS, RadRules.SPORES);
            this.setDead();
        }
    }
}
