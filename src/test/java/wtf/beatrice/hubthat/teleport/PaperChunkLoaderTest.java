package wtf.beatrice.hubthat.teleport;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static wtf.beatrice.hubthat.BukkitTestSupport.proxy;

class PaperChunkLoaderTest {
    @Test
    void preparesOnlyUnloadedChunksOnPaperAndFallsBackOnSpigot() {
        PaperChunkLoader loader = new PaperChunkLoader();
        CompletableFuture<Void> loading = new CompletableFuture<>();
        AtomicBoolean loaded = new AtomicBoolean();
        World world = proxy(World.class, (self, method, args) -> {
            switch (method.getName()) {
                case "isChunkLoaded":
                    assertArrayEquals(new Object[]{2, -1}, args);
                    return loaded.get();
                case "getChunkAtAsync":
                    assertArrayEquals(new Object[]{2, -1, true}, args);
                    return loading;
                default: throw new AssertionError(method);
            }
        });
        Location destination = new Location(world, 33, 70, -1);
        try {
            World.class.getMethod("getChunkAtAsync", int.class, int.class, boolean.class);
        } catch (NoSuchMethodException legacy) {
            assertNull(loader.prepare(destination));
            return;
        }
        assertSame(loading, loader.prepare(destination));
        loaded.set(true);
        assertNull(loader.prepare(destination));
    }
}
