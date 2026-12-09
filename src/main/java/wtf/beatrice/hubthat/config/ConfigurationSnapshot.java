package wtf.beatrice.hubthat.config;

import wtf.beatrice.hubthat.utils.LocalizedMessage;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ConfigurationSnapshot {
    private final Settings settings;
    private final Map<LocalizedMessage, String> messages;
    private final Destination hub;
    private final Map<String, Destination> spawns;

    ConfigurationSnapshot(Settings settings, Map<LocalizedMessage, String> messages, Destination hub, Map<String, Destination> spawns) {
        this.settings = settings;
        this.messages = Collections.unmodifiableMap(new EnumMap<>(messages));
        this.hub = hub;
        this.spawns = Collections.unmodifiableMap(new LinkedHashMap<>(spawns));
    }

    public Settings settings() { return settings; }
    public String message(LocalizedMessage message) { return messages.get(message); }
    public Destination hub() { return hub; }
    public Destination spawn(String worldName) { return spawns.get(worldName); }

    public String chatWorld(String worldName) {
        Destination spawn = spawn(worldName);
        return spawn == null ? worldName : spawn.worldName;
    }

    ConfigurationSnapshot withHub(Destination newHub) {
        return new ConfigurationSnapshot(settings, messages, newHub, spawns);
    }

    ConfigurationSnapshot withSpawns(Map<String, Destination> newSpawns) {
        return new ConfigurationSnapshot(settings, messages, hub, newSpawns);
    }
}
