package unboundtech.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.particle.Particle;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderSpecificHandEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import unboundtech.UnboundTech;
import unboundtech.common.UTItems;
import unboundtech.common.items.ItemFluxMachinegun;

/** Пулемёт на клиенте: шаг стрелка, поза, гильзы и дым. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class MachinegunView {

    /** Ваниль умножает шаг на 0.2, пока предмет «используют»; у пулемёта своё замедление. */
    private static final float USING_ITEM_STEP = 5.0F;
    private static final double SEEN_FROM = 48.0;
    private static final float SMOKE_FROM = 0.6F * ItemFluxMachinegun.HEAT_TICKS;
    /** Столько тиков после щелчка рука не «ныряет». */
    private static final int STEADY_TICKS = 6;

    /** Последний увиденный остаток ленты: убыло — был выстрел. */
    private static final Map<EntityPlayer, Integer> SEEN = new WeakHashMap<>();
    private static int steadyUntil;

    private MachinegunView() {
    }

    private static boolean isGun(ItemStack stack) {
        return stack.getItem() instanceof ItemFluxMachinegun;
    }

    @SubscribeEvent
    public static void onInput(InputUpdateEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        if (player.isHandActive() && !player.isRiding() && isGun(player.getActiveItemStack())) {
            event.getMovementInput().moveForward *= USING_ITEM_STEP;
            event.getMovementInput().moveStrafe *= USING_ITEM_STEP;
        }
    }

    /** Каждый щелчок ваниль показывает нырком руки, а очереди это ни к чему. */
    @SubscribeEvent
    public static void onHand(RenderSpecificHandEvent event) {
        if (event.getHand() == EnumHand.MAIN_HAND && isGun(event.getItemStack())
                && event.getSwingProgress() <= 0.0F
                && Minecraft.getMinecraft().player.ticksExisted <= steadyUntil) {
            BayonetThrust.drawHeld(event, 0.0F, 0.0F, 0.0F);
        }
    }

    /** Держат двумя руками. */
    @SubscribeEvent
    public static void onPlayer(RenderLivingEvent.Pre<AbstractClientPlayer> event) {
        ModelBase model = event.getRenderer().getMainModel();
        if (event.getEntity() instanceof EntityPlayer && model instanceof ModelBiped
                && isGun(event.getEntity().getHeldItemMainhand())) {
            if (event.getEntity().getPrimaryHand() == EnumHandSide.RIGHT) {
                ((ModelBiped) model).rightArmPose = ModelBiped.ArmPose.BOW_AND_ARROW;
            } else {
                ((ModelBiped) model).leftArmPose = ModelBiped.ArmPose.BOW_AND_ARROW;
            }
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END || mc.world == null || mc.player == null
                || mc.isGamePaused()) {
            return;
        }
        if (isGun(mc.player.getHeldItemMainhand()) && mc.gameSettings.keyBindUseItem.isKeyDown()) {
            steadyUntil = mc.player.ticksExisted + STEADY_TICKS;
        } else if (steadyUntil > mc.player.ticksExisted + STEADY_TICKS) {
            steadyUntil = 0;   // новый игрок после смерти или входа в мир
        }
        for (EntityPlayer player : mc.world.playerEntities) {
            ItemStack gun = player.getHeldItemMainhand();
            if (!isGun(gun) || player.getDistanceSq(mc.player) > SEEN_FROM * SEEN_FROM) {
                SEEN.remove(player);
                continue;
            }
            int count = ItemFluxMachinegun.ammoCount(gun);
            Integer before = SEEN.put(player, count);
            long now = mc.world.getTotalWorldTime();
            if (before != null && count == before - 1) {
                mc.effectRenderer.addEffect(new Casing(mc.world, player));
            }
            if (ItemFluxMachinegun.heat(gun, now) > SMOKE_FROM && now % 6 == 0) {
                Vec3d muzzle = beside(player, 1.35, 0.32, -0.28);
                mc.world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, muzzle.x, muzzle.y, muzzle.z,
                        0.0, 0.03, 0.0);
            }
        }
    }

    /** Разряд искрового патрона: голубая молния от цели к соседу, видная и днём. */
    public static void arc(double[] ends) {
        World world = Minecraft.getMinecraft().world;
        if (world != null) {
            Minecraft.getMinecraft().effectRenderer.addEffect(new SparkArcParticle(world,
                    new Vec3d(ends[0], ends[1], ends[2]), new Vec3d(ends[3], ends[4], ends[5])));
        }
    }

    /** Точка возле рук: вперёд по взгляду, вбок к рабочей руке и вверх. */
    private static Vec3d beside(EntityPlayer player, double forward, double aside, double up) {
        double side = player.getPrimaryHand() == EnumHandSide.RIGHT ? aside : -aside;
        return player.getPositionEyes(1.0F).add(player.getLookVec().scale(forward))
                .add(Vec3d.fromPitchYaw(0.0F, player.rotationYaw + 90.0F).scale(side))
                .add(0.0, up, 0.0);
    }

    /** Стреляная гильза: только для вида, подобрать её нельзя (`cartridges.md` §4.1). */
    private static final class Casing extends Particle {

        private final float spin;

        Casing(World world, EntityPlayer player) {
            super(world, 0.0, 0.0, 0.0);
            Vec3d from = beside(player, 0.9, 0.5, -0.3);
            this.setPosition(from.x, from.y, from.z);
            this.prevPosX = from.x;
            this.prevPosY = from.y;
            this.prevPosZ = from.z;
            Vec3d aside = Vec3d.fromPitchYaw(0.0F, player.rotationYaw + 90.0F)
                    .scale(player.getPrimaryHand() == EnumHandSide.RIGHT ? 1.0 : -1.0);
            this.motionX = player.motionX + aside.x * (0.12 + 0.05 * this.rand.nextFloat());
            this.motionY = 0.16 + 0.06 * this.rand.nextFloat();
            this.motionZ = player.motionZ + aside.z * (0.12 + 0.05 * this.rand.nextFloat());
            this.setParticleTexture(Minecraft.getMinecraft().getRenderItem().getItemModelMesher()
                    .getParticleIcon(UTItems.casing));
            this.particleGravity = 0.9F;
            this.particleScale = 0.3F;
            this.particleMaxAge = 24 + this.rand.nextInt(12);
            this.particleRed = 1.0F;
            this.particleGreen = 1.0F;
            this.particleBlue = 1.0F;
            this.spin = 0.5F + 0.4F * this.rand.nextFloat();
        }

        @Override
        public int getFXLayer() {
            return 1;   // атлас предметов
        }

        @Override
        public void onUpdate() {
            super.onUpdate();
            this.prevParticleAngle = this.particleAngle;
            if (!this.onGround) {
                this.particleAngle += this.spin;
            }
        }
    }
}
