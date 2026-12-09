package wtf.beatrice.hubthat.listeners;

import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import wtf.beatrice.hubthat.config.ConfigurationSnapshot;
import wtf.beatrice.hubthat.config.ConfigurationStore;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class PlayerChatListener implements Listener {
    private final ConfigurationStore configuration;
    private final ConcurrentMap<UUID, String> worlds = new ConcurrentHashMap<>();

    public PlayerChatListener(Server server, ConfigurationStore configuration) {
        this.configuration = configuration;
        for (Player player : server.getOnlinePlayers()) track(player);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        track(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        track(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        worlds.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        ConfigurationSnapshot snapshot = configuration.snapshot();
        if (!snapshot.settings().worldChat) return;

        String senderWorld = worlds.get(event.getPlayer().getUniqueId());
        if (senderWorld == null) {
            event.setCancelled(true);
            return;
        }
        String group = snapshot.chatWorld(senderWorld);
        try {
            event.getRecipients().removeIf(player -> {
                String world = worlds.get(player.getUniqueId());
                return world == null || !group.equalsIgnoreCase(snapshot.chatWorld(world));
            });
        } catch (UnsupportedOperationException ignored) {
            // Some plugins can supply immutable recipients, so don't send an unfiltered message
            event.setCancelled(true);
        }
    }

    private void track(Player player) {
        worlds.put(player.getUniqueId(), player.getWorld().getName());
    }
}
