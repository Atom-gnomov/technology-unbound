package unboundtech.common.radiation;

import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityOwnable;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIAvoidEntity;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIEatGrass;
import net.minecraft.entity.ai.EntityAIFollowParent;
import net.minecraft.entity.ai.EntityAILookAtTradePlayer;
import net.minecraft.entity.ai.EntityAIMate;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIPanic;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.ai.EntityAITempt;
import net.minecraft.entity.ai.EntityAITradePlayer;
import net.minecraft.entity.ai.EntityAIVillagerInteract;
import net.minecraft.entity.ai.EntityAIVillagerMate;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import unboundtech.UnboundTech;
import unboundtech.common.UTItems;
import unboundtech.common.entities.EntityRadTentacle;
import unboundtech.module.UTModule;

/**
 * Мутация: метка на обычном мобе, а не свой моб. Меченый крепче, бьёт сильнее,
 * нападает на всех без метки и после грозы выгорает.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class Mutation {

    public static final String TAG = "UTMutated";
    private static final UUID HEALTH = UUID.fromString("5e0a5a5e-2f0c-4c39-9d0b-6f1f0d7f6a01");
    private static final UUID DAMAGE = UUID.fromString("5e0a5a5e-2f0c-4c39-9d0b-6f1f0d7f6a02");
    private static final double SIGHT = 16.0;
    private static final double CHASE = 32.0;
    /** Скот сам драться не умеет: два за укус и два за мутацию. */
    private static final float MEEK_BITE = 4.0F;
    private static final double MEEK_SPEED = 0.28;

    private Mutation() {
    }

    public static boolean is(Entity entity) {
        return entity instanceof EntityLiving && entity.getEntityData().getBoolean(TAG);
    }

    /** Ручные, названные и главные мобы не мутируют; крипер ломал бы чужие стены. */
    public static boolean possible(EntityLivingBase body) {
        if (!(body instanceof EntityCreature) || is(body) || !body.isNonBoss() || body.hasCustomName()
                || body instanceof EntityCreeper) {
            return false;
        }
        if (body instanceof IEntityOwnable && ((IEntityOwnable) body).getOwnerId() != null) {
            return false;
        }
        return !(body instanceof AbstractHorse && ((AbstractHorse) body).isTame());
    }

    public static void mark(EntityCreature body) {
        body.getEntityData().setBoolean(TAG, true);
        boost(body.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH), HEALTH, 0.5, 2);
        boost(body.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE), DAMAGE, 2.0, 0);
        IAttributeInstance sight = body.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE);
        if (sight != null && sight.getBaseValue() < CHASE) {
            sight.setBaseValue(CHASE);
        }
        body.clearActivePotions();
        body.setHealth(body.getMaxHealth());
        body.enablePersistence();
        if (body instanceof EntitySheep) {
            ((EntitySheep) body).setSheared(true);   // шерсть вылезла, прожилки видно
        }
        settle(body);
        RadNet.mutated(body);
    }

    private static void boost(IAttributeInstance stat, UUID id, double amount, int operation) {
        if (stat != null && stat.getModifier(id) == null) {
            stat.applyModifier(new AttributeModifier(id, "UT mutation", amount, operation));
        }
    }

    /** Повадки в сохранение не пишутся: ставим их и при мутации, и при загрузке. */
    private static void settle(EntityCreature body) {
        for (EntityAITasks.EntityAITaskEntry entry : body.tasks.taskEntries) {
            if (entry.action instanceof Body) {
                return;
            }
        }
        for (EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(body.tasks.taskEntries)) {
            EntityAIBase habit = entry.action;
            if (habit instanceof EntityAIPanic || habit instanceof EntityAIAvoidEntity
                    || habit instanceof EntityAIMate || habit instanceof EntityAITempt
                    || habit instanceof EntityAIFollowParent || habit instanceof EntityAITradePlayer
                    || habit instanceof EntityAILookAtTradePlayer || habit instanceof EntityAIVillagerMate
                    || habit instanceof EntityAIVillagerInteract || habit instanceof EntityAIEatGrass) {
                body.tasks.removeTask(habit);
            }
        }
        for (EntityAITasks.EntityAITaskEntry entry : new ArrayList<>(body.targetTasks.taskEntries)) {
            body.targetTasks.removeTask(entry.action);
        }
        body.setAttackTarget(null);
        body.tasks.addTask(0, new Body(body));
        if (body.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE) == null) {
            double pace = body.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).getBaseValue();
            body.tasks.addTask(1, new Bite(body, MEEK_SPEED / Math.max(0.05, pace)));
        }
        body.targetTasks.addTask(1, new Prey(body));
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinWorldEvent event) {
        if (!event.getWorld().isRemote && event.getEntity() instanceof EntityCreature && is(event.getEntity())) {
            settle((EntityCreature) event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onSeen(PlayerEvent.StartTracking event) {
        if (event.getEntityPlayer() instanceof EntityPlayerMP && is(event.getTarget())) {
            RadNet.mutated(event.getTarget(), (EntityPlayerMP) event.getEntityPlayer());
        }
    }

    /** Удар и стрела меченого облучают. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        Entity from = event.getSource().getTrueSource();
        if (!event.getEntity().world.isRemote && from != null && is(from)) {
            Radiation.expose(event.getEntityLiving(), RadRules.BITE, RadRules.BITE);
        }
    }

    /** Кого добила гроза, тот иногда встаёт. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRadiationDeath(LivingDeathEvent event) {
        EntityLivingBase body = event.getEntityLiving();
        if (body.world.isRemote || !UTModule.RADIATION.isEnabled() || !Radiation.by(event.getSource())
                || !RadStorm.active(body.world) || !possible(body)
                || body.world.rand.nextFloat() >= RadRules.RISE) {
            return;
        }
        event.setCanceled(true);
        mark((EntityCreature) body);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        EntityLivingBase body = event.getEntityLiving();
        if (body.world.isRemote || !is(body)) {
            return;
        }
        if (event.getSource().getTrueSource() instanceof EntityPlayer) {
            RadLore.mutant((EntityPlayer) event.getSource().getTrueSource());
        }
        if (!RadStorm.of(body.world).fallen(body.getUniqueID())) {
            Wastes.slain(body, event.getSource().getTrueSource());
        }
        if (!body.isInLava()) {
            RadClouds.add(body.world, body.getPositionVector(), RadRules.CLOUD_RADIUS, RadRules.CLOUD);
        }
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        EntityLivingBase body = event.getEntityLiving();
        if (is(body) && body.world.getGameRules().getBoolean("doMobLoot")) {
            int count = body.world.rand.nextInt(3);
            if (count > 0) {
                event.getDrops().add(new EntityItem(body.world, body.posX, body.posY + 0.3, body.posZ,
                        new ItemStack(UTItems.glowingFlesh, count)));
            }
        }
    }

    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent event) {
        if (is(event.getEntityLiving())) {
            event.setDroppedExperience(event.getDroppedExperience() * 2);
        }
    }

    /** Мутанта не подоить, не остричь, не назвать и с ним не поторговать. */
    @SubscribeEvent
    public static void onTouch(PlayerInteractEvent.EntityInteract event) {
        event.setCanceled(event.isCanceled() || is(event.getTarget()));
    }

    @SubscribeEvent
    public static void onTouch(PlayerInteractEvent.EntityInteractSpecific event) {
        event.setCanceled(event.isCanceled() || is(event.getTarget()));
    }

    /** Нужда самого тела: не гореть на солнце в грозу и выгорать после неё. */
    private static final class Body extends EntityAIBase {
        private final EntityCreature body;

        private Body(EntityCreature body) {
            this.body = body;
        }

        @Override
        public boolean shouldExecute() {
            return true;
        }

        @Override
        public void updateTask() {
            if (this.body.isBurning() && this.body.isEntityUndead() && this.body.world.isDaytime()
                    && this.body.world.canSeeSky(this.body.getPosition())) {
                this.body.extinguish();
            }
            if (this.body.ticksExisted % 20 != 0 || RadStorm.active(this.body.world)) {
                return;
            }
            if (Wastes.at(this.body)) {   // там гроза не кончается, зато без игроков держать их незачем
                if (this.body.world.getClosestPlayerToEntity(this.body, RadRules.WASTE_FORGET) == null) {
                    this.body.setDead();
                }
                return;
            }
            if (this.body.getHealth() > 1.0F) {
                this.body.setHealth(this.body.getHealth() - 1.0F);
                return;
            }
            ((WorldServer) this.body.world).spawnParticle(EnumParticleTypes.SMOKE_LARGE, this.body.posX,
                    this.body.posY + this.body.height / 2.0F, this.body.posZ, 12, 0.3, 0.4, 0.3, 0.01);
            this.body.setDead();
        }
    }

    /** Укус того, кто от природы не дерётся. */
    private static final class Bite extends EntityAIAttackMelee {

        private Bite(EntityCreature body, double speed) {
            super(body, speed, true);
        }

        @Override
        protected void checkAndPerformAttack(EntityLivingBase prey, double distance) {
            if (distance <= this.getAttackReachSqr(prey) && this.attackTick <= 0) {
                this.attackTick = 20;
                this.attacker.swingArm(EnumHand.MAIN_HAND);
                prey.attackEntityFrom(DamageSource.causeMobDamage(this.attacker), MEEK_BITE);
            }
        }
    }

    /** Добыча: всё живое без метки. Замечает за 16 блоков, гонится до 32. */
    private static final class Prey extends EntityAINearestAttackableTarget<EntityLivingBase> {

        private Prey(EntityCreature body) {
            super(body, EntityLivingBase.class, 10, true, false,
                    prey -> !is(prey) && !(prey instanceof EntityRadTentacle)
                            && !(prey instanceof net.minecraft.entity.item.EntityArmorStand));
        }

        @Override
        protected double getTargetDistance() {
            return this.taskOwner.getAttackTarget() == null ? SIGHT : CHASE;
        }
    }
}
