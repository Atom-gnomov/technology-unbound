package unboundtech.common.rift;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import unboundtech.common.UTBlocks;

/** Насыпает гору {@link RiftHill} из камня и земли здешнего биома. */
final class HillBuilder {

    private static final int FLAGS = 2 | 16;
    /** Площадка перед воротами кончается здесь, ещё через столько от неё нет следа. */
    private static final int LEVEL = 13;
    private static final int BLEND = 9;

    private final World world;
    private final Rift rift;
    private final RiftHill hill;

    HillBuilder(World world, Rift rift) {
        this.world = world;
        this.rift = rift;
        this.hill = new RiftHill(rift);
    }

    void build(int x0, int z0, int x1, int z1) {
        for (int x = Math.max(x0, this.rift.minX()); x <= Math.min(x1, this.rift.maxX()); x++) {
            for (int z = Math.max(z0, this.rift.minZ()); z <= Math.min(z1, this.rift.maxZ()); z++) {
                this.column(x, z);
            }
        }
        this.plant(x0, z0, x1, z1);
    }

    private void column(int wx, int wz) {
        int x = wx - this.rift.origin.getX();
        int z = wz - this.rift.origin.getZ();
        int base = this.rift.origin.getY();
        int land = this.land(wx, wz);
        int top = this.top(x, z, land);
        if (top > land) {
            this.raise(wx, wz, land, top, this.steep(x, z, land));
        } else if (top < land) {
            this.lower(wx, wz, land, top);
        }
        int stair = this.hill.stair(x, z);
        if (stair >= 0) {
            BlockPos step = new BlockPos(wx, base + (stair + 1) / 2, wz);
            this.world.setBlockState(step, RiftDress.style(this.rift, (stair % 2 == 0 ? UTBlocks.riftTile
                    : UTBlocks.riftStep).getDefaultState()), FLAGS);
            this.world.setBlockState(step.down(), RiftDress.style(this.rift,
                    UTBlocks.riftBrick.getDefaultState()), FLAGS);
            for (int y = 1; y <= 4; y++) {
                this.world.setBlockState(step.up(y), Blocks.AIR.getDefaultState(), FLAGS);
            }
        }
    }

    /** Каким станет верх столбца, где сейчас земля на высоте {@code land}. */
    private int top(int x, int z, int land) {
        int base = this.rift.origin.getY();
        int level = base + this.rift.ground();
        int raw = this.hill.top(x, z);
        int top = land;
        if (raw != Integer.MIN_VALUE && base + raw > level) {
            int lift = base + raw - level;
            // В ямах подножие опускается вместе с землёй, иначе вокруг горы осталась бы ступенька.
            top = land >= level ? Math.max(land, level + lift)
                    : land + lift + (level - land) * Math.min(8, lift) / 8;
        }
        double path = this.hill.path(x, z);
        if (path == Double.POSITIVE_INFINITY) {
            return top;
        }
        // У самых ворот ровно, дальше проход плавно переходит в здешнюю местность.
        double far = Math.max(0.0, Math.min(1.0, (this.hill.out(x, z) - LEVEL) / (double) BLEND));
        double limit = base + path;
        top = (int) Math.floor(Math.min(top, limit + Math.max(0.0, land - limit) * far));
        boolean lane = path <= this.rift.exit && this.hill.along(x, z) <= 5;
        return lane && top < limit ? (int) Math.floor(top + (limit - top) * (1.0 - far)) : top;
    }

    private boolean steep(int x, int z, int land) {
        int here = this.top(x, z, land);
        for (int side = -1; side <= 1; side += 2) {
            if (here - this.top(x + side, z, land) > 2 || here - this.top(x, z + side, land) > 2) {
                return true;
            }
        }
        return false;
    }

    /** Верхний блок земли без деревьев, травы и воды. */
    private int land(int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x,
                this.world.getHeight(x, z) + 1, z);
        while (at.getY() > 1) {
            IBlockState state = this.world.getBlockState(at);
            Material material = state.getMaterial();
            if (material.isSolid() && material != Material.LEAVES && material != Material.WOOD
                    && material != Material.CACTUS && material != Material.GOURD) {
                break;
            }
            at.setY(at.getY() - 1);
        }
        return at.getY();
    }

    private void raise(int x, int z, int land, int top, boolean steep) {
        Biome biome = this.world.getBiome(new BlockPos(x, 64, z));
        // Трава под водой за минуту превратилась бы в землю.
        boolean sunk = this.world.getBlockState(new BlockPos(x, top + 1, z)).getMaterial().isLiquid();
        IBlockState cover = steep ? Blocks.STONE.getDefaultState()
                : sunk ? biome.fillerBlock : biome.topBlock;
        IBlockState soil = steep ? Blocks.STONE.getDefaultState() : biome.fillerBlock;
        int deep = 2 + Math.floorMod(x * 31 + z * 17, 3);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = this.world.getHeight(x, z) + 1; y > top; y--) {   // кроны, что остались над горой
            Material material = this.world.getBlockState(at.setPos(x, y, z)).getMaterial();
            if (material != Material.AIR && !material.isLiquid()) {   // подножие может стоять в реке
                this.world.setBlockState(at, Blocks.AIR.getDefaultState(), FLAGS);
            }
        }
        for (int y = top; y >= land; y--) {
            this.world.setBlockState(at.setPos(x, y, z), y == top ? cover
                    : top - y <= deep ? soil : Blocks.STONE.getDefaultState(), FLAGS);
        }
        if (this.world.canSnowAt(at.setPos(x, top + 1, z), false) && biome.isSnowyBiome()) {
            this.world.setBlockState(at, Blocks.SNOW_LAYER.getDefaultState(), FLAGS);
        }
    }

    private void lower(int x, int z, int land, int floor) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = this.world.getHeight(x, z) + 1; y > floor; y--) {
            if (y <= land || !this.world.getBlockState(at.setPos(x, y, z)).getMaterial().isLiquid()) {
                this.world.setBlockState(at.setPos(x, y, z), Blocks.AIR.getDefaultState(), FLAGS);
            }
        }
        this.world.setBlockState(at.setPos(x, floor, z),
                this.world.getBiome(at).topBlock, FLAGS);
    }

    /** Немного травы и деревьев, чтобы гора не выглядела лысой насыпью. */
    private void plant(int x0, int z0, int x1, int z1) {
        Random random = new Random(x0 * 341873128712L + z0 * 132897987541L + this.rift.origin.toLong());
        Biome biome = this.world.getBiome(new BlockPos(x0, 64, z0));
        int trees = Math.min(4, Math.max(0, biome.decorator.treesPerChunk));
        for (int i = 0; i < 24 + trees; i++) {
            int x = x0 + random.nextInt(x1 - x0 + 1);
            int z = z0 + random.nextInt(z1 - z0 + 1);
            int rx = x - this.rift.origin.getX();
            int rz = z - this.rift.origin.getZ();
            BlockPos at = new BlockPos(x, this.world.getHeight(x, z), z);
            Block under = this.world.getBlockState(at.down()).getBlock();
            if (under != Blocks.GRASS || this.hill.top(rx, rz) == Integer.MIN_VALUE
                    || this.hill.path(rx, rz) < this.rift.exit + 12) {
                continue;
            }
            if (i < trees) {
                biome.getRandomTreeFeature(random).generate(this.world, random, at);
            } else if (this.world.isAirBlock(at)) {
                biome.getRandomWorldGenForGrass(random).generate(this.world, random, at);
            }
        }
    }
}
