package wtf.beatrice.hubthat.commands.hubthatcommands;

import org.bukkit.command.CommandSender;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.Permissions;

public final class HelpCommand {
    private static final LocalizedMessage[] LINES = {
            LocalizedMessage.INFO_HELP_TITLE,
            LocalizedMessage.INFO_HELP_INFO,
            LocalizedMessage.INFO_HELP_HELP,
            LocalizedMessage.INFO_HELP_RELOAD,
            LocalizedMessage.INFO_HELP_HUB,
            LocalizedMessage.INFO_HELP_SPAWN,
            LocalizedMessage.INFO_HELP_SET_HUB,
            LocalizedMessage.INFO_HELP_SET_SPAWN,
            LocalizedMessage.INFO_HELP_WORLD_LIST,
            LocalizedMessage.INFO_HELP_WORLD_TP
    };

    private HelpCommand() {}

    public static void show(CommandSender sender, String label, MessageUtils messages) {
        if (!sender.hasPermission(Permissions.HELP_MESSAGE.permission)) {
            messages.send(sender, LocalizedMessage.NO_PERMISSION, "%permission%", Permissions.HELP_MESSAGE.permission);
            return;
        }
        for (LocalizedMessage line : LINES) messages.send(sender, line, "%label%", label);
    }
}
