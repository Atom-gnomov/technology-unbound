package unboundtech.common.tiles;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Нить вис между машиной и узлом (`machine_feedback.md` §3).
 *
 * Доставка ванильная: {@code World.addBlockEvent} с сервера приходит в
 * {@code receiveClientEvent} на клиенте. Смещение узла от машины занимает по
 * 5 бит на ось, а по сети номер и параметр события идут одним байтом каждый:
 * младшие 8 бит везёт параметр, старшие 7 — номер вместе с меткой нити.
 */
final class VisThread {

    private static final int MARK = 0x80;

    private VisThread() {
    }

    /** Рассылает клиентам нить от машины к узлу. */
    static void send(World world, BlockPos machine, BlockPos node) {
        int packed = (node.getX() - machine.getX() + 8)
                | (node.getY() - machine.getY() + 8) << 5
                | (node.getZ() - machine.getZ() + 8) << 10;
        world.addBlockEvent(machine, world.getBlockState(machine).getBlock(),
                MARK | packed >> 8, packed & 0xFF);
    }

    static boolean isThread(int event) {
        return (event & MARK) != 0;
    }

    /**
     * Эффект обмена вис между машиной и узлом — ровно тот, каким ТК рисует
     * зарядку жезла: фиолетовый разряд {@code nodeBolt}
     * ({@code FXLightningBolt}, как в инфузионной матрице порта) плюс пара
     * родных искр у принимающей стороны. {@code toNode} — разряд бьёт от
     * машины к узлу. На сервере и bolt, и sparkle молчат сами.
     */
    static void spawn(World world, BlockPos machine, int event, int param, boolean toNode) {
        int packedOffset = (event & ~MARK) << 8 | param;
        int dx = (packedOffset & 31) - 8;
        int dy = (packedOffset >> 5 & 31) - 8;
        int dz = (packedOffset >> 10 & 31) - 8;
        float mx = machine.getX() + 0.5F;
        float my = machine.getY() + 0.5F;
        float mz = machine.getZ() + 0.5F;
        float nx = mx + dx;
        float ny = my + dy;
        float nz = mz + dz;
        // Разряд бьёт от отдающего к принимающему.
        if (toNode) {
            thaumcraft.common.Thaumcraft.proxy.nodeBolt(world, mx, my, mz, nx, ny, nz);
        } else {
            thaumcraft.common.Thaumcraft.proxy.nodeBolt(world, nx, ny, nz, mx, my, mz);
        }
        // Пара искр у принимающей стороны — послесвечение разряда.
        float tx = toNode ? nx : mx;
        float ty = toNode ? ny : my;
        float tz = toNode ? nz : mz;
        for (int i = 0; i < 2; i++) {
            thaumcraft.common.Thaumcraft.proxy.sparkle(
                    tx + (world.rand.nextFloat() - 0.5F) * 0.6F,
                    ty + 0.3F + world.rand.nextFloat() * 0.4F,
                    tz + (world.rand.nextFloat() - 0.5F) * 0.6F,
                    1.2F, 0, -0.02F);   // type 0 — фиолетовый вис
        }
    }
}
