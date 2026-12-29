package unboundtech.common.rift;

import java.util.Collections;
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
 * Для хозяина сервера: {@code /rift find} называет ближайший Разлом,
 * {@code /rift build} врезает его прямо под вами, вратами по взгляду. Второе
 * нужно мирам, где горы уже исхожены и новый Разлом появиться не может.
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
        String what = args.length == 1 ? args[0] : "";
        WorldServer world = server.getWorld(sender.getEntityWorld().provider.getDimension());
        RiftMap map = RiftMap.of(world);
        if ("build".equals(what)) {
            Entity at = sender.getCommandSenderEntity();
            EntityPlayerMP player = at instanceof EntityPlayerMP ? (EntityPlayerMP) at
                    : getCommandSenderAsPlayer(sender);
            BlockPos floor = new BlockPos(player).down();
            Rift rift = Rift.under(floor.offset(player.getHorizontalFacing(), -6),
                    player.getHorizontalFacing());
            if (rift.origin.getY() + RiftPlan.BOTTOM < 2) {
                throw new CommandException("unboundtech.command.rift.low", Rift.DEPTH + 12);
            }
            RiftBuilder.buildAll(world, rift);
            map.add(rift);
            this.tell(sender, "unboundtech.command.rift.built", rift);
        } else if ("find".equals(what)) {
            Rift rift = world.provider.getDimension() != 0 ? null : map.nearest(world,
                    world.getChunkProvider().chunkGenerator, sender.getPosition());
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
        sender.sendMessage(new TextComponentTranslation(key, at.getX(), at.getY() + 1, at.getZ()));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender,
                                          String[] args, @Nullable BlockPos target) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "find", "build")
                : Collections.emptyList();
    }
}
