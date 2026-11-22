## Unreleased changes
- The Background style now works on the Keystrokes HUD, including borders, and replaces its unpressed key color, text color and corner radius settings. Existing HUDs are converted so they look the same as before
- The Text style color now applies to Potion Effects names and durations, unless Separate Name/Duration Formatting is on
- Hid the prefix, suffix and brackets options on the Custom Text and Item Lore HUDs, which didn't do anything
- Fixed TPS format string changes not showing until the next sample, and accuracy changes dropping the format string
- Fixed the Ping HUD preview showing -1ms
- Fixed the Direction and Mouse Strokes HUDs rounding off their corners when the background is off
- Fixed the media and lyrics HUD border disappearing when Album Art Background is on
- Fixed the media HUD's Album Art Background settings not updating right away
- Fixed the Shape and Custom Image HUDs not updating right away when their settings change
- Fixed Keystrokes showing the old key names after rebinding a key
- Fixed the global text color overwriting the Clock HUD's hand colors
- Split Armor Status into one HUD per slot, grouped by default so they move and resize together (#282)
- Armor Status can be added from the HUD library as one card
- Added Horizontal, Vertical and Reverse Order buttons for the armor HUDs to the HUD group settings
- Empty armor slots take no space outside the editor, so anchored HUDs close up
- Vanilla style armor slots join into one hotbar strip where their edges meet
- Existing Armor Status settings and layout are migrated automatically

## 3.10.4
- Fixed the media and lyrics HUD playhead drifting when the playback speed isn't 1x
- Hide Vanilla Status Effects on the Potion Effects HUD now works without VanillaHUD and no longer shows on 1.8.9
- Added support for Minecraft 26.4
- Updated to OneConfig 1.11.2 and PolyCompose 3.1.5
- Dropped support for Minecraft 1.21.4–1.21.10
- The TPS HUD now reads the server's actual tick rate, so it no longer shows wrong values on servers that send time updates at odd intervals, and it can show above 20 TPS with `/tick rate`
- Text size now only changes the size of the text, and HUD scale sizes the whole HUD. Existing HUDs are converted so they look the same as before

## 3.10.3
- The Position HUD shows placeholder coordinates in the HUD editor and behind the OneConfig menu, so real coordinates can't leak on stream
- Restored the Show in Single Player option on the Ping HUD
- Added an option to show or hide filtered effects in the HUD editor
- Fixed right-to-left text in the media HUD
- Fixed potion effect sections overriding restored positions
- Centered keystrokes text

## 3.10.2
- Fixed the player preview jittering on 1.8.9
- Fixed the player preview nametag setting being overridden by other mods
- Added a Style option to the Player Head HUD: Face, Flat (the default, same as before) or 3D
- Needs PolyCompose 3.0.7

## 3.10.1
- Performance improvements: the media and lyrics HUDs do much less work while idle, and several HUDs allocate less each frame
- Fixed sprites not loading from protected server resource packs

## 3.10.0
- Updated to OneConfig 1.9.0, which needs PolyCompose installed

## 3.9.19
- Updated to OneConfig 1.8.0
- Added FPS lows, and percentiles are now shown as FPS
- Added an option to show only the number in the keystrokes CPS counter
- Added more HUD options and fixed several HUD bugs
- Anchored the lyrics HUD to the media card
- Performance improvements

## 3.9.18
- Use vanilla FPS counter for FPS hud
- Fixed media hud controlling music even when It's not actually shown
