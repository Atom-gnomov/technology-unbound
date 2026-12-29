package unboundtech.common.items;

import ic2.api.info.Info;
import ic2.api.item.ElectricItem;
import ic2.api.item.IElectricItem;
import ic2.api.item.IHazmatLike;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.MultiPartEntityPart;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ActionResult;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EntityDamageSource;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.NonNullList;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import unboundtech.common.UTSounds;
import unboundtech.common.entities.DisintegratorBeam;
import unboundtech.common.entities.SparkArc;

/**
 * Дезинтегратор (`disintegrator.md`): 50 000 EU за луч, одна цель раз в десять
 * секунд. Обычный моб, у которого осталось не больше 20 здоровья, исчезает;
 * всем остальным достаётся 50 урона, горение и радиация IC2.
 *
 * Время выстрела мировое и лежит в NBT, поэтому перезарядка идёт и в сундуке.
 */
public class ItemDisintegrator extends Item implements IElectricItem {

    /** §5. */
    public static final double CAPACITY = 1_000_000.0;
    public static final double SHOT_COST = 50_000.0;
    public static final int RELOAD_TICKS = 200;
    public static final int TIER = 4;
    public static final float THRESHOLD = 20.0F;
    private static final double TRANSFER = 2048.0;
    private static final double RANGE = 24.0;
    private static final float DAMAGE = 50.0F;
    private static final int RADIATION_TICKS = 400;
    private static final int BURN_SECONDS = 10;

    /** Зажатая кнопка щёлкает раз в 4 тика, отказ звучит один раз на нажатие. */
    private static final int HELD_TICKS = 8;
    private static final Map<EntityPlayer, Integer> PRESSED = new WeakHashMap<>();
    private static final String TAG_SHOT = "UTShot";

    public ItemDisintegrator() {
        this.setMaxStackSize(1);
        this.setNoRepair();
    }

    // ================= выстрел =================

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isRemote) {
            Integer last = PRESSED.put(player, player.ticksExisted);
            boolean fresh = last == null || Math.abs(player.ticksExisted - last) > HELD_TICKS;
            if (reload(stack, world.getTotalWorldTime()) < 1.0F) {
                if (fresh) {
                    sound(player, SoundEvents.BLOCK_LEVER_CLICK, 0.4F, 1.4F);
                }
            } else if (charge(stack) < SHOT_COST) {
                if (fresh) {
                    sound(player, SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.3F, 0.7F);
                    player.sendStatusMessage(new TextComponentTranslation(
                            "unboundtech.message.disintegrator_empty", (int) SHOT_COST), true);
                }
            } else {
                ElectricItem.manager.discharge(stack, SHOT_COST, Integer.MAX_VALUE, true, false, false);
                // разряженному до нуля менеджер IC2 снимает весь тег
                stack.setTagInfo(TAG_SHOT, new net.minecraft.nbt.NBTTagLong(world.getTotalWorldTime()));
                this.fire(world, player, hand);
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    private void fire(World world, EntityPlayer player, EnumHand hand) {
        Vec3d eyes = player.getPositionEyes(1.0F);
        Vec3d end = eyes.add(player.getLookVec().scale(RANGE));
        RayTraceResult wall = world.rayTraceBlocks(eyes, end, false, true, false);
        if (wall != null) {
            end = wall.hitVec;
        }
        Entity target = null;
        for (Entity next : world.getEntitiesInAABBexcluding(player,
                new AxisAlignedBB(eyes.x, eyes.y, eyes.z, end.x, end.y, end.z).grow(1.0),
                next -> next.canBeCollidedWith() && !isGhost(next) && !isCorpse(next)
                        && !next.isRidingSameEntity(player))) {
            AxisAlignedBB box = next.getEntityBoundingBox().grow(next.getCollisionBorderSize());
            RayTraceResult hit = box.calculateIntercept(eyes, end);
            Vec3d at = box.contains(eyes) ? eyes : hit == null ? null : hit.hitVec;
            if (at != null) {   // следующая цель считается ближней, только если ближе этой
                target = next;
                end = at;
            }
        }
        boolean gone = false;
        if (target != null) {
            Vec3d middle = SparkArc.middle(target);
            gone = strike(player, target);
            end = gone ? middle : end;
        }
        DisintegratorBeam.show(player, hand, end, gone);
        sound(player, UTSounds.disintegratorShot, 1.0F, 0.96F + 0.08F * world.rand.nextFloat());
    }

    /** Умирающий моб ещё секунду лежит и ловил бы луч вместо живых. */
    private static boolean isCorpse(Entity entity) {
        return entity instanceof EntityLivingBase && ((EntityLivingBase) entity).getHealth() <= 0.0F;
    }

    private static boolean isGhost(Entity entity) {
        return entity instanceof EntityPlayer && ((EntityPlayer) entity).isSpectator();
    }

    /** true, если цели не стало. */
    private static boolean strike(EntityPlayer player, Entity target) {
        Entity body = target instanceof MultiPartEntityPart
                && ((MultiPartEntityPart) target).parent instanceof Entity
                ? (Entity) ((MultiPartEntityPart) target).parent : target;
        if (body instanceof EntityLivingBase && vanishes(((EntityLivingBase) body).getHealth(),
                body instanceof EntityLiving, body.isNonBoss()
                        && !(body instanceof unboundtech.common.entities.EntityPylonCore))) {
            EntityLivingBase living = (EntityLivingBase) body;
            living.hurtResistantTime = 0;
            living.attackEntityFrom(source(player).setDamageBypassesArmor().setDamageIsAbsolute(),
                    Float.MAX_VALUE);
            if (living.getHealth() > 0.0F) {
                return false;   // неуязвимую цель чужого мода не трогаем
            }
            // Вещи уже выпали, а опыт моб роняет в конце своей смерти: до неё не дойдёт.
            living.setDead();
            return true;
        }
        // Урон идёт двумя равными частями, вторая мимо брони (§4.1).
        int guard = body.hurtResistantTime;
        body.hurtResistantTime = 0;   // недавний удар мечом луча не ослабляет
        boolean hurt = target.attackEntityFrom(source(player), DAMAGE / 2.0F);
        guard = hurt ? body.hurtResistantTime : guard;
        body.hurtResistantTime = 0;
        if (target.attackEntityFrom(source(player).setDamageBypassesArmor(), DAMAGE / 2.0F)) {
            hurt = true;
        } else {
            body.hurtResistantTime = guard;
        }
        if (hurt && body instanceof EntityLivingBase) {
            body.setFire(BURN_SECONDS);
            if (Info.POTION_RADIATION != null && !IHazmatLike.hasCompleteHazmat((EntityLivingBase) body)) {
                ((EntityLivingBase) body).addPotionEffect(
                        new PotionEffect(Info.POTION_RADIATION, RADIATION_TICKS));
            }
        }
        return false;
    }

    /** §4.1: мгновенно исчезает только обычный моб; игроки и боссы никогда. */
    static boolean vanishes(float health, boolean mob, boolean common) {
        return mob && common && health > 0.0F && health <= THRESHOLD;
    }

    private static DamageSource source(EntityPlayer player) {
        return new EntityDamageSource("unboundtech.disintegrator", player);
    }

    // ================= заряд и перезарядка =================

    /** Менеджер IC2 при чтении навешивает на стек тег, поэтому без тега его не зовём. */
    public static double charge(ItemStack stack) {
        return stack.hasTagCompound() && ElectricItem.manager != null
                ? ElectricItem.manager.getCharge(stack) : 0.0;
    }

    /** От 0 сразу после выстрела до 1, когда можно стрелять снова. */
    public static float reload(ItemStack stack, double now) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? 1.0F : reload(tag.getLong(TAG_SHOT), now);
    }

    static float reload(long shot, double now) {
        return shot <= 0L ? 1.0F : (float) Math.min(1.0, Math.abs(now - shot) / RELOAD_TICKS);
    }

    /** Сколько тиков прошло с выстрела; у нестрелявшего время идёт от начала мира. */
    public static double sinceShot(ItemStack stack, double now) {
        NBTTagCompound tag = stack.getTagCompound();
        return Math.abs(now - (tag == null ? 0L : tag.getLong(TAG_SHOT)));
    }

    @Override
    public boolean canProvideEnergy(ItemStack stack) {
        return false;
    }

    @Override
    public double getMaxCharge(ItemStack stack) {
        return CAPACITY;
    }

    @Override
    public int getTier(ItemStack stack) {
        return TIER;
    }

    @Override
    public double getTransferLimit(ItemStack stack) {
        return TRANSFER;
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return true;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1.0 - Math.min(1.0, charge(stack) / CAPACITY);
    }

    @Override
    public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (!this.isInCreativeTab(tab)) {
            return;
        }
        items.add(new ItemStack(this));
        if (ElectricItem.manager != null) {
            ItemStack full = new ItemStack(this);
            ElectricItem.manager.charge(full, CAPACITY, Integer.MAX_VALUE, true, false);
            items.add(full);
        }
    }

    // ================= в руках =================

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.EPIC;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack,
                                               boolean slotChanged) {
        return slotChanged || newStack.getItem() != this;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        double charge = charge(stack);
        lines.add("§7" + I18n.translateToLocalFormatted("unboundtech.tooltip.disintegrator.charge",
                (int) charge, (int) CAPACITY));
        lines.add("§7" + I18n.translateToLocalFormatted("unboundtech.tooltip.disintegrator.shots",
                (int) (charge / SHOT_COST)));
        lines.add("§7" + I18n.translateToLocalFormatted("unboundtech.tooltip.disintegrator.limit",
                (int) THRESHOLD));
    }

    private static void sound(EntityPlayer player, SoundEvent sound, float volume, float pitch) {
        player.world.playSound(null, player.posX, player.posY, player.posZ, sound,
                SoundCategory.PLAYERS, volume, pitch);
    }
}
