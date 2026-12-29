package unboundtech.client.pda;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import unboundtech.UnboundTech;
import unboundtech.client.gui.GuiMechanistPda;
import unboundtech.common.items.ItemMechanistPda;
import unboundtech.common.pda.PdaNet;

/** Что КПК уже узнал от сервера; недостающую местность просит сам. */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID, value = Side.CLIENT)
public final class PdaData {

    /** Через столько тиков просьба без ответа повторяется. */
    private static final int PATIENCE = 100;

    private static final Map<Long, PdaNet.Tile> LAND = new HashMap<>();
    private static final Map<Long, Integer> ASKED = new HashMap<>();
    private static List<PdaNet.Signal> signals = Collections.emptyList();
    private static int waiting;
    private static boolean heard;
    private static int ticks;
    /** Растёт с каждой новой плиткой: по нему картинки узнают, что устарели. */
    static int version;

    private PdaData() {
    }

    public static List<PdaNet.Signal> signals() {
        return signals;
    }

    /** Сколько участков ещё осматривается. */
    public static int waiting() {
        return waiting;
    }

    /** Ответил ли сервер хоть раз. */
    public static boolean heard() {
        return heard;
    }

    @Nullable
    static PdaNet.Tile land(int zoom, int x, int z) {
        return LAND.get(key(zoom, x, z));
    }

    private static long key(int zoom, int x, int z) {
        return (x & 0x3FFFFFFFL) << 31 | (z & 0x3FFFFFFFL) << 1 | zoom;
    }

    public static void put(PdaNet.Tile tile) {
        LAND.put(key(tile.zoom, tile.x, tile.z), tile);
        version++;
    }

    public static void put(PdaNet.Signals news) {
        heard = true;
        waiting = news.waiting;
        BlockPos from = new BlockPos(Minecraft.getMinecraft().player);
        List<PdaNet.Signal> all = new ArrayList<>(news.all);
        all.sort(java.util.Comparator.comparingDouble(next -> away(next.entrance, from.getX(), from.getZ())));
        signals = all;
    }

    /** Расстояние по земле, без высоты. */
    public static double away(BlockPos to, double x, double z) {
        return Math.sqrt((to.getX() + 0.5 - x) * (to.getX() + 0.5 - x)
                + (to.getZ() + 0.5 - z) * (to.getZ() + 0.5 - z));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        EntityPlayer player = Minecraft.getMinecraft().player;
        if (event.phase != TickEvent.Phase.END || player == null || ++ticks % 5 != 0
                || player.dimension != 0) {
            return;
        }
        ItemStack stack = ItemMechanistPda.held(player);
        if (stack.isEmpty()) {
            return;
        }
        int zoom = ItemMechanistPda.zoom(stack);
        int half = Minecraft.getMinecraft().currentScreen instanceof GuiMechanistPda
                ? GuiMechanistPda.MAP / 2 : PdaHand.MAP / 2;
        int x = MathHelper.floor(player.posX / ItemMechanistPda.SCALE[zoom]);
        int z = MathHelper.floor(player.posZ / ItemMechanistPda.SCALE[zoom]);
        List<int[]> need = new ArrayList<>();
        for (int i = x - half >> 5; i <= x + half >> 5; i++) {
            for (int j = z - half >> 5; j <= z + half >> 5; j++) {
                Integer asked = ASKED.get(key(zoom, i, j));
                if (land(zoom, i, j) == null && (asked == null || ticks - asked > PATIENCE)) {
                    need.add(new int[]{i, j});
                }
            }
        }
        if (need.isEmpty()) {
            return;
        }
        // от середины к краям: под ногами местность нужнее
        need.sort(java.util.Comparator.comparingInt(at -> Math.abs(at[0] * 32 + 16 - x)
                + Math.abs(at[1] * 32 + 16 - z)));
        int[] at = new int[Math.min(need.size(), PdaNet.ASK_LIMIT) * 2];
        for (int i = 0; i < at.length; i += 2) {
            at[i] = need.get(i / 2)[0];
            at[i + 1] = need.get(i / 2)[1];
            ASKED.put(key(zoom, at[i], at[i + 1]), ticks);
        }
        PdaNet.NET.sendToServer(new PdaNet.Ask(zoom, at));
    }

    @SubscribeEvent
    public static void forget(WorldEvent.Unload event) {
        if (event.getWorld().isRemote) {
            LAND.clear();
            ASKED.clear();
            PdaArt.forget();
            signals = Collections.emptyList();
            waiting = 0;
            heard = false;
            version++;
        }
    }
}
