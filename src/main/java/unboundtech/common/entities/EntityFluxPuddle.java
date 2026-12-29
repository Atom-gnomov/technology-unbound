package unboundtech.common.entities;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.init.MobEffects;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import thaumcraft.common.Thaumcraft;

/**
 * Флюкс-сгусток Колосса: перелетает к месту, растекается лужей и держится
 * десять секунд. Кто в ней стоит, вязнет, обжигается и копит временное искажение.
 */
public class EntityFluxPuddle extends Entity {

    public static final int FLIGHT = 18;
    private static final int SPREAD = 20;
    private static final int LIFE = 240;
    public static final float RADIUS = 2.2F;

    private static final DataParameter<BlockPos> FROM =
            EntityDataManager.createKey(EntityFluxPuddle.class, DataSerializers.BLOCK_POS);

    public EntityFluxPuddle(World world) {
        super(world);
        this.setSize(RADIUS * 2.0F, 0.3F);
        this.noClip = true;
    }

    EntityFluxPuddle(World world, Vec3d from, Vec3d to) {
        this(world);
        this.setPosition(to.x, to.y + 0.02, to.z);
        this.dataManager.set(FROM, new BlockPos(from));
    }

    @Override
    protected void entityInit() {
        this.dataManager.register(FROM, BlockPos.ORIGIN);
    }

    /** Где сгусток, пока он летит, от своего места. */
    public Vec3d flight(float age) {
        double t = Math.min(1.0, age / FLIGHT);
        BlockPos from = this.dataManager.get(FROM);
        return new Vec3d(from.getX() + 0.5 - this.posX, from.getY() + 0.5 - this.posY,
                from.getZ() + 0.5 - this.posZ).scale(1.0 - t)
                .add(0.0, Math.sin(t * Math.PI) * 2.0, 0.0);
    }

    /** Доля полного размера: растекается, в конце высыхает. */
    public float spread(float age) {
        float grown = Math.min(1.0F, (age - FLIGHT) / SPREAD);
        return Math.max(0.0F, Math.min(grown, (LIFE - age) / 30.0F));
    }

    @Override
    public void onUpdate() {
        this.prevPosX = this.posX;
        this.prevPosY = this.posY;
        this.prevPosZ = this.posZ;
        this.firstUpdate = false;
        if (this.world.isRemote) {
            return;
        }
        if (this.ticksExisted == FLIGHT) {
            this.playSound(SoundEvents.ENTITY_SLIME_ATTACK, 1.2F, 0.6F);
        } else if (this.ticksExisted > LIFE) {
            this.setDead();
        } else if (this.ticksExisted > FLIGHT + SPREAD / 2 && this.ticksExisted % 20 == 0) {
            double reach = RADIUS * this.spread(this.ticksExisted);
            for (EntityPlayer player : this.world.getEntitiesWithinAABB(EntityPlayer.class,
                    new AxisAlignedBB(this.posX - reach, this.posY - 0.5, this.posZ - reach,
                            this.posX + reach, this.posY + 0.6, this.posZ + reach),
                    next -> !next.isCreative() && !next.isSpectator() && next.isEntityAlive())) {
                double x = player.posX - this.posX;
                double z = player.posZ - this.posZ;
                if (x * x + z * z <= reach * reach) {
                    Thaumcraft.addWarpToPlayer(player, 1, true);
                    player.attackEntityFrom(DamageSource.MAGIC, 1.0F);
                    player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 30, 1));
                }
            }
        }
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    /** Лужа принадлежит бою: сохранять её незачем. */
    @Override
    public boolean writeToNBTOptional(NBTTagCompound tag) {
        return false;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {
    }
}
