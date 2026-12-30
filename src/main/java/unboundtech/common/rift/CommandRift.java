package unboundtech.common.rift;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;

/**
 * Для хозяина сервера: {@code /rift find} называет ближайший Разлом, с
 * {@code small} малый, с названием цеха именно такой;
 * {@code /rift build} врезает его прямо под вами, вратами по взгляду: можно
 * добавить {@code small}, {@code hill}, {@code crew} (малый с бригадой) и название цеха. Второе нужно мирам,
 * где всё уже исхожено и новый Разлом появиться не может.
 */
public final class CommandRift extends CommandBase {

    @Override
    public String getName() {
        return "rift";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "unboundtech.command.rift.usage";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
            throws CommandException {
        String what = args.length > 0 ? args[0] : "";
        WorldServer world = server.getWorld(sender.getEntityWorld().provider.getDimension());
        RiftMap map = RiftMap.of(world);
        boolean small = false;
        boolean hill = false;
        boolean crew = false;
        boolean nest = false;
        RiftWear wear = null;
        RiftKind kind = null;
        for (int i = 1; i < args.length; i++) {
            RiftKind named = RiftKind.byName(args[i]);
            kind = named == null ? kind : named;
            small |= "small".equals(args[i]);
            hill |= "hill".equals(args[i]);
            crew |= "crew".equals(args[i]);
            nest |= "nest".equals(args[i]);
            small |= crew || nest;   // бригады и гнёзда бывают только в малых
            RiftWear worn = RiftWear.byName(args[i]);
            wear = worn == null ? wear : worn;
            if (named == null && worn == null && !"nest".equals(args[i]) && !"small".equals(args[i]) && !"hill".equals(args[i])
                    && !"crew".equals(args[i])) {
                throw new WrongUsageException(this.getUsage(sender));
            }
        }
        if ("build".equals(what)) {
            Entity at = sender.getCommandSenderEntity();
            EntityPlayerMP player = at instanceof EntityPlayerMP ? (EntityPlayerMP) at
                    : getCommandSenderAsPlayer(sender);
            BlockPos floor = new BlockPos(player).down();
            if (kind == null) {
                kind = RiftKind.byIndex(world.rand.nextInt(RiftKind.values().length));
            }
            BlockPos axis = floor.offset(player.getHorizontalFacing(), -6);
            Rift rift = hill ? Rift.hill(axis, player.getHorizontalFacing(), kind, small)
                    : Rift.under(axis, player.getHorizontalFacing(), kind, small);
            if (rift.origin.getY() < Rift.LOWEST) {
                throw new CommandException("unboundtech.command.rift.low",
                        (small ? Rift.DEN_DEPTH : Rift.DEPTH) + 12);
            }
            if (crew) {
                rift.man(true);
            }
            if (nest) {
                rift.infest();
            }
            rift.wear = wear != null ? wear : RiftWear.pick(
                    RiftMap.biome(world, new net.minecraft.util.math.ChunkPos(axis)), world.rand);
            RiftBuilder.vacate(world, rift);
            RiftBuilder.buildAll(world, rift);
            map.add(rift);
            this.tell(sender, "unboundtech.command.rift.built", rift);
        } else if ("find".equals(what)) {
            Rift rift = world.provider.getDimension() != 0 ? null : map.nearest(world,
                    world.getChunkProvider().chunkGenerator, sender.getPosition(), small, kind);
            if (rift == null) {
                throw new CommandException("unboundtech.command.rift.none");
            }
            this.tell(sender, "unboundtech.command.rift.found", rift);
        } else {
            throw new WrongUsageException(this.getUsage(sender));
        }
    }

    private void tell(ICommandSender sender, String key, Rift rift) {
        BlockPos at = rift.entrance();
        sender.sendMessage(new TextComponentTranslation(key, at.getX(), at.getY() + 1, at.getZ(),
                new TextComponentTranslation(rift.kind.titleKey(rift.small))));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                          String[] args, @Nullable BlockPos target) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "find", "build");
        }
        return "build".equals(args[0]) ? getListOfStringsMatchingLastWord(args, "small", "hill", "crew",
                "nest", "whole", "collapsed", "overgrown", "frozen", "circuits", "crystals", "wands", "foundry", "armory")
                : getListOfStringsMatchingLastWord(args, "small", "circuits", "crystals", "wands",
                "foundry", "armory");
    }
}
