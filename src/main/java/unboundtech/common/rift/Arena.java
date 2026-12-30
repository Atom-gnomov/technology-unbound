package unboundtech.common.rift;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import unboundtech.common.UTBlocks;
import unboundtech.common.entities.EntityFluxColossus;
import unboundtech.common.entities.EntityPylonCore;

/** Арена вокруг своего пьедестала: переводит чертёж в мир и знает, кто внутри. */
public final class Arena {

    public final World world;
    /** Плита пола в самом центре. */
    public final BlockPos centre;

    public Arena(World world, BlockPos pedestal) {
        this.world = world;
        this.centre = pedestal.add(0, -1, -RiftPlan.PEDESTAL_Z);
    }

    public BlockPos at(int x, int y, int z) {
        return this.centre.add(x, y, z);
    }

    /** Точка на полу арены. */
    public Vec3d floor(double x, double z) {
        return new Vec3d(this.centre.getX() + 0.5 + x, this.centre.getY() + 1.0,
                this.centre.getZ() + 0.5 + z);
    }

    public Vec3d fromCentre(Entity entity) {
        return new Vec3d(entity.posX, entity.posY, entity.posZ).subtract(this.floor(0, 0));
    }

    /** Разлом на карте мира, которому принадлежит эта арена. */
    @Nullable
    public Rift rift() {
        return this.world.isRemote ? null : RiftMap.of(this.world).at(this.centre);
    }

    public boolean loaded() {
        return this.world.isAreaLoaded(this.at(-RiftPlan.REACH, 0, -RiftPlan.REACH),
                this.at(RiftPlan.REACH, 0, RiftPlan.REACH));
    }

    /** Стоит ли пьедестал там, где есть кого будить. */
    public boolean built() {
        for (int i = 0; i < ColossusRules.PYLONS; i++) {
            int[] pylon = RiftPlan.pylon(i);
            if (this.world.getBlockState(this.at(pylon[0], 1, pylon[1])).getBlock()
                    != UTBlocks.riftPylonBase) {
                return false;
            }
        }
        return true;
    }

    /** Всё подземелье с преддверием и хранилищем, без спуска. */
    private AxisAlignedBB halls() {
        return new AxisAlignedBB(this.at(-RiftPlan.REACH, RiftPlan.BOTTOM, RiftPlan.NORTH),
                this.at(RiftPlan.REACH + 1, RiftPlan.TOP, RiftPlan.SHAFT_Z - 3));
    }

    public boolean inHalls(Entity entity) {
        return this.halls().contains(new Vec3d(entity.posX, entity.posY, entity.posZ))
                && !this.onTiers(entity);
    }

    /** Комнаты ярусов стоят вплотную к преддверию, но к бою отношения не имеют. */
    private boolean onTiers(Entity entity) {
        Vec3d at = this.fromCentre(entity);
        return at.z > RiftPlan.REACH && (Math.abs(at.x) > 6.5 || at.y > HallPlan.UPPER - 2);
    }

    public List<EntityPlayer> visitors() {
        return this.world.getEntitiesWithinAABB(EntityPlayer.class, this.halls(),
                player -> player.isEntityAlive() && !player.isSpectator() && !this.onTiers(player));
    }

    /** Все, кто ходит по Разлому, вместе с ярусами. */
    public List<EntityPlayer> explorers() {
        Rift rift = this.rift();
        return this.world.getPlayers(EntityPlayer.class, player -> player.isEntityAlive()
                && !player.isSpectator() && (this.halls().contains(player.getPositionVector())
                || rift != null && rift.power != null && rift.power.holds(player)));
    }

    /** На кого Колосс может напасть: кто стоит на самой арене и не в творчестве. */
    public List<EntityPlayer> fighters() {
        List<EntityPlayer> found = this.visitors();
        found.removeIf(player -> player.isCreative() || !this.inRotunda(player));
        return found;
    }

    public boolean inRotunda(Entity entity) {
        Vec3d at = this.fromCentre(entity);
        return RiftPlan.inArena(at.x, at.y, at.z);
    }

    /** Бьют ли из самого зала: из коридора бой превратился бы в тир. */
    public boolean reaches(DamageSource source) {
        Entity by = source.getTrueSource();
        return by == null || this.inRotunda(by);
    }

    public <T extends Entity> List<T> inhabitants(Class<T> type) {
        return this.world.getEntitiesWithinAABB(type, this.halls(),
                entity -> !entity.isDead && !this.onTiers(entity));
    }

    /** Катушки пилонов по номерам; какой-то может не быть. */
    public EntityPylonCore[] cores() {
        EntityPylonCore[] cores = new EntityPylonCore[ColossusRules.PYLONS];
        for (EntityPylonCore core : this.inhabitants(EntityPylonCore.class)) {
            if (cores[core.index()] == null) {
                cores[core.index()] = core;
            } else {
                core.setDead();
            }
        }
        return cores;
    }

    @Nullable
    private static Block ours(IBlockState state) {
        Block block = state.getBlock();
        return block == UTBlocks.riftBrick || block == UTBlocks.riftScrap ? block : null;
    }

    /**
     * Приводит ротонду к чертежу: заделывает дыры и убирает обвал. То, что
     * принёс и поставил игрок, остаётся на месте.
     *
     * @param mound сложить ли курган: пока Колосс на ногах, кургана нет
     * @return {@code false}, если где-то на месте блока стоял игрок или его зверь
     */
    public boolean repair(boolean mound) {
        List<AxisAlignedBB> bodies = new ArrayList<>();
        for (EntityLivingBase body : this.inhabitants(EntityLivingBase.class)) {
            if (!(body instanceof EntityFluxColossus) && !(body instanceof EntityPylonCore)) {
                bodies.add(body.getEntityBoundingBox());
            }
        }
        boolean whole = true;
        Rift rift = RiftMap.of(this.world).at(this.at(0, 0, 0));
        for (int x = -RiftPlan.REACH; x <= RiftPlan.REACH; x++) {
            for (int z = -RiftPlan.REACH; z <= RiftPlan.REACH; z++) {
                if (x * x + z * z > RiftPlan.REACH * RiftPlan.REACH) {
                    continue;
                }
                for (int y = RiftPlan.BOTTOM; y <= RiftPlan.TOP; y++) {
                    whole &= this.repair(rift, x, y, z, mound, bodies);
                }
            }
        }
        return whole;
    }

    private boolean repair(@Nullable Rift rift, int x, int y, int z, boolean mound,
                           List<AxisAlignedBB> bodies) {
        RiftPlan.Cell cell = RiftPlan.at(x, y, z);
        if (cell == null || cell == RiftPlan.Cell.GATE) {
            return true;   // отпертые ворота так и остаются отпертыми
        }
        if (cell == RiftPlan.Cell.SCRAP && !mound) {
            cell = RiftPlan.Cell.AIR;
        }
        BlockPos pos = this.at(x, y, z);
        IBlockState now = this.world.getBlockState(pos);
        IBlockState want = RiftBuilder.state(rift, pos, cell);
        if (now.getBlock() == want.getBlock()) {
            return true;
        }
        boolean free = now.getMaterial().isReplaceable() || ours(now) != null;
        if (free && !(cell == RiftPlan.Cell.AIR && now.getMaterial() == net.minecraft.block.material.Material.AIR)) {
            if (want.getMaterial().blocksMovement()) {
                AxisAlignedBB place = new AxisAlignedBB(pos);
                for (AxisAlignedBB body : bodies) {
                    if (body.intersects(place)) {
                        return false;
                    }
                }
            }
            this.world.setBlockState(pos, want, 2);
        }
        return true;
    }

    /** Клетки кургана по слоям сверху вниз: при пробуждении он осыпается. */
    public List<BlockPos> mound() {
        List<BlockPos> cells = new ArrayList<>();
        java.util.Random random = new java.util.Random(this.centre.toLong());
        for (int y = 4; y >= 1; y--) {
            List<BlockPos> layer = new ArrayList<>();
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    if (RiftPlan.at(x, y, z) == RiftPlan.Cell.SCRAP) {
                        layer.add(this.at(x, y, z));
                    }
                }
            }
            java.util.Collections.shuffle(layer, random);   // осыпается вразнобой
            cells.addAll(layer);
        }
        return cells;
    }
}
