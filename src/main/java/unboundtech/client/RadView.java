package unboundtech.client;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.tileentity.TileEntityBeaconRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.IRenderHandler;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.opengl.GL11;
import unboundtech.UnboundTech;
import unboundtech.common.UTSounds;
import unboundtech.common.UTBlocks;
import unboundtech.common.radiation.Mutation;
import unboundtech.common.radiation.RadRules;
import unboundtech.common.radiation.Radiation;
import unboundtech.common.world.BiomeRottingWastes;
import unboundtech.module.UTModule;

/** Рад-гроза на экране: жёлтое небо, зелёный дождь, треск счётчика и столб над очагом. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class RadView {

    private static final ResourceLocation RAIN =
            new ResourceLocation(UnboundTech.MODID, "textures/environment/rad_rain.png");
    private static final ResourceLocation PLAIN = new ResourceLocation("textures/environment/rain.png");
    private static final ResourceLocation SNOW = new ResourceLocation("textures/environment/snow.png");
    private static final float[] BEAM = {0.45F, 1.0F, 0.2F};
    private static final Random RANDOM = new Random();

    private static int left;
    private static BlockPos focus;
    private static int wave;
    private static boolean rooted;
    private static int bars;
    private static float shown;
    private static float before;
    private static int clock;
    /** Насколько игрок в Гниющих Пустошах, от 0 до 1. */
    private static float waste;
    private static float wasteBefore;
    private static float wasteGoal;
    private static int need = -1;
    private static BlockPos crater;
    private static boolean layered;

    private RadView() {
    }

    public static void storm(int ticks, BlockPos at, int mutants, boolean tentacle) {
        left = ticks;
        focus = at;
        wave = mutants;
        rooted = tentacle;
    }

    public static void wastes(int mutants, BlockPos at) {
        need = mutants;
        crater = at;
    }

    public static boolean goggles() {
        return RiftLight.goggles();
    }

    private static boolean wasteland(World world, BlockPos at) {
        return UTModule.RADIATION.isEnabled() && world.getBiome(at) == BiomeRottingWastes.ONE;
    }

    private static float wasteland(float partialTicks) {
        return wasteBefore + (waste - wasteBefore) * partialTicks;
    }

    /** Доля Пустошей вокруг: у края небо желтеет постепенно, а не по черте биома. */
    private static float share(Minecraft mc) {
        int found = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                found += wasteland(mc.world, new BlockPos(mc.player.posX + dx * 8, 64.0, mc.player.posZ + dz * 8)) ? 1 : 0;
            }
        }
        return Math.min(1.0F, found / 18.0F);
    }

    public static void mark(int id) {
        WorldClient world = Minecraft.getMinecraft().world;
        Entity body = world == null ? null : world.getEntityByID(id);
        if (body instanceof EntityLiving && !Mutation.is(body)) {
            String name = body.getName();
            body.getEntityData().setBoolean(Mutation.TAG, true);
            EntityLiving mob = (EntityLiving) body;
            mob.setCustomNameTag(I18n.format("unboundtech.mutant", name));
            mob.setAlwaysRenderNameTag(true);
        }
    }

    @SubscribeEvent
    public static void onLoad(WorldEvent.Load event) {
        if (event.getWorld().isRemote) {
            left = 0;
            focus = null;
            shown = 0.0F;
            before = 0.0F;
            waste = 0.0F;
            wasteBefore = 0.0F;
            wasteGoal = 0.0F;
            need = -1;
        }
    }

    private static float strength(float partialTicks) {
        return before + (shown - before) * partialTicks;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END || mc.world == null || mc.player == null || mc.isGamePaused()) {
            return;
        }
        if (!layered) {
            layered = true;
            LayerMutation.attach();
            LayerGoggles.attach();
            LayerMechArmor.attach();
        }
        clock++;
        left = Math.max(0, left - 1);
        before = shown;
        shown += MathHelper.clamp(RadRules.strength(left) - shown, -0.02F, 0.02F);
        if (clock % 10 == 0) {
            wasteGoal = share(mc);
        }
        wasteBefore = waste;
        waste += MathHelper.clamp(wasteGoal - waste, -0.02F, 0.02F);
        float power = Math.max(shown, waste);
        boolean on = power > 0.01F;
        mc.world.provider.setWeatherRenderer(swap(mc.world.provider.getWeatherRenderer(), Rain.ONE, on));
        mc.world.provider.setSkyRenderer(swap(mc.world.provider.getSkyRenderer(), Sky.ONE,
                shown > 0.01F && mc.world.getRainStrength(1.0F) > 0.95F || waste > 0.5F));
        if (on) {
            boolean open = Radiation.open(mc.player);
            if (RANDOM.nextFloat() < power * (open ? 0.45F : 0.09F)) {
                mc.world.playSound(mc.player.posX, mc.player.posY, mc.player.posZ, UTSounds.geigerClick,
                        SoundCategory.WEATHER, open ? 0.55F : 0.12F, 0.9F + RANDOM.nextFloat() * 0.25F, false);
            }
            if (waste > 0.5F && open && mc.world.getRainStrength(1.0F) < 0.2F && RANDOM.nextInt(9) == 0) {
                mc.world.playSound(mc.player.posX + RANDOM.nextInt(9) - 4, mc.player.posY, mc.player.posZ
                        + RANDOM.nextInt(9) - 4, SoundEvents.WEATHER_RAIN, SoundCategory.WEATHER, 0.12F, 0.9F, false);
            }
            splash(mc);
        }
    }

    /** Льёт ли над этим столбцом зелёный дождь. */
    private static boolean pours(World world, BlockPos at) {
        return shown > 0.01F || wasteland(world, at);
    }

    /** Ставит наш обработчик на свободное место и снимает только свой. */
    private static IRenderHandler swap(IRenderHandler now, IRenderHandler ours, boolean on) {
        if (now != null && now != ours) {
            return now;
        }
        return on ? ours : null;
    }

    private static void splash(Minecraft mc) {
        if (mc.gameSettings.particleSetting == 2) {
            return;
        }
        for (int i = 0; i < 5; i++) {
            BlockPos at = mc.world.getPrecipitationHeight(new BlockPos(mc.player.posX + RANDOM.nextInt(17) - 8, 0,
                    mc.player.posZ + RANDOM.nextInt(17) - 8));
            if (i < 2 && wasteland(mc.world, at)) {   // пепел сыплется и без дождя
                mc.world.spawnParticle(EnumParticleTypes.FALLING_DUST, at.getX() + RANDOM.nextDouble(),
                        Math.max(at.getY() + 1.0, mc.player.posY + 1.0 + RANDOM.nextDouble() * 7.0),
                        at.getZ() + RANDOM.nextDouble(), 0.0, 0.0, 0.0,
                        Block.getStateId(UTBlocks.ashLayer.getDefaultState()));
            }
            if (Math.abs(at.getY() - mc.player.posY) < 10.0 && pours(mc.world, at)) {
                mc.world.spawnParticle(EnumParticleTypes.REDSTONE, at.getX() + RANDOM.nextDouble(), at.getY() + 0.1,
                        at.getZ() + RANDOM.nextDouble(), 0.4, 0.9, 0.15);
            }
        }
    }

    @SubscribeEvent
    public static void onFogColour(EntityViewRenderEvent.FogColors event) {
        float power = strength((float) event.getRenderPartialTicks()) * 0.85F;
        if (power <= 0.0F && waste <= 0.0F || event.getState().getMaterial().isLiquid() || blind(event.getEntity())) {
            return;
        }
        float day = Minecraft.getMinecraft().world.getSunBrightness((float) event.getRenderPartialTicks());
        event.setRed(blend(event.getRed(), 0.70F * day, power));
        event.setGreen(blend(event.getGreen(), 0.66F * day, power));
        event.setBlue(blend(event.getBlue(), 0.26F * day, power));
        haze(event, day);
    }

    /** Над Пустошами муть серее грозовой и не темнеет до черноты даже ночью. */
    private static void haze(EntityViewRenderEvent.FogColors event, float day) {
        float power = wasteland((float) event.getRenderPartialTicks());
        float light = Math.max(day, 0.4F);
        event.setRed(blend(event.getRed(), 0.60F * light, power));
        event.setGreen(blend(event.getGreen(), 0.57F * light, power));
        event.setBlue(blend(event.getBlue(), 0.33F * light, power));
    }

    @SubscribeEvent
    public static void onFog(EntityViewRenderEvent.RenderFogEvent event) {
        float power = strength((float) event.getRenderPartialTicks());
        float thick = wasteland((float) event.getRenderPartialTicks());
        if ((power > 0.0F || thick > 0.0F) && !event.getState().getMaterial().isLiquid() && !blind(event.getEntity())) {
            float far = event.getFarPlaneDistance();
            float start = far * blend(event.getFogMode() < 0 ? 0.0F : 0.75F, 0.05F, power);
            float end = far * blend(1.0F, 0.8F, power);
            GlStateManager.setFogStart(blend(start, Math.min(start, 6.0F), thick));
            GlStateManager.setFogEnd(blend(end, Math.min(end, 56.0F), thick));
        }
    }

    /** Слепота темнее грозы, её туман не трогаем. */
    private static boolean blind(Entity eye) {
        return eye instanceof EntityLivingBase && ((EntityLivingBase) eye).isPotionActive(MobEffects.BLINDNESS);
    }

    private static float blend(float from, float to, float share) {
        return from + (to - from) * share;
    }

    @SubscribeEvent
    public static void onWorldDrawn(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity eye = mc.getRenderViewEntity();
        if (focus == null || left <= 0 || eye == null
                || rooted && eye.getDistanceSqToCenter(focus) < 24.0 * 24.0) {   // вблизи столб закрыл бы щупальце
            return;
        }
        float pt = event.getPartialTicks();
        Vec3d at = new Vec3d(eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * pt,
                eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * pt,
                eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * pt);
        mc.getTextureManager().bindTexture(TileEntityBeaconRenderer.TEXTURE_BEACON_BEAM);
        GlStateManager.pushMatrix();
        GlStateManager.disableFog();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        TileEntityBeaconRenderer.renderBeamSegment(focus.getX() - at.x, focus.getY() - at.y, focus.getZ() - at.z,
                pt, 1.0, mc.world.getTotalWorldTime(), 0, 160, BEAM, 0.45, 0.8);
        GlStateManager.enableCull();
        GlStateManager.popMatrix();
    }

    /** Очки откровений показывают, сколько до очага, сколько осталось и сколько мутантов живо. */
    @SubscribeEvent
    public static void onOverlay(RenderGameOverlayEvent.Post event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.getType() != RenderGameOverlayEvent.ElementType.HOTBAR || left <= 0 && (waste < 0.3F || need < 0)
                || !RiftLight.goggles()) {
            return;
        }
        String time = String.format("%d:%02d", left / 1200, left / 20 % 60);
        String line = left <= 0 ? crater == null ? I18n.format("unboundtech.gui.wastes", need)
                : I18n.format("unboundtech.gui.wastes.crater", need,
                        (int) Math.hypot(mc.player.posX - crater.getX(), mc.player.posZ - crater.getZ()))
                : focus == null ? I18n.format("unboundtech.gui.radstorm", time)
                : I18n.format(rooted ? "unboundtech.gui.radstorm.tentacle" : "unboundtech.gui.radstorm.focus",
                        time, (int) Math.sqrt(mc.player.getDistanceSqToCenter(focus)), wave);
        ScaledResolution screen = event.getResolution();
        mc.fontRenderer.drawStringWithShadow(line,
                (screen.getScaledWidth() - mc.fontRenderer.getStringWidth(line)) / 2.0F, Math.max(24.0F, bars - 9.0F), 0xC8F060);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        bars = 0;
    }

    /** Докуда спускаются полоски боссов: строка грозы встаёт под ними. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBossBar(RenderGameOverlayEvent.BossInfo event) {
        bars = Math.max(bars, event.getY() + event.getIncrement());
    }

    /** Свод неба: ровная жёлтая муть вместо солнца и луны, их в дождь и так не видно. */
    private static final class Sky extends IRenderHandler {
        private static final Sky ONE = new Sky();

        @Override
        public void render(float partialTicks, WorldClient world, Minecraft mc) {
            float thick = wasteland(partialTicks);
            float power = Math.max(strength(partialTicks) * 0.85F, thick);
            float day = Math.max(world.getSunBrightness(partialTicks), 0.4F * thick);
            Vec3d plain = world.getSkyColor(mc.getRenderViewEntity(), partialTicks);
            GlStateManager.disableTexture2D();
            GlStateManager.color(blend((float) plain.x, 0.52F * day, power),
                    blend((float) plain.y, 0.50F * day, power), blend((float) plain.z, 0.17F * day, power));
            GlStateManager.depthMask(false);
            GlStateManager.enableFog();
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
            for (int x = -384; x <= 384; x += 64) {
                for (int z = -384; z <= 384; z += 64) {
                    buffer.pos(x, 16.0, z).endVertex();
                    buffer.pos(x + 64, 16.0, z).endVertex();
                    buffer.pos(x + 64, 16.0, z + 64).endVertex();
                    buffer.pos(x, 16.0, z + 64).endVertex();
                }
            }
            tessellator.draw();
            GlStateManager.disableFog();
            GlStateManager.enableTexture2D();
            GlStateManager.depthMask(true);
        }
    }

    /** Ванильный дождь, но зелёный и над любым биомом: гроза льёт и в пустыне, и в снегах. */
    private static final class Rain extends IRenderHandler {
        private static final Rain ONE = new Rain();
        private final Random random = new Random();

        @Override
        public void render(float partialTicks, WorldClient world, Minecraft mc) {
            float rain = Math.min(world.getRainStrength(partialTicks), 1.0F);
            this.pass(partialTicks, world, mc, RAIN, rain);
            if (rain > 0.0F && shown <= 0.01F) {   // за краем Пустошей идёт обычный дождь
                this.pass(partialTicks, world, mc, PLAIN, rain);
                this.pass(partialTicks, world, mc, SNOW, rain);
            }
        }

        private void pass(float partialTicks, WorldClient world, Minecraft mc, ResourceLocation what, float rain) {
            boolean green = what == RAIN;
            boolean snow = what == SNOW;
            Entity eye = mc.getRenderViewEntity();
            if (eye == null) {
                return;
            }
            mc.entityRenderer.enableLightmap();
            int ex = MathHelper.floor(eye.posX);
            int ey = MathHelper.floor(eye.posY);
            int ez = MathHelper.floor(eye.posZ);
            int reach = mc.gameSettings.fancyGraphics ? 10 : 5;
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);
            GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            mc.getTextureManager().bindTexture(what);
            Tessellator tessellator = Tessellator.getInstance();
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.setTranslation(-(eye.lastTickPosX + (eye.posX - eye.lastTickPosX) * partialTicks),
                    -(eye.lastTickPosY + (eye.posY - eye.lastTickPosY) * partialTicks),
                    -(eye.lastTickPosZ + (eye.posZ - eye.lastTickPosZ) * partialTicks));
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.PARTICLE_POSITION_TEX_COLOR_LMAP);
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int z = ez - reach; z <= ez + reach; z++) {
                for (int x = ex - reach; x <= ex + reach; x++) {
                    at.setPos(x, 0, z);
                    if (pours(world, at) != green || !green && !(world.getBiome(at).canRain()
                            || world.getBiome(at).getEnableSnow())) {
                        continue;
                    }
                    float power = green && wasteland(world, at) ? 1.0F : rain;
                    int roof = world.getPrecipitationHeight(at).getY();
                    at.setPos(x, Math.max(roof, ey - reach), z);
                    if (!green && snow != world.getBiome(at).getTemperature(at) < 0.15F) {
                        continue;   // холодно бывает и на вершине горы
                    }
                    int low = Math.max(ey - reach, roof);
                    int high = Math.max(ey + reach, roof);
                    if (low == high) {
                        continue;
                    }
                    this.random.setSeed((long) (x * x * 3121 + x * 45238971 ^ z * z * 418711 + z * 13761));
                    double fall = -((clock + x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761 & 31)
                            + (double) partialTicks) / 32.0 * (3.0 + this.random.nextDouble());
                    if (snow) {
                        fall = -((clock & 511) + (double) partialTicks) / 512.0 + this.random.nextDouble();
                    }
                    double dx = x + 0.5 - eye.posX;
                    double dz = z + 0.5 - eye.posZ;
                    double far = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
                    float alpha = (float) ((1.0 - far * far / (reach * reach)) * 0.5 + (snow ? 0.3 : 0.5)) * power;
                    double sideX = -dz / far * 0.5;
                    double sideZ = dx / far * 0.5;
                    at.setPos(x, Math.max(roof, ey), z);
                    int light = world.getCombinedLight(at, 0);
                    int sky = light >> 16 & 65535;
                    int block = light & 65535;
                    drop(buffer, x - sideX, high, z - sideZ, 0.0, low * 0.25 + fall, alpha, sky, block);
                    drop(buffer, x + sideX, high, z + sideZ, 1.0, low * 0.25 + fall, alpha, sky, block);
                    drop(buffer, x + sideX, low, z + sideZ, 1.0, high * 0.25 + fall, alpha, sky, block);
                    drop(buffer, x - sideX, low, z - sideZ, 0.0, high * 0.25 + fall, alpha, sky, block);
                }
            }
            tessellator.draw();
            buffer.setTranslation(0.0, 0.0, 0.0);
            GlStateManager.enableCull();
            GlStateManager.disableBlend();
            mc.entityRenderer.disableLightmap();
        }

        private static void drop(BufferBuilder buffer, double x, double y, double z, double u, double v,
                                 float alpha, int sky, int block) {
            buffer.pos(x + 0.5, y, z + 0.5).tex(u, v).color(1.0F, 1.0F, 1.0F, alpha).lightmap(sky, block).endVertex();
        }
    }
}
