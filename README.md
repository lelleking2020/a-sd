# WinterPvP - PvP mod menu for Minecraft 1.21.11 (Fabric, client-side)

Press **Right Shift** in-game to open the menu (rebind under Controls > WinterPvP).

## Categories
- **PVP**: Keystrokes, CPS Counter, Reach Display, Combo Counter, Target HUD, Armor Status, Item Counter, Potion Status, Cooldown Bar, Pearl Cooldown, Toggle Sprint
- **Visual**: Custom Crosshair, Fullbright, Zoom (hold C), Damage Flash, Low Health Frost, Snowfall
- **Performance**: Video Tuner (presets), Unfocused FPS Saver, Disable VSync, FPS Counter, Memory Usage, Ping Display
- **GUI**: HUD Style (+ drag-and-drop HUD editor), HUD Cleaner, Coordinates, Direction, Speed, Clock
- **Settings**: Menu Theme (accent colour, snow, darkness), Configuration (save / reload / reset)
- **Miscellaneous**: Toggle Sneak, Quick Respawn, Death Coordinates, Session Timer, Durability Warning

## Menu controls
- Left click a module = toggle, right click (or arrow) = open its settings
- Drag sliders, click dropdowns / colour swatches (right click goes backwards)
- Type anywhere to search, scroll wheel to scroll
- GUI tab > HUD Style > "Edit HUD Layout" to drag widgets (R resets, Esc back)

Settings are saved to `config/winterpvp.json` when you close the menu and when the game exits.

## Build
1. Install JDK 21.
2. Easiest: open this folder in IntelliJ IDEA (it imports Gradle). If there is no `gradlew`,
   run `gradle wrapper --gradle-version 9.2.1` once (or copy gradlew + gradle/wrapper/*.jar
   from the Fabric example mod at https://fabricmc.net/develop/template/).
3. `./gradlew build` -> jar in `build/libs/winterpvp-1.0.0.jar`
4. Put the jar in your mods folder with Fabric Loader + Fabric API for 1.21.11.

Versions are in `gradle.properties`; check https://fabricmc.net/develop if they are outdated.

## Notes
- Fair-play client: HUD, visuals and quality-of-life only. No reach/aim/hitbox cheats.
- Written without being compiled against the game. If the build complains about a Minecraft
  method name, it is almost always a one-line rename (see error line).
