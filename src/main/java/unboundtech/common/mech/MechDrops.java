package unboundtech.common.mech;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import thaumcraft.common.config.Config;
import thaumcraft.common.config.ConfigBlocks;
import unboundtech.common.UTBlocks;
import unboundtech.common.entities.EntityRadTentacle;
import unboundtech.common.entities.EntityThaumonaut;

/** Где достаётся механистское: боссы, зомби, мобы и урны Внешних Земель. */
public final class MechDrops {

    private static final MechKit[] BRONZE = {MechKit.BRONZE_HELMET, MechKit.BRONZE_CHESTPLATE,
            MechKit.BRONZE_LEGGINGS, MechKit.BRONZE_BOOTS, MechKit.BRONZE_SWORD};
    private static final MechKit[] NANO = {MechKit.NANO_HELMET, MechKit.NANO_CHESTPLATE,
            MechKit.NANO_LEGGINGS, MechKit.NANO_BOOTS};
    private static final MechKit[] GEAR = {MechKit.ALLOY_CHESTPLATE, MechKit.BATPACK,
            MechKit.LAPPACK, MechKit.JETPACK, MechKit.GOGGLES, MechKit.STATIC_BOOTS,
            MechKit.CHAINSAW, MechKit.NANO_SABER, MechKit.MINING_LASER};
    private static final MechKit[] QUANTUM = {MechKit.QUANTUM_HELMET, MechKit.QUANTUM_CHESTPLATE,
            MechKit.QUANTUM_LEGGINGS, MechKit.QUANTUM_BOOTS};

    private static <T> T any(Random random, T[] from) {
        return from[random.nextInt(from.length)];
    }

    /** Добыча босса: квант редко, остальное поровну. */
    static MechKit bossPick(Random random) {
        int roll = random.nextInt(100);
        return any(random, roll < 10 ? QUANTUM : roll < 45 ? NANO : GEAR);
    }

    /** Добыча Внешних Земель: в основном бронза. */
    static MechKit outerPick(Random random) {
        int roll = random.nextInt(100);
        return any(random, roll < 50 ? BRONZE : roll < 70 ? NANO : GEAR);
    }

    private static ItemStack blocks(Random random) {
        Block[] all = {UTBlocks.mechReinforcedStone, UTBlocks.mechReinforcedGlass,
                UTBlocks.mechMachineCasing, UTBlocks.mechAdvancedCasing};
        return new ItemStack(any(random, all), 2 + random.nextInt(5));
    }

    private static void add(LivingDropsEvent event, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        Entity from = event.getEntity();
        EntityItem item = new EntityItem(from.world, from.posX, from.posY + 0.5, from.posZ, stack);
        item.setDefaultPickupDelay();
        event.getDrops().add(item);
    }

    @SubscribeEvent
    public void onDrops(LivingDropsEvent event) {
        if (!(event.getSource().getTrueSource() instanceof EntityPlayer)
                || !event.getEntity().world.getGameRules().getBoolean("doMobLoot")) {
            return;
        }
        Entity dead = event.getEntity();
        Random random = event.getEntityLiving().getRNG();
        // Таумонавт и Щупальце с полоской босса, но isNonBoss не переопределяют.
        if (!dead.isNonBoss() || dead instanceof EntityThaumonaut || dead instanceof EntityRadTentacle) {
            if (random.nextInt(100) < 60) {
                add(event, bossPick(random).stack());
            }
            if (random.nextInt(100) < 30) {
                add(event, blocks(random));
            }
        } else if (dead instanceof IMob && dead.dimension == Config.dimensionOuterId
                && random.nextInt(100) < 4) {
            add(event, outerPick(random).stack());
        }
    }

    @SubscribeEvent
    public void onContainer(BlockEvent.HarvestDropsEvent event) {
        Block block = event.getState().getBlock();
        if (event.getWorld().isRemote || event.getHarvester() == null
                || event.getWorld().provider.getDimension() != Config.dimensionOuterId
                || block != ConfigBlocks.blockLootUrn && block != ConfigBlocks.blockLootCrate) {
            return;
        }
        Random random = event.getWorld().rand;
        if (random.nextInt(100) < 8) {
            ItemStack found = random.nextInt(4) == 0 ? blocks(random) : outerPick(random).stack();
            if (!found.isEmpty()) {
                event.getDrops().add(found);
            }
        }
    }

    @SubscribeEvent
    public void onZombie(LivingSpawnEvent.SpecialSpawn event) {
        if (!(event.getEntityLiving() instanceof EntityZombie)
                || event.getEntityLiving() instanceof EntityPigZombie) {
            return;
        }
        EntityZombie zombie = (EntityZombie) event.getEntityLiving();
        Random random = zombie.getRNG();
        if (random.nextInt(100) >= 3) {
            return;
        }
        // Изредка вместо бронзы нано-часть или композитный нагрудник.
        MechKit rare = random.nextInt(10) == 0
                ? (random.nextBoolean() ? any(random, NANO) : MechKit.ALLOY_CHESTPLATE) : null;
        MechKit sure = rare != null ? rare : BRONZE[random.nextInt(4)];
        dress(zombie, sure);
        for (int i = 0; i < 4; i++) {
            if (random.nextInt(3) == 0) {
                dress(zombie, BRONZE[i]);
            }
        }
    }

    private static void dress(EntityZombie zombie, MechKit kit) {
        ItemStack stack = kit.stack();
        if (stack.isEmpty()) {
            return;
        }
        EntityEquipmentSlot slot = net.minecraft.entity.EntityLiving.getSlotForItemStack(stack);
        if (zombie.getItemStackFromSlot(slot).isEmpty()) {
            zombie.setItemStackToSlot(slot, stack);
        }
    }
}
