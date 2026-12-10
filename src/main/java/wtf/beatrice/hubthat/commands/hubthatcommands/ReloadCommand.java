package wtf.beatrice.hubthat.commands.hubthatcommands;

import org.bukkit.command.CommandSender;
import wtf.beatrice.hubthat.HubThat;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.Permissions;

import java.io.IOException;

public final class ReloadCommand {
    private ReloadCommand() {}

    public static void reloadCommand(CommandSender sender, HubThat plugin, MessageUtils messages) {
        if (!sender.hasPermission(Permissions.RELOAD_CONFIG.permission)) {
            messages.send(sender, LocalizedMessage.NO_PERMISSION, "%permission%", Permissions.RELOAD_CONFIG.permission);
            return;
        }
        try {
            plugin.reloadSettings();
        } catch (IOException e) {
            plugin.getLogger().warning("Configuration reload rejected: " + e.getMessage());
            messages.send(sender, LocalizedMessage.ERROR_RELOAD_FAILED);
            return;
        }
        messages.send(sender, LocalizedMessage.INFO_CONFIG_RELOADED);
    }
}
