package wtf.beatrice.hubthat.commands;

import org.junit.jupiter.api.Test;
import wtf.beatrice.hubthat.utils.Permissions;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TeleportCommandTest {
    @Test
    void skipDelayDoesNotGrantSpawnOrCrossWorldAccess() {
        EnumSet<Permissions> permissions = EnumSet.of(Permissions.NO_SPAWN_DELAY);
        assertEquals(Permissions.SPAWN_TELEPORT, TeleportCommand.missingSpawnPermission(0, permissions::contains));

        permissions.add(Permissions.SPAWN_TELEPORT);
        assertNull(TeleportCommand.missingSpawnPermission(0, permissions::contains));
        assertEquals(Permissions.SPAWN_TELEPORT_ANOTHER_WORLD, TeleportCommand.missingSpawnPermission(1, permissions::contains));

        permissions.add(Permissions.SPAWN_TELEPORT_ANOTHER_WORLD);
        assertNull(TeleportCommand.missingSpawnPermission(1, permissions::contains));
        permissions.remove(Permissions.NO_SPAWN_DELAY);
        assertNull(TeleportCommand.missingSpawnPermission(1, permissions::contains));
        assertEquals(Permissions.SPAWN_TELEPORT_OTHERS, TeleportCommand.missingSpawnPermission(2, permissions::contains));
    }

    @Test
    void targetedSpawnUsesItsOwnPermission() {
        EnumSet<Permissions> permissions = EnumSet.of(Permissions.SPAWN_TELEPORT_OTHERS);
        assertNull(TeleportCommand.missingSpawnPermission(2, permissions::contains));
        assertEquals(Permissions.SPAWN_TELEPORT, TeleportCommand.missingSpawnPermission(0, permissions::contains));
    }
}
