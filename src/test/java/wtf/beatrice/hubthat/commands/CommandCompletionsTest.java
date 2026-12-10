package wtf.beatrice.hubthat.commands;

import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import wtf.beatrice.hubthat.utils.Permissions;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static wtf.beatrice.hubthat.BukkitTestSupport.command;
import static wtf.beatrice.hubthat.BukkitTestSupport.proxy;
import static wtf.beatrice.hubthat.utils.Permissions.*;

class CommandCompletionsTest {
    private final Player hidden = named(Player.class, "AlHidden");
    private final List<Player> online = Arrays.asList(hidden, named(Player.class, "Alex"), named(Player.class, "Bee"));
    private final List<World> worlds = Arrays.asList(named(World.class, "world_nether"), named(World.class, "lobby"), named(World.class, "World"));
    private final CommandCompletions completions = new CommandCompletions(proxy(Server.class, (self, method, args) -> {
        switch (method.getName()) {
            case "getWorlds": return worlds;
            case "getOnlinePlayers": return online;
            default: throw new AssertionError(method);
        }
    }));

    @Test
    void worldSuggestionsAreLoadedNamesSortedAndFilteredByPrefix() {
        List<String> expected = Arrays.asList("World", "world_nether");
        Player admin = sender(Player.class, SPAWN_TELEPORT, SPAWN_TELEPORT_ANOTHER_WORLD, SPAWN_SET, TELEPORT_TO_WORLD);
        for (String command : Arrays.asList("spawn", "setspawn", "worldtp")) {
            assertEquals(expected, suggest(admin, command, "Wo"));
            assertEquals(Collections.emptyList(), suggest(admin, command, "missing"));
        }
    }

    @Test
    void permissionChecksRespectConsoleAndSpawnAuthorization() {
        Player onlyDelayBypass = sender(Player.class, SPAWN_TELEPORT, NO_SPAWN_DELAY);
        assertEquals(Collections.emptyList(), suggest(onlyDelayBypass, "spawn", ""));
        CommandSender console = sender(CommandSender.class, SPAWN_TELEPORT_OTHERS, SPAWN_SET, TELEPORT_TO_WORLD);
        assertEquals(Collections.singletonList("lobby"), suggest(console, "spawn", "l"));
        assertEquals(Collections.emptyList(), suggest(console, "setspawn", ""));
        assertEquals(Collections.emptyList(), suggest(console, "worldtp", ""));
    }

    @Test
    void playerTargetsRespectPermissionsAndVisibility() {
        Player admin = sender(Player.class, HUB_TELEPORT_OTHERS, SPAWN_TELEPORT_OTHERS);
        assertEquals(Collections.singletonList("Alex"), suggest(admin, "hub", "al"));
        assertEquals(Collections.singletonList("Alex"), suggest(admin, "spawn", "lobby", "AL"));
        assertEquals(Collections.emptyList(), suggest(admin, "spawn", "lobby", "Alex", ""));
        Player regular = sender(Player.class, HUB_TELEPORT, SPAWN_TELEPORT);
        assertEquals(Collections.emptyList(), suggest(regular, "hub", ""));
        assertEquals(Collections.emptyList(), suggest(regular, "spawn", "lobby", ""));
        CommandSender console = sender(CommandSender.class, HUB_TELEPORT_OTHERS);
        assertEquals(Arrays.asList("Alex", "AlHidden"), suggest(console, "hub", "al"));
    }

    @Test
    void hubThatOnlySuggestsAuthorizedSubcommandsMatchingThePrefix() {
        Player regular = sender(Player.class, HELP_MESSAGE);
        assertEquals(Collections.singletonList("help"), suggest(regular, "hubthat", "H"));
        assertEquals(Collections.emptyList(), suggest(regular, "hubthat", "re"));
        assertEquals(Arrays.asList("help", "reload"), suggest(sender(Player.class, HELP_MESSAGE, RELOAD_CONFIG), "hubthat", ""));
    }

    private List<String> suggest(CommandSender sender, String name, String... args) {
        return completions.onTabComplete(sender, command(name), name, args);
    }

    private <T extends CommandSender> T sender(Class<T> type, Permissions... permissions) {
        return proxy(type, (self, method, args) -> {
            switch (method.getName()) {
                case "hasPermission": return Arrays.stream(permissions).anyMatch(p -> p.permission.equals(args[0]));
                case "canSee": return args[0] != hidden;
                default: throw new AssertionError(method);
            }
        });
    }

    private static <T> T named(Class<T> type, String name) {
        return proxy(type, (self, method, args) -> {
            if ("getName".equals(method.getName())) return name;
            throw new AssertionError(method);
        });
    }
}
