package wtf.beatrice.hubthat.commands;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.PluginDescriptionFile;
import wtf.beatrice.hubthat.commands.hubthatcommands.HelpCommand;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;

import java.util.List;
import java.util.function.Consumer;

public final class HubThatCommand implements CommandExecutor {
    private final PluginDescriptionFile description;
    private final MessageUtils messages;
    private final Consumer<CommandSender> reload;

    public HubThatCommand(PluginDescriptionFile description, MessageUtils messages, Consumer<CommandSender> reload) {
        this.description = description;
        this.messages = messages;
        this.reload = reload;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            messages.send(sender, LocalizedMessage.INFO_PLUGIN_VERSION,
                    "%plugin%", description.getName(), "%version%", description.getVersion());
            List<String> authors = description.getAuthors();
            if (authors != null && !authors.isEmpty()) {
                messages.send(sender, LocalizedMessage.INFO_PLUGIN_CREDITS, "%authors%", String.join(", ", authors));
            }
            sender.sendMessage("");
            messages.send(sender, LocalizedMessage.INFO_PLUGIN_HELP_HINT, "%label%", label);
        } else if (args.length == 1 && args[0].equalsIgnoreCase("help")) {
            HelpCommand.show(sender, label, messages);
        } else if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reload.accept(sender);
        } else {
            messages.send(sender, LocalizedMessage.ERROR_WRONG_USAGE, "%usage%", "/" + label + " [help|reload]");
        }
        return true;
    }
}
