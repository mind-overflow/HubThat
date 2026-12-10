package wtf.beatrice.hubthat;

import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import wtf.beatrice.hubthat.commands.CommandCompletions;
import wtf.beatrice.hubthat.commands.HubThatCommand;
import wtf.beatrice.hubthat.commands.SetHubCommand;
import wtf.beatrice.hubthat.commands.SetSpawnCommand;
import wtf.beatrice.hubthat.commands.TeleportCommand;
import wtf.beatrice.hubthat.commands.WorldListCommand;
import wtf.beatrice.hubthat.commands.hubthatcommands.ReloadCommand;
import wtf.beatrice.hubthat.config.ConfigurationStore;
import wtf.beatrice.hubthat.config.Settings;
import wtf.beatrice.hubthat.listeners.PlayerChatListener;
import wtf.beatrice.hubthat.listeners.PlayerJoinListener;
import wtf.beatrice.hubthat.listeners.PlayerRespawnListener;
import wtf.beatrice.hubthat.listeners.TeleportLifecycleListener;
import wtf.beatrice.hubthat.teleport.TeleportService;
import wtf.beatrice.hubthat.update.UpdateChecker;
import wtf.beatrice.hubthat.utils.MessageUtils;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HubThat extends JavaPlugin {
    private static final int BSTATS_ID = 4810;
    public static Logger logger;
    private static HubThat instance;
    private ConfigurationStore configuration;
    private TeleportService teleports;
    private UpdateChecker updateChecker;
    private Metrics metrics;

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

        MessageUtils messages = new MessageUtils(configuration);
        updateChecker = new UpdateChecker(this, messages);
        teleports = new TeleportService(this, configuration, messages);
        TeleportCommand teleportCommand = new TeleportCommand(getServer(), teleports, messages);
        CommandCompletions completions = new CommandCompletions(getServer());

        registerCommand("hubthat", new HubThatCommand(getDescription(), messages,
                sender -> ReloadCommand.reloadCommand(sender, this, messages)), completions);
        registerCommand("hub", teleportCommand, completions);
        registerCommand("sethub", new SetHubCommand(this, configuration, messages), completions);
        registerCommand("spawn", teleportCommand, completions);
        registerCommand("setspawn", new SetSpawnCommand(this, configuration, messages), completions);
        registerCommand("worldlist", new WorldListCommand(getServer(), messages), completions);
        registerCommand("worldtp", teleportCommand, completions);

        plugins.registerEvents(new PlayerChatListener(getServer(), configuration), this);
        plugins.registerEvents(new PlayerJoinListener(this, configuration, teleports, updateChecker), this);
        plugins.registerEvents(new PlayerRespawnListener(configuration, teleports), this);
        plugins.registerEvents(new TeleportLifecycleListener(teleports), this);

        updateChecker.setEnabled(settings().checkForUpdates);
        try {
            setupMetrics();
        } catch (RuntimeException | LinkageError e) {
            stopMetrics();
            logger.log(Level.WARNING, "Could not initialize bStats metrics", e);
        }
        logger.info(getName() + " successfully loaded!");
    }

    @Override
    public void onDisable() {
        if (teleports != null) teleports.cancelAll();
        if (updateChecker != null) updateChecker.setEnabled(false);
        stopMetrics();
        getServer().getScheduler().cancelTasks(this);
        getLogger().info(getName() + " unloaded!");
    }

    public void reloadSettings() throws IOException {
        configuration.reload();
        updateChecker.setEnabled(settings().checkForUpdates);
    }

    private void registerCommand(String name, CommandExecutor executor, CommandCompletions completions) {
        PluginCommand command = getCommand(name);
        if (command == null) throw new IllegalStateException("Command missing from plugin.yml: " + name);
        command.setExecutor(executor);
        command.setTabCompleter(completions);
    }

    private Settings settings() {
        return configuration.snapshot().settings();
    }

    private void setupMetrics() {
        metrics = new Metrics(this, BSTATS_ID);
        metrics.addCustomChart(new SimplePie("respawn-handler", () -> String.valueOf(settings().handleRespawn)));
        metrics.addCustomChart(new SimplePie("world-related-chat", () -> String.valueOf(settings().worldChat)));
        metrics.addCustomChart(new SimplePie("update-notify", () -> String.valueOf(settings().checkForUpdates)));
        metrics.addCustomChart(new SimplePie("set-gamemode-on-join", () -> String.valueOf(settings().setGameModeOnJoin)));
        metrics.addCustomChart(new SimplePie("tp-hub-on-join", () -> String.valueOf(settings().hubOnJoin)));
        metrics.addCustomChart(new SimplePie("tp-hub-on-respawn", () -> String.valueOf(settings().hubOnRespawn)));
        metrics.addCustomChart(new SimplePie("multiverse-bypass", () -> String.valueOf(settings().multiverseBypass)));
        metrics.addCustomChart(new SimplePie("send-tp-message-on-join", () -> String.valueOf(settings().notifyOnJoinTeleport)));
        metrics.addCustomChart(new SimplePie("fix-invisible-after-tp", () -> String.valueOf(settings().invisibilityFix)));
        metrics.addCustomChart(new SimplePie("join-gamemode", () -> {
            Settings snapshot = settings();
            return snapshot.setGameModeOnJoin ? String.valueOf(snapshot.gameModeId()) : null;
        }));
    }

    private void stopMetrics() {
        if (metrics != null) {
            metrics.shutdown();
            metrics = null;
        }
    }

    public static HubThat getInstance() {
        return instance;
    }
}
