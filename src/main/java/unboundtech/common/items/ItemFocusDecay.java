package unboundtech.common.items;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.wands.FocusUpgradeType;
import thaumcraft.api.wands.ItemFocusBasic;
import thaumcraft.common.items.wands.ItemWandCasting;
import unboundtech.UnboundTech;
import unboundtech.common.entities.EntityDecayBolt;

/**
 * Фокус Распада (`05_objects/techno_foci.md` §4.2): сгусток по дуге, 4 урона и
 * 20 секунд радиации. Полный костюм оставляет только урон, мутантам и
 * Рад-Щупальцу радиация нипочём, зато урон по ним двойной. Блоков не портит.
 */
public class ItemFocusDecay extends ItemFocusBasic {

    private static final AspectList COST = cost(40, 10);
    private static final AspectList COST_DUST = cost(80, 20);
    private static final AspectList COST_DOWNPOUR = cost(60, 15);

    private static final FocusUpgradeType DUST = upgrade(21, "decay_dust", Aspect.AIR);
    private static final FocusUpgradeType DOWNPOUR = upgrade(22, "decay_downpour", Aspect.WEAPON);

    public ItemFocusDecay() {
        this.setMaxStackSize(1);
    }

    private static AspectList cost(int entropy, int fire) {
        return new AspectList().add(Aspect.ENTROPY, entropy).add(Aspect.FIRE, fire);
    }

    private static FocusUpgradeType upgrade(int id, String name, Aspect second) {
        return new FocusUpgradeType(id, new ResourceLocation(UnboundTech.MODID, "textures/foci/" + name + ".png"),
                "focus.upgrade." + name + ".name", "focus.upgrade." + name + ".text",
                new AspectList().add(Aspect.POISON, 1).add(second, 1));
    }

    @Override
    public int getFocusColor(ItemStack stack) {
        return 0x9ACD32;
    }

    @Override
    public AspectList getVisCost(ItemStack stack) {
        return this.isUpgradedWith(stack, DUST) ? COST_DUST
                : this.isUpgradedWith(stack, DOWNPOUR) ? COST_DOWNPOUR : COST;
    }

    /** В миллисекундах. */
    @Override
    public int getActivationCooldown(ItemStack stack) {
        return 1_000;
    }

    @Override
    public String getSortingHelper(ItemStack stack) {
        return "UTDE" + super.getSortingHelper(stack);
    }

    @Override
    public FocusUpgradeType[] getPossibleUpgradesByRank(ItemStack stack, int rank) {
        return rank == 3
                ? new FocusUpgradeType[]{FocusUpgradeType.frugal, FocusUpgradeType.potency, DUST, DOWNPOUR}
                : new FocusUpgradeType[]{FocusUpgradeType.frugal, FocusUpgradeType.potency};
    }

    @Override
    public ItemStack onFocusRightClick(ItemStack wandstack, World world, EntityPlayer player, RayTraceResult mop) {
        if (!(wandstack.getItem() instanceof ItemWandCasting)) {
            return wandstack;
        }
        ItemWandCasting wand = (ItemWandCasting) wandstack.getItem();
        ItemStack focus = wand.getFocusItem(wandstack);
        if (!world.isRemote && wand.consumeAllVis(wandstack, player, this.getVisCost(focus), true, false)) {
            EntityDecayBolt bolt = new EntityDecayBolt(world, player,
                    this.getUpgradeLevel(focus, FocusUpgradeType.potency),
                    this.isUpgradedWith(focus, DUST), this.isUpgradedWith(focus, DOWNPOUR));
            bolt.shoot(player, player.rotationPitch, player.rotationYaw, 0.0F, EntityDecayBolt.SPEED, 0.5F);
            world.spawnEntity(bolt);
            world.playSound(null, player.posX, player.posY, player.posZ,
                    net.minecraft.init.SoundEvents.ENTITY_LLAMA_SPIT, SoundCategory.PLAYERS, 0.8F, 0.6F);
            player.swingArm(ItemWandCasting.getHandHoldingWand(player, wandstack));
        }
        return wandstack;
    }

    @Override
    public void addFocusInformation(ItemStack stack, EntityPlayer player, List<String> list, boolean advanced) {
        super.addFocusInformation(stack, player, list, advanced);
        list.add("§7" + I18n.translateToLocal("unboundtech.tooltip.focus_decay"));
        list.add("§7" + I18n.translateToLocal("unboundtech.tooltip.focus_decay.suit"));
    }
}
