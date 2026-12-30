package unboundtech.common.radiation;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import unboundtech.UnboundTech;
import unboundtech.common.UTBlocks;
import unboundtech.common.entities.EntityRadTentacle;
import unboundtech.common.world.BiomeRottingWastes;
import unboundtech.common.world.WastesMap;
import unboundtech.common.world.WorldGenRottingCrater;
import unboundtech.module.UTModule;

/** Жизнь Гниющих Пустошей: гроза без конца, свои мутанты и Щупальце тому, кто их перебил. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class Wastes {

    /** Лежит в данных игрока вне сохраняемой части: смерть счёт обнуляет. */
    private static final String KILLS = "UTWasteKills";
    private static final String GREETED = "UTWasteGreeted";
    private static final int GREET_AGAIN = 6_000;

    private Wastes() {
    }

    public static boolean at(World world, BlockPos pos) {
        return UTModule.RADIATION.isEnabled() && world.isBlockLoaded(pos)
                && world.getBiome(pos) == BiomeRottingWastes.ONE;
    }

    public static boolean at(Entity body) {
        return at(body.world, new BlockPos(body));
    }

    static void tick(WorldServer world) {
        List<EntityPlayer> here = new ArrayList<>();
        for (EntityPlayer player : world.playerEntities) {
            if (at(player)) {
                here.add(player);
            }
        }
        if (!RadStorm.active(world)) {   // в грозу дождь один на всех, вторую дозу он не даёт
            for (Entity body : new ArrayList<>(world.loadedEntityList)) {
                if (body instanceof EntityLivingBase && at(body) && Radiation.open((EntityLivingBase) body)) {
                    Radiation.expose((EntityLivingBase) body, RadRules.DOSE, RadRules.DOSE_CAP);
                }
            }
        }
        for (EntityPlayer player : here) {
            blight(world, player);
            populate(world, player);
            greet(player);
            RadLore.wastes(player);
            show(world, player);
        }
    }

    private static void blight(WorldServer world, EntityPlayer player) {
        for (int i = 0; i < RadStorm.CROP_TRIES; i++) {
            int x = MathHelper.floor(player.posX) + world.rand.nextInt(RadRules.ZONE * 2 + 1) - RadRules.ZONE;
            int z = MathHelper.floor(player.posZ) + world.rand.nextInt(RadRules.ZONE * 2 + 1) - RadRules.ZONE;
            if (at(world, new BlockPos(x, 64, z)) && RadStorm.wither(world, x, z, true)) {
                return;
            }
        }
    }

    /** Мутанты здесь водятся сами: не больше дюжины вокруг игрока, не ближе 24 блоков от любого. */
    private static void populate(WorldServer world, EntityPlayer player) {
        if (world.getDifficulty() == EnumDifficulty.PEACEFUL || player.isSpectator()
                || !world.getGameRules().getBoolean("doMobSpawning") || world.rand.nextInt(3) == 0
                || mutants(world, new BlockPos(player), RadRules.WASTE_SIGHT).size() >= RadRules.WASTE_CROWD) {
            return;
        }
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = world.rand.nextDouble() * Math.PI * 2.0;
            double far = RadRules.FOCUS_NEAR + world.rand.nextDouble() * (RadRules.FOCUS_FAR - RadRules.FOCUS_NEAR);
            BlockPos at = RadStorm.ground(world, MathHelper.floor(player.posX + Math.cos(angle) * far),
                    MathHelper.floor(player.posZ + Math.sin(angle) * far));
            if (at != null && at(world, at) && world.getClosestPlayer(at.getX(), at.getY(), at.getZ(),
                    RadRules.FOCUS_NEAR - 6, false) == null) {
                RadStorm.sprout(world, at, 1 + world.rand.nextInt(2));
                return;
            }
        }
    }

    private static List<EntityLivingBase> mutants(World world, BlockPos at, int reach) {
        return world.getEntitiesWithinAABB(EntityLivingBase.class, new AxisAlignedBB(at).grow(reach),
                body -> Mutation.is(body) && body.isEntityAlive());
    }

    /** Мутанта Пустошей убили. Зовётся до того, как он пропал, поэтому сам он в счёт живых не идёт. */
    static void slain(EntityLivingBase body, @Nullable Entity killer) {
        if (!(killer instanceof EntityPlayer) || !at(body)) {
            return;
        }
        WorldServer world = (WorldServer) body.world;
        EntityPlayer player = (EntityPlayer) killer;
        BlockPos at = new BlockPos(body);
        int kills = player.getEntityData().getInteger(KILLS) + 1;
        if (kills >= RadRules.wave(RadTier.near(world, at)) && beside(world, at, body) == 0) {
            BlockPos open = RadStorm.ground(world, at.getX(), at.getZ());
            if (RadStorm.plant(world, open == null ? at : open, RadTier.near(world, at)) != null) {
                kills = 0;
            }
        }
        player.getEntityData().setInteger(KILLS, kills);
        show(world, player);
    }

    private static int beside(World world, BlockPos at, @Nullable Entity but) {
        List<EntityLivingBase> left = mutants(world, at, RadRules.WASTE_HUNT);
        left.remove(but);
        return left.size();
    }

    private static void greet(EntityPlayer player) {
        NBTTagCompound tag = player.getEntityData();
        long now = player.world.getTotalWorldTime();
        if (!tag.hasKey(GREETED) || now - tag.getLong(GREETED) > GREET_AGAIN) {
            TextComponentTranslation line = new TextComponentTranslation("unboundtech.wastes.enter");
            line.getStyle().setColor(TextFormatting.YELLOW);
            player.sendMessage(line);
        }
        tag.setLong(GREETED, now);
    }

    private static void show(WorldServer world, EntityPlayer player) {
        BlockPos at = new BlockPos(player);
        int need = Math.max(RadRules.wave(RadTier.near(world, at)) - player.getEntityData().getInteger(KILLS),
                beside(world, at, null));
        WastesMap.Spot spot = WorldGenRottingCrater.crater(world, at.getX(), at.getZ());
        RadNet.wastes((EntityPlayerMP) player, need, spot == null ? null : new BlockPos(spot.x, 58, spot.z));
    }

    /** Простых мобов здесь нет, даже если чужой мод вписал своих во все биомы. */
    @SubscribeEvent
    public static void onSpawnList(WorldEvent.PotentialSpawns event) {
        if (at(event.getWorld(), event.getPos())) {
            event.setCanceled(true);
        }
    }

    /** Корка облучает и через крышу, поэтому ищем её вокруг самого игрока. */
    @SubscribeEvent
    public static void onPlayer(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.world.isRemote || player.ticksExisted % 20 != 0
                || !Radiation.harms(player)) {
            return;
        }
        BlockPos at = new BlockPos(player);
        int reach = RadRules.CRUST_RADIUS;
        if (!player.world.isAreaLoaded(at, reach)) {
            return;
        }
        for (BlockPos spot : BlockPos.getAllInBoxMutable(at.add(-reach, -reach, -reach), at.add(reach, reach, reach))) {
            if (player.world.getBlockState(spot).getBlock() == UTBlocks.radCrust) {
                Radiation.expose(player, RadRules.CRUST_DOSE, RadRules.CRUST_CAP);
                return;
            }
        }
    }
}
