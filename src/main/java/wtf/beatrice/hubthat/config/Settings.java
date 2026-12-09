package wtf.beatrice.hubthat.config;

import org.bukkit.GameMode;
import org.bukkit.configuration.ConfigurationSection;

import java.io.IOException;

/** Validated runtime settings. Keys and defaults are only consulted at load time. */
public final class Settings {
    private static final String FILE = "config.yml";
    private static final GameMode[] MODES = {GameMode.SURVIVAL, GameMode.CREATIVE, GameMode.ADVENTURE, GameMode.SPECTATOR};

    public final int hubDelaySeconds;
    public final int spawnDelaySeconds;
    public final boolean worldChat;
    public final boolean checkForUpdates;
    public final boolean cancelOnMove;
    public final boolean setGameModeOnJoin;
    public final GameMode gameMode;
    public final boolean hubOnJoin;
    public final boolean notifyOnJoinTeleport;
    public final boolean hubOnRespawn;
    public final boolean handleRespawn;
    public final boolean multiverseBypass;
    public final boolean invisibilityFix;
    private final int gameModeId;

    Settings(ConfigurationSection yaml, ConfigurationSection defaults, boolean legacy) throws IOException {
        Values values = new Values(yaml, defaults, legacy);
        hubDelaySeconds = values.integer("hub.delay", null, Integer.MAX_VALUE);
        spawnDelaySeconds = values.integer("spawn.delay", null, Integer.MAX_VALUE);
        worldChat = values.bool("chat.limit-to-worlds-sharing-spawns", "global.world-related-chat");
        checkForUpdates = values.bool("update-checker.enable", "updates.update-notify");
        cancelOnMove = values.bool("movement-detection.enable", "global.move-detect");
        setGameModeOnJoin = values.bool("gamemode.set-on-join", "global.set-gamemode-on-join");
        gameModeId = values.integer("gamemode.mode", "global.gamemode", MODES.length - 1);
        gameMode = MODES[gameModeId];
        hubOnJoin = values.bool("teleportation.teleport-to-hub-on-join", "global.tp-hub-on-join");
        notifyOnJoinTeleport = values.bool("teleportation.send-tp-message-on-join", null);
        hubOnRespawn = values.bool("teleportation.teleport-to-hub-on-respawn", "global.tp-hub-on-respawn");
        handleRespawn = values.bool("teleportation.respawn-handler", "global.respawn-handler");
        multiverseBypass = values.bool("settings.multiverse-bypass", null);
        invisibilityFix = values.bool("settings.fix-invisible-after-tp", null);
    }

    public int gameModeId() {
        return gameModeId;
    }

    private static final class Values {
        private final ConfigurationSection yaml;
        private final ConfigurationSection defaults;
        private final boolean legacy;

        Values(ConfigurationSection yaml, ConfigurationSection defaults, boolean legacy) {
            this.yaml = yaml;
            this.defaults = defaults;
            this.legacy = legacy;
        }

        private Object value(String path, String alias) throws IOException {
            Object value = YamlValues.get(yaml, FILE, path);
            if (value == null && legacy && alias != null) value = YamlValues.get(yaml, FILE, alias);
            return value != null ? value : YamlValues.get(defaults, FILE, path);
        }

        private boolean bool(String path, String alias) throws IOException {
            Object value = value(path, alias);
            if (value instanceof Boolean) return (Boolean) value;
            throw YamlValues.invalid(FILE, path, "a boolean (true or false)");
        }

        private int integer(String path, String alias, int max) throws IOException {
            Object value = value(path, alias);
            if (value instanceof Integer && (int) value >= 0 && (int) value <= max) return (int) value;
            throw YamlValues.invalid(FILE, path, "an integer between 0 and " + max);
        }
    }
}
