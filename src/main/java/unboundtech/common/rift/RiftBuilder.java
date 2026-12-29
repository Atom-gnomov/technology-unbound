package unboundtech.common.rift;

import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import unboundtech.common.UTBlocks;

/** Ставит Разлом в мир: целиком или только ту часть, что попала в окно. */
public final class RiftBuilder {

    /** Ворота в склоне: полуширина балкона и его длина от стены спуска. */
    private static final int PORCH_HALF = 4;
    private static final int PORCH_FROM = 5;
    static final int PORCH_TO = 10;
    private static final int PORCH_TOP = 7;
    private static final int FOOTING = 24;

    private RiftBuilder() {
    }

    static IBlockState state(RiftPlan.Cell cell) {
        switch (cell) {
            case BRICK: return UTBlocks.riftBrick.getDefaultState();
            case TILE: return UTBlocks.riftTile.getDefaultState();
            case PILLAR: return UTBlocks.riftPillar.getDefaultState();
            case LAMP: return UTBlocks.riftLamp.getDefaultState();
            case VEIN: return UTBlocks.riftVein.getDefaultState();
            case SCRAP: return UTBlocks.riftScrap.getDefaultState();
            case PEDESTAL: return UTBlocks.awakeningPedestal.getDefaultState();
            case PYLON_BASE: return UTBlocks.riftPylonBase.getDefaultState();
            case PYLON_CAP: return UTBlocks.riftPylonCap.getDefaultState();
            case GATE: return UTBlocks.riftGate.getDefaultState();
            case ARCHIVE: return UTBlocks.riftArchive.getDefaultState();
            case CORE: return UTBlocks.mechanistCore.getDefaultState();
            case STEP: return UTBlocks.riftStep.getDefaultState();
            case CHEST: return Blocks.CHEST.getDefaultState()
                    .withProperty(BlockChest.FACING, EnumFacing.EAST);
            default: return Blocks.AIR.getDefaultState();
        }
    }

    public static void buildAll(World world, Rift rift) {
        BlockPos o = rift.origin;
        build(world, rift, o.getX() - 24, o.getZ() + RiftPlan.NORTH - 1,
                o.getX() + 24, o.getZ() + RiftPlan.SOUTH + PORCH_TO);
    }

    /** Строит столбцы с {@code x0..x1} и {@code z0..z1} включительно. */
    public static void build(World world, Rift rift, int x0, int z0, int x1, int z1) {
        for (int wx = Math.max(x0, rift.minX()); wx <= Math.min(x1, rift.maxX()); wx++) {
            for (int wz = Math.max(z0, rift.minZ()); wz <= Math.min(z1, rift.maxZ()); wz++) {
                column(world, rift, wx - rift.origin.getX(), wz - rift.origin.getZ());
            }
        }
    }

    private static void column(World world, Rift rift, int x, int z) {
        int dz = z - RiftPlan.SHAFT_Z;
        int top = rift.exit + PORCH_TOP;
        boolean shaft = Math.max(Math.abs(x), Math.abs(dz)) <= 4;
        for (int y = shaft ? top : RiftPlan.TOP; y >= RiftPlan.BOTTOM; y--) {
            RiftPlan.Cell cell = shaft
                    ? RiftPlan.shaft(x, y, dz, rift.exit, rift.side.getXOffset(), rift.side.getZOffset())
                    : RiftPlan.at(x, y, z);
            if (cell != null) {
                put(world, rift.origin.add(x, y, z), cell);
            }
        }
        if (!shaft) {
            porch(world, rift, x, dz);
        }
    }

    private static void put(World world, BlockPos pos, RiftPlan.Cell cell) {
        world.setBlockState(pos, state(cell), 2 | 16);
        if (cell == RiftPlan.Cell.CHEST) {
            TileEntity chest = world.getTileEntity(pos);
            if (chest instanceof TileEntityChest) {
                ((TileEntityChest) chest).setLootTable(RiftLoot.HALL, world.rand.nextLong());
            }
        }
    }

    /** Врата в склоне: портик на колоннах и балкон перед ним (§3.1). */
    private static void porch(World world, Rift rift, int x, int dz) {
        int out = x * rift.side.getXOffset() + dz * rift.side.getZOffset();
        int along = Math.abs(x * rift.side.getZOffset()) + Math.abs(dz * rift.side.getXOffset());
        if (out < PORCH_FROM || out > PORCH_TO || along > PORCH_HALF) {
            return;
        }
        BlockPos floor = rift.origin.add(x, rift.exit, RiftPlan.SHAFT_Z + dz);
        for (int y = 1; y <= PORCH_TOP; y++) {
            put(world, floor.up(y), porch(out, along, y));
        }
        put(world, floor, out == 7 && along <= 2 || along == 2 ? RiftPlan.Cell.VEIN
                : RiftPlan.Cell.TILE);
        for (int y = 1; y <= FOOTING; y++) {   // балкон висит над склоном, под ним опора
            BlockPos under = floor.down(y);
            if (y > 1 && world.getBlockState(under).isSideSolid(world, under, EnumFacing.UP)) {
                break;
            }
            if (y <= 2 || along == PORCH_HALF && (out == PORCH_TO || out == PORCH_FROM)) {
                put(world, under, RiftPlan.Cell.BRICK);
            }
        }
    }

    private static RiftPlan.Cell porch(int out, int along, int y) {
        boolean column = along == 3 && (out == 5 || out == 8);
        if (column && y <= 5) {
            return y == 3 ? RiftPlan.Cell.LAMP : RiftPlan.Cell.PILLAR;
        }
        if (out <= 8 && y == 6) {
            return along == 0 || along == 2 ? RiftPlan.Cell.VEIN : RiftPlan.Cell.BRICK;
        }
        if (out <= 8 && y == 7 && along <= 3) {
            return RiftPlan.Cell.TILE;
        }
        if (out == PORCH_TO && (along == PORCH_HALF || along == 2) && y == 1) {
            return along == PORCH_HALF ? RiftPlan.Cell.LAMP : RiftPlan.Cell.STEP;
        }
        return RiftPlan.Cell.AIR;
    }
}
