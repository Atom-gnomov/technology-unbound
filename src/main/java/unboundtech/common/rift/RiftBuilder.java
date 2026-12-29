package unboundtech.common.rift;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import unboundtech.common.UTBlocks;
import unboundtech.common.blocks.BlockRiftEmblem;
import unboundtech.common.entities.EntityMechanistOverseer;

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
        return state(cell, RiftKind.CIRCUITS);
    }

    private static IBlockState state(RiftPlan.Cell cell, RiftKind kind) {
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
            case STORE: return Blocks.CHEST.getDefaultState()
                    .withProperty(BlockChest.FACING, EnumFacing.WEST);
            case EMBLEM: return UTBlocks.riftEmblem.getDefaultState()
                    .withProperty(BlockRiftEmblem.KIND, kind);
            default: return Blocks.AIR.getDefaultState();
        }
    }

    public static void buildAll(World world, Rift rift) {
        build(world, rift, rift.minX(), rift.minZ(), rift.maxX(), rift.maxZ());
    }

    /** Строит столбцы с {@code x0..x1} и {@code z0..z1} включительно. */
    public static void build(World world, Rift rift, int x0, int z0, int x1, int z1) {
        if (!rift.touches(x0, z0, x1, z1)) {
            return;
        }
        if (rift.onHill()) {
            new HillBuilder(world, rift).build(x0, z0, x1, z1);
        }
        for (int wx = Math.max(x0, rift.minX()); wx <= Math.min(x1, rift.maxX()); wx++) {
            for (int wz = Math.max(z0, rift.minZ()); wz <= Math.min(z1, rift.maxZ()); wz++) {
                column(world, rift, wx - rift.origin.getX(), wz - rift.origin.getZ());
            }
        }
    }

    /**
     * Ставит знаки цеха и его сундук в Разлом, построенный до появления цехов.
     * Клетки, которые кто-то уже занял своим, не трогает.
     */
    public static void furnish(World world, Rift rift) {
        rift.plain = false;
        List<BlockPos> cells = new ArrayList<>();
        for (int x = -RiftPlan.REACH; x <= RiftPlan.REACH; x++) {
            for (int z = 0; z <= rift.shaftZ() + PORCH_TO; z++) {
                for (int y = 1; y <= RiftPlan.TOP; y++) {
                    RiftPlan.Cell cell = rift.at(x, y, z);
                    if (cell == RiftPlan.Cell.EMBLEM || cell == RiftPlan.Cell.STORE) {
                        fit(world, rift, rift.origin.add(x, y, z), cell);
                    }
                }
            }
        }
        fit(world, rift, rift.origin.add(0, rift.exit + 6, rift.shaftZ()).offset(rift.side, 8),
                RiftPlan.Cell.EMBLEM);
    }

    private static void fit(World world, Rift rift, BlockPos pos, RiftPlan.Cell cell) {
        IBlockState now = world.getBlockState(pos);
        if (now.getMaterial().isReplaceable() || now.getBlock() == UTBlocks.riftBrick
                || now.getBlock() == UTBlocks.riftVein) {
            put(world, rift, pos, cell);
            world.notifyBlockUpdate(pos, now, world.getBlockState(pos), 3);
        }
    }

    private static void column(World world, Rift rift, int x, int z) {
        int dz = z - rift.shaftZ();
        int top = rift.exit + PORCH_TOP;
        boolean shaft = Math.max(Math.abs(x), Math.abs(dz)) <= 4;
        for (int y = shaft ? top : rift.top(); y >= RiftPlan.BOTTOM; y--) {
            RiftPlan.Cell cell = shaft
                    ? RiftPlan.shaft(x, y, dz, rift.exit, rift.side.getXOffset(), rift.side.getZOffset())
                    : rift.at(x, y, z);
            if (cell != null) {
                put(world, rift, rift.origin.add(x, y, z), cell);
            }
        }
        if (!shaft) {
            porch(world, rift, x, dz);
        }
        if (rift.small && x == 0 && z == DenPlan.LAIR_Z && !rift.cleared) {
            EntityMechanistOverseer.place(world, rift);
        }
    }

    private static void put(World world, Rift rift, BlockPos pos, RiftPlan.Cell cell) {
        IBlockState state = state(cell, rift.kind);
        if (cell == RiftPlan.Cell.STORE && rift.small) {
            state = state.withProperty(BlockChest.FACING, EnumFacing.SOUTH);
        }
        world.setBlockState(pos, state, 2 | 16);
        if (cell == RiftPlan.Cell.CHEST || cell == RiftPlan.Cell.STORE) {
            TileEntity chest = world.getTileEntity(pos);
            if (chest instanceof TileEntityChest) {
                ((TileEntityChest) chest).setLootTable(cell == RiftPlan.Cell.CHEST ? RiftLoot.HALL
                        : RiftLoot.store(rift.kind), world.rand.nextLong());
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
        BlockPos floor = rift.origin.add(x, rift.exit, rift.shaftZ() + dz);
        for (int y = 1; y <= PORCH_TOP; y++) {
            put(world, rift, floor.up(y), porch(out, along, y));
        }
        put(world, rift, floor, out == 7 && along <= 2 || along == 2 ? RiftPlan.Cell.VEIN
                : RiftPlan.Cell.TILE);
        for (int y = 1; y <= FOOTING; y++) {   // балкон висит над склоном, под ним опора
            BlockPos under = floor.down(y);
            if (y > 1 && world.getBlockState(under).isSideSolid(world, under, EnumFacing.UP)) {
                break;
            }
            if (y <= 2 || along == PORCH_HALF && (out == PORCH_TO || out == PORCH_FROM)) {
                put(world, rift, under, RiftPlan.Cell.BRICK);
            }
        }
    }

    private static RiftPlan.Cell porch(int out, int along, int y) {
        boolean column = along == 3 && (out == 5 || out == 8);
        if (column && y <= 5) {
            return y == 3 ? RiftPlan.Cell.LAMP : RiftPlan.Cell.PILLAR;
        }
        if (out <= 8 && y == 6) {
            return along == 0 && out == 8 ? RiftPlan.Cell.EMBLEM
                    : along == 0 || along == 2 ? RiftPlan.Cell.VEIN : RiftPlan.Cell.BRICK;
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
