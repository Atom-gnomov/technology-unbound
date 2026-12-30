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
            return ((IInventory) tile).getField(0) > 0
                    && ((IInventory) tile).getField(1) == ItemDirtyAlumentum.BURN;
        }
        return IC2Machines.burns(tile, ItemDirtyAlumentum.BURN);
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
