package wtf.beatrice.hubthat.commands;

import org.bukkit.Difficulty;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldType;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.Permissions;

import java.util.Locale;

public final class WorldListCommand implements CommandExecutor {
    private final Server server;
    private final MessageUtils messages;

    public WorldListCommand(Server server, MessageUtils messages) {
        this.server = server;
        this.messages = messages;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(Permissions.WORLD_LIST.permission)) {
            messages.send(sender, LocalizedMessage.NO_PERMISSION, "%permission%", Permissions.WORLD_LIST.permission);
            return true;
        }
        if (args.length != 0) {
            messages.send(sender, LocalizedMessage.ERROR_WRONG_USAGE, "%usage%", "/" + label);
            return true;
        }

        messages.send(sender, LocalizedMessage.INFO_WORLDS_LIST);
        messages.send(sender, LocalizedMessage.INFO_WORLDS_SEPARATOR);
        int index = 0;
        for (World world : server.getWorlds()) {
            WorldType type = world.getWorldType();
            String typeName = type == null ? messages.text(LocalizedMessage.INFO_WORLD_TYPE_UNKNOWN)
                    : type.getName().toLowerCase(Locale.ROOT);
            messages.send(sender, LocalizedMessage.INFO_WORLDS_ROW,
                    "%index%", Integer.toString(++index), "%world%", world.getName(), "%type%", typeName,
                    "%players%", Integer.toString(world.getPlayers().size()),
                    "%difficulty%", difficulty(world.getDifficulty()), "%environment%", environment(world.getEnvironment()));
        }
        messages.send(sender, LocalizedMessage.INFO_WORLDS_SEPARATOR);
        return true;
    }

    private String difficulty(Difficulty value) {
        switch (value) {
            case PEACEFUL: return messages.text(LocalizedMessage.INFO_DIFFICULTY_PEACEFUL);
            case EASY: return messages.text(LocalizedMessage.INFO_DIFFICULTY_EASY);
            case NORMAL: return messages.text(LocalizedMessage.INFO_DIFFICULTY_NORMAL);
            case HARD: return messages.text(LocalizedMessage.INFO_DIFFICULTY_HARD);
            default: return value.name().toLowerCase(Locale.ROOT);
        }
    }

    private String environment(World.Environment value) {
        switch (value) {
            case NETHER: return messages.text(LocalizedMessage.INFO_ENVIRONMENT_NETHER);
            case THE_END: return messages.text(LocalizedMessage.INFO_ENVIRONMENT_END);
            case NORMAL: return messages.text(LocalizedMessage.INFO_ENVIRONMENT_NORMAL);
            default: return value.name().toLowerCase(Locale.ROOT);
        }
    }
}
