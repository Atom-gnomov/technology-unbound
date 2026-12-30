package unboundtech.common.wands;

import ic2.api.item.ElectricItem;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.wands.IWandRodOnUpdate;
import thaumcraft.common.items.wands.ItemWandCasting;
import unboundtech.energy.EnergyCanon;

/**
 * Иридиевый стержень (`iridium_wand_components.md` §4.2): раз в 100 тиков
 * снимает с первого заряженного предмета игрока {@link EnergyCanon#EU_PER_VIS}
 * и доливает 1 вис туда, где его меньше всего.
 *
 * Списание целое: предмет, в котором меньше полной цены, не трогается. Вещи,
 * которые EU наружу не отдают (наша броня, кольца, КПК), отсекает сам менеджер
 * IC2: он смотрит на {@code canProvideEnergy}.
 */
public final class IridiumRodCharge implements IWandRodOnUpdate {

    public static final int PERIOD = 100;
    /** Один вис в единицах, которыми его хранит жезл. */
    private static final int VIS = 100;

    @Override
    public void onUpdate(ItemStack wand, EntityPlayer player) {
        if (player.world.isRemote || player.ticksExisted % PERIOD != 0
                || !(wand.getItem() instanceof ItemWandCasting)) {
            return;
        }
        Aspect thirsty = thirsty(wand);
        if (thirsty != null && pay(player, wand)) {
            ItemWandCasting.addRealVis(wand, thirsty, VIS);
            if (player.getHeldItemMainhand() == wand || player.getHeldItemOffhand() == wand) {
                spark(player);
            }
        }
    }

    /** Долить 1 вис в первый жезл игрока, где есть место; платит вызывающий. */
    public static boolean pour(EntityPlayer player) {
        for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            ItemStack wand = player.inventory.getStackInSlot(slot);
            Aspect thirsty = wand.getItem() instanceof ItemWandCasting ? thirsty(wand) : null;
            if (thirsty != null) {
                ItemWandCasting.addRealVis(wand, thirsty, VIS);
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static Aspect thirsty(ItemStack wand) {
        return emptiest(Aspect.getPrimalAspects(),
                aspect -> ItemWandCasting.getVis(wand, aspect), ItemWandCasting.getMaxVis(wand));
    }

    /** Аспект с наименьшим запасом, если в него ещё влезает целый вис. */
    @Nullable
    static <T> T emptiest(Iterable<T> primals, ToIntFunction<T> stored, int max) {
        T best = null;
        int least = max - VIS + 1;
        for (T primal : primals) {
            int amount = stored.applyAsInt(primal);
            if (amount < least) {
                least = amount;
                best = primal;
            }
        }
        return best;
    }

    private static boolean pay(EntityPlayer player, ItemStack wand) {
        if (ElectricItem.manager == null) {
            return false;
        }
        double price = EnergyCanon.EU_PER_VIS;
        InventoryPlayer inventory = player.inventory;
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack battery = inventory.getStackInSlot(slot);
            // Менеджер IC2 навешивает тег при чтении; заряженный предмет тег уже имеет.
            if (battery.isEmpty() || battery == wand || battery.getCount() != 1
                    || !battery.hasTagCompound()) {
                continue;
            }
            if (draw(battery, price, true) >= price) {
                draw(battery, price, false);
                return true;
            }
        }
        return false;
    }

    private static double draw(ItemStack battery, double amount, boolean simulate) {
        return ElectricItem.manager.discharge(battery, amount, Integer.MAX_VALUE,
                true, true, simulate);
    }

    private static void spark(EntityPlayer player) {
        // Наконечник: впереди и сбоку, со стороны руки с жезлом.
        boolean right = (player.getPrimaryHand() == net.minecraft.util.EnumHandSide.RIGHT)
                == (player.getHeldItemMainhand().getItem() instanceof ItemWandCasting);
        net.minecraft.util.math.Vec3d look = player.getLookVec();
        double yaw = Math.toRadians(player.rotationYaw);
        double side = right ? -0.45 : 0.45;
        ((WorldServer) player.world).spawnParticle(EnumParticleTypes.FIREWORKS_SPARK,
                player.posX + look.x * 0.8 + Math.cos(yaw) * side,
                player.posY + player.getEyeHeight() + look.y * 0.8 - 0.1,
                player.posZ + look.z * 0.8 + Math.sin(yaw) * side, 3, 0.05, 0.05, 0.05, 0.02);
        player.world.playSound(null, player.posX, player.posY, player.posZ,
                unboundtech.common.UTSounds.singulatorCharge,
                net.minecraft.util.SoundCategory.PLAYERS, 0.12F, 1.8F);
    }
}
