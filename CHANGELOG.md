# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed

- Updated to OneConfig 1.13.0 and PolyCompose 3.3.0
- The Keystrokes and Media Player HUDs now do less work per frame while keys fade and long titles scroll
- The Media Player no longer follows the playback position while its seek bar is hidden
- The Position HUD no longer updates while it is hidden
- Album art now uses less memory after the music player is closed
- The Resource Pack HUD now only opens the packs it needs to, which avoids a stutter with many packs

### Fixed

- Fixed the Combo and Pop Combo HUDs not counting hits from respawn anchors and beds. Not on 1.8.9
- Fixed the Combo HUD resetting when you hurt yourself, such as with your own anchor, crystal or TNT. Not on 1.8.9
- Fixed the Pop Combo HUD missing the next pop on your target after you popped yourself
- Bold, italic and underline now work with the Minecraft font on the Keystrokes, Armor, Direction, Battery, Inventory, Item Counter, Item Tracker, Resource Pack, Media Player and Lyrics HUDs
- The Clock HUD now shows Poppins as its font, which its numbers were already drawn in
- Fixed the previous world staying in memory after leaving it if you had attacked something there
- Fixed the Block Place Count HUD still running after it was removed or the profile was switched
- Fixed album art of earlier songs staying in memory with Album Art Background on
- Fixed Keystrokes collecting clicks without limit while hidden with the Click Counter on

## [3.10.7] - 2026-12-26

### Changed

- Updated to OneConfig 1.12.1 and PolyCompose 3.2.2
- Fabric Loader 0.19.5 or newer is now required, except on Minecraft 26.4, which still needs 0.20.1

### Removed

- Removed the XP Bottles to Mend option from the Armor HUD and from uku's Armor HUD, it is considered a cheat on many competitive PvP servers

### Fixed

- Fixed wrong durability percentages on the Item Counter for items with more than about 21 million durability

## [3.10.6] - 2026-12-24

### Added

- Added a Show Keys In Menus option to Keystrokes for people who want keys to light up there. It is off by default
- Added a Pop Combo HUD that counts totem pops on the player you last hit. Not available on 1.8.9
- Added a Count Held Item option to the Item Counter HUD, with options for showing durability and an empty hand icon

### Changed

- The Media Player and Lyrics HUDs now also show with the tab list open when Only Show in GUIs is on
- The Keystrokes Arrows option now works with every font
- Updated to PolyCompose 3.1.7

### Fixed

- Fixed Keystrokes lighting up keys while typing in chat or clicking in a menu on 1.8.9
- Fixed Keystrokes text having no shadow in fonts other than Minecraft, and the space bar line being slightly off center
- Fixed animated effect icons from resource packs showing every frame at once on Potion Effects
- Fixed Armor Status durability percentages sometimes being 1% too high

## [3.10.5] - 2026-12-21

### Added

- HUDs now replay their recorded state when watching a Keyframe recording
- Added an XP Bottles to Mend option to the Armor HUD and to uku's Armor HUD on 1.21.1 and newer. It shows how many of your XP bottles to use on each Mending armor piece so they end up at about the same durability
- Click the Media Player's seek bar with chat open to jump to that part of the song
- Added a Prefer Music Apps option to the Media Player HUD, on by default. It shows Spotify and other music apps over a browser tab when both are playing
- Added a Script option to the Lyrics HUD to pick between the original writing and Latin letters
- Added NetEase as a lyrics provider. It is off by default
- Added a Show Plain Lyrics option to the Lyrics HUD for songs without synced lyrics

### Changed

- The Background style now works on the Keystrokes HUD, including borders, and replaces its unpressed key color, text color and corner radius settings. Existing HUDs are converted so they look the same as before
- The Text style color now applies to Potion Effects names and durations, unless Separate Name/Duration Formatting is on
- Hid the prefix, suffix and brackets options on the Custom Text and Item Lore HUDs, which didn't do anything
- Lyrics now show up for more songs, and songs no longer get the lyrics of another track with the same name

### Fixed

- Fixed TPS format string changes not showing until the next sample, and accuracy changes dropping the format string
- Fixed the Ping HUD preview showing -1ms
- Fixed the Direction and Mouse Strokes HUDs rounding off their corners when the background is off
- Fixed the media and lyrics HUD border disappearing when Album Art Background is on
- Fixed the media HUD's Album Art Background settings not updating right away
- Fixed the Shape and Custom Image HUDs not updating right away when their settings change
- Fixed Keystrokes showing the old key names after rebinding a key
- Fixed the global text color overwriting the Clock HUD's hand colors
- Fixed songs from Apple Music on Windows showing the album in the artist name
- Fixed Spotify and other apps showing up as Chromium
- Fixed the Media Player HUD keeping the last song's cover
- Fixed the media and lyrics HUDs keeping the old position when the next song has the same title
- Fixed lyrics running ahead when the player reports a speed of 0
- Fixed the media HUD showing a made-up time when the player gives no position or length

## [3.10.4] - 2026-12-09

### Added

- Added support for Minecraft 26.4
- Added a `#cur` placeholder and a finer update rate to the FPS HUD
- Added search tags to the Keystrokes and CPS HUDs

### Changed

- Hide Vanilla Status Effects on the Potion Effects HUD now works without VanillaHUD and no longer shows on 1.8.9
- Updated to OneConfig 1.11.2 and PolyCompose 3.1.5
- The TPS HUD now reads the server's actual tick rate, so it no longer shows wrong values on servers that send time updates at odd intervals, and it can show above 20 TPS with `/tick rate`
- Text size now only changes the size of the text, and HUD scale sizes the whole HUD. Existing HUDs are converted so they look the same as before

### Removed

- Dropped support for Minecraft 1.21.4–1.21.10

### Fixed

- Fixed the media and lyrics HUD playhead drifting when the playback speed isn't 1x

## [3.10.3] - 2026-12-06

### Added

- Restored the Show in Single Player option on the Ping HUD
- Added an option to show or hide filtered effects in the HUD editor

### Changed

- The Position HUD shows placeholder coordinates in the HUD editor and behind the OneConfig menu, so real coordinates can't leak on stream
- Centered keystrokes text

### Fixed

- Fixed right-to-left text in the media HUD
- Fixed potion effect sections overriding restored positions

## [3.10.2] - 2026-11-29

### Added

- Added a Style option to the Player Head HUD: Face, Flat (the default, same as before) or 3D

### Changed

- Needs PolyCompose 3.0.7

### Fixed

- Fixed the player preview jittering on 1.8.9
- Fixed the player preview nametag setting being overridden by other mods

## [3.10.1] - 2026-11-23

### Changed

- Performance improvements: the media and lyrics HUDs do much less work while idle, and several HUDs allocate less each frame

### Fixed

- Fixed sprites not loading from protected server resource packs

## [3.10.0] - 2026-11-21

### Added

- Added a Show Each Jump toggle to the Keystrokes HUD

### Changed

- Updated to OneConfig 1.9.0, which needs PolyCompose installed

## [3.9.19] - 2026-11-17

### Added

- Added FPS lows, and percentiles are now shown as FPS
- Added an option to show only the number in the keystrokes CPS counter
- Added an option to color the Biome HUD by biome (#224)
- Added an option to hide the Battery HUD while charging (#243)
- Added an option to turn off text wrapping in the Lyrics HUD (#261)
- Added a raw mouse input option to the Mouse Strokes HUD (#256)

### Changed

- Updated to OneConfig 1.8.0
- Anchored the lyrics HUD to the media card
- Performance improvements

### Fixed

- Fixed the Custom Image HUD looking more opaque than its opacity setting (#204)
- Fixed the space key being off center on 1.8.9 (#209)
- Fixed the C Counter HUD not showing (#211)
- Fixed text shadow not turning on in the Inventory HUD (#232)
- Fixed the Item Tracker HUD treating all wool as white wool (#255)
- Fixed the Reach HUD being inaccurate (#263)

## [3.9.18] - 2026-11-11

### Changed

- The FPS HUD now uses the vanilla FPS counter

### Fixed

- Fixed the media HUD controlling music even when it isn't shown

## [3.9.17] - 2026-11-08

### Added

- Added the Lyrics HUD to go along with the Media Player HUD

### Changed

- Improved Media Player performance

## [3.9.16] - 2026-11-06

### Fixed

- Fixed the Media Player not working on macOS due to a missing library

## [3.9.15] - 2026-11-06

### Added

- Added a custom name option to Potion Effects
- Added per-component text formatting to Potion Effects
- Added a spacing icon option to Potion Effects

### Changed

- Improved performance of the Clock, Direction, Media, and Mouse Strokes HUDs

### Fixed

- Fixed full shadow being ignored in Potion Effects

## [3.9.14] - 2026-11-02

### Added

- HUDs now show sample values in the config preview
- Added effect overrides for case type

### Changed

- Split keystroke fades into background and text, added a per tick mode, and made other keystrokes improvements
- Duration and amplifier filters now use range number lists
- Updated to OneConfig 1.6.1

## [3.9.13] - 2026-10-30

### Added

- Added media HUD seek bar, color, backdrop, visibility and button options
- Added a cutout play icon and fixed-width time to the media HUD

### Changed

- The text case option now applies to all text HUDs
- Updated to OneConfig 1.6.0

## [3.9.12] - 2026-10-27

### Added

- Added an "Album Art Average" accent source to the Media Player HUD

### Changed

- The Media Player HUD is now shown by default, below the vanilla potion effects
- The Potion Effects HUD now shows effects even when the server hides their icon

## [3.9.11] - 2026-10-24

### Added

- Added the Media Player HUD
- Added an option to show coordinates in another dimension

### Changed

- Updated to OneConfig 1.5.0
- Redesigned the Battery HUD, which now supports Linux and macOS
- Custom keybinds are no longer mirrored to Minecraft

## [3.9.10] - 2026-10-14

### Changed

- Improved performance of certain HUDs by not updating and redrawing every frame

### Fixed

- Fixed HUDs not redrawing when their settings change
- Fixed example effects not using override options
- Fixed the Potion Effects mode rapidly changing back and forth

## [3.9.9] - 2026-10-11

### Changed

- Potion Effects override options are now set per option

### Fixed

- Fixed the Battery HUD always redrawing HUDs

## [3.9.8] - 2026-10-10

### Changed

- Updated to OneConfig 1.3.0

### Fixed

- Fixed all HUDs freezing when the font is set to Poppins with newer versions of OneConfig

## [3.9.7] - 2026-10-05

### Fixed

- Fixed the armor HUD hotbar with custom hotbar textures

## [3.9.6] - 2026-10-05

### Changed

- Updated to OneConfig 1.2.10

### Fixed

- Fixed potion effect icons being aliased

## [3.9.5] - 2026-10-02

### Changed

- The player head now defaults to 16x16, and the 32x32 cap is gone

### Fixed

- Each player preview now renders into its own target
- The Reach HUD now inflates the target hitbox on all sides

## [3.9.4] - 2026-09-24

### Added

- Added support for Minecraft 1.8.9

### Fixed

- Fixed the HUD's hidden setting being overwritten

## [3.9.3] - 2026-09-22

### Added

- Added item count to the Armor HUD

### Fixed

- Fixed seams between the vanilla container and hotbar slots

## [3.9.2] - 2026-09-21

### Fixed

- Fixed the OneConfig menu and HUD editor breaking on OneConfig 1.2.2 and above

## [3.9.1] - 2026-09-19

### Changed

- Updated to OneConfig 1.2.1

### Fixed

- Fixed a Resource Pack HUD out-of-memory crash caused by intentionally corrupted server resource packs

## [3.9.0] - 2026-09-15

### Added

- Added a vanilla style for the Inventory and Armor HUDs
- Added a smoothing option to the Speed HUD (enabled by default)
- Added support for Minecraft 26.3

### Changed

- Improved performance of the Position HUD

### Fixed

- Fixed the Item Lore HUD
- Fixed the Keystrokes HUD outline (#176)

## [3.8.1] - 2026-08-25

### Fixed

- Fixed the coordinates HUD

## [3.8.0] - 2026-08-23

### Added

- Added the Custom Text HUD, showing any text you type
- Added the Custom Image HUD, showing an image from your computer
- Added the Social Media Stats HUD, showing your YouTube or Twitch counts (#162)
- Added a nametag option to the Player Preview HUD (#155)
- Added Above and Below text positions to the Armor HUD (#159)
- Added resizing to the Inventory HUD
- Added quality colors to the FPS, Ping and TPS HUDs (#154)
- Added FPS quality range and above number visibility options to the FPS HUD
- Added a visibility range to the Saturation HUD
- Added a minimum combo to show the Combo HUD
- Added per-effect and effect type overrides, sorting and filtering to Potion Effects

### Changed

- The Saturation HUD no longer simulates exhaustion and food ticks, which fought the server sync and could show lower, inaccurate values

### Fixed

- Fixed item counts, durability bars and cooldowns being cut off at the item edge
- Fixed the Armor HUD and Item Tracker HUD not redrawing when you change their options
- Fixed Player Head HUD colors
- Fixed the Player Preview HUD ignoring HUD scale
- Fixed the mod icon missing in Prism and Mod Menu (#161)
- Fixed Armor HUD padding not updating (#160)
- Fixed oversized items in the Armor HUD (#158)

## [3.7.0] - 2026-08-14

### Added

- Added the Item Tracker HUD, showing items go in and out of your inventory (#139)
- Added potion variant filtering to the Item Counter HUD (#140)
- Added an option to count your ender chest in the Item Counter HUD (#148)
- Added an option to count shulker boxes in the Item Counter HUD (#148)

### Fixed

- Fixed Item Counter HUD copies sharing one item list (#147)
- Fixed Inventory HUD slot bounds drawing over items

## [3.6.2] - 2026-08-14

### Fixed

- Fixed the Armor HUD and Inventory HUD ignoring item components (skull textures, dyed leather armor, custom item models, etc.)

## [3.6.1] - 2026-08-14

### Added

- Added the Shader HUD, shown when Iris is installed (#94)
- Added the Player Head HUD (#110)
- Added the Item Counter HUD (#130)
- Added the real world Weather HUD
- Added more keys to the Keystrokes HUD (#121)
- Added Inventory HUD customization (#103)
- Added separate text colors for the coordinates in the Position HUD (#125)
- Added stackable, ambient and bad effect sorting to Potion Effects
- Added Vulkan support for the player preview

### Changed

- The vanilla status effects are hidden when VanillaHUD is installed (#117)
- Made the head of the Mouse Strokes snake more visible (#107)
- Keystrokes shows arrow symbols instead of names like "up arrow" (#129)

### Fixed

- Fixed the Play Time HUD going up faster if you're inside OneConfig
- Fixed the global text color not applying to Keystrokes
- Fixed a few minor bugs with various elements (#127)

## [3.5.1] - 2026-08-06

### Changed

- Old configs still on a default are migrated to the new defaults

## [3.5.0] - 2026-08-06

### Added

- Added customizable row order and spacing to the Keystrokes HUD

### Changed

- Rotation HUDs (Facing, Direction, Position) now follow the camera entity, so they read correctly while spectating

### Fixed

- Auto-hide no longer re-shows HUDs you hid yourself

## [3.4.0] - 2026-08-04

### Added

- Added the Facing HUD, a text alternative to the Direction compass
- Added background merging for the Resource Pack, Item Lore, Clock, Mouse Strokes, Shapes, Potion Effects, Direction, and Position HUDs
- Added durability color customization to the Armor HUD

## [3.3.0] - 2026-07-30

### Added

- Added CPS options for Keystrokes (#113)
- Added background options for the Armor Status, Inventory, and Player Preview HUDs

### Changed

- Updated to OneConfig 1.0.7

## [3.2.2] - 2026-07-25

### Fixed

- Fixed an immediate crash on 1.21.1

## [3.2.1] - 2026-07-24

### Fixed

- Fixed the Entity Counter always showing 0 entities on 1.21.1

## [3.2.0] - 2026-07-19

### Added

- Added an Arrow Counter option to Armor Status
- Added ping formatting (ping, avg, high)
- Added an FPS update rate, which replaces the old "#mc" formatting
- Added yaw and pitch to Position

### Changed

- The Entity Counter's prefix is now "Entities:" instead of "E:"

## [3.1.0] - 2026-07-17

## [3.0.0] - 2026-07-16

### Added

- Added several new HUD modules (Keystrokes, Direction, Potion Effects, and more)

### Changed

- A full rewrite built for Minecraft 1.21.1+
- Now built around OneConfig v1, so you can take full advantage of its HUD Designer
- So many new bug fixes and new features

### Removed

- Dropped support for Minecraft 1.8.9 and 1.12.2 on Forge

## [2.1.7] - 2024-08-07

### Added

- Added durability bar and item amount options to the Armour HUD

### Fixed

- Fixed the player preview showing the nametag even when it's off

## [2.1.6] - 2024-06-24

### Added

- Added the ability to show your own name in the player preview
- Added accuracy sliders to the Saturation HUD

### Changed

- Turned the Resource Pack HUD off by default

## [2.1.5] - 2024-05-05

### Added

- Added the Clock HUD
- Added the Resource Pack HUD
- Re-added the Ping HUD

### Changed

- Relicensed to GPL 3.0

### Removed

- Temporarily removed animations from the Armour and Inventory HUDs

### Fixed

- Fixed a memory leak with FPS HUDs, which drastically improves FPS and memory usage when playing for multiple hours
- Fixed compatibility with VanillaHUD

## [2.1.4] - 2024-02-14

### Removed

- Temporarily disabled the Ping HUD

### Fixed

- Fixed item lore opacity not applying properly in Edit HUD

## [2.1.3] - 2023-12-25

### Fixed

- Fixed zLevel not being reset with ArmorHUD and BedWars Resource HUD, which fixes support with SkyHanni and NEU

## [2.1.2] - 2023-12-24

### Removed

- Removed the ArmorHUD Offhand feature

## [2.1.1] - 2023-12-17

### Fixed

- Fixed an NPE with Held Item Tooltip

## [2.1.0] - 2023-12-12

### Added

- Added the Held Item Lore HUD

## [2.0.0] - 2023-11-22

### Added

- Added the Height Limit HUD
- Added the Playtime HUD
- Added the Bedwars Resource Display HUD
- Added the IRL Date HUD
- Added the TPS HUD
- Added the C Counter HUD
- Added the E Counter HUD
- Added the Map, Map Type, Gamemode and Game Type HUDs
- Added the Custom Text and Custom Image HUDs
- Added default positions to all HUDs
- Added a new EvergreenHUD icon
- Added support for Minecraft 1.12.2

### Changed

- A complete rewrite of EvergreenHUD 1.4 on OneConfig, with complete feature parity and all the advantages of a OneConfig HUD (e.g. rounded corners and snapping)
- Improved startup time
- Optimized the Biome HUD
- Nametags are no longer rendered in the player preview

### Fixed

- Various bug fixes to critical HUDs such as ArmorHUD
- Fixed the player position in the player preview
- Fixed speed showing meters per tick as meters per second

## [1.4.0] - 2022-02-19

### Changed

- Made raw the default CPS mode
- Reduced file size
- Some updates
