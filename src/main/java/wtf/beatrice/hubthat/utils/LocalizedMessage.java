package wtf.beatrice.hubthat.utils;

public enum LocalizedMessage
{


    NO_PERMISSION("error.no-permission"),

    WARNING_TELEPORTATION_CANCELLED("warning.teleportation-cancelled"),

    ERROR_ALREADY_TELEPORTING("error.already-teleporting"),

    ERROR_TELEPORT_FAILED("error.teleport-failed"),

    ERROR_TELEPORT_CHUNK_TIMEOUT("error.teleport-chunk-timeout"),

    ERROR_SAVE_FAILED("error.save-failed"),

    ERROR_RELOAD_FAILED("error.reload-failed"),

    ERROR_HUB_NOT_SET("error.hub-not-set"),

    ERROR_SPAWN_NOT_SET("error.spawn-not-set"),

    ERROR_WORLD_NOT_EXISTING("error.unknown-world"),

    ERROR_WRONG_USAGE("error.wrong-usage"),

    ERROR_CONSOLE_ACCESS_BLOCKED("error.console-access-blocked"),

    ERROR_PLAYER_OFFLINE("error.player-offline"),

    INFO_HUB_TELEPORTED("info.hub.teleported"),

    INFO_HUB_TELEPORTED_OTHER("info.hub.teleported-other"),

    INFO_SPAWN_TELEPORTED("info.spawn.teleported"),

    INFO_SPAWN_TELEPORTED_OTHER("info.spawn.teleported-other"),

    INFO_WORLDTP_TELEPORTED("info.worldtp.teleported"),

    INFO_TELEPORT_DELAY("info.global.teleport-delay"),

    INFO_HUB_SET("info.hub.set"),

    INFO_SPAWN_SET("info.spawn.set"),

    INFO_WORLDS_LIST("info.worlds-list"),
    INFO_WORLDS_ROW("info.world-list.row", false),
    INFO_WORLDS_SEPARATOR("info.world-list.separator", false),
    INFO_WORLD_TYPE_UNKNOWN("info.world-list.unknown-type", false),
    INFO_DIFFICULTY_PEACEFUL("info.world-list.difficulty.peaceful", false),
    INFO_DIFFICULTY_EASY("info.world-list.difficulty.easy", false),
    INFO_DIFFICULTY_NORMAL("info.world-list.difficulty.normal", false),
    INFO_DIFFICULTY_HARD("info.world-list.difficulty.hard", false),
    INFO_ENVIRONMENT_NORMAL("info.world-list.environment.normal", false),
    INFO_ENVIRONMENT_NETHER("info.world-list.environment.nether", false),
    INFO_ENVIRONMENT_END("info.world-list.environment.end", false),

    INFO_PLUGIN_VERSION("info.plugin.version", false),
    INFO_PLUGIN_CREDITS("info.plugin.credits", false),
    INFO_PLUGIN_HELP_HINT("info.plugin.help-hint", false),
    INFO_CONFIG_RELOADED("info.plugin.reloaded", false),

    INFO_HELP_TITLE("info.help.title", false),
    INFO_HELP_INFO("info.help.info", false),
    INFO_HELP_HELP("info.help.help", false),
    INFO_HELP_RELOAD("info.help.reload", false),
    INFO_HELP_HUB("info.help.hub", false),
    INFO_HELP_SPAWN("info.help.spawn", false),
    INFO_HELP_SET_HUB("info.help.sethub", false),
    INFO_HELP_SET_SPAWN("info.help.setspawn", false),
    INFO_HELP_WORLD_LIST("info.help.worldlist", false),
    INFO_HELP_WORLD_TP("info.help.worldtp", false),

    INFO_UPDATE_AVAILABLE("info.update-available"),
    INFO_PREFIX("info.global.prefix", false);

    public final String path;
    private final boolean prefixed;

    LocalizedMessage(String path) {
        this(path, true);
    }

    LocalizedMessage(String path, boolean prefixed) {
        this.path = path;
        this.prefixed = prefixed;
    }

    public boolean usesPrefix() {
        return prefixed;
    }

}
