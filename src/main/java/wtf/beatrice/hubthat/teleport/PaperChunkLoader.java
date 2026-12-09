package wtf.beatrice.hubthat.teleport;

import org.bukkit.Location;
import org.bukkit.World;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;

/** Uses Paper's optional API without linking the plugin against it. */
final class PaperChunkLoader {
    private final Method load = findMethod();

    /** Returns null when no async preparation is needed or supported. */
    CompletableFuture<?> prepare(Location destination) {
        if (load == null) return null;
        World world = destination.getWorld();
        int x = destination.getBlockX() >> 4;
        int z = destination.getBlockZ() >> 4;
        if (world.isChunkLoaded(x, z)) return null;
        try {
            return (CompletableFuture<?>) load.invoke(world, x, z, true);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("Cannot access Paper's async chunk loader", e);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Paper could not prepare the destination chunk", e.getCause());
        }
    }

    private static Method findMethod() {
        try {
            Method method = World.class.getMethod("getChunkAtAsync", int.class, int.class, boolean.class);
            return CompletableFuture.class.isAssignableFrom(method.getReturnType()) ? method : null;
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}
