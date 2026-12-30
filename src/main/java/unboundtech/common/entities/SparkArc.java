package unboundtech.common.entities;

import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.common.entities.golems.EntityGolemBase;
import unboundtech.UnboundTech;
import unboundtech.common.UTSounds;

/** Разряд искрового патрона (`cartridges.md` §4.2–4.3): с цели на тех, кто рядом. */
public final class SparkArc {

    public static final double RANGE = 4.0;
    /** Одиночный патрон достаёт двоих, лента всех вокруг. */
    public static final int CARTRIDGE_TARGETS = 2;
    /** Соседям достаётся половина того, что получила цель. */
    public static final float SHARE = 0.5F;

    private static final double VISIBLE_FROM = 48.0;
    private static final SimpleNetworkWrapper NET =
            NetworkRegistry.INSTANCE.newSimpleChannel(UnboundTech.MODID);

    private SparkArc() {
    }

    public static void register() {
        NET.registerMessage(Show.class, Flash.class, 0, Side.CLIENT);
    }

    /** Кого разряд не ищет: своих, их зверей и игроков там, где бои между ними запрещены. */
    public static boolean spares(@Nullable Entity owner, EntityLivingBase target) {
        if (target == owner || !target.isEntityAlive() || target instanceof EntityArmorStand
                || target instanceof EntityPlayer && (((EntityPlayer) target).isSpectator()
                        || ((EntityPlayer) target).isCreative())) {
            return true;
        }
        if (owner == null) {
            return false;
        }
        return owner.isRidingSameEntity(target) || belongs(target, owner)
                || owner.isOnSameTeam(target)
                || target instanceof EntityPlayer && target.world.getMinecraftServer() != null
                        && !target.world.getMinecraftServer().isPVPEnabled();
    }

    /** Питомец, сундук-путешественник, лошадь или голем этого хозяина. */
    private static boolean belongs(EntityLivingBase target, Entity owner) {
        if (target instanceof EntityGolemBase) {
            return owner.getName().equals(((EntityGolemBase) target).getOwnerName());
        }
        return owner.getUniqueID().equals(target instanceof AbstractHorse
                ? ((AbstractHorse) target).getOwnerUniqueId()
                : target instanceof IEntityOwnable ? ((IEntityOwnable) target).getOwnerId() : null);
    }

    /**
     * Бьёт ближайших к точке, но не сквозь стены.
     *
     * @param skip кого уже ударил сам выстрел и кого трогать нельзя
     */
    /** @return сколько целей достала молния */
    public static int strike(Entity shot, @Nullable EntityLivingBase shooter, Vec3d from,
                       double range, Predicate<EntityLivingBase> skip, float damage, int limit) {
        World world = shot.world;
        List<EntityLivingBase> near = world.getEntitiesWithinAABB(EntityLivingBase.class,
                new AxisAlignedBB(from.x, from.y, from.z, from.x, from.y, from.z).grow(range),
                next -> !skip.test(next)
                        && !spares(shooter, next)
                        && middle(next).distanceTo(from) <= range + next.width / 2.0
                        && world.rayTraceBlocks(from, middle(next), false, true, false) == null);
        near.sort(Comparator.comparingDouble(next -> next.getDistanceSq(from.x, from.y, from.z)));
        for (EntityLivingBase next : near.subList(0, Math.min(limit, near.size()))) {
            Vec3d to = middle(next);
            int guard = next.hurtResistantTime;
            next.hurtResistantTime = 0;
            next.hurtResistantTime = next.attackEntityFrom(
                    DamageSource.causeIndirectDamage(shot, shooter), damage)
                    ? EntityFluxBullet.SHORT_GUARD : guard;
            flash(world, from, to);
        }
        if (!near.isEmpty()) {
            world.playSound(null, from.x, from.y, from.z, UTSounds.teslaDischarge,
                    SoundCategory.PLAYERS, 0.25F, 1.8F);
        }
        return Math.min(limit, near.size());
    }

    /** Только молния, без удара; видят все, кто рядом. */
    public static void flash(World world, Vec3d from, Vec3d to) {
        NET.sendToAllAround(new Flash(from, to), new NetworkRegistry.TargetPoint(
                world.provider.getDimension(), from.x, from.y, from.z, VISIBLE_FROM));
    }

    static void flash(Entity from, Vec3d to) {
        flash(from.world, middle(from), to);
    }

    public static Vec3d middle(Entity entity) {
        return new Vec3d(entity.posX, entity.posY + entity.height * 0.6, entity.posZ);
    }

    /** Молния между двумя точками, только для глаз. */
    public static final class Flash implements IMessage {

        private final double[] ends = new double[6];

        public Flash() {
        }

        private Flash(Vec3d from, Vec3d to) {
            this.ends[0] = from.x;
            this.ends[1] = from.y;
            this.ends[2] = from.z;
            this.ends[3] = to.x;
            this.ends[4] = to.y;
            this.ends[5] = to.z;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            for (int i = 0; i < 6; i++) {
                this.ends[i] = buf.readDouble();
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            for (double end : this.ends) {
                buf.writeDouble(end);
            }
        }
    }

    public static final class Show implements IMessageHandler<Flash, IMessage> {

        @Override
        public IMessage onMessage(Flash message, MessageContext ctx) {
            draw(message.ends);
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void draw(double[] ends) {
            Minecraft mc = Minecraft.getMinecraft();
            mc.addScheduledTask(() -> unboundtech.client.MachinegunView.arc(ends));
        }
    }
}
