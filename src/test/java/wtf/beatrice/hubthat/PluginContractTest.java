package wtf.beatrice.hubthat;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginDescriptionFile;
import org.junit.jupiter.api.Test;
import wtf.beatrice.hubthat.utils.ConfigEntry;
import wtf.beatrice.hubthat.utils.LocalizedMessage;

import java.io.DataInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginContractTest {
    @Test
    void descriptorCanBeLoadedByBukkit18() throws Exception {
        try (Reader reader = resource("plugin.yml")) {
            PluginDescriptionFile description = new PluginDescriptionFile(reader);
            assertEquals("HubThat", description.getName());
            assertEquals(HubThat.class.getName(), description.getMain());
            assertEquals(System.getProperty("hubthat.version"), description.getVersion());
            assertEquals(new HashSet<>(Arrays.asList("hubthat", "hub", "sethub", "spawn", "setspawn", "worldlist", "worldtp")),
                    description.getCommands().keySet());
        }
        assertEquals("1.13", yaml("plugin.yml").getString("api-version"));
    }

    @Test
    void defaultConfigurationDefinesEverySettingUsedByThePlugin() throws Exception {
        YamlConfiguration config = yaml("config.yml");
        for (ConfigEntry entry : ConfigEntry.values()) {
            switch (entry) {
                case HUB_DELAY:
                case SPAWN_DELAY:
                case GAMEMODE:
                    assertTrue(config.isInt(entry.path), entry.path);
                    break;
                default:
                    assertTrue(config.isBoolean(entry.path), entry.path);
            }
        }
        assertEquals("__UNSET__", yaml("hub.yml").getString("hub.world"));
        assertTrue(yaml("spawn.yml").getKeys(false).isEmpty());
    }

    @Test
    void everyLocalizedMessageHasADefault() throws Exception {
        YamlConfiguration lang = yaml("lang.yml");
        for (LocalizedMessage message : LocalizedMessage.values()) {
            assertTrue(lang.isString(message.path), message.path);
        }
    }

    @Test
    void productionClassesHaveJava8Bytecode() throws Exception {
        Path classes = Paths.get(HubThat.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (Stream<Path> paths = Files.walk(classes)) {
            List<Path> classFiles = paths.filter(path -> path.toString().endsWith(".class")).collect(Collectors.toList());
            assertTrue(classFiles.contains(classes.resolve("wtf/beatrice/hubthat/HubThat.class")));
            for (Path classFile : classFiles) {
                try (DataInputStream bytes = new DataInputStream(Files.newInputStream(classFile))) {
                    assertEquals(0xCAFEBABE, bytes.readInt(), classFile.toString());
                    assertEquals(0, bytes.readUnsignedShort(), classFile.toString());
                    assertEquals(52, bytes.readUnsignedShort(), classFile.toString());
                }
            }
        }
    }

    private static YamlConfiguration yaml(String name) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        try (Reader reader = resource(name)) {
            yaml.load(reader);
        }
        return yaml;
    }

    private static Reader resource(String name) {
        InputStream stream = HubThat.class.getResourceAsStream("/" + name);
        assertNotNull(stream, name);
        return new InputStreamReader(stream, StandardCharsets.UTF_8);
    }
}
