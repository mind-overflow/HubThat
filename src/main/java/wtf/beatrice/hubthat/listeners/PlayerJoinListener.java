package wtf.beatrice.hubthat.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import wtf.beatrice.hubthat.HubThat;
import wtf.beatrice.hubthat.config.ConfigurationStore;
import wtf.beatrice.hubthat.config.Settings;
import wtf.beatrice.hubthat.teleport.TeleportService;
import wtf.beatrice.hubthat.utils.Debugger;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.metrics.UpdateChecker;

public final class PlayerJoinListener implements Listener {
    private final Debugger debugger = new Debugger(getClass().getName());
    private final HubThat plugin;
    private final ConfigurationStore configuration;
    private final TeleportService teleports;
    private final UpdateChecker updates;

    public PlayerJoinListener(HubThat plugin, ConfigurationStore configuration, TeleportService teleports, UpdateChecker updates) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.teleports = teleports;
        this.updates = updates;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Settings settings = configuration.snapshot().settings();
        if (player.getUniqueId().equals(debugger.authorUUID) || player.getName().equals(debugger.authorName)) {
            MessageUtils.sendColorizedMessage(player, "&7This server is running &3HubThat&7 v.&3" + plugin.getDescription().getVersion());
        }
        updates.playerMessage(player);

        if (settings.setGameModeOnJoin) {
            if (settings.multiverseBypass) {
                plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                    if (player.isOnline()) player.setGameMode(settings.gameMode);
                }, 10L);
            } else {
                player.setGameMode(settings.gameMode);
            }
        }
        if (settings.hubOnJoin) {
            long deferTicks = settings.multiverseBypass ? 11L : 1L;
            teleports.joined(player, deferTicks, settings.notifyOnJoinTeleport);
        }
    }
}
