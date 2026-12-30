package unboundtech.common.world;

import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.BlockChest;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;
import unboundtech.UnboundTech;
import unboundtech.common.UTBlocks;
import unboundtech.common.blocks.BlockRiftFacing;
import unboundtech.common.blocks.wasteland.BlockAshLayer;
import unboundtech.common.blocks.wasteland.BlockRadCrust;
import unboundtech.common.rift.Rift;
import unboundtech.common.rift.RiftMap;
import unboundtech.common.tiles.TileRiftLeak;
import unboundtech.config.UTConfig;
import unboundtech.module.UTModule;

/** Гниющий Кратер: воронка в середине Пустошей, на дне расколотый реактор и сундук. */
public class WorldGenRottingCrater implements IWorldGenerator {

    public static final ResourceLocation LOOT = new ResourceLocation(UnboundTech.MODID, "chests/rotting_crater");
    private static final int BOWL = 14;
    private static final int RIM = 17;
    /** Дно воронки; равнина биома лежит на восемь блоков выше. */
    private static final int FLOOR = 57;

    /** Пятно, в квадрат которого попал столбец, если оно легло на сушу. */
    @Nullable
    public static WastesMap.Spot spot(World world, int x, int z) {
        if (!UTModule.RADIATION.isEnabled() || UTConfig.wastesSpacing <= 0) {
            return null;
        }
        return real(world, Math.floorDiv(x, UTConfig.wastesSpacing), Math.floorDiv(z, UTConfig.wastesSpacing));
    }

    @Nullable
    private static WastesMap.Spot real(World world, int squareX, int squareZ) {
        WastesMap.Spot spot = WastesMap.spot(world.getSeed(), UTConfig.wastesSpacing, squareX, squareZ);
        return spot != null && world.getBiomeProvider().getBiome(new BlockPos(spot.x, 64, spot.z))
                == BiomeRottingWastes.ONE ? spot : null;
    }

    /** Кратер этого пятна, если он там есть: старые земли, Разлом и отключённые постройки его не пускают. */
    @Nullable
    public static WastesMap.Spot crater(World world, int x, int z) {
        WastesMap.Spot spot = world.getWorldInfo().isMapFeaturesEnabled() ? spot(world, x, z) : null;
        if (spot == null || crowded(world, spot)) {
            return null;
        }
        BlockPos middle = new BlockPos(spot.x, 64, spot.z);
        return world.isBlockLoaded(middle) && world.getBiome(middle) != BiomeRottingWastes.ONE ? null : spot;
    }

    private static boolean crowded(World world, WastesMap.Spot spot) {
        if (world.provider.getDimension() == 0) {
            for (Rift rift : RiftMap.of(world).all()) {
                if (rift.touches(spot.x - RIM, spot.z - RIM, spot.x + RIM, spot.z + RIM)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Место под Кратер занято заранее: Разлом сюда не ставят. */
    public static boolean claims(World world, int minX, int minZ, int maxX, int maxZ) {
        for (int[] at : new int[][]{{minX, minZ}, {maxX, minZ}, {minX, maxZ}, {maxX, maxZ}}) {
            WastesMap.Spot spot = spot(world, at[0], at[1]);
            if (spot != null && spot.x + RIM >= minX && spot.x - RIM <= maxX
                    && spot.z + RIM >= minZ && spot.z - RIM <= maxZ) {
                return true;
            }
        }
        return false;
    }

    /** Ближайшее пятно для команды; ищет в квадратах вокруг. */
    @Nullable
    public static WastesMap.Spot nearest(World world, BlockPos from) {
        WastesMap.Spot best = null;
        double least = Double.MAX_VALUE;
        for (int dx = -4; dx <= 4 && UTModule.RADIATION.isEnabled() && UTConfig.wastesSpacing > 0; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                WastesMap.Spot spot = real(world, Math.floorDiv(from.getX(), UTConfig.wastesSpacing) + dx,
                        Math.floorDiv(from.getZ(), UTConfig.wastesSpacing) + dz);
                double far = spot == null ? 0.0 : from.distanceSq(spot.x, from.getY(), spot.z);
                if (spot != null && far < least) {
                    least = far;
                    best = spot;
                }
            }
        }
        return best;
    }

    /** Задевает ли участок 16×16 воронку вместе с валом. */
    static boolean touches(World world, int fromX, int fromZ) {
        WastesMap.Spot spot = spot(world, fromX, fromZ);
        return spot != null && spot.x + RIM >= fromX && spot.x - RIM <= fromX + 15
                && spot.z + RIM >= fromZ && spot.z - RIM <= fromZ + 15;
    }

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkGenerator generator,
                         IChunkProvider provider) {
        int fromX = chunkX * 16 + 8;
        int fromZ = chunkZ * 16 + 8;
        if (!world.provider.isSurfaceWorld() || !world.getWorldInfo().isMapFeaturesEnabled()
                || !touches(world, fromX, fromZ)) {
            return;
        }
        WastesMap.Spot spot = spot(world, fromX, fromZ);
        if (crowded(world, spot)) {
            return;
        }
        for (int x = fromX; x < fromX + 16; x++) {
            for (int z = fromZ; z < fromZ + 16; z++) {
                this.column(world, random, x, z, Math.sqrt((x - spot.x) * (x - spot.x) + (z - spot.z) * (z - spot.z)));
            }
        }
        if (spot.x >= fromX && spot.x < fromX + 16 && spot.z >= fromZ && spot.z < fromZ + 16) {
            this.reactor(world, random, new BlockPos(spot.x, FLOOR + 1, spot.z));
        }
    }

    private void column(World world, Random random, int x, int z, double far) {
        double ragged = far + random.nextDouble() * 1.4 - 0.7;
        if (ragged > RIM) {
            return;
        }
        BlockPos top = world.getHeight(new BlockPos(x, 0, z));
        BlockPos ground = top.down();
        while (ground.getY() > 5 && !(world.getBlockState(ground).isNormalCube()
                && world.getBlockState(ground).getBlock() != UTBlocks.deadTrunk)) {
            ground = ground.down();
        }
        int level = ragged > BOWL ? ground.getY() + (ragged > BOWL + 1.5 ? 1 : 2)
                : far <= 5.0 ? FLOOR : FLOOR + (int) Math.round(Math.pow(far / BOWL, 2.2) * 7.0);
        if (ragged <= BOWL && far > 5.0) {
            level = Math.min(level, ground.getY());
        }
        for (int y = top.getY(); y > level; y--) {
            world.setBlockState(new BlockPos(x, y, z), Blocks.AIR.getDefaultState(), 2 | 16);
        }
        for (int y = level; y > level - 4 || y > ground.getY() && y > level - 20; y--) {
            world.setBlockState(new BlockPos(x, y, z), (random.nextInt(far < 7 ? 3 : 9) == 0 ? UTBlocks.slagBlock
                    : UTBlocks.scorchedStone).getDefaultState(), 2 | 16);
        }
        BlockPos over = new BlockPos(x, level + 1, z);
        int roll = random.nextInt(100);
        if (far > 2.0 && far < 9.0 && roll < 22) {
            world.setBlockState(over, UTBlocks.radCrust.getDefaultState().withProperty(BlockRadCrust.ROOT, true), 2 | 16);
        } else if (roll > 70) {
            world.setBlockState(over, UTBlocks.ashLayer.getDefaultState()
                    .withProperty(BlockAshLayer.LAYERS, 1 + random.nextInt(2)), 2 | 16);
        }
    }

    private void reactor(World world, Random random, BlockPos middle) {
        for (BlockPos at : BlockPos.getAllInBox(middle.add(-3, 0, -3), middle.add(3, 3, 3))) {
            world.setBlockState(at, Blocks.AIR.getDefaultState(), 2 | 16);
        }
        // Обломок: кожух с трещинами на три стороны, вокруг лом и шлак.
        this.leak(world, middle, EnumFacing.NORTH);
        this.leak(world, middle.up(), EnumFacing.WEST);
        this.leak(world, middle.east(), EnumFacing.SOUTH);
        for (int[] at : new int[][]{{1, 1, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 2, 0}, {2, 0, 0}, {-2, 0, -2}, {3, 0, 1}}) {
            world.setBlockState(middle.add(at[0], at[1], at[2]), UTBlocks.riftScrap.getDefaultState(), 2 | 16);
        }
        for (int[] at : new int[][]{{1, 0, 1}, {-1, 0, 1}, {2, 0, -1}, {-3, 0, 0}, {0, 0, 2}}) {
            world.setBlockState(middle.add(at[0], at[1], at[2]), UTBlocks.slagBlock.getDefaultState(), 2 | 16);
        }
        for (int[] at : new int[][]{{-1, 1}, {0, 2}, {2, 1}}) {
            world.setBlockState(middle.add(at[0], 1, at[1]), Blocks.IRON_BARS.getDefaultState(), 2 | 16);
        }
        BlockPos store = middle.add(-1, 0, -2);
        IBlockState chest = Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, EnumFacing.NORTH);
        world.setBlockState(store, chest, 2);
        TileEntity tile = world.getTileEntity(store);
        if (tile instanceof TileEntityChest) {
            ((TileEntityChest) tile).setLootTable(LOOT, random.nextLong());
        }
    }

    private void leak(World world, BlockPos at, EnumFacing side) {
        world.setBlockState(at, UTBlocks.riftLeak.getDefaultState().withProperty(BlockRiftFacing.FACING, side), 2);
        TileEntity tile = world.getTileEntity(at);
        if (tile instanceof TileRiftLeak) {
            ((TileRiftLeak) tile).split();
        }
    }
}
