package wtf.beatrice.hubthat.config;

import org.bukkit.Location;
import org.bukkit.World;

/** A stored location; it does not depend on its world currently being loaded. */
public final class Destination {
    public final String worldName;
    public final double x;
    public final double y;
    public final double z;
    public final float yaw;
    public final float pitch;

    public Destination(String worldName, double x, double y, double z, float yaw, float pitch) {
        if (worldName == null || worldName.trim().isEmpty()) throw new IllegalArgumentException("Missing world name");
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IllegalArgumentException("Coordinates and angles must be finite");
        }
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = pitch;
    }

    public static Destination from(Location location) {
        World world = location.getWorld();
        if (world == null) throw new IllegalArgumentException("Missing world");
        return new Destination(world.getName(), location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    public Location in(World world) {
        return new Location(world, x, y, z, yaw, pitch);
    }
}
