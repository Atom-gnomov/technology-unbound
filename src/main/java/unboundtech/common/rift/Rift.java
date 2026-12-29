package unboundtech.common.rift;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/** Один Разлом на карте: где арена, как высоко над ней выход и куда он смотрит. */
public final class Rift {

    /** Плита пола в центре арены. */
    public final BlockPos origin;
    /** Высота плит у выхода над полом арены. */
    public final int exit;
    public final EnumFacing side;

    public Rift(BlockPos origin, int exit, EnumFacing side) {
        this.origin = origin;
        this.exit = exit;
        this.side = side;
    }

    /**
     * Разлом под этой точкой выхода. Высоту спуска подбирает так, чтобы лестница
     * кончалась у нужной стены.
     */
    public static Rift under(BlockPos exitFloor, EnumFacing side) {
        for (int exit = DEPTH; ; exit++) {
            if (RiftPlan.canExit(side.getXOffset(), side.getZOffset(), exit)) {
                return new Rift(exitFloor.add(0, -exit, -RiftPlan.SHAFT_Z), exit, side);
            }
        }
    }

    /** Глубина спуска; подбор может добавить до семи блоков. */
    public static final int DEPTH = 52;

    /** Плита под дверью наружу. */
    public BlockPos entrance() {
        return this.origin.add(0, this.exit, RiftPlan.SHAFT_Z).offset(this.side, 6);
    }

    int minX() {
        return this.origin.getX() - 22;
    }

    int maxX() {
        return this.origin.getX() + 22;
    }

    int minZ() {
        return this.origin.getZ() + RiftPlan.NORTH;
    }

    int maxZ() {
        return this.origin.getZ() + RiftPlan.SHAFT_Z + RiftBuilder.PORCH_TO;
    }

    public boolean touches(int x0, int z0, int x1, int z1) {
        return x1 >= this.minX() && x0 <= this.maxX() && z1 >= this.minZ() && z0 <= this.maxZ();
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Origin", this.origin.toLong());
        tag.setInteger("Exit", this.exit);
        tag.setInteger("Side", this.side.getHorizontalIndex());
        return tag;
    }

    static Rift read(NBTTagCompound tag) {
        return new Rift(BlockPos.fromLong(tag.getLong("Origin")), tag.getInteger("Exit"),
                EnumFacing.byHorizontalIndex(tag.getInteger("Side")));
    }
}
