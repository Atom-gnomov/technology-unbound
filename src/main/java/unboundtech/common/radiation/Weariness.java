package unboundtech.common.radiation;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

/** Сколько щупалец игрок убил с рассвета. Лежит в данных игрока и смерть переживает. */
public final class Weariness {

    private static final String TAG = "UTTentacles";
    private static final int DAY = 24_000;

    private Weariness() {
    }

    public static int today(EntityPlayer player) {
        NBTTagCompound tag = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG)
                .getCompoundTag(TAG);
        // второе условие для миров, где солнце остановлено
        boolean fresh = tag.getLong("Day") == player.world.getWorldTime() / DAY
                && player.world.getTotalWorldTime() - tag.getLong("At") < DAY;
        return fresh ? tag.getInteger("Killed") : 0;
    }

    public static void add(EntityPlayer player) {
        int killed = today(player) + 1;
        NBTTagCompound kept = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Killed", killed);
        tag.setLong("Day", player.world.getWorldTime() / DAY);
        tag.setLong("At", player.world.getTotalWorldTime());
        kept.setTag(TAG, tag);
        player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, kept);
    }
}
