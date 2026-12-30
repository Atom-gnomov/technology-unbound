package unboundtech.common.items;

import baubles.api.BaublesApi;
import baubles.api.cap.IBaublesItemHandler;
import ic2.api.energy.EnergyNet;
import ic2.api.energy.tile.IEnergySink;
import ic2.api.energy.tile.IEnergyTile;
import ic2.api.item.ElectricItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.wands.ItemFocusBasic;
import thaumcraft.common.items.wands.ItemWandCasting;
import unboundtech.energy.EnergyCanon;

/**
 * Фокус Заряда (`05_objects/techno_foci.md` §4.1): «переносная розетка
 * сомнительного происхождения», единственный способ зарядиться вдали от сети.
 *
 *  - под прицелом приёмник EU — заряжает его;
 *  - иначе — всё, что надето (броня и бижутерия), и вещь в другой руке,
 *    каждой до 1 000 EU за импульс (решение владельца, 2026-12-27);
 *  - курс: 1 000 EU за 1 вис ({@link EnergyCanon#EU_PER_WAND_VIS_BACK} —
 *    вдвое хуже Эфирного Двигателя: походный инструмент, не электростанция),
 *    Ordo и Ignis поровну; неполная тысяча оплачивается как целая;
 *  - импульс раз в 10 тиков, вис списывается только за принятое;
 *  - фокус отдаёт EU и никогда не берёт обратно (§4.1 ⛔: без петель).
 */
public class ItemFocusCharge extends ItemFocusBasic {

    /** Один вис (100 сентивис): Ordo и Ignis поровну. */
    private static final AspectList COST = cost(1);

    public ItemFocusCharge() {
        this.setMaxStackSize(1);
    }

    private static AspectList cost(int vis) {
        return new AspectList().add(Aspect.ORDER, 50 * vis).add(Aspect.FIRE, 50 * vis);
    }

    @Override
    public int getFocusColor(ItemStack stack) {
        return 0x7EDCFF;   // §5: голубой
    }

    @Override
    public AspectList getVisCost(ItemStack stack) {
        return COST;
    }

    @Override
    public int getActivationCooldown(ItemStack stack) {
        return 500;   // миллисекунды: те самые 10 тиков
    }

    @Override
    public String getSortingHelper(ItemStack stack) {
        return "UTCH" + super.getSortingHelper(stack);
    }

    @Override
    public ItemStack onFocusRightClick(ItemStack wandstack, World world,
                                       EntityPlayer player, RayTraceResult mop) {
        if (!(wandstack.getItem() instanceof ItemWandCasting) || world.isRemote) {
            return wandstack;
        }
        ItemWandCasting wand = (ItemWandCasting) wandstack.getItem();
        if (!wand.consumeAllVis(wandstack, player, COST, false, false)) {
            return wandstack;   // §4.1: нет нужного примала — фокус молчит
        }
        // Приёмником в сети IC2 бывает не сам тайл, а вложенный в него объект.
        IEnergyTile machine = mop != null && mop.typeOfHit == RayTraceResult.Type.BLOCK
                ? EnergyNet.instance.getTile(world, mop.getBlockPos()) : null;
        double given = machine instanceof IEnergySink
                ? chargeBlock((IEnergySink) machine, mop.sideHit)
                : chargeWorn(wand, wandstack, player);
        if (given <= 0) {
            player.sendStatusMessage(new TextComponentTranslation(machine instanceof IEnergySink
                    ? "unboundtech.message.focus_charge.block"
                    : "unboundtech.message.focus_charge.worn"), true);
            return wandstack;
        }
        wand.consumeAllVis(wandstack, player,
                cost((int) Math.ceil(given / EnergyCanon.EU_PER_WAND_VIS_BACK)), true, false);
        player.swingArm(ItemWandCasting.getHandHoldingWand(player, wandstack));
        return wandstack;
    }

    private static double chargeBlock(IEnergySink sink, EnumFacing side) {
        double offer = Math.min(EnergyCanon.EU_PER_WAND_VIS_BACK, sink.getDemandedEnergy());
        return offer <= 0 ? 0
                : offer - sink.injectEnergy(side == null ? EnumFacing.UP : side, offer, 32.0);
    }

    /** Заряжает по очереди всё, что на игроке, пока жезлу есть чем платить. */
    private static double chargeWorn(ItemWandCasting wand, ItemStack wandstack,
                                     EntityPlayer player) {
        double given = 0;
        for (EnumHand hand : EnumHand.values()) {
            given += charge(wand, wandstack, player, player.getHeldItem(hand), given);
        }
        for (ItemStack worn : player.getArmorInventoryList()) {
            given += charge(wand, wandstack, player, worn, given);
        }
        IBaublesItemHandler baubles = BaublesApi.getBaublesHandler(player);
        for (int slot = 0; baubles != null && slot < baubles.getSlots(); slot++) {
            double got = charge(wand, wandstack, player, baubles.getStackInSlot(slot), given);
            if (got > 0) {
                baubles.setChanged(slot, true);
                given += got;
            }
        }
        return given;
    }

    /** Одна вещь: не больше порции и не больше, чем жезл ещё может оплатить. */
    private static double charge(ItemWandCasting wand, ItemStack wandstack, EntityPlayer player,
                                 ItemStack target, double given) {
        if (target.isEmpty() || target == wandstack || ElectricItem.manager == null) {
            return 0;
        }
        double packet = EnergyCanon.EU_PER_WAND_VIS_BACK;
        int vis = (int) Math.ceil((given + packet) / packet);
        if (!wand.consumeAllVis(wandstack, player, cost(vis), false, false)) {
            packet = Math.ceil(given / packet) * packet - given;   // остаток оплаченной тысячи
        }
        return packet <= 0 ? 0
                : ElectricItem.manager.charge(target, packet, Integer.MAX_VALUE, true, false);
    }
}
