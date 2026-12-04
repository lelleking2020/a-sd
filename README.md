# Frostveil - PvP client menu for Minecraft 1.21.11 (Fabric, client-side)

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

## No local setup: build the jar on GitHub
1. Create a new GitHub repo and upload this folder's contents (keep the `.github` folder).
2. Open the repo's **Actions** tab, wait for "Build mod jar" to finish (about 3-5 minutes).
3. Open the run, download the `winterpvp-jar` artifact, unzip it. Use `winterpvp-1.0.0.jar` (not the -sources one).
4. In the Modrinth App: your profile > Add content > or drag the jar into the mods folder.
   The profile must be Fabric 1.21.11 with Fabric API installed.


## What's new in 1.1.0
- Branding: Frostveil (rename in `Brand.java`), animated gradient watermark, optional animated main menu
- Premium ClickGUI: charcoal + purple, gradients, fade/scale/hover/slider/toggle/tab animations, smooth scroll
- Favorites tab (star on any module), global search, per-module keybinds (also shown in Controls)
- Theme Studio (presets, RGB sliders, HEX input, gradient direction/intensity/animation, transparency)
- GUI Layout (width, height, scale, radius, opacity, spacing, sidebar, icon size, shadow, glow, border, button shape, animation speed)
- Config Manager: named profiles, clipboard import/export
- Toast notifications
- Advanced HUD Designer: GUI sidebar button (or bind "Open HUD Designer" in Controls)
- New modules: Hit Marker, Damage Indicators, Player Tags, Reduced Visual Effects, Performance Profiles, render/simulation/graphics presets

## 1.2.0
- Animated loading screen (world join), toggle in Settings > Effects & Branding
- Hit Particles, Weather Control, Container Highlights (line-of-sight only), Brightness, Clock date option

## 1.3.0
- Totem Animation module (PVP): Custom / Off / Vanilla, scale, X/Y offset ("lower totem"), duration, wobble, test button
- Totem Pop Counter widget
- Uses an access widener (src/main/resources/winterpvp.accesswidener) on GameRenderer.itemActivationTicks / itemActivationItem.
  If a Minecraft update renames them, the build fails with a clear message instead of crashing in-game.

## 1.4.0
- Redesigned menu: pixel category icons, enabled-count badges, gradient top line, tinted enabled cards, inline option chips, one-click colour swatches, footer stats
- New menu settings (Settings > GUI Layout): descriptions on/off, card tint, top line, footer stats, inline chips, sort (Default / A-Z / Enabled First), menu position (Center / Left / Right)
- PvP: Hit Sound, Kill / Death Stats, Combat Timer, Auto GG
- Performance: Graphics Mode, Fancy Leaves (off = opaque), Smooth Lighting, Mipmap Levels in Video Tuner; Dynamic Render Distance; more Reduced Visual Effects (lightning flash, damage tilt, menu blur)
- Visual: Custom Glint (strength / speed); GUI: Server Address widget
