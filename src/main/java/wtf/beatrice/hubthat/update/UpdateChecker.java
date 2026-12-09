package wtf.beatrice.hubthat.update;

import org.bukkit.entity.Player;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.Permissions;

import java.io.IOException;

/** Runs network requests asynchronously. State and notifications belong to the server thread. */
public final class UpdateChecker {
    private static final long CHECK_INTERVAL_TICKS = 12L * 60 * 60 * 20;

    private final Plugin plugin;
    private final BukkitScheduler scheduler;
    private final MessageUtils messages;
    private final String installedVersion;
    private BukkitTask task;
    private long generation;
    private String availableTag;
    private boolean failed;

    public UpdateChecker(Plugin plugin, MessageUtils messages) {
        this.plugin = plugin;
        this.scheduler = plugin.getServer().getScheduler();
        this.messages = messages;
        this.installedVersion = plugin.getDescription().getVersion();
    }

    public void setEnabled(boolean enabled) {
        if (enabled == (task != null)) return;

        long token = ++generation;
        if (enabled) {
            task = scheduler.runTaskTimerAsynchronously(plugin, () -> check(token), 1L, CHECK_INTERVAL_TICKS);
        } else {
            task.cancel();
            task = null;
            availableTag = null;
            failed = false;
        }
    }

    public void playerMessage(Player player) {
        String tag = availableTag;
        if (tag != null && player.hasPermission(Permissions.GET_UPDATES_NOTIFICATIONS.permission)) {
            messages.send(player, LocalizedMessage.INFO_UPDATE_AVAILABLE, "%version%", tag, "%url%", GiteaReleases.releasePage(tag));
        }
    }

    private void check(long token) {
        String tag;
        try {
            tag = GiteaReleases.latestStableTag();
        } catch (IOException e) {
            onServerThread(() -> reportFailure(token, e));
            return;
        }
        onServerThread(() -> publish(token, tag));
    }

    private void onServerThread(Runnable result) {
        try {
            scheduler.runTask(plugin, result);
        } catch (IllegalPluginAccessException ignored) {
            // HubThat was disabled while the request was in flight.
        }
    }

    private void publish(long token, String tag) {
        if (token != generation) return;
        failed = false;
        if (!ReleaseVersion.isNewerStable(tag, installedVersion)) {
            availableTag = null;
        } else if (!tag.equals(availableTag)) {
            availableTag = tag;
            plugin.getLogger().info("HubThat " + tag + " is available: " + GiteaReleases.releasePage(tag));
            for (Player player : plugin.getServer().getOnlinePlayers()) playerMessage(player);
        }
    }

    private void reportFailure(long token, IOException error) {
        if (token != generation || failed) return;
        failed = true;
        plugin.getLogger().warning("Update check failed: " + error.getMessage());
    }
}
