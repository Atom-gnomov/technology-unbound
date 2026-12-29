package unboundtech.common.rift;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/** Один Разлом на карте: где зал, как высоко над ним выход и куда он смотрит. */
public final class Rift {

    /** Глубина спуска; подбор может добавить до семи блоков. */
    public static final int DEPTH = 52;
    static final int DEN_DEPTH = 16;
    /** Ниже зал упрётся в дно мира. */
    static final int LOWEST = 3;
    /** Спуск в мелком мире: столько места нужно под гору. */
    private static final int SHALLOW = 24;
    private static final int DEN_SHALLOW = 12;
    private static final int NO_HILL = Integer.MIN_VALUE;

    /** Плита пола в центре арены или малого зала. */
    public final BlockPos origin;
    /** Высота плит у выхода над полом зала. */
    public final int exit;
    public final EnumFacing side;
    public final RiftKind kind;
    /** Малый Разлом: один зал и его Надзиратель. */
    public final boolean small;
    /** Земля вокруг ворот над полом зала, если гору пришлось насыпать. */
    private final int ground;

    /** Построен прежней версией мода: без знака цеха и его сундука. */
    public boolean plain;
    private int reach = -1;

    /** Кто-нибудь уже входил; Колосс или Надзиратель уже побеждён. */
    public boolean visited;
    public boolean cleared;

    private Rift(BlockPos origin, int exit, EnumFacing side, RiftKind kind, boolean small, int ground) {
        this.origin = origin;
        this.exit = exit;
        this.side = side;
        this.kind = kind;
        this.small = small;
        this.ground = ground;
    }

    /**
     * Разлом под этой точкой выхода. Высоту спуска подбирает так, чтобы лестница
     * кончалась у нужной стены.
     */
    public static Rift under(BlockPos exitFloor, EnumFacing side, RiftKind kind, boolean small) {
        int exit = fit(side, small ? DEN_DEPTH : DEPTH);
        return new Rift(exitFloor.add(0, -exit, -shaftZ(small)), exit, side, kind, small, NO_HILL);
    }

    /** Разлом под собственной горой: {@code ground} — верхний блок земли на оси спуска. */
    static Rift hill(BlockPos ground, EnumFacing side, RiftKind kind, boolean small) {
        int exit = fit(side, small ? DEN_DEPTH : DEPTH);
        if (ground.getY() - exit >= LOWEST) {
            return new Rift(ground.add(0, -exit, -shaftZ(small)), exit, side, kind, small, exit);
        }
        // Под землёй места нет: Разлом стоит на дне, а выход только на юг, от зала прочь.
        int deep = ground.getY() - LOWEST;
        exit = fit(EnumFacing.SOUTH, Math.max(small ? DEN_SHALLOW : SHALLOW, deep));
        return new Rift(new BlockPos(ground.getX(), LOWEST, ground.getZ() - shaftZ(small)),
                exit, EnumFacing.SOUTH, kind, small, deep);
    }

    private static int fit(EnumFacing side, int exit) {
        int fits = exit;
        while (!RiftPlan.canExit(side.getXOffset(), side.getZOffset(), fits)) {
            fits++;
        }
        return fits;
    }

    private static int shaftZ(boolean small) {
        return small ? DenPlan.SHAFT_Z : RiftPlan.SHAFT_Z;
    }

    public int shaftZ() {
        return shaftZ(this.small);
    }

    public boolean onHill() {
        return this.ground != NO_HILL;
    }

    public int ground() {
        return this.ground;
    }

    RiftPlan.Cell at(int x, int y, int z) {
        return this.small ? DenPlan.at(x, y, z) : RiftPlan.at(x, y, z);
    }

    int top() {
        return this.small ? DenPlan.TOP : RiftPlan.TOP;
    }

    /** Плита под дверью наружу. */
    public BlockPos entrance() {
        return this.origin.add(0, this.exit, this.shaftZ()).offset(this.side, 6);
    }

    /** Пол, на котором игрок впервые видит зал. */
    public boolean inside(double x, double y, double z) {
        double dx = x - this.origin.getX() - 0.5;
        double dz = z - this.origin.getZ() - 0.5;
        return y > this.origin.getY() && y < this.origin.getY() + this.exit
                && Math.abs(dx) <= 23 && dz >= RiftPlan.NORTH && dz <= this.shaftZ() + 5;
    }

    private int reach() {
        if (this.reach < 0) {   // границы спрашивает каждый создаваемый чанк
            this.reach = this.onHill() ? RiftHill.reach(this) : 0;
        }
        return this.reach;
    }

    int minX() {
        return this.origin.getX() - Math.max(this.reach(), this.small ? DenPlan.SHELL : RiftPlan.REACH);
    }

    int maxX() {
        return this.origin.getX() + Math.max(this.reach(), this.small ? DenPlan.SHELL : RiftPlan.REACH);
    }

    int minZ() {
        return this.origin.getZ() + Math.min(this.small ? DenPlan.NORTH : RiftPlan.NORTH,
                this.shaftZ() - this.reach());
    }

    int maxZ() {
        return this.origin.getZ() + this.shaftZ() + Math.max(this.reach(), RiftBuilder.PORCH_TO);
    }

    public boolean touches(int x0, int z0, int x1, int z1) {
        return x1 >= this.minX() && x0 <= this.maxX() && z1 >= this.minZ() && z0 <= this.maxZ();
    }

    NBTTagCompound write() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("Origin", this.origin.toLong());
        tag.setInteger("Exit", this.exit);
        tag.setInteger("Side", this.side.getHorizontalIndex());
        tag.setInteger("Kind", this.kind.ordinal());
        tag.setBoolean("Small", this.small);
        tag.setInteger("Ground", this.ground);
        tag.setBoolean("Plain", this.plain);
        tag.setBoolean("Visited", this.visited);
        tag.setBoolean("Cleared", this.cleared);
        return tag;
    }

    static Rift read(NBTTagCompound tag) {
        BlockPos origin = BlockPos.fromLong(tag.getLong("Origin"));
        // Разломы первых версий типа не знали: выводим его из места, чтобы не менялся.
        RiftKind kind = RiftKind.byIndex(tag.hasKey("Kind") ? tag.getInteger("Kind")
                : (origin.getX() >> 4) * 31 + (origin.getZ() >> 4));
        Rift rift = new Rift(origin, tag.getInteger("Exit"),
                EnumFacing.byHorizontalIndex(tag.getInteger("Side")), kind, tag.getBoolean("Small"),
                tag.hasKey("Ground") ? tag.getInteger("Ground") : NO_HILL);
        rift.plain = tag.getBoolean("Plain") || !tag.hasKey("Kind");
        rift.visited = tag.getBoolean("Visited");
        rift.cleared = tag.getBoolean("Cleared");
        return rift;
    }
}
