package unboundtech.common.radiation;

import ic2.api.event.ExplosionEvent;
import ic2.api.info.Info;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockReed;
import net.minecraft.block.BlockSapling;
import net.minecraft.block.BlockStem;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityHusk;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.DerivedWorldInfo;
import net.minecraft.world.storage.WorldInfo;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import unboundtech.UnboundTech;
import unboundtech.common.entities.EntityRadTentacle;
import unboundtech.config.UTConfig;
import unboundtech.module.UTModule;

/**
 * Рад-гроза: одна на измерение. Идёт поверх обычного дождя, поэтому сон и
 * команда погоды прекращают её сами. Постройки не трогает, кроме посевов.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class RadStorm extends WorldSavedData {

    private static final String NAME = "unboundtech_radstorm";
    private static final int DAY = 24_000;
    /** Столбцов на поиск одного посева; полный обход зоны каждые пять секунд был бы дорог. */
    static final int CROP_TRIES = 300;

    private long end;
    private long focusAt;
    private long restUntil;
    /** После ядерного взрыва: к этому времени гроза придёт обязательно. */
    private long due;
    private int tier = 1;
    /** Тир назвали командой: пересчитывать его по игрокам у очага не надо. */
    private boolean ordered;
    private boolean raised;
    @Nullable
    private BlockPos focus;
    private final Set<UUID> wave = new HashSet<>();
    /** Щупальце на месте перебитой волны; пока оно живо, гроза сама не слабеет. */
    @Nullable
    private UUID root;

    /** Не сохраняются: дождь, заставший запуск сервера, началом не считается. */
    @Nullable
    private Boolean rained;
    private boolean slept;

    public RadStorm(String name) {
        super(name);
    }

    public static RadStorm of(World world) {
        RadStorm storm = (RadStorm) world.getPerWorldStorage().getOrLoadData(RadStorm.class, NAME);
        if (storm == null) {
            storm = new RadStorm(NAME);
            world.getPerWorldStorage().setData(NAME, storm);
        }
        return storm;
    }

    public static boolean active(World world) {
        return UTModule.RADIATION.isEnabled() && of(world).end > 0;
    }

    public boolean running() {
        return this.end > 0;
    }

    @Nullable
    public BlockPos focus() {
        return this.focus;
    }

    public int waveLeft() {
        return this.wave.size();
    }

    public boolean rooted() {
        return this.root != null;
    }

    public static boolean possible(World world) {
        return world.provider.isSurfaceWorld() && world.provider.hasSkyLight()
                && !(world.getWorldInfo() instanceof DerivedWorldInfo);   // чужую погоду такой мир не меняет
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world.isRemote || !UTModule.RADIATION.isEnabled()) {
            return;
        }
        WorldServer world = (WorldServer) event.world;
        RadClouds.tick(world);
        if (world.getTotalWorldTime() % 20 == 0) {
            DirtyFire.tick(world);
        }
        if (world.getTotalWorldTime() % 20 == 0 && possible(world)) {
            of(world).tick(world);
        }
        if (world.getTotalWorldTime() % RadRules.DOSE_EVERY == 0 && world.provider.hasSkyLight()) {
            Wastes.tick(world);   // биом бывает и в чужих мирах с обычным рельефом
        }
    }

    @SubscribeEvent
    public static void onNuke(ExplosionEvent event) {
        World world = event.getWorld();
        if (world.isRemote || !UTModule.RADIATION.isEnabled() || !possible(world)
                || event.radiationRange <= 0 && !reactor()) {
            return;
        }
        RadStorm storm = of(world);
        if (storm.due == 0) {
            storm.due = world.getTotalWorldTime() + 1_200 + world.rand.nextInt(DAY - 1_200);
            storm.markDirty();
        }
    }

    /** У взрыва реактора IC2 дальность облучения нулевая, и узнать его можно только по тому, кто взорвал. */
    private static boolean reactor() {
        for (StackTraceElement call : new Throwable().getStackTrace()) {
            if (call.getClassName().contains(".reactor.")) {
                return true;
            }
        }
        return false;
    }

    /** Так игра будит всех разом, когда ночь проспали; часы при этом могут и стоять. */
    @SubscribeEvent
    public static void onWake(PlayerWakeUpEvent event) {
        World world = event.getEntityPlayer().world;
        if (!world.isRemote && !event.wakeImmediately() && !event.updateWorld() && active(world)
                && world.getGameRules().getBoolean("doWeatherCycle")) {
            of(world).slept = true;
        }
    }

    private void tick(WorldServer world) {
        long now = world.getTotalWorldTime();
        boolean rain = world.getWorldInfo().isRaining();
        boolean began = rain && this.rained != null && !this.rained;
        this.rained = rain;
        if (!this.running()) {
            boolean players = !world.playerEntities.isEmpty();
            if (players && this.due > 0 && now >= this.due) {
                this.due = 0;
                this.markDirty();
                if (world.getGameRules().getBoolean("doWeatherCycle")) {
                    this.start(world, RadTier.of(world));
                }
            } else if (players && began && now >= this.restUntil) {
                int best = RadTier.of(world);
                if (world.rand.nextFloat() < RadRules.chance(best, UTConfig.stormChance)) {
                    this.start(world, best);
                }
            }
            return;
        }
        if (!rain) {
            if (this.slept) {
                this.toll(world);
            }
            this.finish(world);
            return;
        }
        if (now >= this.end) {
            WorldInfo weather = world.getWorldInfo();
            weather.setRaining(false);
            weather.setThundering(false);
            weather.setRainTime(DAY / 2 + world.rand.nextInt(DAY * 7));
            this.rained = false;
            this.finish(world);
            return;
        }
        world.getWorldInfo().setRainTime(Math.max(world.getWorldInfo().getRainTime(), (int) (this.end - now) + 200));
        if (now % RadRules.DOSE_EVERY == 0) {
            this.pour(world);
            if (this.focusAt > 0 && now >= this.focusAt) {
                this.seekFocus(world);
            }
            RadNet.storm(world, this);
        }
        if (this.raised && this.wave.isEmpty()) {
            this.raised = false;
            this.markDirty();
            if (this.grow(world)) {
                RadNet.storm(world, this);
            } else {
                this.calm(world, "unboundtech.radstorm.cleared");
            }
        }
    }

    private void calm(WorldServer world, String line) {
        this.root = null;
        this.focus = null;
        this.end = Math.min(this.end, world.getTotalWorldTime() + RadRules.CALM);
        this.markDirty();
        tell(world, new TextComponentTranslation(line));
        RadNet.storm(world, this);
    }

    /** Волна перебита: на её месте вырастает щупальце, если рядом нет другого. */
    private boolean grow(WorldServer world) {
        BlockPos at = this.focus;
        EntityRadTentacle tentacle = at == null ? null
                : plant(world, at, this.ordered ? this.tier : RadTier.near(world, at));
        if (tentacle == null) {
            return false;
        }
        this.root = tentacle.getUniqueID();
        return true;
    }

    /** Вырастить щупальце; ничего, если рядом стоит другое. */
    @Nullable
    static EntityRadTentacle plant(WorldServer world, BlockPos at, int tier) {
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            return null;
        }
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof EntityRadTentacle && entity.isEntityAlive()
                    && entity.getDistanceSq(at) <= TentacleRules.APART * TentacleRules.APART) {
                return null;
            }
        }
        EntityRadTentacle tentacle = new EntityRadTentacle(world);
        tentacle.setLocationAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        tentacle.plant(tier);
        if (!world.spawnEntity(tentacle)) {
            return null;
        }
        for (EntityPlayer player : world.playerEntities) {
            if (heard(player, at)) {
                player.sendMessage(paint(new TextComponentTranslation("unboundtech.radstorm.tentacle")));
            }
        }
        return tentacle;
    }

    /** Щупальца больше нет; чужое, не из этого очага, грозу не касается. */
    public void uprooted(WorldServer world, UUID id) {
        if (id.equals(this.root)) {
            this.calm(world, "unboundtech.radstorm.uprooted");
        }
    }

    /** Щупальце зовёт своих: мутанты встают рядом, в волну не входят. */
    public static void sprout(WorldServer world, BlockPos at, int count) {
        for (int i = 0; i < count; i++) {
            spawn(world, at, pick(world, false));
        }
    }

    public void order(WorldServer world, int tier) {
        this.start(world, tier);
        this.ordered = true;
    }

    public void start(WorldServer world, int tier) {
        long now = world.getTotalWorldTime();
        this.end = now + RadRules.STORM;
        this.tier = MathHelper.clamp(tier, 1, 5);
        this.ordered = false;
        this.focus = null;
        this.root = null;
        this.raised = false;
        this.wave.clear();
        this.slept = false;
        this.rained = true;
        this.due = 0;
        boolean fight = world.getDifficulty() != EnumDifficulty.PEACEFUL
                && world.rand.nextFloat() < UTConfig.stormFocusChance;
        this.focusAt = fight ? now + RadRules.FOCUS_AFTER : 0;
        WorldInfo weather = world.getWorldInfo();
        weather.setCleanWeatherTime(0);
        weather.setRaining(true);
        weather.setRainTime(RadRules.STORM + 200);
        this.markDirty();
        tell(world, new TextComponentTranslation("unboundtech.radstorm.begins"));
        RadNet.storm(world, this);
    }

    /** Для команды: оборвать грозу и вернуть ясную погоду. */
    public void stop(WorldServer world) {
        world.getWorldInfo().setRaining(false);
        world.getWorldInfo().setRainTime(DAY);
        this.rained = false;
        this.finish(world);
    }

    private void finish(WorldServer world) {
        this.end = 0;
        this.focusAt = 0;
        this.focus = null;
        this.root = null;
        this.raised = false;
        this.wave.clear();
        this.restUntil = world.getTotalWorldTime() + UTConfig.stormRestDays * (long) DAY;
        this.markDirty();
        tell(world, new TextComponentTranslation("unboundtech.radstorm.over"));
        world.playerEntities.stream().filter(EntityPlayer::isEntityAlive).forEach(RadLore::storm);
        RadNet.storm(world, this);
    }

    public long left(World world) {
        return this.running() ? Math.max(0, this.end - world.getTotalWorldTime()) : 0;
    }

    /** Был ли павший из волны этой грозы. */
    boolean fallen(UUID id) {
        if (!this.wave.remove(id)) {
            return false;
        }
        this.markDirty();
        return true;
    }

    // ---------------------------------------------------------------- вода с неба

    private void pour(WorldServer world) {
        for (Entity entity : new ArrayList<>(world.loadedEntityList)) {
            if (entity instanceof EntityLivingBase && near(world, entity)
                    && Radiation.open((EntityLivingBase) entity)) {
                Radiation.expose((EntityLivingBase) entity, RadRules.DOSE, RadRules.DOSE_CAP);
            }
        }
        for (EntityPlayer player : world.playerEntities) {
            for (int i = 0; i < CROP_TRIES; i++) {
                int x = MathHelper.floor(player.posX) + world.rand.nextInt(RadRules.ZONE * 2 + 1) - RadRules.ZONE;
                int z = MathHelper.floor(player.posZ) + world.rand.nextInt(RadRules.ZONE * 2 + 1) - RadRules.ZONE;
                if (wither(world, x, z, true)) {
                    break;
                }
            }
        }
    }

    private static boolean near(World world, Entity entity) {
        for (EntityPlayer player : world.playerEntities) {
            double dx = player.posX - entity.posX;
            double dz = player.posZ - entity.posZ;
            if (dx * dx + dz * dz <= RadRules.ZONE * RadRules.ZONE) {
                return true;
            }
        }
        return false;
    }

    /** Посев под открытым небом гибнет без урожая; грядка остаётся. */
    static boolean wither(World world, int x, int z, boolean loud) {
        BlockPos at = new BlockPos(x, 0, z);
        if (!world.isBlockLoaded(at)) {
            return false;
        }
        at = world.getPrecipitationHeight(at);
        Block plant = world.getBlockState(at).getBlock();
        if (!(plant instanceof BlockCrops || plant instanceof BlockStem || plant instanceof BlockSapling
                || plant instanceof BlockReed)) {
            return false;
        }
        BlockPos top = at;
        while (world.getBlockState(top.up()).getBlock() == plant) {
            top = top.up();
        }
        for (BlockPos pos = top; pos.getY() >= at.getY(); pos = pos.down()) {   // сверху, иначе верх осыплется вещами
            if (loud) {
                world.playEvent(2001, pos, Block.getStateId(world.getBlockState(pos)));
            }
            world.setBlockToAir(pos);
        }
        return true;
    }

    /** Грозу проспали: всё, что она успела бы за ночь, случается разом. */
    private void toll(WorldServer world) {
        for (Entity entity : new ArrayList<>(world.loadedEntityList)) {
            if (entity instanceof EntityLivingBase && !(entity instanceof EntityPlayer) && near(world, entity)) {
                EntityLivingBase body = (EntityLivingBase) entity;
                if (Radiation.harms(body) && !Radiation.shielded(body) && Radiation.open(body)) {
                    body.attackEntityFrom(Info.DMG_RADIATION, Float.MAX_VALUE);
                }
            }
        }
        for (EntityPlayer player : world.playerEntities) {
            int x = MathHelper.floor(player.posX);
            int z = MathHelper.floor(player.posZ);
            for (int dx = -RadRules.ZONE; dx <= RadRules.ZONE; dx++) {
                for (int dz = -RadRules.ZONE; dz <= RadRules.ZONE; dz++) {
                    wither(world, x + dx, z + dz, false);   // тысячи звуков разом повесили бы клиент
                }
            }
        }
    }

    // ---------------------------------------------------------------- очаг

    private void seekFocus(WorldServer world) {
        List<EntityPlayer> outside = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities) {
            if (!player.isSpectator()) {
                outside.add(player);
            }
        }
        if (outside.isEmpty()) {
            return;
        }
        EntityPlayer chosen = outside.get(world.rand.nextInt(outside.size()));
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = world.rand.nextDouble() * Math.PI * 2.0;
            double far = RadRules.FOCUS_NEAR + world.rand.nextDouble() * (RadRules.FOCUS_FAR - RadRules.FOCUS_NEAR);
            BlockPos at = ground(world, MathHelper.floor(chosen.posX + Math.sin(angle) * far),
                    MathHelper.floor(chosen.posZ - Math.cos(angle) * far));
            if (at != null && !nearMachines(world, at)) {
                this.raise(world, at);
                return;
            }
        }
    }

    /** Твёрдое место под открытым небом или ничего. */
    @Nullable
    static BlockPos ground(World world, int x, int z) {
        BlockPos at = new BlockPos(x, 0, z);
        if (!world.isBlockLoaded(at)) {
            return null;
        }
        at = world.getPrecipitationHeight(at);
        IBlockState floor = world.getBlockState(at.down());
        return at.getY() > 1 && !floor.getMaterial().isLiquid() && floor.getMaterial().isSolid()
                && !floor.getBlock().isLeaves(floor, world, at.down())
                && world.getBlockState(at).getCollisionBoundingBox(world, at) == null
                && world.getBlockState(at.up()).getCollisionBoundingBox(world, at.up()) == null ? at : null;
    }

    private static boolean nearMachines(World world, BlockPos at) {
        for (TileEntity tile : world.loadedTileEntityList) {
            if (tile.getPos().distanceSq(at) <= RadRules.FOCUS_CLEAR * RadRules.FOCUS_CLEAR
                    && world.isBlockLoaded(tile.getPos())
                    && UnboundTech.MODID.equals(world.getBlockState(tile.getPos()).getBlock()
                            .getRegistryName().getNamespace())) {
                return true;
            }
        }
        return false;
    }

    private void raise(WorldServer world, BlockPos at) {
        boolean village = !world.getEntitiesWithinAABB(EntityVillager.class,
                new AxisAlignedBB(at).grow(RadRules.ZONE)).isEmpty();
        int power = this.ordered ? this.tier : RadTier.near(world, at);
        for (int i = 0; i < RadRules.wave(power); i++) {
            EntityCreature mob = pick(world, village);
            if (spawn(world, at, mob)) {
                this.wave.add(mob.getUniqueID());
            }
        }
        this.focusAt = 0;
        this.markDirty();
        if (this.wave.isEmpty()) {
            return;   // кто-то запретил всем появиться: гроза пройдёт без очага
        }
        this.focus = at;
        this.raised = true;
        for (EntityPlayer player : world.playerEntities) {
            if (!heard(player, at)) {
                continue;
            }
            int heading = RadRules.heading(at.getX() + 0.5 - player.posX, at.getZ() + 0.5 - player.posZ);
            player.sendMessage(paint(new TextComponentTranslation("unboundtech.radstorm.focus",
                    new TextComponentTranslation("unboundtech.heading." + heading))));
        }
    }

    /** Поставить мутанта на открытом месте не дальше пяти блоков. */
    private static boolean spawn(WorldServer world, BlockPos at, EntityCreature mob) {
        BlockPos spot = null;
        for (int attempt = 0; attempt < 8 && spot == null; attempt++) {
            spot = ground(world, at.getX() + world.rand.nextInt(11) - 5, at.getZ() + world.rand.nextInt(11) - 5);
            if (spot != null && Math.abs(spot.getY() - at.getY()) > 5) {
                spot = null;
            }
        }
        spot = spot == null ? at : spot;
        mob.setLocationAndAngles(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5,
                world.rand.nextFloat() * 360.0F, 0.0F);
        Mutation.mark(mob);
        return world.spawnEntity(mob);
    }

    static boolean heard(EntityPlayer player, BlockPos at) {
        double dx = player.posX - at.getX();
        double dz = player.posZ - at.getZ();
        return dx * dx + dz * dz <= RadRules.FOCUS_HEARD * RadRules.FOCUS_HEARD;
    }

    /** Нежить 40 %, пауки 20 %, скот 30 %, остальное волк, а рядом с деревней и житель. */
    private static EntityCreature pick(WorldServer world, boolean village) {
        MinecraftServer server = world.getMinecraftServer();   // запрещённых сервер убрал бы на первом же тике
        int roll = world.rand.nextInt(server.getCanSpawnAnimals() ? 100 : 60);
        if (roll < 16) {
            return new EntityZombie(world);
        }
        if (roll < 26) {
            return new EntityHusk(world);
        }
        if (roll < 40) {
            EntitySkeleton skeleton = new EntitySkeleton(world);
            skeleton.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            return skeleton;
        }
        if (roll < 60) {
            return roll < 52 ? new EntitySpider(world) : new EntityCaveSpider(world);
        }
        if (roll < 90) {
            switch (roll % 4) {
                case 0: return new EntityCow(world);
                case 1: return new EntityPig(world);
                case 2: return new EntitySheep(world);
                default: return new EntityChicken(world);
            }
        }
        return village && roll < 95 && server.getCanSpawnNPCs() ? new EntityVillager(world) : new EntityWolf(world);
    }

    // ---------------------------------------------------------------- прочее

    private static void tell(WorldServer world, TextComponentTranslation line) {
        for (EntityPlayer player : world.playerEntities) {
            player.sendMessage(paint(line));
        }
    }

    private static TextComponentTranslation paint(TextComponentTranslation line) {
        line.getStyle().setColor(TextFormatting.YELLOW);
        return line;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        this.end = tag.getLong("End");
        this.focusAt = tag.getLong("FocusAt");
        this.restUntil = tag.getLong("Rest");
        this.due = tag.getLong("Due");
        this.tier = Math.max(1, tag.getInteger("Tier"));
        this.ordered = tag.getBoolean("Ordered");
        this.raised = tag.getBoolean("Raised");
        this.focus = tag.hasKey("Focus") ? BlockPos.fromLong(tag.getLong("Focus")) : null;
        this.root = tag.hasUniqueId("Root") ? tag.getUniqueId("Root") : null;
        this.wave.clear();
        NBTTagList list = tag.getTagList("Wave", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            this.wave.add(list.getCompoundTagAt(i).getUniqueId("Id"));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setLong("End", this.end);
        tag.setLong("FocusAt", this.focusAt);
        tag.setLong("Rest", this.restUntil);
        tag.setLong("Due", this.due);
        tag.setInteger("Tier", this.tier);
        tag.setBoolean("Ordered", this.ordered);
        tag.setBoolean("Raised", this.raised);
        if (this.focus != null) {
            tag.setLong("Focus", this.focus.toLong());
        }
        if (this.root != null) {
            tag.setUniqueId("Root", this.root);
        }
        NBTTagList list = new NBTTagList();
        for (UUID id : this.wave) {
            NBTTagCompound one = new NBTTagCompound();
            one.setUniqueId("Id", id);
            list.appendTag(one);
        }
        tag.setTag("Wave", list);
        return tag;
    }
}
