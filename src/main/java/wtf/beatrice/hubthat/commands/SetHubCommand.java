package wtf.beatrice.hubthat.commands;

import org.bukkit.Location;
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

public final class SetHubCommand implements CommandExecutor {
    private final HubThat plugin;
    private final ConfigurationStore configuration;
    private final MessageUtils messages;

    public SetHubCommand(HubThat plugin, ConfigurationStore configuration, MessageUtils messages) {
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
        if (!sender.hasPermission(Permissions.HUB_SET.permission)) {
            messages.send(sender, LocalizedMessage.NO_PERMISSION, "%permission%", Permissions.HUB_SET.permission);
            return true;
        }
        if (args.length != 0) {
            messages.send(sender, LocalizedMessage.ERROR_WRONG_USAGE, "%usage%", "/" + label);
            return true;
        }

        Location location = ((Player) sender).getLocation();
        Destination destination;
        try {
            destination = Destination.from(location);
            configuration.saveHub(destination);
        } catch (IOException | IllegalArgumentException e) {
            plugin.getLogger().warning("Could not save hub.yml: " + e.getMessage());
            messages.send(sender, LocalizedMessage.ERROR_SAVE_FAILED);
            return true;
        }
        messages.send(sender, LocalizedMessage.INFO_HUB_SET, "%w%", destination.worldName,
                "%x%", String.valueOf(location.getBlockX()), "%y%", String.valueOf(location.getBlockY()),
                "%z%", String.valueOf(location.getBlockZ()));
        return true;
    }
}
