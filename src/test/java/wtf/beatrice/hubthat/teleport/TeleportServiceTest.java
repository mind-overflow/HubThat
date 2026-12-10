package wtf.beatrice.hubthat.teleport;

import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wtf.beatrice.hubthat.config.ConfigurationStore;
import wtf.beatrice.hubthat.config.Destination;
import wtf.beatrice.hubthat.utils.LocalizedMessage;
import wtf.beatrice.hubthat.utils.MessageUtils;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wtf.beatrice.hubthat.BukkitTestSupport.proxy;
import static wtf.beatrice.hubthat.teleport.TeleportService.CHUNK_TIMEOUT_TICKS;
import static wtf.beatrice.hubthat.teleport.TeleportService.Mode.FORCE;
import static wtf.beatrice.hubthat.teleport.TeleportService.Mode.NORMAL;
import static wtf.beatrice.hubthat.teleport.TeleportService.Mode.SKIP_DELAY;

class TeleportServiceTest {
    private static final long DEFAULT_DELAY_TICKS = 5 * 20;

    @TempDir Path directory;
    private final List<String> inbox = new ArrayList<>();
    private final TickScheduler scheduler = new TickScheduler();
    private final UUID worldId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private World world;
    private Player player;
    private MessageUtils messages;
    private TeleportService teleports;
    private Location destination;
    private int moves;
    private CompletableFuture<Void> nextChunk;

    @BeforeEach
    void setup() throws IOException {
        world = proxy(World.class, (self, method, args) -> {
            switch (method.getName()) {
                case "getName": return "lobby";
                case "getUID": return worldId;
                default: throw new AssertionError(method);
            }
        });
        player = proxy(Player.class, (self, method, args) -> {
            switch (method.getName()) {
                case "getUniqueId": return playerId;
                case "getName": return "Alex";
                case "isOnline": return true;
                case "isDead": return false;
                case "sendMessage": inbox.add((String) args[0]); return null;
                case "teleport":
                    assertTrue(scheduler.isPrimaryThread());
                    moves++;
                    destination = (Location) args[0];
                    return true;
                default: throw new AssertionError(method);
            }
        });
        Server server = proxy(Server.class, (self, method, args) -> {
            switch (method.getName()) {
                case "getScheduler": return scheduler.api;
                case "getWorld": return world;
                case "getPlayer": return player;
                case "isPrimaryThread": return scheduler.isPrimaryThread();
                default: throw new AssertionError(method);
            }
        });
        Logger logger = Logger.getAnonymousLogger();
        logger.setLevel(Level.OFF);
        Plugin plugin = proxy(Plugin.class, (self, method, args) -> {
            switch (method.getName()) {
                case "getServer": return server;
                case "getLogger": return logger;
                case "isEnabled": return true;
                default: throw new AssertionError(method);
            }
        });
        ConfigurationStore configuration = new ConfigurationStore(directory);
        configuration.reload();
        configuration.saveHub(new Destination("lobby", 4, 70, 5, 0, 0));
        messages = new MessageUtils(configuration);
        teleports = new TeleportService(plugin, configuration, messages, location -> nextChunk);
    }

    @Test
    void movementCancelsCountdownButDoesNotCancelChunkPreparation() {
        nextChunk = new CompletableFuture<>();
        teleports.hub(player, player, NORMAL);
        scheduler.advance(DEFAULT_DELAY_TICKS - 1);
        moveOneBlock();
        saw(LocalizedMessage.WARNING_TELEPORTATION_CANCELLED);
        assertEquals(0, scheduler.pending());

        inbox.clear();
        teleports.hub(player, player, NORMAL);
        scheduler.advance(DEFAULT_DELAY_TICKS);
        moveOneBlock();
        assertEquals(1, scheduler.pending());
        assertFalse(inbox.contains(messages.text(LocalizedMessage.WARNING_TELEPORTATION_CANCELLED)));
        nextChunk.complete(null);

        assertTeleportedOnce();
        assertEquals(0, scheduler.pending());
        scheduler.advance(CHUNK_TIMEOUT_TICKS);
        assertFalse(inbox.contains(messages.text(LocalizedMessage.ERROR_TELEPORT_CHUNK_TIMEOUT)));
    }

    @Test
    void timedOutChunkCannotMovePlayerOrConsumeAnImmediateRetry() {
        CompletableFuture<Void> late = nextChunk = new CompletableFuture<>();
        teleports.hub(player, player, SKIP_DELAY);
        scheduler.advance(CHUNK_TIMEOUT_TICKS - 1);
        assertTrue(inbox.isEmpty());
        scheduler.advance(1);
        saw(LocalizedMessage.ERROR_TELEPORT_CHUNK_TIMEOUT);
        assertEquals(0, moves);

        nextChunk = new CompletableFuture<>();
        teleports.hub(player, player, SKIP_DELAY);
        late.complete(null);
        assertEquals(0, moves);
        assertEquals(1, scheduler.pending());
        nextChunk.complete(null);
        assertTeleportedOnce();
    }

    @Test
    void forcedReplacementCancelsOldTimeoutAndIgnoresOldChunkFailure() {
        CompletableFuture<Void> replaced = nextChunk = new CompletableFuture<>();
        teleports.hub(player, player, SKIP_DELAY);
        scheduler.advance(1);
        nextChunk = new CompletableFuture<>();
        teleports.hub(player, player, FORCE);
        replaced.completeExceptionally(new IOException("stale chunk"));
        scheduler.advance(CHUNK_TIMEOUT_TICKS - 1);
        assertTrue(inbox.isEmpty());
        assertEquals(1, scheduler.pending());
        nextChunk.complete(null);
        assertTeleportedOnce();
    }

    @Test
    void completionFromAnotherThreadWaitsForServerThreadAndHonorsCancellation() {
        CompletableFuture<Void> loading = nextChunk = new CompletableFuture<>();
        teleports.hub(player, player, SKIP_DELAY);
        CompletableFuture.runAsync(() -> loading.complete(null)).join();
        assertEquals(0, moves);
        assertEquals(2, scheduler.pending());
        teleports.cancel(player);
        scheduler.advance(1);
        assertEquals(0, moves);
        assertEquals(0, scheduler.pending());
        assertTrue(inbox.isEmpty());
    }

    @Test
    void chunkFailureReleasesRequestAndSpigotFallbackWorksWithoutATimeout() {
        nextChunk = new CompletableFuture<>();
        teleports.hub(player, player, SKIP_DELAY);
        nextChunk.completeExceptionally(new IOException("chunk unavailable"));
        saw(LocalizedMessage.ERROR_TELEPORT_FAILED);
        assertEquals(0, scheduler.pending());
        assertEquals(0, moves);

        nextChunk = null; // No async preparation on Spigot or if the chunk is already loaded.
        teleports.hub(player, player, SKIP_DELAY);
        assertTeleportedOnce();
        assertEquals(0, scheduler.pending());
    }

    private void moveOneBlock() {
        teleports.moved(player, new Location(world, 0, 70, 0), new Location(world, 1, 70, 0));
    }

    private void saw(LocalizedMessage message) {
        assertTrue(inbox.contains(messages.text(message)), inbox::toString);
    }

    private void assertTeleportedOnce() {
        assertEquals(1, moves);
        assertEquals(new Location(world, 4, 70, 5), destination);
        saw(LocalizedMessage.INFO_HUB_TELEPORTED);
    }

    private static final class TickScheduler {
        private final Thread primary = Thread.currentThread();
        private final PriorityQueue<Task> tasks = new PriorityQueue<>(
                Comparator.comparingLong((Task task) -> task.tick).thenComparingInt(task -> task.order));
        private long tick;
        private int order;
        private final BukkitScheduler api = proxy(BukkitScheduler.class, (self, method, args) -> {
            long delay;
            switch (method.getName()) {
                case "runTask": delay = 1; break;
                case "runTaskLater": delay = (Long) args[2]; break;
                default: throw new AssertionError(method);
            }
            Task task = new Task(tick + delay, ++order, (Runnable) args[1]);
            tasks.add(task);
            return proxy(BukkitTask.class, (taskSelf, taskMethod, taskArgs) -> {
                if (!"cancel".equals(taskMethod.getName())) throw new AssertionError(taskMethod);
                tasks.remove(task);
                return null;
            });
        });

        private boolean isPrimaryThread() { return Thread.currentThread() == primary; }
        private int pending() { return tasks.size(); }

        private void advance(long ticks) {
            long limit = tick + ticks;
            while (!tasks.isEmpty() && tasks.peek().tick <= limit) {
                Task task = tasks.remove();
                tick = task.tick;
                task.action.run();
            }
            tick = limit;
        }

        private static final class Task {
            private final long tick;
            private final int order;
            private final Runnable action;

            private Task(long tick, int order, Runnable action) {
                this.tick = tick;
                this.order = order;
                this.action = action;
            }
        }
    }
}
