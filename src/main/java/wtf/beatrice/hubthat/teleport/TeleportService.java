package wtf.beatrice.hubthat.teleport;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import wtf.beatrice.hubthat.config.ConfigurationSnapshot;
import wtf.beatrice.hubthat.config.ConfigurationStore;
import wtf.beatrice.hubthat.config.Destination;
import wtf.beatrice.hubthat.config.Settings;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.logging.Level;

/** Resolves destinations and runs teleports. Call from the server thread. */
public final class TeleportService {
    public enum Mode { NORMAL, SKIP_DELAY, FORCE }

    private enum Kind { HUB, SPAWN, WORLD }

    static final long CHUNK_TIMEOUT_TICKS = 10L * 20;

    private final Plugin plugin;
    private final Server server;
    private final ConfigurationStore configuration;
    private final MessageUtils messages;
    private final TeleportQueue queue = new TeleportQueue();
    private final Function<Location, CompletableFuture<?>> prepareChunk;

    public TeleportService(Plugin plugin, ConfigurationStore configuration, MessageUtils messages) {
        this(plugin, configuration, messages, new PaperChunkLoader()::prepare);
    }

    TeleportService(Plugin plugin, ConfigurationStore configuration, MessageUtils messages,
                    Function<Location, CompletableFuture<?>> prepareChunk) {
        this.plugin = plugin;
        this.server = plugin.getServer();
        this.configuration = configuration;
        this.messages = messages;
        this.prepareChunk = prepareChunk;
    }

    public void hub(CommandSender actor, Player player, Mode mode) {
        request(Kind.HUB, actor, player, null, mode, 0, true);
    }

    public void spawn(CommandSender actor, Player player, World world, Mode mode) {
        request(Kind.SPAWN, actor, player, world, mode, 0, true);
    }

    public void world(Player player, World world) {
        request(Kind.WORLD, player, player, world, Mode.SKIP_DELAY, 0, true);
    }

    public void joined(Player player, long deferTicks, boolean notify) {
        request(Kind.HUB, player, player, null, Mode.FORCE, deferTicks, notify);
    }

    public void respawned(Player player, boolean toHub, long deferTicks) {
        World source = toHub ? null : player.getWorld();
        request(toHub ? Kind.HUB : Kind.SPAWN, player, player, source, Mode.FORCE, deferTicks, true);
    }

    public void moved(Player player, Location from, Location to) {
        UUID playerId = player.getUniqueId();
        if (to == null || !queue.canCancelOnMove(playerId)) return;
        if (from.getBlockX() != to.getBlockX() || from.getBlockY() != to.getBlockY()
                || from.getBlockZ() != to.getBlockZ() || !Objects.equals(from.getWorld(), to.getWorld())) {
            queue.cancel(playerId);
            messages.send(player, LocalizedMessage.WARNING_TELEPORTATION_CANCELLED);
        }
    }

    public void cancel(Player player) {
        queue.cancel(player.getUniqueId());
    }

    public void cancelAll() {
        queue.clear();
    }

    private void request(Kind kind, CommandSender actor, Player player, World source, Mode mode, long deferTicks, boolean notify) {
        UUID playerId = player.getUniqueId();
        if (mode != Mode.FORCE && queue.hasPending(playerId)) {
            messages.send(actor, LocalizedMessage.ERROR_ALREADY_TELEPORTING);
            return;
        }
        ConfigurationSnapshot snapshot = configuration.snapshot();
        Location destination = resolve(kind, actor, source, notify, snapshot);
        if (destination == null) return;

        Settings settings = snapshot.settings();
        int delay = mode == Mode.NORMAL ? (kind == Kind.HUB ? settings.hubDelaySeconds : settings.spawnDelaySeconds) : 0;
        boolean cancelOnMove = delay > 0 && settings.cancelOnMove;
        TeleportQueue.Request request = queue.add(playerId, mode == Mode.FORCE, cancelOnMove);
        if (request == null) {
            messages.send(actor, LocalizedMessage.ERROR_ALREADY_TELEPORTING);
            return;
        }
        Operation operation = new Operation(request, kind, actor, player, source, destination, notify);
        long ticks = deferTicks + 20L * delay;
        if (ticks > 0) {
            try {
                BukkitTask task = server.getScheduler().runTaskLater(plugin, operation::start, ticks);
                queue.setTimer(request, task::cancel);
            } catch (RuntimeException error) {
                operation.complete(error);
                return;
            }
            if (delay > 0) {
                messages.send(actor, LocalizedMessage.INFO_TELEPORT_DELAY, "%delay%", Integer.toString(delay));
            }
        } else {
            operation.start();
        }
    }

    private Location resolve(Kind kind, CommandSender actor, World source, boolean notify, ConfigurationSnapshot snapshot) {
        if (kind == Kind.WORLD) return source.getSpawnLocation();
        boolean hub = kind == Kind.HUB;
        Destination destination = hub ? snapshot.hub() : snapshot.spawn(source.getName());
        if (destination == null) {
            if (notify) messages.send(actor, hub ? LocalizedMessage.ERROR_HUB_NOT_SET : LocalizedMessage.ERROR_SPAWN_NOT_SET);
            return null;
        }
        World world = server.getWorld(destination.worldName);
        if (world == null) {
            if (notify) messages.send(actor, LocalizedMessage.ERROR_WORLD_NOT_EXISTING, "%w%", destination.worldName);
            return null;
        }
        return destination.in(world);
    }

    private void onServerThread(Runnable task) {
        if (server.isPrimaryThread()) {
            task.run();
        } else if (plugin.isEnabled()) {
            try {
                server.getScheduler().runTask(plugin, task);
            } catch (IllegalPluginAccessException e) {
                if (plugin.isEnabled()) throw e;
            }
        }
    }

    private final class Operation {
        private final TeleportQueue.Request request;
        private final Kind kind;
        private final CommandSender actor;
        private final Player player;
        private final World source;
        private final Location destination;
        private final World destinationWorld;
        private final boolean notify;

        Operation(TeleportQueue.Request request, Kind kind, CommandSender actor, Player player, World source, Location destination, boolean notify) {
            this.request = request;
            this.kind = kind;
            this.actor = actor;
            this.player = player;
            this.source = source;
            this.destination = destination;
            this.destinationWorld = destination.getWorld();
            this.notify = notify;
        }

        void start() {
            if (!queue.beginPreparation(request)) return;
            if (!canTeleport() || !worldAvailable()) {
                complete(null);
                return;
            }
            CompletableFuture<?> preparation;
            try {
                preparation = prepareChunk.apply(destination);
                if (preparation != null) {
                    BukkitTask timeout = server.getScheduler().runTaskLater(plugin, this::timedOut, CHUNK_TIMEOUT_TICKS);
                    queue.setTimer(request, timeout::cancel);
                }
            } catch (RuntimeException error) {
                complete(error);
                return;
            }
            // Only prepare the chunk. A late future must never move the player or clear a newer request.
            if (preparation == null) complete(null);
            else preparation.whenComplete((chunk, error) -> onServerThread(() -> complete(error)));
        }

        private void timedOut() {
            complete(new TimeoutException("Destination chunk did not load within " + CHUNK_TIMEOUT_TICKS + " ticks"));
        }

        private void complete(Throwable error) {
            // Drop this request before handing control to Bukkit (which fires PlayerTeleportEvent).
            if (!queue.finish(request) || !canTeleport()) return;
            if (!worldAvailable()) {
                if (notifyActor()) messages.send(actor, LocalizedMessage.ERROR_WORLD_NOT_EXISTING, "%w%", destinationWorld.getName());
                return;
            }
            if (error instanceof TimeoutException) {
                if (notifyActor()) messages.send(actor, LocalizedMessage.ERROR_TELEPORT_CHUNK_TIMEOUT);
                plugin.getLogger().warning("Teleport for " + player.getName() + ": " + error.getMessage());
                return;
            }
            if (error != null) {
                fail(error);
                return;
            }
            boolean teleported;
            try {
                teleported = player.teleport(destination, TeleportCause.PLUGIN);
            } catch (RuntimeException exception) {
                fail(exception);
                return;
            }
            if (!teleported) {
                fail(null);
                return;
            }
            if (notify) announceSuccess();
            if (configuration.snapshot().settings().invisibilityFix) {
                player.getInventory().addItem(new ItemStack(Material.AIR, 1));
            }
        }

        private boolean canTeleport() {
            return player.isOnline() && !player.isDead() && server.getPlayer(player.getUniqueId()) == player;
        }

        private boolean worldAvailable() {
            return server.getWorld(destinationWorld.getUID()) == destinationWorld;
        }

        private boolean notifyActor() {
            return notify && (!(actor instanceof Player) || ((Player) actor).isOnline());
        }

        private void fail(Throwable error) {
            if (notifyActor()) messages.send(actor, LocalizedMessage.ERROR_TELEPORT_FAILED);
            if (error != null) plugin.getLogger().log(Level.WARNING, "Failed to teleport " + player.getName(), error);
        }

        private void announceSuccess() {
            boolean other = notifyActor() && (!(actor instanceof Player)
                    || !player.getUniqueId().equals(((Player) actor).getUniqueId()));
            switch (kind) {
                case HUB:
                    messages.send(player, LocalizedMessage.INFO_HUB_TELEPORTED);
                    if (other) messages.send(actor, LocalizedMessage.INFO_HUB_TELEPORTED_OTHER, "%player%", player.getName());
                    break;
                case SPAWN:
                    messages.send(player, LocalizedMessage.INFO_SPAWN_TELEPORTED);
                    if (other) messages.send(actor, LocalizedMessage.INFO_SPAWN_TELEPORTED_OTHER,
                            "%player%", player.getName(), "%world%", source.getName());
                    break;
                case WORLD:
                    messages.send(player, LocalizedMessage.INFO_WORLDTP_TELEPORTED,
                            "%w%", source.getName(), "%world%", source.getName());
                    break;
            }
        }
    }
}
