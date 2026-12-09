package wtf.beatrice.hubthat.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;
import wtf.beatrice.hubthat.config.ConfigurationStore;
import wtf.beatrice.hubthat.config.Settings;
import wtf.beatrice.hubthat.teleport.TeleportService;

public final class PlayerRespawnListener implements Listener {
    private final ConfigurationStore configuration;
    private final TeleportService teleports;

    public PlayerRespawnListener(ConfigurationStore configuration, TeleportService teleports) {
        this.configuration = configuration;
        this.teleports = teleports;
    }

    @EventHandler
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Settings settings = configuration.snapshot().settings();
        if (!settings.handleRespawn) return;

        long deferTicks = settings.multiverseBypass ? 6L : 1L;
        teleports.respawned(event.getPlayer(), settings.hubOnRespawn, deferTicks);
    }
}
