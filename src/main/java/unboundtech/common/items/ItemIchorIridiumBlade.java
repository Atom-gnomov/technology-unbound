package unboundtech.common.items;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import thaumcraft.common.items.tinkerer.kami.tool.ItemIchorSwordAdv;
import thaumcraft.common.items.tinkerer.kami.tool.KamiToolHandler;

/**
 * Ихоро-Иридиевый Клинок (`ichor_iridium_blade.md`): пробуждённый ихориевый меч
 * с прибавкой в 20 урона. Режимы, прочность и скорость у него от меча.
 */
public class ItemIchorIridiumBlade extends ItemIchorSwordAdv {

    public static final double BONUS = 20.0;
    public static final int MODES = 3;
    private static final int MODE_WAVE = 1;
    private static final double WAVE_RANGE = 3.0;
    /** Цвет кромки по режимам: сосредоточенный удар, волна, похищение душ. */
    private static final int[] EDGE = {0xFFC93A, 0xFF3B2E, 0xB45CFF};

    private boolean waving;

    @Override
    public Multimap<String, AttributeModifier> getAttributeModifiers(EntityEquipmentSlot slot,
                                                                     ItemStack stack) {
        Multimap<String, AttributeModifier> base = super.getAttributeModifiers(slot, stack);
        if (slot != EntityEquipmentSlot.MAINHAND) {
            return base;
        }
        String damage = SharedMonsterAttributes.ATTACK_DAMAGE.getName();
        Multimap<String, AttributeModifier> result = HashMultimap.create();
        for (Map.Entry<String, AttributeModifier> entry : base.entries()) {
            AttributeModifier old = entry.getValue();
            result.put(entry.getKey(), !damage.equals(entry.getKey()) ? old
                    : new AttributeModifier(old.getID(), old.getName(),
                            old.getAmount() + BONUS, old.getOperation()));
        }
        return result;
    }

    /**
     * Волна меча бьёт соседей обычными ударами, а каждый удар сбрасывает замах,
     * поэтому всем после первого доставалась пятая часть урона. Здесь замах
     * перед каждым ударом возвращается, и прибавку получает вся толпа (§4.1).
     */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, EntityPlayer player, Entity entity) {
        if (KamiToolHandler.getMode(stack) != MODE_WAVE) {
            return super.onLeftClickEntity(stack, player, entity);
        }
        // Предмет на оба потока один, поэтому волну ведёт только сервер.
        if (player.world.isRemote || this.waving) {
            return false;
        }
        if (!(entity instanceof EntityLivingBase) || entity.isDead
                || ((EntityLivingBase) entity).hurtTime != 0) {
            return false;
        }
        int swing = swing(player);
        List<Entity> crowd = player.world.getEntitiesWithinAABB(entity.getClass(),
                new AxisAlignedBB(entity.posX - WAVE_RANGE, entity.posY - WAVE_RANGE,
                        entity.posZ - WAVE_RANGE, entity.posX + WAVE_RANGE,
                        entity.posY + WAVE_RANGE, entity.posZ + WAVE_RANGE),
                next -> next != entity && next != player);
        this.waving = true;
        try {
            for (Entity next : crowd) {
                swing(player, swing);
                player.attackTargetEntityWithCurrentItem(next);
            }
        } finally {
            this.waving = false;
        }
        swing(player, swing);   // сам удар по цели ещё впереди
        if (player.world instanceof WorldServer) {
            ring((WorldServer) player.world, entity);
        }
        return false;
    }

    private static int swing(EntityPlayer player) {
        return ReflectionHelper.<Integer, EntityLivingBase>getPrivateValue(EntityLivingBase.class,
                player, "ticksSinceLastSwing", "field_184617_aD");
    }

    private static void swing(EntityPlayer player, int ticks) {
        ReflectionHelper.setPrivateValue(EntityLivingBase.class, player, ticks,
                "ticksSinceLastSwing", "field_184617_aD");
    }

    /** Кольцо показывает, докуда достала волна. */
    private static void ring(WorldServer world, Entity at) {
        for (int i = 0; i < 36; i++) {
            double turn = Math.PI * i / 18.0;
            spark(world, at.posX + WAVE_RANGE * Math.cos(turn), at.posY + 0.4,
                    at.posZ + WAVE_RANGE * Math.sin(turn), EDGE[MODE_WAVE]);
        }
    }

    /** У красной пыли при нулевом счёте скорость означает цвет. */
    private static void spark(WorldServer world, double x, double y, double z, int rgb) {
        world.spawnParticle(EnumParticleTypes.REDSTONE, x, y, z, 0,
                Math.max(0.01, (rgb >> 16 & 255) / 255.0), (rgb >> 8 & 255) / 255.0,
                (rgb & 255) / 255.0, 1.0);
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity holder, int slot, boolean selected) {
        super.onUpdate(stack, world, holder, slot, selected);
        if (selected && world instanceof WorldServer && world.rand.nextInt(30) == 0) {
            double turn = Math.toRadians(holder.rotationYaw + 40.0);
            spark((WorldServer) world, holder.posX - 0.7 * Math.sin(turn),
                    holder.posY + 0.9 + 0.5 * world.rand.nextDouble(),
                    holder.posZ + 0.7 * Math.cos(turn),
                    EDGE[Math.floorMod(KamiToolHandler.getMode(stack), MODES)]);
        }
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world,
                               List<String> lines, ITooltipFlag flag) {
        lines.add(KamiToolHandler.getToolModeStr(this.getType(), stack));
        lines.add("§7" + I18n.translateToLocalFormatted("unboundtech.tooltip.ichor_iridium_blade",
                (int) BONUS));
    }
}
