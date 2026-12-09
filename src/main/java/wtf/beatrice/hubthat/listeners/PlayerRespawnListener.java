package wtf.beatrice.hubthat.listeners;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;
import wtf.beatrice.hubthat.teleport.TeleportService;
import wtf.beatrice.hubthat.utils.ConfigEntry;
import wtf.beatrice.hubthat.utils.files.FileUtils;

public final class PlayerRespawnListener implements Listener {
    private final TeleportService teleports;

    public PlayerRespawnListener(TeleportService teleports) {
        this.teleports = teleports;
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        YamlConfiguration config = FileUtils.FileType.CONFIG_YAML.yaml;
        if (!config.getBoolean(ConfigEntry.TELEPORTATION_RESPAWN_HANDLER.path)) return;

        boolean toHub = config.getBoolean(ConfigEntry.TELEPORTATION_TP_HUB_ON_RESPAWN.path);
        long deferTicks = config.getBoolean(ConfigEntry.MULTIVERSE_BYPASS.path) ? 6L : 1L;
        teleports.respawned(event.getPlayer(), toHub, deferTicks);
    }
}
