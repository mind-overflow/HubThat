package wtf.beatrice.hubthat.config;

import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wtf.beatrice.hubthat.utils.LocalizedMessage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigurationStoreTest {
    @TempDir
    Path directory;

    @Test
    void createsDefaultsAndLoadsTypedSettingsWithoutRewritingExistingFiles() throws IOException {
        String partialConfig = "# personal settings\nhub:\n  delay: 0\ngamemode:\n  mode: 3\n";
        String partialLang = "info:\n  global:\n    prefix: '&a[My server] '\n  hub:\n    teleported: 'Café & friends'\n";
        write("config.yml", partialConfig);
        write("lang.yml", partialLang);

        ConfigurationStore store = load();
        ConfigurationSnapshot snapshot = store.snapshot();
        assertEquals(0, snapshot.settings().hubDelaySeconds);
        assertEquals(5, snapshot.settings().spawnDelaySeconds);
        assertEquals(GameMode.SPECTATOR, snapshot.settings().gameMode);
        assertTrue(snapshot.settings().cancelOnMove);
        assertEquals("§a[My server] Café & friends", snapshot.message(LocalizedMessage.INFO_HUB_TELEPORTED));
        assertTrue(snapshot.message(LocalizedMessage.ERROR_RELOAD_FAILED).contains("Reload failed"));
        assertNull(snapshot.hub());
        assertNull(snapshot.spawn("world"));
        assertTrue(Files.isRegularFile(directory.resolve("hub.yml")));
        assertTrue(Files.isRegularFile(directory.resolve("spawn.yml")));
        assertEquals(partialConfig, read("config.yml"));
        assertEquals(partialLang, read("lang.yml"));
    }

    @Test
    void invalidLastFilePreventsAllChangesFromBecomingActive() throws IOException {
        ConfigurationStore store = load();
        ConfigurationSnapshot old = store.snapshot();
        write("config.yml", "hub:\n  delay: 1\n");
        write("lang.yml", "info:\n  hub:\n    teleported: 'New message'\n");
        String malformed = "spawn: [not closed\n";
        write("spawn.yml", malformed);

        assertTrue(assertThrows(IOException.class, store::reload).getMessage().contains("spawn.yml"));
        assertSame(old, store.snapshot());
        assertEquals(malformed, read("spawn.yml"));

        write("spawn.yml", "");
        store.reload();
        assertEquals(1, store.snapshot().settings().hubDelaySeconds);
        assertTrue(store.snapshot().message(LocalizedMessage.INFO_HUB_TELEPORTED).endsWith("New message"));
        assertEquals(5, old.settings().hubDelaySeconds);
    }

    @Test
    void rejectsWrongTypesRangesAndYamlStructure() throws IOException {
        ConfigurationStore store = load();
        ConfigurationSnapshot old = store.snapshot();
        for (String config : new String[]{"hub: false\n", "hub: {delay: -1}\n", "hub: {delay: '5'}\n", "gamemode: {mode: 4}\n"}) {
            write("config.yml", config);
            assertTrue(assertThrows(IOException.class, store::reload).getMessage().contains("config.yml"));
            assertSame(old, store.snapshot());
        }
        write("config.yml", "");
        write("hub.yml", "hub: {world: world, x: .inf, y: 1, z: 2}\n");
        assertTrue(assertThrows(IOException.class, store::reload).getMessage().contains("hub.x"));
        assertSame(old, store.snapshot());
    }

    @Test
    void legacySettingsAndMessagesAreReadWithoutRenamingTheOriginal() throws IOException {
        String legacy = "global:\n  VERSION: 9\n  gamemode: 2\n  tp-hub-on-join: false\n"
                + "updates:\n  update-notify: false\nhub:\n  delay: 1\n  TELEPORTED: 'Legacy message'\n";
        write("config.yml", legacy);
        ConfigurationStore store = load();
        store.reload();
        assertEquals(GameMode.ADVENTURE, store.snapshot().settings().gameMode);
        assertFalse(store.snapshot().settings().hubOnJoin);
        assertFalse(store.snapshot().settings().checkForUpdates);
        assertEquals(1, store.snapshot().settings().hubDelaySeconds);
        assertTrue(store.snapshot().message(LocalizedMessage.INFO_HUB_TELEPORTED).endsWith("Legacy message"));
        assertEquals(legacy, read("config.yml"));
        assertFalse(Files.exists(directory.resolve("config.old")));

        write("lang.yml", "info:\n  hub:\n    teleported: 'Modern override'\n");
        store.reload();
        assertTrue(store.snapshot().message(LocalizedMessage.INFO_HUB_TELEPORTED).endsWith("Modern override"));
    }

    @Test
    void savingHubPersistsTheLocationAndDoesNotMutateThePreviousSnapshot() throws IOException {
        write("hub.yml", "hub: {world: __UNSET__}\ncustom: keep-me\n");
        ConfigurationStore store = load();
        ConfigurationSnapshot old = store.snapshot();
        Destination hub = new Destination("currently-unloaded", -2.25, 70, 32, 90, -15);
        store.saveHub(hub);

        assertNull(old.hub());
        assertSame(hub, store.snapshot().hub());
        assertTrue(read("hub.yml").contains("custom: keep-me"));
        Destination restored = load().snapshot().hub();
        assertEquals(hub.worldName, restored.worldName);
        assertEquals(hub.x, restored.x);
        assertEquals(hub.yaw, restored.yaw);
        assertEquals(hub.pitch, restored.pitch);
    }

    @Test
    void rejectsExternalEditsRatherThanOverwritingThemOrPublishingAnUnsavedLocation() throws IOException {
        ConfigurationStore store = load();
        ConfigurationSnapshot old = store.snapshot();
        String edit = "hub: {world: edited, x: 1, y: 20, z: 3}\n";
        write("hub.yml", edit);

        IOException error = assertThrows(IOException.class, () -> store.saveHub(new Destination("new", 0, 0, 0, 0, 0)));
        assertTrue(error.getMessage().contains("changed on disk"));
        assertSame(old, store.snapshot());
        assertEquals(edit, read("hub.yml"));
        try (Stream<Path> files = Files.list(directory)) {
            assertTrue(files.noneMatch(path -> path.toString().endsWith(".tmp")));
        }

        store.reload();
        assertEquals("edited", store.snapshot().hub().worldName);
    }

    @Test
    void readsLegacyDottedWorldsAndKeepsBothWorldsWhenSaving() throws IOException {
        write("spawn.yml", "spawn:\n  world: {arena: {pvp: hub}}\n  x: {arena: {pvp: 1}}\n"
                + "  y: {arena: {pvp: 64}}\n  z: {arena: {pvp: 3}}\nmetadata: keep-me\n");
        ConfigurationStore store = load();
        assertEquals("hub", store.snapshot().spawn("arena.pvp").worldName);
        assertEquals("unconfigured", store.snapshot().chatWorld("unconfigured"));
        assertEquals("hub", store.snapshot().chatWorld("arena.pvp"));

        store.saveSpawn("arena", new Destination("world", 8, 16, 24, 0, 0));
        store.saveSpawn("arena.pvp", new Destination("hub", 2, 64, 4, 90, 0));
        assertTrue(read("spawn.yml").contains("metadata: keep-me"));
        ConfigurationSnapshot loaded = load().snapshot();
        assertEquals("world", loaded.spawn("arena").worldName);
        assertEquals(8, loaded.spawn("arena").x);
        assertEquals("hub", loaded.spawn("arena.pvp").worldName);
        assertEquals(90, loaded.spawn("arena.pvp").yaw);
    }

    private ConfigurationStore load() throws IOException {
        ConfigurationStore store = new ConfigurationStore(directory);
        store.reload();
        return store;
    }

    private void write(String name, String content) throws IOException {
        Files.write(directory.resolve(name), content.getBytes(StandardCharsets.UTF_8));
    }

    private String read(String name) throws IOException {
        return new String(Files.readAllBytes(directory.resolve(name)), StandardCharsets.UTF_8);
    }
}
