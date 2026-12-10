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

`/spawn <world>` requires `hubthat.spawn.anotherworld`, even with `hubthat.nospawndelay`. Admins and the console can use `/hub <player>` and `/spawn <world> <player>` with the corresponding `.others` permissions. These commands bypass the countdown and replace the target's pending teleport. Tab completion suggests loaded worlds and online player targets where the command and permissions allow them.

With movement detection enabled, changing blocks cancels a delayed teleport only during its countdown. Once Paper starts preparing the destination chunk, movement no longer cancels the request. Chunk preparation times out after 200 server ticks (about 10 seconds at normal tick rate), so the player can retry; a late completion cannot teleport them. On Spigot the plugin still uses the normal synchronous teleport.

HubThat still reads `config.yml`, `lang.yml`, `hub.yml`, and `spawn.yml` in UTF-8. Missing settings and messages fall back to the bundled defaults without rewriting existing files. To translate the help, plugin info, and world list, see `info.help`, `info.plugin`, and `info.world-list` in the [bundled language file](src/main/resources/lang.yml). Delays must be non-negative integers, `gamemode.mode` must be an integer from 0 to 3, and configured coordinates must be finite numbers. Legacy `global.VERSION` settings are read without renaming `config.yml`.

`/hubthat reload` keeps the last working configuration if any of the four files fails to load or validate. At startup, with no working configuration to fall back to, HubThat disables itself and reports the error in the server log. `/sethub` and `/setspawn` publish the new location only after replacing the file atomically. If the destination file was edited outside the plugin, reload it before saving. Destination files that are symbolic links can be read but cannot be replaced by those commands.

## Updates and metrics

With `update-checker.enable: true`, HubThat checks [Gitea Releases](https://git.beatrice.wtf/SpigotMC/HubThat/releases) shortly after startup and roughly every 12 hours. It reports only newer stable tags to the console and players with `hubthat.updates`; it never downloads or installs a JAR. Publish each stable release on Gitea with a tag matching `pom.xml` (for example `v10.1.199`) and attach the built JAR. Publishing only on SpigotMC or Nexus does not trigger a notification.

HubThat reports metrics to the existing [bStats project](https://bstats.org/plugin/bukkit/HubThat/4810). To opt out, set `enabled: false` in `plugins/bStats/config.yml` and restart the server.

## Compatibility

HubThat targets Spigot and Paper from Minecraft 1.8 onward (where server builds exist). It ships one Java 8 JAR compiled against the Spigot **1.8** API, with no Paper-only dependency. Run the server on the Java version required by that specific release, not necessarily Java 8. `api-version: '1.13'` tells newer servers not to apply legacy material remapping; pre-1.13 servers ignore it.

## Building and testing

Use Maven 3.9+ with JDK 8 or newer and run `mvn clean verify`. Install `target/HubThat-<version>.jar`, which includes bStats; do not install the unshaded `original-HubThat-<version>.jar`. Release versions come from `pom.xml`; building does not increment a counter or modify tracked files.

Drone runs the unit tests on Java 8 and 25. Before releasing, try the built JAR on a legacy server and a modern one: check startup, `/hub`, `/spawn`, `/worldtp`, and retrying a delayed teleport immediately after moving.