package wtf.beatrice.hubthat.commands;

import org.bukkit.ChatColor;
import org.bukkit.Difficulty;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldType;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.PluginDescriptionFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wtf.beatrice.hubthat.config.ConfigurationStore;
import wtf.beatrice.hubthat.utils.MessageUtils;
import wtf.beatrice.hubthat.utils.Permissions;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wtf.beatrice.hubthat.BukkitTestSupport.command;
import static wtf.beatrice.hubthat.BukkitTestSupport.proxy;

class LocalizedCommandsTest {
    @TempDir Path directory;
    private final List<String> inbox = new ArrayList<>();
    private MessageUtils messages;

    @BeforeEach
    void setup() throws IOException {
        String partialLang = "error:\n  wrong-usage: 'Uso: %usage%'\n"
                + "info:\n  global:\n    prefix: '[HT] '\n"
                + "  plugin:\n    version: '%plugin% versione %version%'\n"
                + "  help:\n    title: '&aGuida'\n    help: 'Aiuto: /%label% help'\n"
                + "  worlds-list: 'Mondi:'\n  world-list:\n    unknown-type: 'sconosciuto'\n"
                + "    row: '%index% %world% (%type%): %players% %difficulty% %environment%'\n"
                + "    difficulty:\n      normal: '&enormale'\n    environment:\n      end: '&dFine'\n";
        Files.write(directory.resolve("lang.yml"), partialLang.getBytes(StandardCharsets.UTF_8));
        ConfigurationStore configuration = new ConfigurationStore(directory);
        configuration.reload();
        messages = new MessageUtils(configuration);
    }

    @Test
    void unknownSubcommandAndExtraArgumentsShowLocalizedUsageWithAlias() {
        AtomicInteger reloads = new AtomicInteger();
        HubThatCommand executor = new HubThatCommand(description(), messages, actor -> reloads.incrementAndGet());
        CommandSender sender = sender();
        for (String[] args : new String[][]{{"unknown"}, {"reload", "extra"}}) {
            assertTrue(executor.onCommand(sender, command("hubthat"), "ht", args));
        }
        assertEquals(Arrays.asList("[HT] Uso: /ht [help|reload]", "[HT] Uso: /ht [help|reload]"), inbox);
        assertEquals(0, reloads.get());
        assertTrue(executor.onCommand(sender, command("hubthat"), "ht", new String[]{"ReLoAd"}));
        assertEquals(1, reloads.get());
    }

    @Test
    void helpAndVersionUseCustomTranslationsAndFallBackForMissingLines() {
        HubThatCommand executor = new HubThatCommand(description(), messages, actor -> { throw new AssertionError("reload"); });
        CommandSender sender = sender(Permissions.HELP_MESSAGE);
        assertTrue(executor.onCommand(sender, command("hubthat"), "ht", new String[0]));
        assertEquals("HubThat versione 10.1", inbox.get(0));
        inbox.clear();
        assertTrue(executor.onCommand(sender, command("hubthat"), "ht", new String[]{"help"}));
        assertEquals("§aGuida", inbox.get(0));
        assertTrue(inbox.contains("Aiuto: /ht help"));
        assertTrue(plainInbox().stream().anyMatch(line -> line.startsWith("/worldtp <world>")));
    }

    @Test
    void worldListLocalizesRowsAndContinuesAfterAWorldWithUnknownType() {
        List<World> worlds = Arrays.asList(world("custom", null, World.Environment.NORMAL),
                world("arena", WorldType.FLAT, World.Environment.THE_END));
        Server server = proxy(Server.class, (self, method, args) -> {
            if ("getWorlds".equals(method.getName())) return worlds;
            throw new AssertionError(method);
        });
        WorldListCommand executor = new WorldListCommand(server, messages);
        assertTrue(executor.onCommand(sender(Permissions.WORLD_LIST), command("worldlist"), "worldlist", new String[0]));
        assertEquals(Arrays.asList("[HT] Mondi:", "---------", "1 custom (sconosciuto): 0 normale normal",
                "2 arena (flat): 0 normale Fine", "---------"), plainInbox());
    }

    private List<String> plainInbox() {
        return inbox.stream().map(ChatColor::stripColor).collect(Collectors.toList());
    }

    private CommandSender sender(Permissions... permissions) {
        return proxy(CommandSender.class, (self, method, args) -> {
            switch (method.getName()) {
                case "hasPermission": return Arrays.stream(permissions).anyMatch(p -> p.permission.equals(args[0]));
                case "sendMessage": inbox.add((String) args[0]); return null;
                default: throw new AssertionError(method);
            }
        });
    }

    private static World world(String name, WorldType type, World.Environment environment) {
        return proxy(World.class, (self, method, args) -> {
            switch (method.getName()) {
                case "getName": return name;
                case "getWorldType": return type;
                case "getPlayers": return Collections.emptyList();
                case "getDifficulty": return Difficulty.NORMAL;
                case "getEnvironment": return environment;
                default: throw new AssertionError(method);
            }
        });
    }

    private static PluginDescriptionFile description() {
        return new PluginDescriptionFile("HubThat", "10.1", "wtf.beatrice.hubthat.HubThat");
    }
}
