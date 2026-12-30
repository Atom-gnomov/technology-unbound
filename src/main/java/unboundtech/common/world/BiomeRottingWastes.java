package unboundtech.common.world;

import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.UnboundTech;
import unboundtech.common.UTBlocks;
import unboundtech.common.blocks.wasteland.BlockAshLayer;
import unboundtech.common.blocks.wasteland.BlockDeadTrunk;
import unboundtech.common.blocks.wasteland.BlockRadCrust;

/** Гниющие Пустоши (`docs/design/rotting_wastes.md`): серая равнина, над которой гроза не кончается. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class BiomeRottingWastes extends Biome {

    public static final BiomeRottingWastes ONE = new BiomeRottingWastes();

    private BiomeRottingWastes() {
        super(new BiomeProperties("Rotting Wastes").setBaseHeight(0.12F).setHeightVariation(0.04F)
                .setTemperature(0.9F).setRainfall(0.5F).setWaterColor(0xD8D848));
        this.setRegistryName(UnboundTech.MODID, "rotting_wastes");
        this.spawnableMonsterList.clear();
        this.spawnableCreatureList.clear();
        this.spawnableWaterCreatureList.clear();
        this.spawnableCaveCreatureList.clear();
        this.decorator.treesPerChunk = -999;
        this.decorator.flowersPerChunk = -999;
        this.decorator.grassPerChunk = -999;
        this.decorator.generateFalls = false;
    }

    @SubscribeEvent
    public static void onRegister(RegistryEvent.Register<Biome> event) {
        event.getRegistry().register(ONE);
        BiomeDictionary.addTypes(ONE, BiomeDictionary.Type.WASTELAND, BiomeDictionary.Type.DEAD,
                BiomeDictionary.Type.SPOOKY);
    }

    @Override
    public void genTerrainBlocks(World world, Random random, ChunkPrimer primer, int x, int z, double noise) {
        this.topBlock = (noise > 1.9 ? UTBlocks.scorchedStone : UTBlocks.ashenDirt).getDefaultState();
        this.fillerBlock = UTBlocks.scorchedStone.getDefaultState();
        super.genTerrainBlocks(world, random, primer, x, z, noise);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getGrassColorAtPos(BlockPos pos) {
        return 0x83857A;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getFoliageColorAtPos(BlockPos pos) {
        return 0x787A6E;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getSkyColorByTemp(float temperature) {
        return 0x8E8950;
    }

    @Override
    public void decorate(World world, Random random, BlockPos corner) {
        super.decorate(world, random, corner);
        if (WorldGenRottingCrater.touches(world, corner.getX() + 8, corner.getZ() + 8)) {
            return;
        }
        if (random.nextInt(4) == 0) {
            pool(world, random, corner.add(8 + random.nextInt(16), 0, 8 + random.nextInt(16)));
        }
        if (random.nextInt(10) == 0) {
            boulder(world, random, corner.add(8 + random.nextInt(16), 0, 8 + random.nextInt(16)));
        }
        for (int i = random.nextInt(3); i > 0; i--) {
            trunk(world, random, corner.add(8 + random.nextInt(16), 0, 8 + random.nextInt(16)));
        }
        drift(world, random, corner.add(8 + random.nextInt(16), 0, 8 + random.nextInt(16)));
        if (random.nextInt(5) == 0) {
            crust(world, random, corner.add(8 + random.nextInt(16), 0, 8 + random.nextInt(16)));
        }
        scatter(world, random, corner, UTBlocks.deadGrass.getDefaultState(), 14, 7);
        if (random.nextInt(5) < 2) {
            scatter(world, random, corner, UTBlocks.radBloom.getDefaultState(), 4, 3);
        }
        if (random.nextInt(3) == 0) {
            scatter(world, random, corner, UTBlocks.bloatcap.getDefaultState(), 4, 3);
        }
    }

    /** Наша поверхность в этом столбце или ничего: на чужом камне и на воде ничего не растёт. */
    private static BlockPos ground(World world, BlockPos column) {
        BlockPos top = world.getHeight(column);
        IBlockState under = world.getBlockState(top.down());
        return world.isAirBlock(top) && (under.getBlock() == UTBlocks.ashenDirt
                || under.getBlock() == UTBlocks.scorchedStone) ? top : null;
    }

    private static void scatter(World world, Random random, BlockPos corner, IBlockState plant, int tries, int spread) {
        BlockPos middle = corner.add(8 + random.nextInt(16), 0, 8 + random.nextInt(16));
        for (int i = 0; i < tries; i++) {
            BlockPos at = ground(world, middle.add(random.nextInt(spread * 2 + 1) - spread, 0,
                    random.nextInt(spread * 2 + 1) - spread));
            if (at != null) {
                world.setBlockState(at, plant, 2 | 16);
            }
        }
    }

    private static void drift(World world, Random random, BlockPos middle) {
        int reach = 3 + random.nextInt(4);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double far = Math.sqrt(dx * dx + dz * dz) + random.nextDouble();
                BlockPos at = far > reach ? null : ground(world, middle.add(dx, 0, dz));
                if (at != null) {
                    int layers = Math.max(1, (int) Math.round((1.0 - far / reach) * 4.0));
                    world.setBlockState(at, UTBlocks.ashLayer.getDefaultState()
                            .withProperty(BlockAshLayer.LAYERS, layers), 2 | 16);
                }
            }
        }
    }

    private static void crust(World world, Random random, BlockPos middle) {
        for (int i = 0; i < 12; i++) {
            BlockPos at = ground(world, middle.add(random.nextInt(5) - 2, 0, random.nextInt(5) - 2));
            if (at != null) {
                world.setBlockState(at, UTBlocks.radCrust.getDefaultState()
                        .withProperty(BlockRadCrust.ROOT, true), 2 | 16);
            }
        }
    }

    /** Лужа: чаша в один-два блока. Берег везде должен быть не ниже воды, иначе лужи нет. */
    private static void pool(World world, Random random, BlockPos middle) {
        BlockPos top = ground(world, middle);
        if (top == null) {
            return;
        }
        BlockPos water = top.down();
        int reach = 2 + random.nextInt(2);
        for (int dx = -reach - 1; dx <= reach + 1; dx++) {
            for (int dz = -reach - 1; dz <= reach + 1; dz++) {
                BlockPos at = water.add(dx, 0, dz);
                if (!world.getBlockState(at).isNormalCube() || !world.getBlockState(at.down(2)).isNormalCube()) {
                    return;
                }
            }
        }
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double far = Math.sqrt(dx * dx + dz * dz);
                if (far > reach - 0.2 + random.nextDouble() * 0.5) {
                    continue;
                }
                BlockPos at = water.add(dx, 0, dz);
                for (BlockPos above = world.getHeight(at); above.getY() > at.getY(); above = above.down()) {
                    world.setBlockState(above, net.minecraft.init.Blocks.AIR.getDefaultState(), 2 | 16);
                }
                world.setBlockState(at, UTBlocks.contaminatedWater.getDefaultState(), 2 | 16);
                IBlockState bed = far < reach - 1.2 ? UTBlocks.contaminatedWater.getDefaultState()
                        : UTBlocks.scorchedStone.getDefaultState();
                world.setBlockState(at.down(), bed, 2 | 16);
            }
        }
    }

    private static void boulder(World world, Random random, BlockPos middle) {
        BlockPos top = ground(world, middle);
        if (top == null) {
            return;
        }
        for (BlockPos at : BlockPos.getAllInBox(top.add(-1, -1, -1), top.add(1, 1, 1))) {
            int corner = Math.abs(at.getX() - top.getX()) + Math.abs(at.getZ() - top.getZ())
                    + Math.max(0, at.getY() - top.getY());
            if (corner < 2 || corner == 2 && random.nextInt(3) > 0) {
                world.setBlockState(at, (random.nextInt(3) == 0 ? UTBlocks.scorchedStone
                        : UTBlocks.slagBlock).getDefaultState(), 2 | 16);
            }
        }
    }

    /** Мёртвый ствол: 4–7 блоков, одна-две ветки, под ветками Жгуты. */
    private static void trunk(World world, Random random, BlockPos middle) {
        BlockPos top = ground(world, middle);
        if (top == null) {
            return;
        }
        int tall = 4 + random.nextInt(4);
        for (int y = 0; y < tall; y++) {
            world.setBlockState(top.up(y), UTBlocks.deadTrunk.getDefaultState(), 2 | 16);
        }
        EnumFacing way = EnumFacing.byHorizontalIndex(random.nextInt(4));
        for (int branch = 1 + random.nextInt(2); branch > 0; branch--, way = way.rotateY()) {
            BlockPos from = top.up(tall - branch);
            for (int far = 1; far <= 1 + random.nextInt(2); far++) {
                BlockPos at = from.offset(way, far);
                if (!world.isAirBlock(at)) {
                    break;
                }
                world.setBlockState(at, UTBlocks.deadTrunk.getDefaultState()
                        .withProperty(BlockDeadTrunk.AXIS, way.getAxis()), 2 | 16);
                BlockPos hang = at.down();
                for (int i = random.nextInt(4); i > 0 && world.isAirBlock(hang); i--, hang = hang.down()) {
                    world.setBlockState(hang, UTBlocks.tendrilVine.getDefaultState(), 2 | 16);
                }
            }
        }
    }
}
