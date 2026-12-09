package wtf.beatrice.hubthat.teleport;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import wtf.beatrice.hubthat.utils.ConfigEntry;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.files.FileUtils.FileType;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

import static wtf.beatrice.hubthat.utils.MessageUtils.sendLocalizedMessage;

/** Resolves destinations and runs teleports. Call from the server thread. */
public final class TeleportService {
    public enum Mode { NORMAL, SKIP_DELAY, FORCE }

    private enum Kind { HUB, SPAWN, WORLD }

    private final Plugin plugin;
    private final Server server;
    private final TeleportQueue queue = new TeleportQueue();
    private final PaperChunkLoader chunks = new PaperChunkLoader();

    public TeleportService(Plugin plugin) {
        this.plugin = plugin;
        this.server = plugin.getServer();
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
            sendLocalizedMessage(player, LocalizedMessage.WARNING_TELEPORTATION_CANCELLED);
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
            sendLocalizedMessage(actor, LocalizedMessage.ERROR_ALREADY_TELEPORTING);
            return;
        }
        Location destination = resolve(kind, actor, source, notify);
        if (destination == null) return;

        ConfigEntry delaySetting = kind == Kind.HUB ? ConfigEntry.HUB_DELAY : ConfigEntry.SPAWN_DELAY;
        int delay = mode == Mode.NORMAL ? Math.max(0, FileType.CONFIG_YAML.yaml.getInt(delaySetting.path)) : 0;
        boolean cancelOnMove = delay > 0 && FileType.CONFIG_YAML.yaml.getBoolean(ConfigEntry.MOVEMENT_DETECTION_ENABLED.path);
        TeleportQueue.Request request = queue.add(playerId, mode == Mode.FORCE, cancelOnMove);
        if (request == null) {
            sendLocalizedMessage(actor, LocalizedMessage.ERROR_ALREADY_TELEPORTING);
            return;
        }
        Operation operation = new Operation(request, kind, actor, player, source, destination, notify);
        long ticks = deferTicks + 20L * delay;
        if (ticks > 0) {
            try {
                BukkitTask task = server.getScheduler().runTaskLater(plugin, operation::start, ticks);
                request.cancelTimer = task::cancel;
            } catch (RuntimeException error) {
                operation.complete(error);
                return;
            }
            if (delay > 0) {
                sendLocalizedMessage(actor, LocalizedMessage.INFO_TELEPORT_DELAY, "%delay%", Integer.toString(delay));
            }
        } else {
            operation.start();
        }
    }

    private Location resolve(Kind kind, CommandSender actor, World source, boolean notify) {
        if (kind == Kind.WORLD) return source.getSpawnLocation();
        boolean hub = kind == Kind.HUB;
        YamlConfiguration yaml = (hub ? FileType.HUB_YAML : FileType.SPAWN_YAML).yaml;
        String prefix = hub ? "hub." : "spawn.";
        String suffix = hub ? "" : "." + source.getName();
        String worldName = yaml.getString(prefix + "world" + suffix);
        if (worldName == null || worldName.trim().isEmpty() || (hub && "__UNSET__".equals(worldName))) {
            if (notify) sendLocalizedMessage(actor, hub ? LocalizedMessage.ERROR_HUB_NOT_SET : LocalizedMessage.ERROR_SPAWN_NOT_SET);
            return null;
        }
        World world = server.getWorld(worldName);
        if (world == null) {
            if (notify) sendLocalizedMessage(actor, LocalizedMessage.ERROR_WORLD_NOT_EXISTING, "%w%", worldName);
            return null;
        }
        double x = yaml.getDouble(prefix + "x" + suffix, Double.NaN);
        double y = yaml.getDouble(prefix + "y" + suffix, Double.NaN);
        double z = yaml.getDouble(prefix + "z" + suffix, Double.NaN);
        float yaw = (float) yaml.getDouble(prefix + "yaw" + suffix);
        float pitch = (float) yaml.getDouble(prefix + "pitch" + suffix);
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            if (notify) sendLocalizedMessage(actor, LocalizedMessage.ERROR_TELEPORT_FAILED);
            plugin.getLogger().warning("Invalid " + (hub ? "hub" : "spawn for world " + source.getName()) + " coordinates");
            return null;
        }
        return new Location(world, x, y, z, yaw, pitch);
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
            if (!queue.isCurrent(request)) return;
            request.cancelTimer = null;
            if (!canTeleport() || !worldAvailable()) {
                complete(null);
                return;
            }
            CompletableFuture<?> preparation;
            try {
                preparation = chunks.prepare(destination);
            } catch (RuntimeException error) {
                complete(error);
                return;
            }
            // Prepare the chunk, not the teleport itself; a stale future must never move a player.
            if (preparation == null) complete(null);
            else preparation.whenComplete((chunk, error) -> onServerThread(() -> complete(error)));
        }

        private void complete(Throwable error) {
            // Drop this request before handing control to Bukkit (which fires PlayerTeleportEvent).
            if (!queue.finish(request) || !canTeleport()) return;
            if (!worldAvailable()) {
                if (notifyActor()) sendLocalizedMessage(actor, LocalizedMessage.ERROR_WORLD_NOT_EXISTING, "%w%", destinationWorld.getName());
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
            if (FileType.CONFIG_YAML.yaml.getBoolean(ConfigEntry.INVISIBILITY_FIX.path)) {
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
            if (notifyActor()) sendLocalizedMessage(actor, LocalizedMessage.ERROR_TELEPORT_FAILED);
            if (error != null) plugin.getLogger().log(Level.WARNING, "Failed to teleport " + player.getName(), error);
        }

        private void announceSuccess() {
            boolean other = notifyActor() && (!(actor instanceof Player)
                    || !player.getUniqueId().equals(((Player) actor).getUniqueId()));
            switch (kind) {
                case HUB:
                    sendLocalizedMessage(player, LocalizedMessage.INFO_HUB_TELEPORTED);
                    if (other) sendLocalizedMessage(actor, LocalizedMessage.INFO_HUB_TELEPORTED_OTHER, "%player%", player.getName());
                    break;
                case SPAWN:
                    sendLocalizedMessage(player, LocalizedMessage.INFO_SPAWN_TELEPORTED);
                    if (other) sendLocalizedMessage(actor, LocalizedMessage.INFO_SPAWN_TELEPORTED_OTHER,
                            "%player%", player.getName(), "%world%", source.getName());
                    break;
                case WORLD:
                    sendLocalizedMessage(player, LocalizedMessage.INFO_WORLDTP_TELEPORTED,
                            "%w%", source.getName(), "%world%", source.getName());
                    break;
            }
        }
    }
}
