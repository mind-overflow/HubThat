package wtf.beatrice.hubthat;

import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import wtf.beatrice.hubthat.commands.HubThatCommand;
import wtf.beatrice.hubthat.commands.SetHubCommand;
import wtf.beatrice.hubthat.commands.SetSpawnCommand;
import wtf.beatrice.hubthat.commands.TeleportCommand;
import wtf.beatrice.hubthat.commands.WorldListCommand;
import wtf.beatrice.hubthat.completers.InfoCompleter;
import wtf.beatrice.hubthat.completers.SpawnCompleter;
import wtf.beatrice.hubthat.config.ConfigurationStore;
import wtf.beatrice.hubthat.config.Settings;
import wtf.beatrice.hubthat.listeners.PlayerChatListener;
import wtf.beatrice.hubthat.listeners.PlayerJoinListener;
import wtf.beatrice.hubthat.listeners.PlayerRespawnListener;
import wtf.beatrice.hubthat.listeners.TeleportLifecycleListener;
import wtf.beatrice.hubthat.teleport.TeleportService;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.metrics.Metrics;
import wtf.beatrice.hubthat.utils.metrics.UpdateChecker;

import java.io.IOException;
import java.util.logging.Logger;

public class HubThat extends JavaPlugin {
    public static Logger logger;
    private static HubThat instance;
    private ConfigurationStore configuration;
    private TeleportService teleports;
    private UpdateChecker updateChecker;

    public HubThat() {
        instance = this;
    }

    @Override
    public void onEnable() {
        logger = getLogger();
        configuration = new ConfigurationStore(getDataFolder().toPath());
        PluginManager plugins = getServer().getPluginManager();
        try {
            configuration.reload();
        } catch (IOException e) {
            logger.severe("Cannot enable HubThat: " + e.getMessage());
            plugins.disablePlugin(this);
            return;
        }

        updateChecker = new UpdateChecker(this);
        MessageUtils messages = new MessageUtils(configuration);
        teleports = new TeleportService(this, configuration, messages);
        TeleportCommand teleportCommand = new TeleportCommand(getServer(), teleports, messages);
        SpawnCompleter worlds = new SpawnCompleter();

        getCommand("hubthat").setExecutor(new HubThatCommand(this, messages));
        getCommand("hubthat").setTabCompleter(new InfoCompleter());
        getCommand("hub").setExecutor(teleportCommand);
        getCommand("sethub").setExecutor(new SetHubCommand(this, configuration, messages));
        getCommand("spawn").setExecutor(teleportCommand);
        getCommand("spawn").setTabCompleter(worlds);
        getCommand("setspawn").setExecutor(new SetSpawnCommand(this, configuration, messages));
        getCommand("setspawn").setTabCompleter(worlds);
        getCommand("worldlist").setExecutor(new WorldListCommand(this, messages));
        getCommand("worldtp").setExecutor(teleportCommand);
        getCommand("worldtp").setTabCompleter(worlds);

        plugins.registerEvents(new PlayerChatListener(getServer(), configuration), this);
        plugins.registerEvents(new PlayerJoinListener(this, configuration, teleports, updateChecker), this);
        plugins.registerEvents(new PlayerRespawnListener(configuration, teleports), this);
        plugins.registerEvents(new TeleportLifecycleListener(teleports), this);

        updateChecker.setEnabled(settings().checkForUpdates);
        setupMetrics();
        logger.info(getName() + " successfully loaded!");
    }

    @Override
    public void onDisable() {
        if (teleports != null) teleports.cancelAll();
        if (updateChecker != null) updateChecker.setEnabled(false);
        getServer().getScheduler().cancelTasks(this);
        getLogger().info(getName() + " unloaded!");
    }

    public void reloadSettings() throws IOException {
        configuration.reload();
        updateChecker.setEnabled(settings().checkForUpdates);
    }

    private Settings settings() {
        return configuration.snapshot().settings();
    }

    private void setupMetrics() {
        Metrics metrics = new Metrics(this);
        metrics.addCustomChart(new Metrics.SimplePie("respawn-handler", () -> String.valueOf(settings().handleRespawn)));
        metrics.addCustomChart(new Metrics.SimplePie("world-related-chat", () -> String.valueOf(settings().worldChat)));
        metrics.addCustomChart(new Metrics.SimplePie("update-notify", () -> String.valueOf(settings().checkForUpdates)));
        metrics.addCustomChart(new Metrics.SimplePie("set-gamemode-on-join", () -> String.valueOf(settings().setGameModeOnJoin)));
        metrics.addCustomChart(new Metrics.SimplePie("tp-hub-on-join", () -> String.valueOf(settings().hubOnJoin)));
        metrics.addCustomChart(new Metrics.SimplePie("tp-hub-on-respawn", () -> String.valueOf(settings().hubOnRespawn)));
        metrics.addCustomChart(new Metrics.SimplePie("multiverse-bypass", () -> String.valueOf(settings().multiverseBypass)));
        metrics.addCustomChart(new Metrics.SimplePie("send-tp-message-on-join", () -> String.valueOf(settings().notifyOnJoinTeleport)));
        metrics.addCustomChart(new Metrics.SimplePie("fix-invisible-after-tp", () -> String.valueOf(settings().invisibilityFix)));
        metrics.addCustomChart(new Metrics.SimplePie("join-gamemode", () -> {
            Settings snapshot = settings();
            return snapshot.setGameModeOnJoin ? String.valueOf(snapshot.gameModeId()) : null;
        }));
    }

    public static HubThat getInstance() {
        return instance;
    }
}
