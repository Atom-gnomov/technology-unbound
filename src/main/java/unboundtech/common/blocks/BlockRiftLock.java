package unboundtech.common.blocks;

import java.util.List;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import thaumcraft.common.lib.research.ResearchManager;
import unboundtech.common.UTBlocks;
import unboundtech.common.UTItems;
import unboundtech.common.rift.RiftLoot;
import unboundtech.research.UTResearch;

/**
 * Замки хранилища за ареной. Ворота Ключ Архива отпирает и остаётся целым,
 * архивная ячейка забирает его себе и отдаёт всё, что в ней лежит.
 */
public class BlockRiftLock extends BlockRift {

    private final boolean archive;

    public BlockRiftLock(boolean archive) {
        super(SoundType.METAL);
        this.fixed();
        this.archive = archive;
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand, EnumFacing side,
                                    float hitX, float hitY, float hitZ) {
        if (hand != EnumHand.MAIN_HAND || world.isRemote) {
            return true;
        }
        ItemStack key = player.getHeldItem(hand);
        if (key.getItem() != UTItems.archiveKey) {
            player.sendStatusMessage(new TextComponentTranslation(
                    "unboundtech.message.rift.locked"), true);
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_TRAPDOOR_CLOSE,
                    SoundCategory.BLOCKS, 0.6F, 0.6F);
        } else if (this.archive) {
            if (!player.capabilities.isCreativeMode) {
                key.shrink(1);
            }
            this.unseal((WorldServer) world, pos, player);
        } else {
            open(world, pos);
            world.playSound(null, pos, SoundEvents.BLOCK_IRON_DOOR_OPEN,
                    SoundCategory.BLOCKS, 1.5F, 0.5F);
        }
        return true;
    }

    /** Все плиты ворот, что соприкасаются с этой. */
    private static void open(World world, BlockPos pos) {
        for (BlockPos next : BlockPos.getAllInBox(pos.add(-1, -1, -1), pos.add(1, 1, 1))) {
            if (world.getBlockState(next).getBlock() == UTBlocks.riftGate) {
                world.destroyBlock(next, false);
                open(world, next);
            }
        }
    }

    private void unseal(WorldServer world, BlockPos pos, EntityPlayer player) {
        List<ItemStack> loot = world.getLootTableManager().getLootTableFromLocation(RiftLoot.VAULT)
                .generateLootForPools(world.rand, new LootContext.Builder(world)
                        .withLuck(player.getLuck()).withPlayer(player).build());
        for (ItemStack stack : loot) {
            EntityItem drop = new EntityItem(world, pos.getX() + 0.5, pos.getY() + 1.1,
                    pos.getZ() + 0.5, stack);
            drop.motionX = world.rand.nextGaussian() * 0.06;
            drop.motionZ = Math.abs(world.rand.nextGaussian() * 0.06);   // к входу
            drop.motionY = 0.25;
            drop.setDefaultPickupDelay();
            world.spawnEntity(drop);
        }
        world.playSound(null, pos, SoundEvents.BLOCK_ENDERCHEST_OPEN,
                SoundCategory.BLOCKS, 1.0F, 0.7F);
        ResearchManager.addResearch(player, UTResearch.VOICE_IN_STATIC);
    }
}
