package unboundtech.common.rift;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import unboundtech.common.UTBlocks;
import unboundtech.common.blocks.BlockRift;
import unboundtech.common.blocks.BlockRiftBreaker;
import unboundtech.common.blocks.BlockRiftDevice;
import unboundtech.common.blocks.BlockRiftEmblem;
import unboundtech.common.blocks.BlockRiftFacing;
import unboundtech.common.blocks.BlockRiftScheme;
import unboundtech.common.entities.EntityMechanistArtisan;
import unboundtech.common.entities.EntityMechanistOverseer;
import unboundtech.common.entities.EntityMechanistServitor;
import unboundtech.common.entities.EntityRiftTurret;
import unboundtech.common.entities.EntityTechnoSpirit;
import unboundtech.common.entities.EntityThaumonaut;
import unboundtech.common.entities.RiftFolk;
import unboundtech.compat.ic2.IC2Machines;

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

    /** Что должно стоять в этом месте мира; {@code rift} может быть неизвестен. */
    static IBlockState state(@Nullable Rift rift, BlockPos pos, RiftPlan.Cell cell) {
        return RiftDress.dress(rift, pos, cell, state(cell, rift == null ? RiftKind.CIRCUITS : rift.kind));
    }

    /** Блок другого мода; нет его, и место остаётся пустым. */
    private static IBlockState foreign(String name, int meta) {
        Block block = Block.getBlockFromName(name);
        return block == null ? Blocks.AIR.getDefaultState() : block.getStateFromMeta(meta);
    }

    private static IBlockState plant(int index) {
        switch (index) {
            case 0: return foreign("thaumcraft:blockcustomplant", 2);
            case 1: return Blocks.DEADBUSH.getDefaultState();
            case 2: return Blocks.RED_MUSHROOM.getDefaultState();
            case 3: return Blocks.BROWN_MUSHROOM.getDefaultState();
            default: return Blocks.TALLGRASS.getStateFromMeta(2);
        }
    }

    /** Вещь ярусов: кроме клетки у неё есть сторона и номер. */
    private static IBlockState state(HallPlan.Piece piece) {
        switch (piece.cell) {
            case CHEST: return Blocks.CHEST.getDefaultState()
                    .withProperty(BlockChest.FACING, piece.side);
            case TABLE: return facing(UTBlocks.riftTable, piece.side);
            case VENT: return facing(UTBlocks.riftVent, piece.side);
            case BELT: return facing(UTBlocks.riftBelt, piece.side);
            case LOCKER: return facing(UTBlocks.riftLocker, piece.side);
            case GENERATOR: return facing(UTBlocks.riftGenerator, piece.side)
                    .withProperty(BlockRiftDevice.STAGE, piece.index);
            case SCHEME: return UTBlocks.riftScheme.getDefaultState()
                    .withProperty(BlockRiftScheme.SIGN, piece.index);
            case BREAKER: return UTBlocks.riftBreaker.getDefaultState()
                    .withProperty(BlockRiftBreaker.SIGN, piece.index);
            case LEAK: return facing(UTBlocks.riftLeak, piece.side);
            case BOOKS: return Blocks.BOOKSHELF.getDefaultState();
            case SOIL: return Blocks.DIRT.getStateFromMeta(2);
            case PLANT: return plant(piece.index);
            case BARS: return Blocks.IRON_BARS.getDefaultState();
            case JAR: return foreign("thaumcraft:blockjar", 0);
            case RACK: return UTBlocks.riftRack.getDefaultState();
            default: return Blocks.AIR.getDefaultState();
        }
    }

    private static IBlockState facing(Block block, EnumFacing side) {
        return block.getDefaultState().withProperty(BlockRiftFacing.FACING, side);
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
            case RACK: return UTBlocks.riftRack.getDefaultState();
            case DUCT: return UTBlocks.riftDuct.getDefaultState();
            case STRIPES: return UTBlocks.riftStripes.getDefaultState();
            case PRESS: return UTBlocks.riftPress.getDefaultState();
            case SHUTTER: return UTBlocks.riftShutter.getDefaultState();
            case EMBLEM: return UTBlocks.riftEmblem.getDefaultState()
                    .withProperty(BlockRiftEmblem.KIND, kind);
            default: return Blocks.AIR.getDefaultState();
        }
    }

    public static void buildAll(World world, Rift rift) {
        build(world, rift, rift.minX(), rift.minZ(), rift.maxX(), rift.maxZ());
    }

    /** Убирает прежних обитателей, если Разлом строят командой на старом месте. */
    static void vacate(World world, Rift rift) {
        for (Entity old : world.getEntitiesWithinAABB(Entity.class, new AxisAlignedBB(
                rift.minX(), rift.origin.getY(), rift.minZ(), rift.maxX() + 1,
                rift.entrance().getY(), rift.maxZ() + 1), next -> RiftFolk.dweller(next)
                        && rift.inside(next.posX, next.posY, next.posZ))) {
            old.setDead();
        }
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
            RiftPlan.Cell cell = cell(rift, x, y, z);
            HallPlan.Piece piece = rift.power == null ? null : rift.power.plan().piece(x, y, z);
            if (piece != null) {
                put(world, rift, rift.origin.add(x, y, z), piece);
            } else if (cell != null) {
                put(world, rift, rift.origin.add(x, y, z), cell);
            }
        }
        if (rift.power != null) {
            for (HallPlan.Spawn spawn : rift.power.plan().spawns()) {
                if (spawn.x == x && spawn.z == z) {
                    settle(world, rift, spawn);
                }
            }
        }
        if (!shaft) {
            porch(world, rift, x, dz);
        }
        if (rift.small && rift.nest) {
            nest(world, rift, x, z);
        } else if (rift.small && rift.crew) {
            crew(world, rift, x, z);
        } else if (rift.small && x == 0 && z == DenPlan.LAIR_Z && !rift.cleared) {
            EntityMechanistOverseer.place(world, rift);
        }
    }

    /** Клетка чертежа вместе со спуском, но без ворот. */
    private static RiftPlan.Cell cell(Rift rift, int x, int y, int z) {
        int dz = z - rift.shaftZ();
        boolean shaft = Math.max(Math.abs(x), Math.abs(dz)) <= 4;
        return shaft && !(rift.power != null && rift.power.plan().at(x, y, z) != null)
                ? RiftPlan.shaft(x, y, dz, rift.exit, rift.side.getXOffset(), rift.side.getZOffset())
                : rift.at(x, y, z);
    }

    /** Стоит ли этот блок на своём месте по чертежу; принесённое игроком сюда не входит. */
    static boolean stands(Rift rift, BlockPos pos, IBlockState now) {
        int x = pos.getX() - rift.origin.getX();
        int y = pos.getY() - rift.origin.getY();
        int z = pos.getZ() - rift.origin.getZ();
        if (y < RiftPlan.BOTTOM || y > rift.exit + PORCH_TOP) {
            return false;
        }
        HallPlan.Piece piece = rift.power == null ? null : rift.power.plan().piece(x, y, z);
        if (piece != null) {
            return piece.cell == RiftPlan.Cell.MACHINE ? machine(now)
                    : now.getBlock() == state(piece).getBlock();
        }
        RiftPlan.Cell cell = cell(rift, x, y, z);
        if (cell != null) {
            IBlockState want = state(rift, pos, cell);
            return want.getMaterial() == net.minecraft.block.material.Material.AIR
                    ? rift.small && rift.crew && y == 1 && machine(now) && bench(x, z)
                    : now.getBlock() == want.getBlock() || now.getBlock() instanceof BlockRift;
        }
        int dz = z - rift.shaftZ();
        int out = x * rift.side.getXOffset() + dz * rift.side.getZOffset();
        int along = Math.abs(x * rift.side.getZOffset()) + Math.abs(dz * rift.side.getXOffset());
        return out >= PORCH_FROM && out <= PORCH_TO && along <= PORCH_HALF
                && now.getBlock() instanceof BlockRift
                && (y <= rift.exit || porch(out, along, y - rift.exit) != RiftPlan.Cell.AIR);
    }

    private static boolean machine(IBlockState now) {
        return "ic2".equals(now.getBlock().getRegistryName().getNamespace());
    }

    private static boolean bench(int x, int z) {
        for (DenPlan.Bench bench : DenPlan.BENCHES) {
            if (x == bench.x + bench.side.getXOffset() && z == bench.z + bench.side.getZOffset()) {
                return true;
            }
        }
        return false;
    }

    private static void nest(World world, Rift rift, int x, int z) {
        for (int i = 0; i < DenPlan.NEST.length && !rift.cleared; i++) {
            if (DenPlan.NEST[i][0] == x && DenPlan.NEST[i][1] == z) {
                EntityTechnoSpirit.nest(world, rift.origin, rift.origin.add(x, 3, z));
            }
        }
    }

    /** Бригада малого Разлома: у каждого своя машина цеха. */
    private static void crew(World world, Rift rift, int x, int z) {
        String[] machines = HallPlan.machines(rift.kind);
        for (int i = 0; i < DenPlan.BENCHES.size(); i++) {
            DenPlan.Bench bench = DenPlan.BENCHES.get(i);
            if (x == bench.x + bench.side.getXOffset() && z == bench.z + bench.side.getZOffset()) {
                IC2Machines.place(world, rift.origin.add(x, 1, z), bench.side.getOpposite(), machines[i]);
            }
            if (x == bench.x && z == bench.z && !rift.cleared) {
                world.spawnEntity(EntityMechanistArtisan.at(world, rift.kind, rift.origin.add(x, 1, z),
                        bench.side, rift.origin));
            }
        }
    }

    private static void put(World world, Rift rift, BlockPos pos, RiftPlan.Cell cell) {
        IBlockState state = state(rift, pos, cell);
        if (cell == RiftPlan.Cell.STORE && rift.small) {
            state = state.withProperty(BlockChest.FACING, EnumFacing.SOUTH);
        }
        world.setBlockState(pos, state, 2 | 16);
        if (cell == RiftPlan.Cell.CHEST || cell == RiftPlan.Cell.STORE) {
            fill(world, pos, cell == RiftPlan.Cell.CHEST ? RiftLoot.HALL : RiftLoot.store(rift.kind));
        }
    }

    private static final String REACTOR = "nuclear_reactor";
    private static final String CHAMBER = "reactor_chamber";

    private static void put(World world, Rift rift, BlockPos pos, HallPlan.Piece piece) {
        if (piece.cell == RiftPlan.Cell.MACHINE) {
            world.setBlockToAir(pos);
            // Камера без реактора рядом рассыпается, поэтому их ставит он сам.
            if (!CHAMBER.equals(piece.name) || reactorBeside(world, pos)) {
                IC2Machines.place(world, pos, piece.side, piece.name);
            }
            for (EnumFacing side : REACTOR.equals(piece.name) ? EnumFacing.VALUES : new EnumFacing[0]) {
                BlockPos beside = pos.offset(side);
                BlockPos local = beside.subtract(rift.origin);
                HallPlan.Piece next = rift.power.plan().piece(local.getX(), local.getY(), local.getZ());
                if (next != null && CHAMBER.equals(next.name) && world.isBlockLoaded(beside)) {
                    world.setBlockToAir(beside);
                    IC2Machines.place(world, beside, next.side, next.name);
                }
            }
            return;
        }
        world.setBlockState(pos, state(piece), 2 | 16);
        if (piece.cell == RiftPlan.Cell.CHEST) {
            fill(world, pos, RiftLoot.chest(piece.name));
        }
    }

    private static boolean reactorBeside(World world, BlockPos pos) {
        for (EnumFacing side : EnumFacing.VALUES) {
            TileEntity tile = world.isBlockLoaded(pos.offset(side)) ? world.getTileEntity(pos.offset(side)) : null;
            if (tile instanceof ic2.api.reactor.IReactor) {
                return true;
            }
        }
        return false;
    }

    private static void fill(World world, BlockPos pos, ResourceLocation loot) {
        TileEntity chest = world.getTileEntity(pos);
        if (chest instanceof TileEntityChest) {
            ((TileEntityChest) chest).setLootTable(loot, world.rand.nextLong());
        }
    }

    /** Обитатели ярусов: появляются один раз, вместе со своей комнатой. */
    private static void settle(World world, Rift rift, HallPlan.Spawn spawn) {
        BlockPos at = rift.origin.add(spawn.x, spawn.y, spawn.z);
        EntityLiving body;
        switch (spawn.who) {
            case GUARD:
                EntityThaumonaut guard = new EntityThaumonaut(world);
                guard.guard(rift.origin.add(0, HallPlan.UPPER, HallPlan.GUARD_Z));
                body = guard;
                break;
            case TURRET:
                body = new EntityRiftTurret(world);
                break;
            case SPIRIT:
                EntityTechnoSpirit.keep(world, at);
                return;
            case ARTISAN:
                body = EntityMechanistArtisan.at(world, rift.kind, at, spawn.side, null);
                break;
            default:
                EntityMechanistServitor servitor = new EntityMechanistServitor(world);
                servitor.post(at);
                body = servitor;
        }
        body.setLocationAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5,
                spawn.side.getHorizontalAngle(), 0.0F);
        body.rotationYawHead = body.renderYawOffset = body.rotationYaw;
        if (body instanceof EntityRiftTurret) {
            ((EntityRiftTurret) body).turn(spawn.side);
        }
        world.spawnEntity(body);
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
