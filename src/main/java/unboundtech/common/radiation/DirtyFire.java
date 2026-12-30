package unboundtech.common.radiation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import unboundtech.common.EnergySight;
import unboundtech.common.items.ItemDirtyAlumentum;
import unboundtech.compat.ic2.IC2Machines;

/**
 * Грязный алюментум фонит, пока горит: печь или генератор облучают всех вокруг,
 * и крыша не спасает. Узнаём его по длине горения, другого топлива на 8000 тиков
 * в сборке нет.
 */
final class DirtyFire {

    /** Сколько ещё гореть грязному куску; лежит в данных самой печи. */
    private static final String LEFT = "UTDirtyFire";
    /** Осмотр раз в 20 тиков, с запасом на пропущенный. */
    private static final int FRESH_TICKS = 100;

    private DirtyFire() {
    }

    /** Раз в секунду. Соседние печи дозу не складывают: каждого облучаем один раз. */
    static void tick(WorldServer world) {
        List<BlockPos> fires = new ArrayList<>();
        for (TileEntity tile : world.loadedTileEntityList) {
            if (!tile.isInvalid() && burns(tile)) {
                fires.add(tile.getPos().toImmutable());
            }
        }
        if (fires.isEmpty()) {
            return;
        }
        Set<EntityLivingBase> near = new LinkedHashSet<>();
        for (BlockPos fire : fires) {
            near.addAll(world.getEntitiesWithinAABB(EntityLivingBase.class,
                    new AxisAlignedBB(fire).grow(RadRules.FUME_RADIUS)));
            world.spawnParticle(EnumParticleTypes.VILLAGER_HAPPY, fire.getX() + 0.5, fire.getY() + 0.7,
                    fire.getZ() + 0.5, 5, 0.45, 0.35, 0.45, 0.0);
            outline(world, fire);
        }
        for (EntityLivingBase body : near) {
            Radiation.expose(body, RadRules.CRUST_DOSE, RadRules.CRUST_CAP);
        }
    }

    private static boolean burns(TileEntity tile) {
        if (tile instanceof IInventory && ((IInventory) tile).getFieldCount() >= 2) {   // ванильная печь и её родня
            return smoulders(tile, ((IInventory) tile).getField(0), ((IInventory) tile).getField(1));
        }
        return IC2Machines.burns(tile, ItemDirtyAlumentum.BURN);
    }

    /**
     * Ванильная печь не сохраняет, чем растоплена: после загрузки она судит по
     * тому, что лежит в ячейке топлива. Поэтому розжиг запоминаем сами и верим
     * записи, пока остаток только убывает.
     */
    private static boolean smoulders(TileEntity tile, int left, int whole) {
        boolean lit = left > ItemDirtyAlumentum.BURN - FRESH_TICKS && whole == ItemDirtyAlumentum.BURN;
        if (!lit && !tile.getTileData().hasKey(LEFT)) {
            return false;
        }
        if (!lit && (left <= 0 || left > tile.getTileData().getInteger(LEFT))) {
            tile.getTileData().removeTag(LEFT);
            return false;
        }
        tile.getTileData().setInteger(LEFT, left);
        tile.markDirty();
        return true;
    }

    /** Кто смотрит через гогглы, видит, докуда фонит. */
    private static void outline(WorldServer world, BlockPos fire) {
        double reach = RadRules.FUME_RADIUS + 0.5;
        for (EntityPlayer player : world.playerEntities) {
            if (player.getDistanceSqToCenter(fire) > 256.0 || !EnergySight.goggles(player)) {
                continue;
            }
            for (double step = -reach; step <= reach; step += 0.5) {
                for (int side = -1; side <= 1; side += 2) {
                    dot(world, player, fire, step, side * reach);
                    dot(world, player, fire, side * reach, step);
                }
            }
        }
    }

    private static void dot(WorldServer world, EntityPlayer player, BlockPos fire, double dx, double dz) {
        // при нуле частиц смещение читается как цвет
        world.spawnParticle((EntityPlayerMP) player, EnumParticleTypes.REDSTONE, false, fire.getX() + 0.5 + dx,
                fire.getY() + 0.15, fire.getZ() + 0.5 + dz, 0, 0.45, 0.95, 0.15, 1.0);
    }
}
