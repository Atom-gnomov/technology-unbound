package unboundtech.common.entities;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Луч Дезинтегратора для глаз: урон к этому времени уже нанесён. */
public final class DisintegratorBeam {

    private static final double VISIBLE_FROM = 64.0;
    private static final SimpleNetworkWrapper NET =
            NetworkRegistry.INSTANCE.newSimpleChannel("unboundtech_beam");

    private DisintegratorBeam() {
    }

    public static void register() {
        NET.registerMessage(Show.class, Shot.class, 0, Side.CLIENT);
    }

    /** @param gone на том конце луча кого-то не стало */
    public static void show(EntityPlayer player, EnumHand hand, Vec3d end, boolean gone) {
        boolean right = (hand == EnumHand.MAIN_HAND) == (player.getPrimaryHand() == EnumHandSide.RIGHT);
        Vec3d look = player.getLookVec();
        Vec3d side = Vec3d.fromPitchYaw(0.0F, player.rotationYaw + 90.0F).scale(right ? 0.34 : -0.34);
        Vec3d muzzle = player.getPositionEyes(1.0F).add(look.scale(0.9)).add(side).add(0.0, -0.24, 0.0);
        NET.sendToAllAround(new Shot(muzzle, end, gone), new NetworkRegistry.TargetPoint(
                player.dimension, player.posX, player.posY, player.posZ, VISIBLE_FROM));
    }

    public static final class Shot implements IMessage {

        private final double[] ends = new double[6];
        private boolean gone;

        public Shot() {
        }

        private Shot(Vec3d from, Vec3d to, boolean gone) {
            this.ends[0] = from.x;
            this.ends[1] = from.y;
            this.ends[2] = from.z;
            this.ends[3] = to.x;
            this.ends[4] = to.y;
            this.ends[5] = to.z;
            this.gone = gone;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            for (int i = 0; i < 6; i++) {
                this.ends[i] = buf.readDouble();
            }
            this.gone = buf.readBoolean();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            for (double end : this.ends) {
                buf.writeDouble(end);
            }
            buf.writeBoolean(this.gone);
        }
    }

    public static final class Show implements IMessageHandler<Shot, IMessage> {

        @Override
        public IMessage onMessage(Shot message, MessageContext ctx) {
            draw(message);
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void draw(Shot shot) {
            Minecraft.getMinecraft().addScheduledTask(() -> unboundtech.client.BeamView.add(
                    new Vec3d(shot.ends[0], shot.ends[1], shot.ends[2]),
                    new Vec3d(shot.ends[3], shot.ends[4], shot.ends[5]), shot.gone));
        }
    }
}
