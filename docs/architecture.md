# HK Map architecture and run guide

[HK Map Atlas 0.7.1](../FEATURES.md) has three map components and an optional journal reader on the AYN Thor.
A patch inside Hollow Knight reads game state and makes the map image.
A Go relay carries that data and the Thor's button state.
A Java Android app draws the image and marker on the lower touchscreen.
The journal reader supplies only requested numeric and boolean fields from the matching save.

The [product design](product-design.md) explains the player experience and the alternatives we considered.

## Data flow

```mermaid
flowchart LR
    subgraph Thor["AYN Thor"]
        subgraph Eden["Stock Eden"]
            Game["Hollow Knight and HK Map patch"]
        end
        Top["Upper display"]
        Controller["Odin Controller"]
        Relay["Go relay under Android shell"]
        App["Java companion"]
        Save["Selected Eden user and slot"] -->|Read only| Journal["Journal reader under Android shell"]
        Journal -->|Local socket| App
        Bottom["Lower display"]
        Game -->|"Gameplay"| Top
        Game -->|"Live state via UDP 42682"| Relay
        Game -->|"Map PNG via Eden disk log"| Relay
        Relay -->|"Recovery request via UDP"| Game
        Game -->|"Fallback state via logcat"| Relay
        Controller -->|"L1 and L3"| Relay
        Relay -->|"State and PNG via TCP 42681"| App
        App -->|"Android overlay"| Bottom
    end
```

Both sockets use `127.0.0.1` on the Thor.
The workstation uses ADB to install and start the components.
After setup, the Thor runs the data flow on its own.
scrcpy is optional and mirrors the displays for inspection.

## 1. Read the game state

Hollow Knight uses Unity.
Unity's IL2CPP tool compiles the game's managed code into native ARM64 instructions for Switch.
The patch uses code and object offsets verified for that executable.

Eden loads the game's IPS32 add-on files.
Each file names a Switch module Build ID and contains byte replacements for that module.
The **main** patch redirects the start of `HeroController.Update` to a small routine, then executes the original instruction and returns control to the game.
The **SDK** patch holds the map state and marker projection code.
The **render module** patch holds the private map renderer.
The **runtime loader** patch holds the area resolver.
Build all four together with `--capture-compass`. [Patch builder](../tools/live/build-patch.py) · [Frame hook](../tools/live/position.S)

Each position sample asks Unity for the Knight's `Transform.position` and the active scene name.
That gives X and Y in game units for the current room and a name such as `Abyss_03`.
The patch reads the active map zone, save profile, and version of the game's `scenesMapped` list.
It reads the Quick Map state machine's transitions and action data to select the map root, area name, and ownership flag.
For an interior room, it uses the game's stored door zone when available.
It reads the selected method to find which `GameMap` field that method activates.
It leaves the Quick Map state machine in its current state. [Resolver](../tools/live/resolve-area.c) · [State read](../tools/live/capture-state.inc)

## 2. Make the background and place the marker

The game checks for a new capture every eight game frames.
The cache key uses the save session, native map root, and version of the game's mapped-room list.
The game keeps 14 slots for the last completed revisions and camera projection data.
The active area has priority. Background captures then iterate the other owned GameMap fields.
Resting Grounds uses field `0xd8`. The neighboring `0xd0` field contains Queen’s Gardens.
A new mapped-room list starts a new save session, even when the save profile number stays the same.
A room change within the same area or a revisit can reuse the stored image when that key matches.
A bench visit triggers a new capture if the game's map update changes the list version.
The new image replaces the previous image for that area.
The diagnostic bench test verified a sit with zero new rooms.
The bench case that adds a newly mapped room still needs a live device test. [Bench probe](../work-explanation.md#switch-build-inspection)

For an owned area, the patch copies the area's map objects and calls the game's `GameMap.SetupMap` on that copy.
That call applies the save's room visibility and pins.
A private Unity camera draws the copy into a transparent 1920 × 1080 `RenderTexture`.
The texture is a render target in memory.
The capture reads the resulting pixels, encodes them as a PNG, and cleans up the temporary camera and objects.
The private camera frames room art and nearby labels and leaves the upper display on its normal gameplay render path. [Private renderer](../tools/live/capture-region.c) · [Image capture](../tools/live/capture.S)

The marker needs a second calculation because Unity room coordinates are measured in game units.
The patch uses the current room's sprite bounds and scene rectangle to calculate the compass point on the area map.
For cases such as the tram interior, the game supplies a door position and room reference.
The patch saves a camera origin and two axis scales at image capture and uses them to turn each new compass position into fractions of that exact PNG.
It flips Y so `(0, 0)` means the upper-left corner.
For example, `(0.5, 0.25)` is halfway across and a quarter of the way down.
The patch supplies a marker only when the Wayward Compass is equipped and it can project the position for the current map. [Projection code](../tools/live/project.c)

## 3. Carry positions and images to Android

| Data | Path and timing |
| --- | --- |
| Live map state | The patch uses Unity's existing Switch socket service to send a `HKMAP-CAPTURE/1` UDP record to port `42682` every two game frames. |
| Fallback state | The patch writes to Eden's `YuzuNative` Android log every eight game frames. The relay uses this path when direct updates stop. |
| Map image | The game logs the PNG in numbered hex chunks. The relay follows Eden's disk log, checks the complete image, and accepts it only for the matching owned area and revision. |
| Image recovery | If an owned area still has no image after eight seconds, the relay asks the game to resend it. |
| Button state | The relay finds the Linux input device named `Odin Controller` and reads L1 and L3. It sends updated button state promptly using the most recent fresh position. |
| Relay output | A local TCP stream on port `42681` sends live state and occasional image records to the app. |

Direct positions keep marker movement responsive when Eden batches its log messages.
At 60 game frames per second, a sample every two frames gives 30 position samples per second.
The [relay writer](../tools/live/relay.go#L903) reuses the last encoded snapshot for identical updates. It still sends each heartbeat and processes room observations before encoding.
One Thor test measured 30 position packets per second and 29.73 presented frames per second on the lower display. [Rate measurements](../work-explanation.md#faster-marker-position-updates)

The guest UDP record has space-separated fields.
The frame, save profile, revision, zone, root offset, and save generation are hexadecimal.
The position fields contain the bits of two 32-bit floats or a pair of dashes.
The owned field is `1` or `0`.

```text
HKMAP-CAPTURE/1 frame area room profile revision owned u v zone root_offset save_generation
```

Atlas 0.7.0 appends 28 fields after `save_generation`. The first 26 are eight-digit hex words. The final two are scene names or `-`. The relay also reads the 27-field extension without Geo and the earlier 23-field extension without any of the five leading words.

```text
geo mask_counts soul_counts reserve max_reserve
origin_x origin_y dx dy area_x area_y room_x room_y half_width half_height health soul_limited shade_x shade_y
tile_slot tile_origin_x tile_origin_y tile_dx tile_dy tile_area_x tile_area_y shade_scene mapped_scene
```

[Capture](../tools/live/capture-state.inc#L47) reads Geo from `playerData + 0x60` before the eight counters in the same position sample. The projector saves its return address and result at offsets 168 and 176, leaving 44 through 63 for the five words. In `mask_counts`, bytes 0, 1 and 2 from least significant to most significant hold maximum health, base masks and Lifeblood. The low and high halves of `soul_counts` hold Soul capacity and current Soul. Two separate words hold reserve and its capacity. Current health is already present in the layout for life tracking. These five extra words add 45 bytes to the guest message. With the existing name bounds the record fits in 512 bytes.

The private camera calibration maps the active area's local coordinates into its PNG. Background tiles carry their own calibration and area position. One mapped room is sampled per position update. [Projection](../tools/live/project.c) · [State](../tools/live/capture-state.inc)

The native TCP frame has tab-separated fields.
The image header also contains the byte count of the PNG that follows it.

```text
HKMAP/5      program_id build_id area room u v l1 l3 session revision owned life shade_room shade_u shade_v health max_health base_masks lifeblood soul max_soul reserve max_reserve geo
HKMAP/4      program_id build_id area room u v l1 l3 session revision owned life shade_room shade_u shade_v health max_health base_masks lifeblood soul max_soul reserve max_reserve
HKMAP/3      program_id build_id area room u v l1 l3 session revision owned life shade_room shade_u shade_v
HKMAP/IMAGE  program_id build_id session area revision png_bytes room_count passage_count
HKMAP/LAYOUT program_id build_id session area revision 0 room_count passage_count left top right bottom
HKMAP/TILE   program_id build_id session area revision png_bytes 0 0 left top right bottom
```

[The relay](../tools/live/relay.go#L109) sends `HKMAP/5` with nine trailing decimal counters, ending in Geo. Without valid Geo, `HKMAP/4` supplies eight counters. Missing or invalid status words leave the map on `HKMAP/3`. The [receiver](../src/dev/hkmap/companion/MapSession.java#L43) accepts all three. Update the APK and relay before starting the new patch. Earlier receivers cannot parse the longer record.

`u` and `v` carry the projected position or a pair of dashes.
The live image arrives first. Layout records update its world rectangle, mapped room rectangles and directed passages without retransmitting pixels.
Each room row has a scene ID and four normalized edges. Each passage row has source and destination IDs. A tile carries a world rectangle and PNG for another owned area.
Shade fields are present only for a valid unresolved Shade inside a mapped room. The relay derives a life change from a zero-to-positive health transition.
The single-patch room view uses `HKMAP/2` records with room-local X and Y, which draw a trail for the current room. [Relay](../tools/live/relay.go) · [Receiver](../src/dev/hkmap/companion/TelemetryServer.java)

## 4. Draw the lower map and handle pinning

The setup app stores a per-title enable switch in Android preferences.
It selects the first valid secondary display, preferring Android's presentation display list.
The app measures the actual window and artwork to calculate the fit.
The tested Thor reported display ID `0` for the upper screen and `4` for the lower screen.
Android supplies both the display ID and the window size at runtime.
The 1920 × 1080 capture size is fixed.

A foreground service owns the loopback listener and adds a touchable overlay to the secondary display.
The window stays out of keyboard and gamepad focus.
`MapSession` checks the title and Build ID and applies the L1 and L3 button transitions.
After 1.5 seconds without updates, the app discards the live position and hides an unpinned preview. A pinned native map stays on screen with **Map paused** until the same session resumes or the player unpins it. The socket allows 10 seconds between reads. A repeated image for the same session, area and revision preserves the existing room layout. Layout changes can reuse the decoded image.
At a doorway the Knight can move up to 12 capture pixels beyond the reported room before the scene changes. If the projection drops out, the display can hold the last mapped position for up to 750 ms. This hold ends immediately when the map key, ownership, life or Shade changes. It adds no trail samples.
A new game session clears the pin and cache.
An explicit open pins the first available owned area once. The relay and app retain up to 14 compressed area images each in RAM.
The relay keeps the observed zones for a root in a session map and prints a registration record when it sees a new pair.
The relay clears these records at a session change.
The app keeps two decoded area images. [AreaImage](../src/dev/hkmap/companion/AreaImage.java#L29) trims transparent borders and keeps the original coordinates for drawing, route sampling and taps. A full 1080p RGBA capture takes 7.91 MiB before trimming.
World decodes on a worker thread, reuses its decode buffer and retains finished tiles when the same PNG is already loaded. It trims detached Quick Map lettering on a copy and skips tiles outside the viewport.
Screen-space area labels avoid each other and the two markers. The original area PNG remains intact. [World rendering](../src/dev/hkmap/companion/WorldAtlas.java)
Room guidance follows a directed graph. The [planner](../src/dev/hkmap/companion/RoomLinks.java#L34) prefers walked paths. Estimated paths can use additional standard exits if both endpoints are mapped in this area. Labels open an area guide by root ID and terrain taps still zoom. The drawing estimates turns from artwork after the room sequence is known. Each position update projects onto the current room’s segments. The app keeps the original points so backtracking reveals the path again. [Directions](../src/dev/hkmap/companion/RoomGuide.java)

[TelemetryServer](../src/dev/hkmap/companion/TelemetryServer.java#L55) notifies the UI of changes. The receiver reuses the last validated frame on identical input and reuses metadata when only the coordinates change. Every sample still updates freshness. Doorway holds and feed expiry have separate deadlines. While the Knight is still, visible trail dots fade on a 60 ms timer for their remaining lifetime. Touch and new positions can redraw immediately. [Thor measurements](performance.md)
Its Canvas view uses the same image-to-screen transform for the artwork, marker, and touch coordinates.
Follow calculates that transform around the current marker on each position update.
Unpin removes the overlay window and exposes the lower app underneath. [Session](../src/dev/hkmap/companion/MapSession.java) · [Display setup](../src/dev/hkmap/companion/SetupActivity.java) · [Renderer](../src/dev/hkmap/companion/MapService.java)

## Field Journal

[Knight](../src/dev/hkmap/companion/KnightPanel.java#L86) renders the active frame’s health and Soul values, including Lifeblood and reserve, plus live Geo. The [journal](../src/dev/hkmap/companion/JournalView.java#L164) updates the meters when readings or pause state change, including while stationary. A stalled feed labels the held values **Paused**. A legacy feed shows the saved set under **Last save**. Live values still work without the reader. [Progress](../src/dev/hkmap/companion/KnightJournal.java#L79), Nail tier, spell tiers and base damage come from the last save. Only the sidebar preference persists across journal sessions on disk.

The [launcher](../tools/start-journal.sh) selects one Eden user directory and the package UID. The [Go reader](../tools/journal/server_linux.go) listens on the Android abstract socket `hk-map-journal-<uid>`. It accepts only that UID. The [client](../src/dev/hkmap/companion/JournalReader.java) checks the peer is Android shell (UID 2000). No external service receives player data.

While the journal is visible the app requests its field list for the slot in `Live_<timestamp>_<profile>` every five seconds on a background thread. The [reader](../tools/journal/read.go) checks file type, size, timestamps, slot and game version. It returns `HKJ1`, slot and modification time, one scalar per line, then a dot on its own line. The [parser](../src/dev/hkmap/companion/JournalSnapshot.java) bounds the response and rejects partial or duplicate fields. A session change drops the snapshot. The overlay keeps rendering the map underneath the journal, preserving the route and viewport.

## Requirements

| Item | Required for the tested setup |
| --- | --- |
| Thor | AYN Thor with its lower display enabled, Android 13 or later, USB debugging, and the built-in Odin Controller. |
| Game | Your own Switch copy of Hollow Knight `1.3.2.9`, Program ID `0100633007D48000`, main Build ID `155C8506C654FB4DB14CC3AA668D029E`. |
| Emulator | Stock Android Eden `1f6734c` with the native CPU layout used for verification. Its runtime must load the four matching module patches and expose its Eden log to the ADB shell. |
| Save | An owned area map. Equip Wayward Compass to display the live marker. |
| Workstation | ADB, JDK 17, Android SDK platform 35 and build tools 35.0.0, Python 3, Clang, `llvm-objcopy`, `llvm-readelf`, and Go 1.21 or later. |

The Program ID identifies the title across updates.
The Build IDs identify exact Switch executables, separate from Eden's version.
A new game executable needs revalidated code and object offsets.
The controller name, L1/L3 input codes `310` and `317`, and loopback ports are fixed.
The relay discovers the event device number at runtime.
The Eden package path below is for the tested package.
The relay accepts the image log path through `HK_MAP_EDEN_IMAGE_LOG`.

## Build and run the native map

### 1. Build on the workstation

Open the root of your copy of the [HK Map repository](https://github.com/alam-zishan/hk-map).
Set `ANDROID_SDK_ROOT` and put the JDK and LLVM tools on `PATH` first.

```sh
sh build.sh
python3 tools/live/build-patch.py --capture-compass
CGO_ENABLED=0 GOOS=linux GOARCH=arm64 go build -trimpath -o build/hk-map-relay tools/live/relay.go
```

This produces `build/hk-map-debug.apk`, `build/hk-map-relay`, and four IPS files in `build/capture-compass/HK Map Live/exefs/`.
The APK uses a local development signing key.
Keep that key to install future builds over the same app.

### 2. Check the Thor and the game

Connect the Thor, accept its USB debugging prompt, and run the model check.
Replace `YOUR_SERIAL` with the serial from `adb devices -l`.
Keep using the same shell for the following commands.

```sh
adb devices -l
SERIAL=YOUR_SERIAL
adb -s "$SERIAL" shell getprop ro.product.model
adb -s "$SERIAL" shell getprop ro.build.version.release
```

In the verified Eden build, long-press the Hollow Knight library tile and open **Info** to check the Program ID.
Apply and verify **Accurate** GPU Mode in [Hollow Knight's per-game settings](../agent-setup.md#1-check-the-device-and-game).
Check the main executable Build ID in the log from a normal launch.
Use the IDs in the [requirements](#requirements) to confirm the game before installing the patch.

```sh
EDEN_FILES=/sdcard/Android/data/dev.eden.eden_emulator/files
adb -s "$SERIAL" shell cat "$EDEN_FILES/log/eden_log.txt" |
  grep -Ei 'build.?id|0100633007D48000|155C8506C654FB4DB14CC3AA668D029E'
```

### 3. Install the APK, relay, and patches

Close Hollow Knight before you copy the patches.
For an upgrade, back up any previous HK Map files and disable any earlier HK Map variant in Eden.
Run `adb -s "$SERIAL" shell pidof hk-map-relay` and stop any old relay with `adb -s "$SERIAL" shell kill PID`, using the reported PID.
Use one matching set of four IPS files.

```sh
ADDON="$EDEN_FILES/load/0100633007D48000/HK Map Live/exefs"
adb -s "$SERIAL" install -r build/hk-map-debug.apk
adb -s "$SERIAL" push build/hk-map-relay /data/local/tmp/hk-map-relay
adb -s "$SERIAL" shell chmod 755 /data/local/tmp/hk-map-relay
adb -s "$SERIAL" shell "mkdir -p '$ADDON'"
adb -s "$SERIAL" push 'build/capture-compass/HK Map Live/exefs/'*.ips "$ADDON/"
```

### 4. Start the app and the relay

Open **HK Map Atlas**, turn on **Enable bottom-screen map**, and select **Open on bottom screen**.
Grant **Display over other apps** when Android asks, then select **Open on bottom screen** again.
Check for an existing relay process before starting another.
Start the relay before loading a save so it can see new image records from the beginning of the game session.

```sh
if ! adb -s "$SERIAL" shell pidof hk-map-relay; then
  adb -s "$SERIAL" shell "HK_MAP_EDEN_IMAGE_LOG='$EDEN_FILES/log/eden_log.txt' nohup /data/local/tmp/hk-map-relay </dev/null >/data/local/tmp/hk-map-relay.log 2>&1 &"
fi
adb -s "$SERIAL" shell pidof hk-map-relay
```

Open Hollow Knight in Eden and load a save in a supported area with the map and Wayward Compass.
Resume Eden if needed. When the map is unpinned, hold L1, click L3, then release L1.
Walk or jump and verify that the lower marker updates.
Check Follow, Reset, and L3 unpin.
Restart the relay and [journal reader](../agent-setup.md#start-the-field-journal) after a Thor reboot.
Start HK Map again if its service has stopped.

## Verify and diagnose

```sh
go test tools/live/relay.go tools/live/relay_test.go
go test tools/journal/read.go tools/journal/read_test.go
adb -s "$SERIAL" shell cat /data/local/tmp/hk-map-relay.log
```

`sh build.sh` runs the companion tests as part of the APK build.
The Java tests cover the pin state, viewport controls, and image receiver.
The Go tests cover position parsing and image assembly.
Live verification also checks controller input and Eden's behavior across room loads. [Test history](../work-explanation.md)

| Symptom | What to check |
| --- | --- |
| The map never opens | Check the enable switch, overlay permission, relay PID, and the relay log for `Reading Odin Controller` and `Connected to HK Map`. |
| The room trail opens | Check that you installed the four IPS files from the `capture-compass` build. |
| **Waiting for area map** persists | Check that all four patches are enabled, the relay has the correct image log path, and it started before the game rendered the area. Restart the game after the relay is ready. |
| **No map for this area** | Check area support and map ownership in the save. |
| The image appears without a marker | Equip Wayward Compass and move to a room the game can place on the map. |

To remove HK Map from play, close the game and disable **HK Map Live** in Eden's Hollow Knight add-ons.
Turn off **Enable bottom-screen map** and stop the relay by its PID.
