package unboundtech.common.items;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import unboundtech.common.entities.EntitySporeSac;

/** Споровый мешок: бросают, и там, куда он упал, десять секунд висит облако радиации. */
public class ItemSporeSac extends Item {

    public ItemSporeSac() {
        this.setMaxStackSize(16);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        world.playSound(null, player.posX, player.posY, player.posZ, SoundEvents.ENTITY_SNOWBALL_THROW,
                SoundCategory.PLAYERS, 0.5F, 0.6F);
        player.getCooldownTracker().setCooldown(this, 10);
        if (!world.isRemote) {
            EntitySporeSac sac = new EntitySporeSac(world, player);
            sac.shoot(player, player.rotationPitch, player.rotationYaw, 0.0F, 1.1F, 1.0F);
            world.spawnEntity(sac);
        }
        if (!player.capabilities.isCreativeMode) {
            held.shrink(1);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, held);
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add("\u00a77" + I18n.translateToLocal("unboundtech.tooltip.spore_sac"));
    }
}
