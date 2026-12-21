# Timer Repeater (Fabric 1.20.1)

A redstone repeater whose delay you can set to any value.

- **Craft:** Redstone Repeater + Clock (shapeless). Also in the Redstone creative tab.
- **Use:** right-click it to open the delay screen. Type a delay and press Enter or Done:
  `40` or `40t` = ticks, `2s` = seconds, `5m` = minutes, `1h` = hours (decimals fine, e.g. `1.5s`).
- Default delay is 20 ticks (1 s). Maximum is 2,147,483,647 ticks (about 3.4 years).
- It works like a vanilla repeater: same input/output rules and tick priorities.
  As with vanilla, an input pulse shorter than the delay comes out as a pulse as long as the delay.
- The delay is saved with the world and kept in the block (not on the dropped item).

## Get the .jar

### Option A: build on your Mac (about 5-10 min the first time)
1. Install Java 17 (Minecraft 1.20.1 modding needs 17, not 21):
   `brew install --cask temurin@17`  (or download "Temurin 17, macOS aarch64 .pkg" from adoptium.net)
2. In Terminal, inside this folder:
   ```
   chmod +x gradlew
   JAVA_HOME=$(/usr/libexec/java_home -v 17) ./gradlew build
   ```
3. Your mod: `build/libs/timerrepeater-fabric-1.20.1-1.0.0.jar` -> copy it into your `.minecraft/mods` folder.

### Option B: let GitHub build it (no Java setup)
1. Make a new GitHub repository and upload this whole folder (including the hidden `.github` folder).
2. Open the **Actions** tab -> "Build mod jar" runs automatically.
3. When it finishes (green tick), open the run and download **timer-repeater-jar** under Artifacts.
   Unzip it to get the .jar.

## Test in a dev game
`./gradlew runClient` starts Minecraft with the mod loaded.

Needs Fabric Loader 0.14.21+ and Fabric API for 1.20.1. The NeoForge version is on the `neoforge` branch.
