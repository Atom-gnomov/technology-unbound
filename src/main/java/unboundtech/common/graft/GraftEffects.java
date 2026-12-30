package unboundtech.common.graft;

import ic2.api.item.ElectricItem;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSourceIndirect;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import thaumcraft.common.Thaumcraft;
import unboundtech.UnboundTech;
import unboundtech.common.entities.SparkArc;
import unboundtech.common.wands.IridiumRodCharge;

/** Что делают скрещённые вещи. Всё решает сервер, каждое срабатывание стоит EU самой вещи. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class GraftEffects {

    static final float EDGE_DAMAGE = 8.0F;
    static final float EDGE_HEAL = 1.0F;
    static final int EDGE_COST = 2_000;
    static final int BARREL_COST = 500;
    static final int BARREL_TARGETS = 2;
    static final float STRING_BONUS = 0.3F;
    static final int STRING_COST = 1_000;
    /** Дальше стрела падает как обычная, иначе промах висел бы в небе вечно. */
    static final int STRING_TICKS = 60;
    static final float LINING_SHARE = 0.5F;
    static final int LINING_COST = 10_000;
    static final float MIRROR_DAMAGE = 6.0F;
    static final int MIRROR_COST = 1_500;
    static final int MIRROR_REST = 10;
    static final int STILL_PERIOD = 100;
    static final int STILL_COST = 5_000;
    /** Мутировавшая вещь раз в столько срабатываний кусает хозяина. */
    static final int BITE_CHANCE = 20;

    private static final Map<EntityLivingBase, Long> CUT = new WeakHashMap<>();
    private static final Map<EntityPlayer, Long> MIRRORED = new WeakHashMap<>();
    private static final Map<EntityArrow, Integer> ARROWS = new WeakHashMap<>();
    /** Кто в этот тик бил рукой: приклад лазера METS бьёт сильнее его же пули. */
    private static final Map<EntityPlayer, Long> SWUNG = new WeakHashMap<>();
    private static final Map<EntityPlayer, Long> HEALED = new WeakHashMap<>();
    /** Метка стрелы: невесомость сохраняется в мир, а отсчёт нет. */
    private static final String FLOATING = "UTStill";

    private GraftEffects() {
    }

    private static boolean pay(ItemStack stack, EntityPlayer player, int cost) {
        if (ElectricItem.manager == null || !ElectricItem.manager.use(stack, cost, player)) {
            return false;
        }
        if (Graft.mutated(stack) && player.getRNG().nextInt(BITE_CHANCE) == 0) {
            Thaumcraft.addWarpToPlayer(player, 1, true);
        }
        return true;
    }

    /** Меч: пустота берёт своё уже после брони. METS бьёт дважды за взмах, поэтому раз в тик на цель. */
    @SubscribeEvent
    public static void onDamage(LivingDamageEvent event) {
        EntityLivingBase target = event.getEntityLiving();
        EntityPlayer player = wielder(event.getSource(), target);
        if (player == null || Graft.of(player.getHeldItemMainhand()) != Graft.HOLLOW_EDGE) {
            return;
        }
        Long last = CUT.get(target);
        ItemStack blade = player.getHeldItemMainhand();
        if (last != null && last == target.world.getTotalWorldTime() || !pay(blade, player, EDGE_COST)) {
            return;
        }
        CUT.put(target, target.world.getTotalWorldTime());
        event.setAmount(event.getAmount() + Graft.power(blade, EDGE_DAMAGE));
        if (!now(HEALED, player)) {   // круговой удар задевает многих, а лечит один раз
            HEALED.put(player, player.world.getTotalWorldTime());
            player.heal(Graft.power(blade, EDGE_HEAL));
        }
    }

    private static boolean now(Map<EntityPlayer, Long> when, EntityPlayer player) {
        Long last = when.get(player);
        return last != null && last == player.world.getTotalWorldTime();
    }

    @SubscribeEvent
    public static void onSwing(AttackEntityEvent event) {
        if (!event.getEntityPlayer().world.isRemote) {
            SWUNG.put(event.getEntityPlayer(), event.getEntityPlayer().world.getTotalWorldTime());
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        EntityLivingBase target = event.getEntityLiving();
        if (target instanceof EntityPlayer && !target.world.isRemote) {
            line((EntityPlayer) target, event);
        }
        EntityPlayer player = wielder(event.getSource(), target);
        if (player == null || now(SWUNG, player)) {
            return;
        }
        ItemStack gun = player.getHeldItemMainhand();
        if (Graft.of(gun) == Graft.SPARK_BARREL && ElectricItem.manager.canUse(gun, BARREL_COST)
                && SparkArc.strike(player, player, SparkArc.middle(target), SparkArc.RANGE,
                next -> next == target, Graft.power(gun, event.getAmount() * SparkArc.SHARE),
                Graft.mutated(gun) ? BARREL_TARGETS * 2 : BARREL_TARGETS) > 0) {
            pay(gun, player, BARREL_COST);
        }
    }

    /** Нагрудник: чары, иссушение и удары, которые проходят мимо брони. Падение и удушье не его дело. */
    private static void line(EntityPlayer player, LivingHurtEvent event) {
        DamageSource source = event.getSource();
        ItemStack chest = player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
        if (Graft.of(chest) != Graft.VOID_LINING || source.canHarmInCreative()
                || !source.isMagicDamage() && source != DamageSource.WITHER
                && !(source.isUnblockable() && source.getTrueSource() != null)) {
            return;
        }
        float taken = event.getAmount() * Graft.power(chest, LINING_SHARE);
        if (pay(chest, player, Math.max(1, Math.round(taken * LINING_COST)))) {
            event.setAmount(event.getAmount() - taken);
        }
    }

    /** Удар или пуля игрока. Шипы, взрывы и наши собственные разряды сюда не попадают. */
    private static EntityPlayer wielder(DamageSource source, EntityLivingBase target) {
        return target.world.isRemote || source instanceof EntityDamageSourceIndirect
                || !"player".equals(source.getDamageType())
                || !(source.getTrueSource() instanceof EntityPlayer) || source.getTrueSource() == target
                ? null : (EntityPlayer) source.getTrueSource();
    }

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayer) || event.getEntityLiving().world.isRemote
                || !(event.getSource().getTrueSource() instanceof EntityLivingBase)
                || event.getSource().isUnblockable()) {
            return;
        }
        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        ItemStack shield = player.getActiveItemStack();
        EntityLivingBase attacker = (EntityLivingBase) event.getSource().getTrueSource();
        Long last = MIRRORED.get(player);
        long now = player.world.getTotalWorldTime();
        if (!player.isActiveItemStackBlocking() || Graft.of(shield) != Graft.FLUX_MIRROR
                || last != null && now - last < MIRROR_REST || !faces(player, attacker)
                || SparkArc.spares(player, attacker) || !pay(shield, player, MIRROR_COST)) {
            return;
        }
        MIRRORED.put(player, now);
        SparkArc.flash(player.world, SparkArc.middle(player), SparkArc.middle(attacker));
        attacker.attackEntityFrom(DamageSource.causeIndirectDamage(player, player),
                Graft.power(shield, MIRROR_DAMAGE));
    }

    /** Щит прикрывает только спереди, как и сам удар по нему в игре. */
    private static boolean faces(EntityPlayer player, EntityLivingBase attacker) {
        Vec3d away = new Vec3d(attacker.posX - player.posX, 0.0, attacker.posZ - player.posZ);
        return away.dotProduct(player.getLook(1.0F)) > 0.0;
    }

    @SubscribeEvent
    public static void onArrow(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote || !(event.getEntity() instanceof EntityArrow)) {
            return;
        }
        if (event.getEntity().getEntityData().getBoolean(FLOATING)) {   // из сохранения или портала
            event.getEntity().getEntityData().removeTag(FLOATING);
            event.getEntity().setNoGravity(false);
            return;
        }
        if (event.getEntity().ticksExisted > 0) {
            return;
        }
        EntityArrow arrow = (EntityArrow) event.getEntity();
        // Стрелок не сохраняется в мир, поэтому загруженная с чанком стрела сюда не попадёт.
        if (!(arrow.shootingEntity instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) arrow.shootingEntity;
        ItemStack bow = player.getActiveItemStack();
        if (Graft.of(bow) == Graft.STILL_STRING && pay(bow, player, STRING_COST)) {
            arrow.setDamage(arrow.getDamage() * (1.0F + Graft.power(bow, STRING_BONUS)));
            arrow.setNoGravity(true);
            arrow.getEntityData().setBoolean(FLOATING, true);
            ARROWS.put(arrow, STRING_TICKS);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ARROWS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<EntityArrow, Integer>> flying = ARROWS.entrySet().iterator();
        while (flying.hasNext()) {
            Map.Entry<EntityArrow, Integer> next = flying.next();
            if (next.getKey().isDead || next.getValue() <= 1) {
                next.getKey().setNoGravity(false);
                next.getKey().getEntityData().removeTag(FLOATING);
                flying.remove();
            } else {
                next.setValue(next.getValue() - 1);
            }
        }
    }

    /** Солнечный шлем: днём доливает вис в жезл, мутировавшему хватает и луны. */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        EntityPlayer player = event.player;
        if (event.phase != TickEvent.Phase.END || player.world.isRemote
                || player.ticksExisted % STILL_PERIOD != 0) {
            return;
        }
        ItemStack helmet = player.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
        if (Graft.of(helmet) != Graft.SUN_STILL || !lit(player, Graft.mutated(helmet))
                || !ElectricItem.manager.canUse(helmet, STILL_COST)) {
            return;
        }
        if (IridiumRodCharge.pour(player)) {
            pay(helmet, player, STILL_COST);
        }
    }

    private static boolean lit(EntityPlayer player, boolean moon) {
        return player.world.provider.hasSkyLight() && !player.world.isRaining()
                && (moon || player.world.isDaytime())
                && player.world.canSeeSky(player.getPosition().up());
    }
}
