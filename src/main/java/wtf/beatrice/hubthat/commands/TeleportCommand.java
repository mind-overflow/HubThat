package wtf.beatrice.hubthat.commands;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import wtf.beatrice.hubthat.teleport.TeleportService;
import wtf.beatrice.hubthat.teleport.TeleportService.Mode;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.Permissions;

import java.util.function.Predicate;

public final class TeleportCommand implements CommandExecutor {
    private final Server server;
    private final TeleportService teleports;
    private final MessageUtils messages;

    public TeleportCommand(Server server, TeleportService teleports, MessageUtils messages) {
        this.server = server;
        this.teleports = teleports;
        this.messages = messages;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName()) {
            case "hub":
                hub(sender, label, args);
                return true;
            case "spawn":
                spawn(sender, label, args);
                return true;
            case "worldtp":
                world(sender, label, args);
                return true;
            default:
                return false;
        }
    }

    private void hub(CommandSender sender, String label, String[] args) {
        if (args.length > 1) {
            wrongUsage(sender, label, "[player]");
        } else if (args.length == 1) {
            if (!requirePermission(sender, Permissions.HUB_TELEPORT_OTHERS)) return;
            Player target = onlinePlayer(sender, args[0]);
            if (target != null) teleports.hub(sender, target, Mode.FORCE);
        } else {
            Player player = playerSender(sender);
            if (player == null || !requirePermission(sender, Permissions.HUB_TELEPORT)) return;
            teleports.hub(sender, player, personalMode(sender, Permissions.NO_HUB_DELAY));
        }
    }

    private void spawn(CommandSender sender, String label, String[] args) {
        if (args.length > 2) {
            wrongUsage(sender, label, "[world] [player]");
            return;
        }
        boolean targeted = args.length == 2;
        Player player = targeted ? null : playerSender(sender);
        if (!targeted && player == null) return;
        Permissions missing = missingSpawnPermission(args.length, permission -> sender.hasPermission(permission.permission));
        if (missing != null) {
            noPermission(sender, missing);
            return;
        }
        if (targeted) player = onlinePlayer(sender, args[1]);
        if (player == null) return;
        World world = args.length == 0 ? player.getWorld() : loadedWorld(sender, args[0]);
        if (world != null) {
            Mode mode = targeted ? Mode.FORCE : personalMode(sender, Permissions.NO_SPAWN_DELAY);
            teleports.spawn(sender, player, world, mode);
        }
    }

    // Delay bypass never participates in authorization.
    static Permissions missingSpawnPermission(int argumentCount, Predicate<Permissions> hasPermission) {
        if (argumentCount == 2) {
            return hasPermission.test(Permissions.SPAWN_TELEPORT_OTHERS) ? null : Permissions.SPAWN_TELEPORT_OTHERS;
        }
        if (!hasPermission.test(Permissions.SPAWN_TELEPORT)) return Permissions.SPAWN_TELEPORT;
        if (argumentCount == 1 && !hasPermission.test(Permissions.SPAWN_TELEPORT_ANOTHER_WORLD)) {
            return Permissions.SPAWN_TELEPORT_ANOTHER_WORLD;
        }
        return null;
    }

    private void world(CommandSender sender, String label, String[] args) {
        Player player = playerSender(sender);
        if (player == null || !requirePermission(sender, Permissions.TELEPORT_TO_WORLD)) return;
        if (args.length != 1) {
            wrongUsage(sender, label, "<world>");
            return;
        }
        World destination = loadedWorld(sender, args[0]);
        if (destination != null) teleports.world(player, destination);
    }

    private Player onlinePlayer(CommandSender sender, String name) {
        Player player = server.getPlayerExact(name);
        if (player == null) messages.send(sender, LocalizedMessage.ERROR_PLAYER_OFFLINE, "%player%", name);
        return player;
    }

    private World loadedWorld(CommandSender sender, String name) {
        World world = server.getWorld(name);
        if (world == null) messages.send(sender, LocalizedMessage.ERROR_WORLD_NOT_EXISTING, "%w%", name);
        return world;
    }

    private Player playerSender(CommandSender sender) {
        if (sender instanceof Player) return (Player) sender;
        messages.send(sender, LocalizedMessage.ERROR_CONSOLE_ACCESS_BLOCKED);
        return null;
    }

    private boolean requirePermission(CommandSender sender, Permissions permission) {
        if (sender.hasPermission(permission.permission)) return true;
        noPermission(sender, permission);
        return false;
    }

    private void noPermission(CommandSender sender, Permissions permission) {
        messages.send(sender, LocalizedMessage.NO_PERMISSION, "%permission%", permission.permission);
    }

    private static Mode personalMode(CommandSender sender, Permissions skipDelay) {
        return sender.hasPermission(skipDelay.permission) ? Mode.SKIP_DELAY : Mode.NORMAL;
    }

    private void wrongUsage(CommandSender sender, String label, String usage) {
        messages.send(sender, LocalizedMessage.ERROR_WRONG_USAGE, "%usage%", "/" + label + " " + usage);
    }
}
