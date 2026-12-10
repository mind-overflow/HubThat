package wtf.beatrice.hubthat.commands;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import wtf.beatrice.hubthat.utils.Permissions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class CommandCompletions implements TabCompleter {
    private final Server server;

    public CommandCompletions(Server server) {
        this.server = server;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean player = sender instanceof Player;
        if (args.length == 1) {
            String prefix = args[0];
            switch (command.getName()) {
                case "hubthat":
                    List<String> subcommands = new ArrayList<>(2);
                    if (has(sender, Permissions.HELP_MESSAGE)) addMatch(subcommands, "help", prefix);
                    if (has(sender, Permissions.RELOAD_CONFIG)) addMatch(subcommands, "reload", prefix);
                    return subcommands;
                case "hub":
                    if (has(sender, Permissions.HUB_TELEPORT_OTHERS)) return players(sender, prefix);
                    break;
                case "spawn":
                    if (has(sender, Permissions.SPAWN_TELEPORT_OTHERS) || (player && canChooseSpawn(sender))) {
                        return worlds(prefix);
                    }
                    break;
                case "setspawn":
                    if (player && has(sender, Permissions.SPAWN_SET)) return worlds(prefix);
                    break;
                case "worldtp":
                    if (player && has(sender, Permissions.TELEPORT_TO_WORLD)) return worlds(prefix);
                    break;
                default:
                    break;
            }
        } else if (args.length == 2 && "spawn".equals(command.getName()) && has(sender, Permissions.SPAWN_TELEPORT_OTHERS)) {
            return players(sender, args[1]);
        }
        // Do not fall back to Bukkit's default player-name completion on denied or unsupported arguments.
        return Collections.emptyList();
    }

    private boolean canChooseSpawn(CommandSender sender) {
        return TeleportCommand.missingSpawnPermission(1, permission -> has(sender, permission)) == null;
    }

    private List<String> worlds(String prefix) {
        List<String> matches = new ArrayList<>();
        for (World world : server.getWorlds()) addMatch(matches, world.getName(), prefix);
        matches.sort(String.CASE_INSENSITIVE_ORDER);
        return matches;
    }

    private List<String> players(CommandSender sender, String prefix) {
        List<String> matches = new ArrayList<>();
        for (Player online : server.getOnlinePlayers()) {
            if (!(sender instanceof Player) || ((Player) sender).canSee(online)) addMatch(matches, online.getName(), prefix);
        }
        matches.sort(String.CASE_INSENSITIVE_ORDER);
        return matches;
    }

    private static boolean has(CommandSender sender, Permissions permission) {
        return sender.hasPermission(permission.permission);
    }

    private static void addMatch(List<String> matches, String value, String prefix) {
        if (value.regionMatches(true, 0, prefix, 0, prefix.length())) matches.add(value);
    }
}
