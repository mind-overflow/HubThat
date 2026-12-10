package wtf.beatrice.hubthat.utils;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import wtf.beatrice.hubthat.config.ConfigurationStore;

public final class MessageUtils {
    private final ConfigurationStore configuration;

    public MessageUtils(ConfigurationStore configuration) {
        this.configuration = configuration;
    }

    public String text(LocalizedMessage message) {
        return configuration.snapshot().message(message);
    }

    public void send(CommandSender sender, LocalizedMessage message, String... replacements) {
        String text = text(message);
        for (int i = 0; i < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        sender.sendMessage(text);
    }

    public static void sendColorizedMessage(CommandSender sender, String message) {
        sender.sendMessage(ChatColor.translateAlternateColorCodes('&', message));
    }
}
