package unboundtech.common.blocks;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Explosion;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Блок IC2 в исполнении механистов: прочность, взрывостойкость и звук как у оригинала. */
public class BlockMech extends Block {

    private final boolean glass;
    private final float blast;

    public BlockMech(Material material, SoundType sound, float hardness, float blast, boolean glass) {
        super(material);
        this.glass = glass;
        this.blast = blast;
        this.setHardness(hardness);
        this.setSoundType(sound);
        this.fullBlock = !glass;
        this.lightOpacity = glass ? 0 : 255;
        this.translucent = glass;
    }

    @Override
    public float getExplosionResistance(World world, BlockPos pos, Entity exploder, Explosion explosion) {
        return this.blast;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return !this.glass;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return !this.glass;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public BlockRenderLayer getRenderLayer() {
        return this.glass ? BlockRenderLayer.CUTOUT : BlockRenderLayer.SOLID;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos, EnumFacing side) {
        return !(this.glass && world.getBlockState(pos.offset(side)).getBlock() == this)
                && super.shouldSideBeRendered(state, world, pos, side);
    }

    @Override
    public int quantityDropped(Random random) {
        return this.glass ? 0 : 1;
    }

    @Override
    public boolean canCreatureSpawn(IBlockState state, IBlockAccess world, BlockPos pos,
                                    EntityLiving.SpawnPlacementType type) {
        return !this.glass && super.canCreatureSpawn(state, world, pos, type);
    }
}
