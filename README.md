# HubThat

![banner](https://i.ibb.co/KNyJTMq/hubthat-new-banner.png)  

*A hub for one world, a spawn for each world!*

## Project info

HubThat is a Bukkit/SpigotMC plugin that allows players to manage
different spawn points in multiple worlds, and connects all
worlds together through a hub. This is useful to emulate a
small-scale network, where players can play different game modes
in different sub-servers - which in this case, are worlds.  
  
Spawn points can also be grouped and shared through different
worlds. Every message is configurable and the plugin also
includes features such as teleportation cool-downs (useful for
PvP) and Multiverse-Core support.  
  
## Configuration

Full configuration information and setup guide can be found
on the official [SpigotMC forum thread](https://www.spigotmc.org/resources/hubthat.1166/).

`/spawn <world>` requires `hubthat.spawn.anotherworld`, even with `hubthat.nospawndelay`. Admins and the console can use `/hub <player>` and `/spawn <world> <player>` with the corresponding `.others` permissions. These commands bypass the countdown and replace the target's pending teleport.

## Compatibility

HubThat targets Spigot and Paper from Minecraft 1.8 onward (where server builds exist). It ships one Java 8 JAR compiled against the Spigot **1.8** API, with no Paper-only dependency. Run the server on the Java version required by that specific release, not necessarily Java 8. `api-version: '1.13'` tells newer servers not to apply legacy material remapping; pre-1.13 servers ignore it.

## Building and testing

Use Maven 3.9+ with JDK 8 or newer and run `mvn clean verify`. The JAR is written to `target/`. Release versions come from `pom.xml`; building does not increment a counter or modify tracked files.

Drone runs the unit tests on Java 8 and 25. Before releasing, try the built JAR on a legacy server and a modern one: check startup, `/hub`, `/spawn`, `/worldtp`, and retrying a delayed teleport immediately after moving.