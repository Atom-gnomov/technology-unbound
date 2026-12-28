package unboundtech.common.items;

import com.google.common.collect.Multimap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import unboundtech.common.UTItems;
import unboundtech.common.UTSounds;
import unboundtech.common.entities.EntityFluxBullet;

/**
 * Флюкс-Пулемёт (`flux_machinegun.md`). Стреляет только лентами: урон у него
 * невелик, зато эффект ленты копится от попадания к попаданию.
 *
 * Темп, расход и перезарядку ведёт сервер, клиент лишь показывает то, что
 * пришло в NBT. Время там мировое, поэтому ствол остывает сам, без записи
 * каждый тик.
 */
public class ItemFluxMachinegun extends Item {

    /** §4–5. */
    public static final float BASE_DAMAGE = 4.0F;
    public static final int SHOT_TICKS = 5;
    public static final int RELOAD_TICKS = 60;
    public static final int DURABILITY_SHOTS = 2048;
    /** За две секунды огня разброс вырастает с одного градуса до шести и за две проходит. */
    public static final int HEAT_TICKS = 40;
    private static final float SPREAD_MIN = 1.0F;
    private static final float SPREAD_MAX = 6.0F;

    private static final double SLOWDOWN = -0.3;
    private static final double BASH_DAMAGE = 4.0;
    private static final double BASH_SPEED = -3.0;
    /** 48 блоков за 12 тиков. */
    private static final float VELOCITY = 4.2F;
    private static final int BULLET_LIFE = 11;   // шаг в тик выстрела тоже считается

    /** Инерция после остановки ещё не движение. */
    private static final double RELOAD_STEP = 0.3;
    /** Кто отпустил Shift раньше кнопки мыши, перезарядку не сорвёт. */
    private static final int RELOAD_GRACE = 12;
    /** Позже этого метка чужая: пулемёт лежал в сундуке или в другом мире. */
    private static final int RELOAD_LATE = 10;
    private static final int DRY_CLICK_TICKS = 10;
    /** Зажатая кнопка щёлкает раз в 4 тика; пауза длиннее значит новое нажатие. */
    private static final int HELD_TICKS = 8;
    private static final Map<EntityPlayer, Integer> PRESSED = new WeakHashMap<>();

    /** Разные для каждой руки: иначе второй пулемёт снял бы замедление первого. */
    private static final UUID SLOW_MAIN = UUID.fromString("5d0f3c1e-7f0a-4e0e-9a43-6b1f1d2a7c01");
    private static final UUID SLOW_OFF = UUID.fromString("5d0f3c1e-7f0a-4e0e-9a43-6b1f1d2a7c02");

    private static final String TAG_TYPE = "UTAmmo";
    private static final String TAG_COUNT = "UTAmmoCount";
    private static final String TAG_HEAT = "UTHeat";
    private static final String TAG_SHOT = "UTShot";
    private static final String TAG_RELOAD = "UTReload";

    public ItemFluxMachinegun() {
        this.setMaxStackSize(1);
        this.setMaxDamage(DURABILITY_SHOTS);
        this.setNoRepair();   // два пулемёта в сетке слились бы в один без ленты
    }

    // ================= огонь =================

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player,
                                                    EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (hand != EnumHand.MAIN_HAND) {
            return new ActionResult<>(EnumActionResult.PASS, stack);
        }
        long now = world.getTotalWorldTime();
        if (player.isSneaking()) {
            if (!world.isRemote && pressedAnew(player) && !isReloading(stack, now)) {
                this.startReload(stack, player, now);
            }
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        if (isReloading(stack, now)
                && (ammoCount(stack) <= 0 || reloadTime(stack, now) < RELOAD_GRACE)) {
            return new ActionResult<>(EnumActionResult.SUCCESS, stack);
        }
        if (!world.isRemote) {
            stopReload(stack);
            this.fire(stack, player, now);
        }
        player.setActiveHand(hand);
        // Не stack: если он сломался, в руке уже может лежать остаток ленты.
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }

    /** Одно нажатие меняет одну ленту, сколько бы кнопку ни держали. */
    private static boolean pressedAnew(EntityPlayer player) {
        Integer last = PRESSED.put(player, player.ticksExisted);
        return last == null || Math.abs(player.ticksExisted - last) > HELD_TICKS;
    }

    @Override
    public void onUsingTick(ItemStack stack, EntityLivingBase living, int count) {
        if (living instanceof EntityPlayer && !living.world.isRemote) {
            this.fire(stack, (EntityPlayer) living, living.world.getTotalWorldTime());
        }
    }

    private void fire(ItemStack stack, EntityPlayer player, long now) {
        double since = sinceShot(stack, now);
        int count = ammoCount(stack);
        if (count <= 0) {
            if (since >= DRY_CLICK_TICKS) {
                tag(stack).setLong(TAG_SHOT, now);
                tag(stack).setFloat(TAG_HEAT, 0.0F);
                sound(player, SoundEvents.BLOCK_LEVER_CLICK, 0.4F, 1.2F);
                say(player, "unboundtech.message.machinegun_empty");
            }
            return;
        }
        if (since < SHOT_TICKS) {
            return;
        }
        int type = ammoType(stack);
        float heat = heat(stack, now);
        NBTTagCompound tag = tag(stack);
        tag.setInteger(TAG_COUNT, count - 1);
        tag.setFloat(TAG_HEAT, Math.min(HEAT_TICKS, heat + SHOT_TICKS));
        tag.setLong(TAG_SHOT, now);

        EntityFluxBullet bullet = new EntityFluxBullet(player.world, player, type)
                .withGunProfile(BASE_DAMAGE, 0, BULLET_LIFE).fromBelt();
        bullet.shoot(player, player.rotationPitch, player.rotationYaw, 0.0F, VELOCITY, spread(heat));
        player.world.spawnEntity(bullet);
        sound(player, UTSounds.machinegunShot, 0.7F, 0.95F + 0.1F * player.world.rand.nextFloat());

        stack.damageItem(1, player);
        if (stack.isEmpty() && count > 1) {   // сломался: остаток ленты цел
            give(player, ItemCartridgeBelt.of(type, count - 1));
        }
    }

    /** Разброс в градусах: приседание его не уменьшает (§4). */
    public static float spread(float heat) {
        return SPREAD_MIN + (SPREAD_MAX - SPREAD_MIN) * heat / HEAT_TICKS;
    }

    /** Нагрев от 0 до {@link #HEAT_TICKS}; между выстрелами очереди не спадает. */
    public static float heat(ItemStack stack, double now) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            return 0.0F;
        }
        double cooled = Math.abs(now - tag.getLong(TAG_SHOT)) - SHOT_TICKS - 1;
        return (float) Math.max(0.0, tag.getFloat(TAG_HEAT) - Math.max(0.0, cooled));
    }

    /** Сколько тиков прошло после выстрела. Метка из другого мира значит «давно». */
    public static double sinceShot(ItemStack stack, double now) {
        long shot = stack.hasTagCompound() ? stack.getTagCompound().getLong(TAG_SHOT) : 0L;
        return shot <= 0L ? Integer.MAX_VALUE : Math.abs(now - shot);
    }

    // ================= смена ленты =================

    private void startReload(ItemStack stack, EntityPlayer player, long now) {
        int slot = findBelt(stack, player);
        if (slot < 0) {
            say(player, "unboundtech.message.no_belt");
            return;
        }
        NBTTagCompound reload = new NBTTagCompound();
        reload.setLong("start", now);
        reload.setInteger("type", ItemCartridgeBelt.type(player.inventory.getStackInSlot(slot)));
        reload.setInteger("count", ItemCartridgeBelt.left(player.inventory.getStackInSlot(slot)));
        reload.setDouble("x", player.posX);
        reload.setDouble("y", player.posY);
        reload.setDouble("z", player.posZ);
        tag(stack).setTag(TAG_RELOAD, reload);
        sound(player, UTSounds.machinegunReload, 0.8F, 1.0F);
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity holder, int slot, boolean selected) {
        if (world.isRemote || !(holder instanceof EntityPlayer) || reload(stack) == null) {
            return;
        }
        EntityPlayer player = (EntityPlayer) holder;
        NBTTagCompound reload = reload(stack);
        long time = world.getTotalWorldTime() - reload.getLong("start");
        boolean moved = player.getDistanceSq(reload.getDouble("x"), reload.getDouble("y"),
                reload.getDouble("z")) > RELOAD_STEP * RELOAD_STEP;
        if (moved || player.getHeldItemMainhand() != stack || time < 0
                || time > RELOAD_TICKS + RELOAD_LATE) {
            stopReload(stack);
            say(player, "unboundtech.message.reload_broken");
        } else if (time >= RELOAD_TICKS) {
            stopReload(stack);
            this.swapBelt(stack, player);
        }
    }

    /** Старая лента, если в ней что-то осталось, ложится на место новой. */
    private void swapBelt(ItemStack stack, EntityPlayer player) {
        int slot = findBelt(stack, player);
        if (slot < 0) {
            say(player, "unboundtech.message.no_belt");
            return;
        }
        ItemStack fresh = player.inventory.getStackInSlot(slot);
        ItemStack old = belt(stack);
        load(stack, ItemCartridgeBelt.type(fresh), ItemCartridgeBelt.left(fresh));
        fresh.shrink(1);
        if (fresh.isEmpty()) {
            player.inventory.setInventorySlotContents(slot, old);
        } else if (!old.isEmpty()) {
            give(player, old);
        }
        say(player, "unboundtech.message.belt_loaded", new TextComponentTranslation(
                "item.unboundtech.cartridge_belt." + ItemCartridge.key(ammoType(stack)) + ".name"));
    }

    private static int findBelt(ItemStack stack, EntityPlayer player) {
        int best = -1;
        int bestRank = Integer.MAX_VALUE;
        for (int slot = 0; slot < player.inventory.getSizeInventory(); slot++) {
            ItemStack belt = player.inventory.getStackInSlot(slot);
            if (belt.getItem() instanceof ItemCartridgeBelt) {
                int rank = rank(ammoType(stack), ammoCount(stack),
                        ItemCartridgeBelt.type(belt), ItemCartridgeBelt.left(belt));
                if (rank < bestRank) {
                    best = slot;
                    bestRank = rank;
                }
            }
        }
        return best;
    }

    /**
     * Чем меньше, тем охотнее берём. Вместо пустой ленты идёт такая же, вместо
     * начатой следующая по кругу видов, а своего вида только более полная.
     */
    static int rank(int type, int count, int beltType, int beltLeft) {
        int turn = Math.floorMod(beltType - type, EntityFluxBullet.TYPES);
        if (count > 0 && turn == 0) {
            if (beltLeft <= count) {
                return Integer.MAX_VALUE;
            }
            turn = EntityFluxBullet.TYPES;
        }
        return turn * (ItemCartridgeBelt.SIZE + 1) + ItemCartridgeBelt.SIZE - beltLeft;
    }

    @Nullable
    private static NBTTagCompound reload(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.hasKey(TAG_RELOAD) ? tag.getCompoundTag(TAG_RELOAD) : null;
    }

    public static boolean isReloading(ItemStack stack, long now) {
        NBTTagCompound reload = reload(stack);
        return reload != null && Math.abs(now - reload.getLong("start")) <= RELOAD_TICKS + RELOAD_LATE;
    }

    /** Тики с начала перезарядки, если она идёт. */
    public static double reloadTime(ItemStack stack, double now) {
        NBTTagCompound reload = reload(stack);
        return reload == null ? 0.0 : now - reload.getLong("start");
    }

    /** Вид и остаток ленты, которую сейчас вставляют. */
    public static int reloadType(ItemStack stack) {
        NBTTagCompound reload = reload(stack);
        return reload == null ? 0 : reload.getInteger("type");
    }

    public static int reloadCount(ItemStack stack) {
        NBTTagCompound reload = reload(stack);
        return reload == null ? 0 : reload.getInteger("count");
    }

    private static void stopReload(ItemStack stack) {
        if (stack.hasTagCompound()) {
            stack.getTagCompound().removeTag(TAG_RELOAD);
        }
    }

    // ================= лента в пулемёте =================

    /** Лента, которая сейчас в пулемёте. */
    static ItemStack belt(ItemStack stack) {
        return stack.getItem() instanceof ItemFluxMachinegun && ammoCount(stack) > 0
                ? ItemCartridgeBelt.of(ammoType(stack), ammoCount(stack)) : ItemStack.EMPTY;
    }

    public static int ammoType(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound().getInteger(TAG_TYPE) : 0;
    }

    public static int ammoCount(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound().getInteger(TAG_COUNT) : 0;
    }

    public static ItemStack load(ItemStack stack, int type, int count) {
        tag(stack).setInteger(TAG_TYPE, type);
        tag(stack).setInteger(TAG_COUNT, count);
        return stack;
    }

    private static NBTTagCompound tag(ItemStack stack) {
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        return stack.getTagCompound();
    }

    // ================= в руках =================

    @Override
    public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot,
                                                                     ItemStack stack) {
        Multimap<String, AttributeModifier> map = super.getAttributeModifiers(slot, stack);
        if (slot == EntityEquipmentSlot.MAINHAND || slot == EntityEquipmentSlot.OFFHAND) {
            map.put(SharedMonsterAttributes.MOVEMENT_SPEED.getName(), new AttributeModifier(
                    slot == EntityEquipmentSlot.MAINHAND ? SLOW_MAIN : SLOW_OFF,
                    "Heavy weapon", SLOWDOWN, 2));
        }
        if (slot == EntityEquipmentSlot.MAINHAND) {
            map.put(SharedMonsterAttributes.ATTACK_DAMAGE.getName(), new AttributeModifier(
                    ATTACK_DAMAGE_MODIFIER, "Weapon modifier", BASH_DAMAGE - 1.0, 0));
            map.put(SharedMonsterAttributes.ATTACK_SPEED.getName(), new AttributeModifier(
                    ATTACK_SPEED_MODIFIER, "Weapon modifier", BASH_SPEED, 0));
        }
        return map;
    }

    @Override
    public boolean getIsRepairable(ItemStack toRepair, ItemStack repair) {
        return repair.getItem() == UTItems.temperedIngot;
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return 72000;
    }

    /** NBT меняется с каждым выстрелом, а очередь от этого рваться не должна. */
    @Override
    public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
        return newStack.getItem() == this;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack,
                                               boolean slotChanged) {
        return slotChanged || newStack.getItem() != this;
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        int count = ammoCount(stack);
        if (count > 0) {
            String key = ItemCartridge.key(ammoType(stack));
            lines.add("§7" + I18n.translateToLocal("item.unboundtech.cartridge_belt." + key + ".name")
                    + ": " + count + " / " + ItemCartridgeBelt.SIZE);
            lines.add("§7" + I18n.translateToLocal("unboundtech.tooltip.belt." + key));
        } else {
            lines.add("§7" + I18n.translateToLocal("unboundtech.tooltip.machinegun_empty"));
        }
        float damage = BASE_DAMAGE * EntityFluxBullet.damageFactor(ammoType(stack));
        lines.add("§7" + I18n.translateToLocal("unboundtech.tooltip.revolver_damage")
                + " " + (int) damage);
    }

    private static void sound(EntityPlayer player, SoundEvent sound, float volume, float pitch) {
        player.world.playSound(null, player.posX, player.posY, player.posZ, sound,
                SoundCategory.PLAYERS, volume, pitch);
    }

    private static void say(EntityPlayer player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation(key, args), true);
    }

    private static void give(EntityPlayer player, ItemStack stack) {
        if (!player.inventory.addItemStackToInventory(stack)) {
            player.dropItem(stack, false);
        }
    }
}
