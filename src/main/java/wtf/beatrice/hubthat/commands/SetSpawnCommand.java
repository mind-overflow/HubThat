package wtf.beatrice.hubthat.commands;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import wtf.beatrice.hubthat.HubThat;
import wtf.beatrice.hubthat.config.ConfigurationStore;
import wtf.beatrice.hubthat.config.Destination;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.Permissions;

import java.io.IOException;
import java.util.logging.Level;

public final class SetSpawnCommand implements CommandExecutor {
    private final HubThat plugin;
    private final ConfigurationStore configuration;
    private final MessageUtils messages;

    public SetSpawnCommand(HubThat plugin, ConfigurationStore configuration, MessageUtils messages) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.messages = messages;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            messages.send(sender, LocalizedMessage.ERROR_CONSOLE_ACCESS_BLOCKED);
            return true;
        }
        if (!sender.hasPermission(Permissions.SPAWN_SET.permission)) {
            messages.send(sender, LocalizedMessage.NO_PERMISSION, "%permission%", Permissions.SPAWN_SET.permission);
            return true;
        }
        if (args.length > 1) {
            messages.send(sender, LocalizedMessage.ERROR_WRONG_USAGE, "%usage%", "/" + label + " [world]");
            return true;
        }

        Player player = (Player) sender;
        World source = args.length == 0 ? player.getWorld() : plugin.getServer().getWorld(args[0]);
        if (source == null) {
            messages.send(sender, LocalizedMessage.ERROR_WORLD_NOT_EXISTING, "%w%", args[0]);
            return true;
        }
        Location location = player.getLocation();
        Destination destination;
        try {
            destination = Destination.from(location);
            configuration.saveSpawn(source.getName(), destination);
        } catch (IOException | IllegalArgumentException e) {
            plugin.getLogger().warning("Could not save spawn.yml: " + e.getMessage());
            messages.send(sender, LocalizedMessage.ERROR_SAVE_FAILED);
            return true;
        }

        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        if (source.equals(location.getWorld())) {
            try {
                if (!source.setSpawnLocation(x, y, z)) {
                    plugin.getLogger().warning("HubThat spawn saved, but vanilla spawn was not updated for " + source.getName());
                }
            } catch (RuntimeException e) {
                plugin.getLogger().log(Level.WARNING, "HubThat spawn saved, but could not update vanilla spawn for " + source.getName(), e);
            }
        }
        messages.send(sender, LocalizedMessage.INFO_SPAWN_SET, "%dw%", source.getName(), "%cw%", destination.worldName,
                "%x%", String.valueOf(x), "%y%", String.valueOf(y), "%z%", String.valueOf(z));
        return true;
    }
}
