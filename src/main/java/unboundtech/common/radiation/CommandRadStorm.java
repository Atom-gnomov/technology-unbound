package unboundtech.common.radiation;

import java.util.Collections;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.WorldServer;
import unboundtech.common.world.WastesMap;
import unboundtech.common.world.WorldGenRottingCrater;
import unboundtech.module.UTModule;

/** Для хозяина сервера: {@code /radstorm start [тир]}, {@code stop}, {@code info}. */
public final class CommandRadStorm extends CommandBase {

    @Override
    public String getName() {
        return "radstorm";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "unboundtech.command.radstorm.usage";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        WorldServer world = server.getWorld(sender.getEntityWorld().provider.getDimension());
        String what = args.length > 0 ? args[0] : "";
        if (!UTModule.RADIATION.isEnabled() || !RadStorm.possible(world)) {
            throw new CommandException("unboundtech.command.radstorm.impossible");
        }
        RadStorm storm = RadStorm.of(world);
        if ("wastes".equals(what)) {
            WastesMap.Spot spot = WorldGenRottingCrater.nearest(world, sender.getPosition());
            if (spot == null) {
                throw new CommandException("unboundtech.command.radstorm.nowastes");
            }
            sender.sendMessage(new TextComponentTranslation("unboundtech.command.radstorm.wastes",
                    spot.x, spot.z, spot.radius));
            return;
        }
        if ("start".equals(what)) {
            if (args.length > 1) {
                storm.order(world, parseInt(args[1], 1, 5));
            } else {
                storm.start(world, RadTier.of(world));
            }
        } else if ("stop".equals(what)) {
            if (!storm.running()) {
                throw new CommandException("unboundtech.command.radstorm.none");
            }
            storm.stop(world);
        } else if (!"info".equals(what)) {
            throw new WrongUsageException(this.getUsage(sender));
        }
        BlockPos at = storm.focus();
        sender.sendMessage(storm.running()
                ? new TextComponentTranslation("unboundtech.command.radstorm.info", storm.left(world) / 20,
                        at == null ? "-" : at.getX() + " " + at.getY() + " " + at.getZ(), storm.waveLeft())
                : new TextComponentTranslation("unboundtech.command.radstorm.none"));
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
                                          @Nullable BlockPos target) {
        return args.length == 1 ? getListOfStringsMatchingLastWord(args, "start", "stop", "info", "wastes")
                : Collections.emptyList();
    }
}
