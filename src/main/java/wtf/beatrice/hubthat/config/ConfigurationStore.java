package wtf.beatrice.hubthat.config;

import org.bukkit.ChatColor;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import wtf.beatrice.hubthat.utils.LocalizedMessage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/** All writes run on the server thread. Readers only see complete, immutable snapshots. */
public final class ConfigurationStore {
    private static final String CONFIG = "config.yml";
    private static final String LANG = "lang.yml";
    private static final String HUB = "hub.yml";
    private static final String SPAWN = "spawn.yml";
    private static final Map<LocalizedMessage, String> LEGACY_MESSAGES = legacyMessages();

    private final Path directory;
    private volatile ConfigurationSnapshot current;
    private byte[] hubBytes;
    private byte[] spawnBytes;

    public ConfigurationStore(Path directory) {
        this.directory = directory;
    }

    public ConfigurationSnapshot snapshot() {
        return Objects.requireNonNull(current, "Configuration not loaded");
    }

    public void reload() throws IOException {
        Files.createDirectories(directory);
        Document config = read(CONFIG);
        Document lang = read(LANG);
        Document hub = read(HUB);
        Document spawn = read(SPAWN);

        YamlConfiguration defaults = parse(CONFIG, config.defaults);
        YamlConfiguration defaultLang = parse(LANG, lang.defaults);
        boolean legacy = config.yaml.get("global.VERSION") != null;
        Settings settings = new Settings(config.yaml, defaults, legacy);
        Map<LocalizedMessage, String> messages = messages(lang, defaultLang, legacy ? config.yaml : null);
        Destination hubLocation = YamlDestinations.readHub(hub.yaml);
        Map<String, Destination> spawns = YamlDestinations.readSpawns(spawn.yaml);
        ConfigurationSnapshot next = new ConfigurationSnapshot(settings, colorized(messages), hubLocation, spawns);

        if (lang.missing && legacy) {
            // Make inherited translations editable without renaming or rewriting the legacy YAML.
            messages.forEach((key, text) -> lang.yaml.set(key.path, text));
            write(LANG, serialize(LANG, lang.yaml), null);
        } else {
            createIfMissing(lang);
        }
        createIfMissing(config);
        createIfMissing(hub);
        createIfMissing(spawn);
        hubBytes = hub.bytes;
        spawnBytes = spawn.bytes;
        current = next;
    }

    public void saveHub(Destination destination) throws IOException {
        ConfigurationSnapshot active = snapshot();
        YamlConfiguration yaml = parse(HUB, hubBytes);
        YamlDestinations.putHub(yaml, destination);
        byte[] replacement = serialize(HUB, yaml);
        write(HUB, replacement, hubBytes);
        hubBytes = replacement;
        current = active.withHub(destination);
    }

    public void saveSpawn(String world, Destination destination) throws IOException {
        ConfigurationSnapshot active = snapshot();
        YamlConfiguration yaml = parse(SPAWN, spawnBytes);
        YamlDestinations.putSpawn(yaml, world, destination);
        Map<String, Destination> spawns = YamlDestinations.readSpawns(yaml);
        byte[] replacement = serialize(SPAWN, yaml);
        write(SPAWN, replacement, spawnBytes);
        spawnBytes = replacement;
        current = active.withSpawns(spawns);
    }

    private Document read(String name) throws IOException {
        byte[] defaults = resource(name);
        byte[] bytes = readExisting(directory.resolve(name));
        return new Document(name, defaults, bytes);
    }

    private static byte[] readExisting(Path path) throws IOException {
        try {
            return Files.readAllBytes(path);
        } catch (NoSuchFileException missing) {
            return null;
        }
    }

    private void createIfMissing(Document document) throws IOException {
        if (document.missing) write(document.name, document.bytes, null);
    }

    private void write(String name, byte[] bytes, byte[] expected) throws IOException {
        Path target = directory.resolve(name);
        Path temp = Files.createTempFile(directory, name + ".", ".tmp");
        try {
            try (FileChannel output = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) output.write(buffer);
                output.force(true);
            }
            if (Files.isSymbolicLink(target)) throw new IOException(name + ": cannot replace a symbolic link");
            if (!Arrays.equals(expected, readExisting(target))) {
                throw new IOException(name + " changed on disk; run /hubthat reload before saving");
            }
            // No in-place overwrite or non-atomic fallback if the filesystem rejects the move.
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static YamlConfiguration parse(String file, byte[] bytes) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        if (SPAWN.equals(file)) yaml.options().pathSeparator('\0');
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8.newDecoder())) {
            yaml.load(reader);
            return yaml;
        } catch (InvalidConfigurationException | RuntimeException e) {
            throw new IOException(file + ": " + e.getMessage(), e);
        }
    }

    private static byte[] serialize(String file, YamlConfiguration yaml) throws IOException {
        try {
            return yaml.saveToString().getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException e) {
            throw new IOException("Could not serialize " + file + ": " + e.getMessage(), e);
        }
    }

    private static byte[] resource(String name) throws IOException {
        try (InputStream input = ConfigurationStore.class.getResourceAsStream("/" + name)) {
            if (input == null) throw new IOException("Missing bundled " + name);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int count; (count = input.read(buffer)) != -1; ) bytes.write(buffer, 0, count);
            return bytes.toByteArray();
        }
    }

    private static Map<LocalizedMessage, String> messages(Document lang, YamlConfiguration defaults, YamlConfiguration legacy) throws IOException {
        Map<LocalizedMessage, String> result = new EnumMap<>(LocalizedMessage.class);
        for (LocalizedMessage key : LocalizedMessage.values()) {
            Object text = lang.missing ? null : YamlValues.get(lang.yaml, LANG, key.path);
            String origin = LANG;
            String path = key.path;
            if (text == null && legacy != null && LEGACY_MESSAGES.containsKey(key)) {
                String alias = LEGACY_MESSAGES.get(key);
                text = YamlValues.get(legacy, CONFIG, alias);
                if (text != null) {
                    origin = CONFIG;
                    path = alias;
                }
            }
            if (text == null) text = YamlValues.get(defaults, LANG, key.path);
            result.put(key, YamlValues.text(text, origin, path));
        }
        return result;
    }

    private static Map<LocalizedMessage, String> colorized(Map<LocalizedMessage, String> messages) {
        String prefix = messages.get(LocalizedMessage.INFO_PREFIX);
        Map<LocalizedMessage, String> rendered = new EnumMap<>(LocalizedMessage.class);
        messages.forEach((key, text) -> rendered.put(key, ChatColor.translateAlternateColorCodes('&',
                key == LocalizedMessage.INFO_PREFIX ? prefix : prefix + text)));
        return rendered;
    }

    private static Map<LocalizedMessage, String> legacyMessages() {
        Map<LocalizedMessage, String> paths = new EnumMap<>(LocalizedMessage.class);
        paths.put(LocalizedMessage.ERROR_ALREADY_TELEPORTING, "global.ALREADY-TELEPORTING");
        paths.put(LocalizedMessage.ERROR_HUB_NOT_SET, "hub.HUB_NOT_SET");
        paths.put(LocalizedMessage.ERROR_SPAWN_NOT_SET, "spawn.SPAWN_NOT_SET");
        paths.put(LocalizedMessage.ERROR_WORLD_NOT_EXISTING, "worldtp.UNKNOWN_WORLD");
        paths.put(LocalizedMessage.WARNING_TELEPORTATION_CANCELLED, "global.MOVED");
        paths.put(LocalizedMessage.INFO_HUB_TELEPORTED, "hub.TELEPORTED");
        paths.put(LocalizedMessage.INFO_SPAWN_TELEPORTED, "spawn.TELEPORTED");
        paths.put(LocalizedMessage.INFO_WORLDTP_TELEPORTED, "worldtp.TELEPORTED");
        return paths;
    }

    private static final class Document {
        final String name;
        final byte[] defaults;
        final byte[] bytes;
        final boolean missing;
        final YamlConfiguration yaml;

        Document(String name, byte[] defaults, byte[] existing) throws IOException {
            this.name = name;
            this.defaults = defaults;
            this.missing = existing == null;
            this.bytes = missing ? defaults : existing;
            this.yaml = parse(name, bytes);
        }
    }
}
