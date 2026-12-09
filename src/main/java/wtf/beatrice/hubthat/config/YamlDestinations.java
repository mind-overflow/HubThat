package wtf.beatrice.hubthat.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

final class YamlDestinations {
    private static final String HUB = "hub.yml";
    private static final String SPAWN = "spawn.yml";
    private static final String[] FIELDS = {"world", "x", "y", "z", "yaw", "pitch"};

    private YamlDestinations() {}

    static Destination readHub(YamlConfiguration yaml) throws IOException {
        ConfigurationSection hub = YamlValues.section(yaml, HUB, "hub", "hub");
        if (hub == null) return null;
        Object worldValue = hub.get("world");
        if (worldValue == null || "__UNSET__".equals(worldValue)
                || (worldValue instanceof String && ((String) worldValue).trim().isEmpty())) return null;
        String world = worldName(worldValue, HUB, "hub.world");
        return new Destination(world, coordinate(hub.get("x"), HUB, "hub.x"), coordinate(hub.get("y"), HUB, "hub.y"),
                coordinate(hub.get("z"), HUB, "hub.z"), angle(hub.get("yaw"), HUB, "hub.yaw"), angle(hub.get("pitch"), HUB, "hub.pitch"));
    }

    static Map<String, Destination> readSpawns(YamlConfiguration yaml) throws IOException {
        Map<String, Map<String, Object>> columns = columns(yaml);
        Map<String, Object> worlds = columns.get("world");
        Map<String, Destination> spawns = new LinkedHashMap<>();
        // spawn.world is authoritative; coordinates without a world do not define a spawn.
        for (String source : worlds.keySet()) {
            if (source.trim().isEmpty()) throw YamlValues.invalid(SPAWN, "spawn.world", "a map with non-empty world names");
            String world = worldName(worlds.get(source), SPAWN, "spawn.world." + source);
            spawns.put(source, new Destination(world,
                    coordinate(columns.get("x").get(source), SPAWN, "spawn.x." + source),
                    coordinate(columns.get("y").get(source), SPAWN, "spawn.y." + source),
                    coordinate(columns.get("z").get(source), SPAWN, "spawn.z." + source),
                    angle(columns.get("yaw").get(source), SPAWN, "spawn.yaw." + source),
                    angle(columns.get("pitch").get(source), SPAWN, "spawn.pitch." + source)));
        }
        return spawns;
    }

    static void putHub(YamlConfiguration yaml, Destination destination) {
        if ("__UNSET__".equals(destination.worldName)) throw new IllegalArgumentException("__UNSET__ is reserved for an unset hub");
        Object[] values = values(destination);
        for (int i = 0; i < FIELDS.length; i++) yaml.set("hub." + FIELDS[i], values[i]);
    }

    static void putSpawn(YamlConfiguration yaml, String source, Destination destination) throws IOException {
        Map<String, Map<String, Object>> columns = columns(yaml);
        ConfigurationSection spawn = yaml.getConfigurationSection("spawn");
        if (spawn == null) spawn = yaml.createSection("spawn");
        Object[] values = values(destination);
        for (int i = 0; i < FIELDS.length; i++) {
            String field = FIELDS[i];
            Map<String, Object> column = columns.get(field);
            column.put(source, values[i]);
            // Keep the existing columns; emit dotted world names as literal keys.
            spawn.createSection(field, column);
        }
    }

    private static Object[] values(Destination destination) {
        return new Object[]{destination.worldName, destination.x, destination.y, destination.z,
                (double) destination.yaw, (double) destination.pitch};
    }

    private static Map<String, Map<String, Object>> columns(YamlConfiguration yaml) throws IOException {
        ConfigurationSection spawn = YamlValues.section(yaml, SPAWN, "spawn", "spawn");
        Map<String, Map<String, Object>> columns = new LinkedHashMap<>();
        for (String field : FIELDS) {
            Map<String, Object> column = new LinkedHashMap<>();
            if (spawn != null) {
                ConfigurationSection section = YamlValues.section(spawn, SPAWN, field, "spawn." + field);
                if (section != null) flatten(section, column, "", "spawn." + field);
            }
            columns.put(field, column);
        }
        return columns;
    }

    private static void flatten(ConfigurationSection section, Map<String, Object> output, String prefix, String path) throws IOException {
        for (Map.Entry<String, Object> entry : section.getValues(false).entrySet()) {
            String name = prefix + entry.getKey();
            Object value = entry.getValue();
            if (value instanceof ConfigurationSection) {
                // Older versions turned dots in world names into nested YAML sections.
                flatten((ConfigurationSection) value, output, name + ".", path);
            } else if (output.putIfAbsent(name, value) != null) {
                throw new IOException(SPAWN + ": duplicate world '" + name + "' in '" + path + "'");
            }
        }
    }

    private static String worldName(Object value, String file, String path) throws IOException {
        if (value instanceof String && !((String) value).trim().isEmpty()) return (String) value;
        throw YamlValues.invalid(file, path, "a non-empty world name");
    }

    private static double coordinate(Object value, String file, String path) throws IOException {
        if (value instanceof Number) {
            double number = ((Number) value).doubleValue();
            if (Double.isFinite(number)) return number;
        }
        throw YamlValues.invalid(file, path, "a finite number");
    }

    private static float angle(Object value, String file, String path) throws IOException {
        if (value == null) return 0;
        float angle = (float) coordinate(value, file, path);
        if (!Float.isFinite(angle)) throw YamlValues.invalid(file, path, "a finite angle representable as a float");
        return angle;
    }
}
