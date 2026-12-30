package unboundtech.common.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.Explosion;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Кладка Разлома: кирпич, плиты, колонны, лампы. Взрыв её не берёт, кирка берёт. */
public class BlockRift extends Block {

    private AxisAlignedBB box = FULL_BLOCK_AABB;
    private boolean hollow;

    public BlockRift(SoundType sound) {
        super(Material.ROCK);
        this.setHardness(4.0F);
        this.setResistance(2000.0F);
        this.setSoundType(sound);
        this.setHarvestLevel("pickaxe", 2);
    }

    /** Части механизма арены: без них бой не собрать, поэтому сломать их нельзя. */
    public BlockRift fixed() {
        this.setBlockUnbreakable();
        return this;
    }

    public BlockRift glowing(float light) {
        this.setLightLevel(light);
        return this;
    }

    /** Неполный блок: высота и отступ от краёв в шестнадцатых. */
    public BlockRift shaped(double inset, double height) {
        this.box = new AxisAlignedBB(inset / 16, 0, inset / 16,
                1 - inset / 16, height / 16, 1 - inset / 16);
        this.setLightOpacity(0);
        this.fullBlock = false;
        this.useNeighborBrightness = true;
        return this;
    }

    /** Занимает клетку целиком, но сквозь него видно соседей. */
    public BlockRift hollow() {
        this.hollow = true;
        return this.shaped(0, 16);
    }

    /** Конструктор блока спрашивает об этом раньше, чем заполнены поля. */
    private boolean full() {
        return this.box == null || !this.hollow && this.box == FULL_BLOCK_AABB;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return this.box == null ? FULL_BLOCK_AABB : this.box;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return this.full();
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return this.full();
    }

    @Override
    public net.minecraft.block.state.BlockFaceShape getBlockFaceShape(
            IBlockAccess world, IBlockState state, BlockPos pos, net.minecraft.util.EnumFacing face) {
        return this.full() || face == net.minecraft.util.EnumFacing.DOWN
                ? net.minecraft.block.state.BlockFaceShape.SOLID
                : net.minecraft.block.state.BlockFaceShape.UNDEFINED;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getRenderLayer() {
        return this.full() ? BlockRenderLayer.SOLID : BlockRenderLayer.CUTOUT;
    }

    /** Пока хозяин Разлома цел, кладка держится: об этом спрашивают и инструменты, и чары. */
    @Override
    @SuppressWarnings("deprecation")
    public float getBlockHardness(IBlockState state, World world, BlockPos pos) {
        return this.blockHardness >= 0.0F && unboundtech.common.rift.RiftSeal.holds(world, pos, state)
                ? -1.0F : super.getBlockHardness(state, world, pos);
    }

    @Override
    public boolean canEntityDestroy(IBlockState state, IBlockAccess world, BlockPos pos,
                                    Entity entity) {
        return this.blockHardness >= 0.0F && super.canEntityDestroy(state, world, pos, entity);
    }

    @Override
    public boolean canDropFromExplosion(Explosion explosion) {
        return false;
    }

    @Override
    public boolean canCreatureSpawn(IBlockState state, IBlockAccess world, BlockPos pos,
                                    net.minecraft.entity.EntityLiving.SpawnPlacementType type) {
        return false;   // в Разломе живут только его машины
    }

    /** Хранит ли этот блок обломок обвала: такие убирает и Колосс, и сама арена. */
    public static boolean isRubble(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock() == unboundtech.common.UTBlocks.riftBrick;
    }
}
