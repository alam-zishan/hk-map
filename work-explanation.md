# HK Map work explanation

## Follow Knight and tighter overview

HK Map 0.3.7 caches the visible artwork bounds with the area's bitmap.
Overview fits those bounds inside the lower display and leaves room for the toolbar.
It keeps the visible area labels inside that fit.

Follow Knight applies twice the overview scale and uses each live player position to position the map.
The viewport places that position at the center of the physical lower display, so the map moves under the icon.
A drag or pinch starts from the current view and switches back to manual control.
The Reset button restores the overview from either mode.
If the map is available and the game has no projected position, the preset shows the overview until the next valid position arrives.

The header formats the live area ID with spaces and capitalization.
The game still supplies room IDs for tracking and navigation.

In the Thor test, the Ancient Basin overview kept all three area labels visible and reduced the side margins from 125 to 58 pixels each.
Follow Knight kept the marker centered at the same screen pixel while the map moved underneath it.

## Faster marker position updates

The original native add-on sampled once every eight game frames.
At 60 game frames per second, this produced 7.5 position samples per second.
Eden usually delivered them in pairs about 266 milliseconds apart, so the app normally saw about four new positions per second.

An on-device probe verified that this Hollow Knight build skips Unity's socket initialization.
The title patch now runs the existing Unity socket setup and sends one small UDP packet every two game frames to the relay on the Thor's loopback address.
The relay uses the direct positions while they arrive and falls back to Eden's logs if the direct stream stops.
The game checks for a new image every eight frames and sends PNG data using the existing log path.
HK Map 0.3.6 checks for new positions every 16 milliseconds while the map is visible.

On November 29, 2026, the relay received exactly 30 position packets in each of four complete seconds during a walk on the Thor.
All 169 successive packet pairs were two Unity frames apart.
Android reported 30.00 frames per second for the map overlay, and SurfaceFlinger measured 29.73 frames per second on the lower display.
The 1920 × 1080 Basin image loaded, and pin, unpin, and re-pin worked in stock Eden `1f6734c`.

## Sharper map frames and Knight marker

The live area capture uses a 1920 × 1080 Unity render target, up from 640 × 360.
The render target, CPU texture, and pixel readback rectangle use the same dimensions.
The 16:9 frame and normalized marker coordinates keep the existing map alignment.
The relay sends the PNG at its original size, and the companion draws it at the current zoom.

HK Map 0.3.4 draws the Knight head from a Canvas path with a dark outline and two eyes.
The map position sets the center of the marker.
The marker is about the size of the old yellow dot and stays that size as the image zooms.

On first decode, the companion finds the smallest rectangle that contains the nontransparent artwork and labels.
It caches the center with the bitmap and aligns that point to the lower screen center for the default view and Reset view.
This shifts the artwork and marker together at the same starting zoom.

On November 29, 2026, the new Ancient Basin PNG was 157,152 bytes, up from 27,179 bytes at 640 × 360.
The relay received the complete PNG 0.88 seconds after the first room sample at the Lower Tram.
The screenshot measurements put both the old yellow fill and the new cream fill at 27 × 27 pixels on the lower screen.
The 154,809-byte Waterways PNG reached the relay at 0.88 seconds and appeared on the lower screen within 1.07 seconds of the room sample.
Returning to Waterways showed the cached frame within 0.15 seconds, with no new PNG sent.
At the same zoom, the 1080p frames showed sharper labels and room outlines.
The old Basin view left 24 pixels of space on the Deepnest side and 225 on the Palace Grounds side.
The first centering test used the map panel and still had a 96-pixel difference between the physical top and bottom margins.
With the full display as the target, the Basin art had 125 pixels on each side and about 366 pixels above and below.
The opposite margins in Royal Waterways were within two pixels of each other.
After drag and pinch, Reset view restored the same Basin framing.

## Touch controls on the lower screen

HK Map 0.3.3 opens with 12 percent more zoom.
The Android map view reads one-finger movement as a drag.
Two fingers scale the image around their midpoint and can move that midpoint at the same time.
Lifting one finger sets a new drag starting point.

One viewport transform places the image, marker, and route overlays and converts route taps back to map coordinates.
The view holds its position during live samples and resets when the area or map revision changes.
The Reset view button restores the starting zoom and position at any time while the map is pinned.

On November 29, 2026, the Thor test dragged and pinched the actual Ancient Basin map on display 4.
The marker stayed with the artwork through both zoom directions and during the drag.
Reset view restored the starting placement.
The Unpin button returned to Cocoon, and the L1 and L3 chord pinned the map again while the same game session remained open.

## Automatic area maps

On November 29, 2026, we recorded Eden's Android and disk logs before jumping from `Abyss_03` to `Abyss_02`.
The native L1 map in `Abyss_02` showed Royal Waterways.
The old add-on still reported Ancient Basin with ownership `0` and sent no image.

The game patch now reads the active scene's map zone and the corresponding map ownership flag from `PlayerData`.
The Basin root covers the Abyss and Lower Tram zones.
The Waterways root covers the Waterways and Isma's Grove zones.
The capture key uses the save slot, area, and the version of the game's `scenesMapped` list.
The relay and companion select the image for that key when the active area changes.

The renderer makes a private copy of the chosen map root and lets the game's `SetupMap` apply room visibility to that copy.
It keeps the game's map visuals and draws them with a separate camera on a private layer.
The renderer saves the camera projection with the PNG so the live marker uses the same frame.
The original L1 map and gameplay keep their existing cameras and input.
The additional IPS file holds the private renderer and must match the main and SDK patch files.

The first automatic build rendered Ancient Basin at the tram before L1 opened.
On entering `Abyss_02`, it sent a 38,942-byte Waterways PNG and kept the map pinned.
The relay received the Waterways image about five seconds after the room change.
The lower marker sat in the same gray passage as the native compass and tracked the Knight in both axes.
The first image clipped the Fungal Wastes and City of Tears labels.

The faster build checks for a new area at each position sample and can render while the room finishes loading.
The patch sends up to eight PNG chunks per game frame and adds one log block after the last chunk so Eden writes the remaining image bytes.
The relay checks for new file data every 50 milliseconds, starting after the bytes already present.
The camera also includes active text meshes when it measures the region's bounds.
[Eden debug message buffering](https://github.com/eden-emulator/mirror/blob/d99a8c65ccfdd7dcf9ff80a8aac0ff8109998c47/src/core/hle/kernel/svc/svc_debug_string.cpp#L14-L67)

In the Thor test, the relay received a 27,464-byte Waterways PNG 206 milliseconds after the first `Abyss_02` room sample reached the workstation recorder.
The first lower-screen sample with the new image completed within 339 milliseconds of the room sample.
The image showed all three exit labels.
The upper screen stayed in gameplay through the transition.
On the return trip, the Basin image reappeared on the drop and the cached Waterways image appeared within 159 milliseconds of the first `Abyss_02` sample.
The screen recorder saw no waiting message on the return, and the game sent no new PNG.
The fresh native L1 view showed the same three labels and placed its compass in the same entrance passage as the lower marker.
We left the map pinned at the Waterways entrance.

## Ancient Basin marker alignment and zoom

In `Abyss_03`, the lower marker sat about 152 pixels below the native marker on a 640 by 360 reference.
The Knight stayed still, and opening L1 brought the lower marker back within about 3 pixels of the native icon.
The cached image stayed the same while the old patch projected the marker with the current game map framing.

The capture now records three reference points using the same camera that draws the PNG.
The game uses that saved framing to project later positions into the image.
The companion trims the Basin image margins and applies the same crop to the marker.
On the Thor, the crop enlarges the art by 25 percent.
[Unity viewport coordinates](https://docs.unity3d.com/2017.4/Documentation/ScriptReference/Camera.WorldToViewportPoint.html)

With 0.3.2, we captured the map in the Lower Tram and then exited to `Abyss_03`.
At the test spot, the pinned marker occupied the correct upper corridor before L1 reopened.
The sample stayed at approximately `(0.4901, 0.3088)` in the cached image before and after opening L1.
The native icon was in the same corridor.
We moved the native world map and closed it while the Knight stood at the test spot.
The lower marker reported the same coordinates through that test and stayed pinned.

## Native art pin on the Thor

The manual L1 test loaded the same save at the Lower Tram and let Hollow Knight open its original map.
The Unity patch captured the original view and kept its PNG alive while it sent one chunk per frame.
The relay recovered a 39,713-byte image from Eden's disk log and forwarded it over TCP port 42681 on the Thor.
The lower screen showed the original room shapes, dark fills, text, and bench icon after L1 release.
The captured frame also included the upper HUD and a stationary copy of the original Knight icon.
The companion drew its own yellow marker using the live image coordinates.

The projected marker stayed at the tram entrance while the Knight was inside the tram, which is how the game handles that interior.
Exiting to `Abyss_03` kept the same image pinned and updated the active room.
The reviewer moved left and right, and the marker moved left and back on the lower screen.
At the tram entrance, the native Knight icon and the companion marker both sat about 52.4 percent across their respective images.
L3 restored Cocoon, and a new L1 and L3 chord restored the map from cache.

The first transfer exposed a 2.17-second gap in the Android position log while Eden sent the image.
The relay received the complete PNG about five seconds after Unity encoded it.
The doorway test reused the cached image and received no new PNG.
The first chord did not persist during that gap, and re-pinning after receipt worked.
The updated relay recognizes truncated image records as signs of current transfer and keeps accepting buttons during the gap.
It still checks the whole PNG from disk before it displays the artwork.

The final test patch disables only the original Compass renderers during the private camera draw and restores them immediately.
The updated relay and the new patch passed a cold L1 and L3 pin on the first chord and received a 38,337-byte image.
The native white Knight icon was visible when L1 reopened on the top screen.
On the lower display, the baked icon was gone and the pin persisted across the tram exit.
The final relay received the image about 4.5 seconds after encoding.
The map was visible at the 10-second check, and the test did not measure the exact first paint.
The Knight moved left and right in `Abyss_03`, the lower marker followed, and L3 restored Cocoon.
The reviewer pinned the map again and left the Knight at the Ancient Basin tram entrance.
The captured HUD remains visible, and the hidden capture still has no usable artwork.

## Regional renderer and routing in 0.3.0

- The Android receiver accepts a regional state row and a PNG with visible room bounds and directed passages.
  The image cache uses the save session, area, and map revision as its key.
  Loading another room in the same revision keeps the current background.
  A changed revision waits for new art, and an unowned area displays a no-map message.
- Full and cropped views draw the same cached bitmap with different viewport bounds.
  The app converts a touch from display coordinates back to a point in that bitmap and asks for confirmation when rooms overlap.
  The app searches for up to three loop-free room routes and highlights the next room while the Knight moves.
- Trail dots are sampled from positions in visible rooms for the current image revision.
  The latest direction arrow uses two points from the same room.
  A confirmed increment in the feed's life number moves the current trail into the previous-life slot.
  The Shade action checks the current map, the native marker fields in the feed, and the crop before offering guidance.
- A generated feed exercises image delivery, a room reveal at a new revision, routing, two lives, and a return to cached art.
  The Thor test verified the lower-screen map, two route choices, crop and full views, simulated Shade, map reveal, unmapped display, and L3 restoration.
  The stock Eden relay still sends room-local positions.
  The live room view now uses dots and a direction arrow.
  The native map experiments below test the source for pixels and regional state.

### Switch build inspection

- The owned Switch executable matched Build ID `155C8506C654FB4DB14CC3AA668D029E`.
  The executable sections passed their embedded hash checks.
  IL2CPP metadata version 23 identifies the fields below.
- The optional map-state probe reads the active profile, saved respawn map zone, bench state, Quill, charm slot 1, map ownership flags, visited and mapped counts, mapped list version, and Shade scene.
  Its bench hook calls the original game logic once and records its Boolean result.
  The probe sends `HKMAP-MAP/1` and `HKMAP-BENCH/1` through Eden's existing log.
  It has no image output and the installed relay continues to send room positions.

The November 28, 2026 Thor test loaded save 1 at the Lower Tram bench in Hollow Knight `1.3.2.9` on stock Eden `1f6734c`.
Logcat received live `Room_Tram` positions and the map-state record.
The record reported saved zone 29, Quill present, 207 visited entries, 253 mapped entries, and mapped list version 81.
The Shade scene field reported `Ruins2_04`.
The scene field alone cannot establish whether the Shade is visible on the native map.
Holding L1 showed the native Ancient Basin map and a Knight marker on display 0 while display 4 showed the room grid.
The probe's charm slot 1 bit was clear, so the bit alone cannot tell the companion whether the native marker is visible.
Standing and sitting again changed the bench flag from 0 to 1 and logged `HKMAP-BENCH/1 0`.
The mapped count and list version stayed at 253 and 81.
A bench visit that adds a room still needs verification.

| Switch code or field | Finding for this build |
| --- | --- |
| `GameManager.UpdateGameMap` at `0x7BFD98` | Calls `PlayerData.UpdateGameMap` and returns its result. |
| `PlayerData.UpdateGameMap` at `0x86462C` | Checks the Quill and map ownership, then adds eligible visited rooms to `scenesMapped`. |
| `GameManager.SetCurrentMapZoneAsRespawn` at `0x7BFBF0` | Copies the current scene's map zone into the saved respawn zone read by the probe. |
| `GameManager.GetCurrentMapZone` at `0x7C31B8` | Reads the active scene's zone. Use the active zone for area lookups during travel. |
| `GameMap.SetupMap` at `0x7C0228` | Changes the active state of map child objects. |
| `GameMap.PositionCompass` at `0x7CA5FC` | Moves the compass and changes its visibility. It can also write the saved Shade map position. |
| `Camera.Render` at `0xA56C24` | The executable includes Unity's explicit camera render call. |
| `Texture2D.INTERNAL_CALL_ReadPixels` at `0xF10060` | Verified against the paired name and function tables and the native function's rectangle and coordinate arguments. |
| `Texture2D.EncodeToPNG` at `0x9EA8F0` | The executable includes the managed entry for PNG encoding. |
| `Texture2D::EncodeToPNG` at `0xF10154` | The native PNG encoder is the next entry in the Unity registration table after pixel readback. |

The render entries came from offline inspection.
The private camera still needs an isolated set of render objects and a test that confirms the pixels, room placement, and gameplay frame time.
Calling `SetupMap` or `PositionCompass` on the live game map would change the same objects that normal gameplay uses.
Keep those calls out of the capture path.

### Capture development tests

The first capture target is the Ancient Basin map visible from the Lower Tram.
The reviewer saved a native L1 reference from display 0 to compare room shapes, labels, markers, and dark rooms against the captured image.
The private capture image can have a transparent background where L1 shows dimmed gameplay.

| Patch build option | Purpose |
| --- | --- |
| `--capture-lookup` | Report when the game finds the native map and HUD camera. |
| `--capture-probe` | Test whether a private copy of the HUD camera can output a PNG while the player opens L1. |
| `--capture-paced` | Test whether sending one PNG chunk per Unity frame preserves the complete image in Eden's Android log. |
| `--capture-feed` | Add the current area, room, ownership, and mapped list version to the image feed. |
| `--capture-hidden` | Try rendering a private copy of the area map while the top map stays closed. |
| `--capture-project` | Try hidden rendering and send the Knight's position in image coordinates. |
| `--capture-guard` | Read the script types on the native area map without changing any objects. |
| `--capture-visuals` | Keep the approved visual scripts on the inactive copy before rendering. |
| `--capture-pinned` | Capture the native L1 view once and send a separate live marker. |
| `--capture-compass` | Capture the native L1 view with its original marker suppressed only for the private camera draw. |

The first device run stopped before producing a PNG.
A branch returned into the capture routine instead of the normal game update.
The corrected lookup found the Ancient Basin map and HUD camera on the Thor.
The next test rendered to a private 640 by 360 Unity texture and called the game's PNG encoder.
Eden logged the start of a 39,816-byte PNG, but the Android log only carried parts of 15 of the expected 104 chunks.
Live positions and normal gameplay continued after the render.

The paced probe sends one 384-byte chunk per Unity frame after encoding.
A Unity garbage-collection handle keeps the byte array available until the final chunk leaves the game.
Eden still groups several messages before it writes to logcat, where this build cuts the group short.
Eden's own log file kept all 104 chunks for a 39,610-byte PNG.
The reviewer decoded that image and matched the native room shapes, dark fills, area names, blue bench icon, and Knight marker.
The visible probe also captured the normal HUD in the upper left, so it serves as a comparison image for the hidden capture.
The background came from the private camera and left out the dimmed game view behind L1.

The relay combines the chunks for one capture frame, checks the PNG, and forwards the original bytes to the Android receiver.
It continues to read position updates during the transfer and drops an incomplete image if the save, area, ownership, or map revision changes.
The file reader takes image bytes from Eden's disk log while position and state still arrive through Android logcat.
Eden's disk logger buffers writes, so timing needs a test with the lower display in use.
[Eden debug batching change](https://git.eden-emu.dev/eden-emu/eden/pulls/3744) and [Eden file logging source](https://github.com/eden-emulator/mirror/blob/v0.2.1/src/common/logging.cpp#L231-L273).

The first hidden integration run reported the owned Ancient Basin map and its revision, but emitted no image.
The lower screen pinned to its waiting message, stayed open after L1 release, and returned to Cocoon on L3.
The top screen stayed at the bench without a hidden map render.
After opening L1, the game sent a projected marker at image coordinates (352, 111) in the 640 by 360 reference.
That point is inside the native Knight icon in the visible capture from the same bench.
The read-only guard test found 37 scripts on the source area, so the requirement for zero scripts blocked that capture.
The script list includes room outlines, area transitions, text localization, map pins, and PlayMaker objects.

The next test allowed eight visual script types in the private copy and removed the other scripts before enabling the copy.
Without an L1 press, the game created the copy and encoded a 4,101-byte image.
All 230,400 pixels in that image were transparent, and the relay rejected it.
The top game remained visible and the lower view continued to wait for an image.

## Work completed on the Thor

The first working build shows the Knight's live position and recent path on the AYN Thor's lower display.
It leaves Hollow Knight running in stock Eden on the upper display.
The path resets at a room change because its points belong to the current Unity scene.
Version 0.2.1 used room-local positions and had no region layout or map ownership checks.

### 1. Identify the game and test input

- Eden reported Hollow Knight Program ID `0100633007D48000` and executable Build ID `155C8506C654FB4DB14CC3AA668D029E`.
  The Program ID identifies the title, and the Build ID identifies the exact executable the patch targets.
- ADB verified the Thor and identified its upper display as 0 and lower display as 4.
  We used ADB screen captures to check both physical displays during testing.
  scrcpy can mirror those displays for inspection from a workstation.
- Android's injected L1 long-press did not open the map in Eden during the first input test.
  The Thor's Odin Controller exposed a Linux input device, and a timed key-down and key-up on that device opened the native map.
  The Thor reported Linux key codes 310 for L1 and 317 for L3.
  Tests verified the controller name before injection and released held inputs on exit.

### 2. Prove the connection and find the live position

- We built a small Switch homebrew probe with libnx to test a local TCP connection from Eden.
  The build converted the executable into an NRO, the Switch homebrew format, and embedded NACP metadata for the title's name and identity.
  Eden accepted the rebuilt probe and its message reached port 42681 on the Thor. [Probe source](tools/switch-probe/probe.c)
- We matched the Switch executable to Eden's Build ID and inspected its Unity IL2CPP metadata.
  IL2CPP compiles Unity game code into native machine code.
  The metadata gave us names and locations to investigate for the active scene and the Knight's transform.
- Eden's guest debugger confirmed that the scene name and X/Y coordinates changed as expected during walking, jumping, and a tram door transition.
  One software breakpoint then caused Eden's native CPU mode to exit with `SIGTRAP`.
  We reopened the save, used memory reads for the remaining checks, and removed the temporary debugger setup.

### 3. Get live data from the game into the Android app

1. **Game patch.** Eden applies an IPS32 executable patch for this title and Build ID.
   A small ARM64 routine runs at the start of `HeroController.Update` and samples every eighth game frame.
   It asks Unity for the Knight's `Transform.position` and the active scene name, then returns to the normal update.
   It sends the room name and the two 32-bit float bit patterns through the game's existing Switch SDK debug function.
   The installed patch runs without the debugger, and its code offsets depend on the verified build and native CPU layout. [Patch code](tools/live/position.S) · [Patch builder](tools/live/build-patch.py)
2. **On-device relay.** A Go process runs under the Thor's ADB shell account.
   It reads `YuzuNative` entries from Android logcat, decodes the float values, and reads L1/L3 from the Odin Controller device in parallel.
   It sends tab-separated `HKMAP/2` records with title, build, room, X/Y, and button states to `127.0.0.1:42681`.
   The area field currently repeats the room ID.
   The relay sends new button edges immediately when it has a fresh position. [Relay code](tools/live/relay.go)
3. **Android companion.** The Java `ServerSocket` listens on the Thor's loopback interface and checks the title and build in each record.
   `MapSession` turns the L3 press edge into a pin when L1 is held, and an unpin when a map is already pinned.
   Version 0.2.1 uses a foreground service and a nonfocusable `WindowManager` overlay on the lower display.
   The app removes that overlay on unpin so Cocoon can show and receive touch.
   The overlay uses Android `Canvas` to draw the current room's path and marker from the position samples. [Session code](src/dev/hkmap/companion/MapSession.java) · [Overlay code](src/dev/hkmap/companion/MapService.java)

### 4. Fix the display and update failures

- The first Android activity took focus on the lower display while its window could not accept focus.
  Android reported an input dispatch timeout.
  Moving the map into a foreground service let Eden and Cocoon retain their windows.
- Eden wrote its disk log in batches about 19 seconds apart in the test.
  The map feed expired after 1.5 seconds, so the first overlay could lose a pin.
  Android logcat delivered the same samples about every 0.27 seconds, with two guest records sometimes joined into one line.
  The relay now reads logcat and selects the newest record in each line. [Eden logging source](https://github.com/eden-emulator/mirror/blob/master/src/common/logging.cpp)
- The final Thor test verified L1 preview, L1 plus L3 pin, persistence after releasing both buttons, and Cocoon returning on L3 alone.
  The Knight walked right and then left in the Lower Tram.
  The game X samples went from `22.92390` to `29.72992` to `25.57991`, and the marker moved in both directions.
  We left Eden focused with the lower route pinned.

## Proposal for the native region map

**Recommended approach.** Let the user's installed game draw the same region map that L1 would show into an off-screen render texture.
The companion can keep that image on the lower display and move the marker using coordinates from the game's map.
The game should keep drawing and accepting normal input on the upper display.

### What we know about the renderer

- **Verified on desktop.** MapChanger's source locates the quick-map area title below the HUD camera and finds the room sprites under the game's map object.
  It also calls the game's `GameMap.PositionCompass` and reads its compass icon.
  These are concrete places to inspect in the installed Switch build. [Map hierarchy](https://github.com/syyePhenomenol/MapChanger/blob/d32b807515acce3411ef4fddf97b3d6161f4875c/MapChanger/Map/BuiltInObjects.cs#L65-L94) · [HUD quick-map title](https://github.com/syyePhenomenol/MapChanger/blob/d32b807515acce3411ef4fddf97b3d6161f4875c/MapChanger/Map/BuiltInObjects.cs#L143-L146) · [Compass placement hook](https://github.com/syyePhenomenol/MapChanger/blob/d32b807515acce3411ef4fddf97b3d6161f4875c/MapChanger/Map/BehaviourChanges.cs#L157-L175)
- **Supported by Unity.** A camera with a `RenderTexture` target draws into an image in memory.
  A second camera or a private copy of the relevant render objects could isolate that image, depending on which cameras and UI modes the game uses.
  A screen-space overlay canvas, if the Switch map uses one, needs a camera-renderable copy or another suitable capture point. [Unity camera target](https://docs.unity3d.com/560/Documentation/ScriptReference/Camera-targetTexture.html) · [Unity canvas render modes](https://docs.unity3d.com/2017.4/Documentation/Manual/class-Canvas.html)
- **Verified on the Switch build.** The manual capture uses the live map object, the HUD camera, and the Compass position calculation.
  The private copy still needs a successful hidden render.

### Where the hidden render runs

A Unity camera is a virtual viewpoint inside the game.
The proposed camera looks at the quick-map objects in a private render pass, with its view centered on the region layout.
It draws those objects into a `RenderTexture`, an image in GPU memory.
The companion receives a copy of the resulting pixels after the game reads them back and encodes them.
The game's normal camera supplies the top-screen picture. [Unity camera target](https://docs.unity3d.com/560/Documentation/ScriptReference/Camera-targetTexture.html) · [Unity RenderTexture](https://docs.unity3d.com/560/Documentation/ScriptReference/RenderTexture.html)

| Component | What it exposes |
| --- | --- |
| Hollow Knight | Its Unity scene and map objects are the proposed source for the private camera, region artwork, and compass position. |
| Stock Eden | The verified add-on path applies our title-specific executable patch. Its Android renderer presents the emulated game's display through an Android surface. We found no public interface that gives the companion a separately drawn quick-map texture. [Eden Android surface code](https://github.com/eden-emulator/mirror/blob/1cd2ecd562c5679c3220129259b64d3f38b862cf/src/android/app/src/main/jni/native.cpp) |
| Android | The companion can draw to a window on the lower display. On the tested Android 13 build, MediaProjection captures display output into a surface. The game must still draw any map content that we want to capture. [Android MediaProjection](https://developer.android.com/media/grow/media-projection) |

1. Inspect the native L1 map in an area with a purchased map and identify the room sprites, labels, and compass objects that contribute to the view.
   Check the Switch IL2CPP metadata and executable for render texture allocation, camera rendering, and pixel readback.
2. In a separate render path inside the game, use those visual objects and render the map once with a private camera targeting a `RenderTexture`.
   If the visible quick map uses a screen-space overlay, give the private copy a camera-renderable layout.
   Keep the private camera out of the top screen's render pass and run it outside the L1 input state. [Unity Camera.Render](https://docs.unity3d.com/2017.4/Documentation/ScriptReference/Camera.Render.html)
3. Read the result after rendering and send one image to Android.
   The first experiment can time a single `ReadPixels` call during a transition.
   Measure its frame-time cost because synchronous readback can wait for the GPU.
   Check whether the installed Switch build supports asynchronous GPU readback before choosing it for regular use.
   The standalone Switch probe proved loopback for a separate title, and the working capture uses Eden's disk log to transfer the PNG. [Unity ReadPixels](https://docs.unity3d.com/2017.4/Documentation/ScriptReference/Texture2D.ReadPixels.html) · [Unity asynchronous readback](https://docs.unity3d.com/2018.3/Documentation/ScriptReference/Rendering.AsyncGPUReadback.html)

### How the background and live marker fit together

1. **Build the background with the game's map rules.** Read the active region and the visibility state the native quick map uses.
   Keep map ownership, the rooms already drawn by the game, and game-owned pins and labels.
   An earlier test gave the native message “Do not have a map for this area.”
   The successful Ancient Basin comparison used a save with that map acquired. [Desktop map ownership and room visibility hooks](https://github.com/AuthorX/SteadyHands/blob/f074b3b9fc5e0f3fec74ea9944d513c25c890ff4/SteadyHands/SteadyHands.cs#L99-L109)
2. **Render and cache the background.** Render one full regional background without the moving compass and keep it in the companion's session cache.
   The Android receiver now accepts a compressed PNG alongside its area revision and visible room list.
   The relay will need to deliver that record from the game and continue passing the small state updates.
3. **Ask the game where the compass belongs.** Read the native compass position after the game calculates it, or call its placement logic on the private view if we can verify that it has no gameplay effects.
   Project the result through the same camera and crop used to make the background.
   Send `map revision, u, v, compass visible`, where `u` and `v` are fractions of the saved image from the upper-left corner.
   For an uncropped render, Unity viewport `(x, y)` becomes image `(x, 1 - y)`.
   The Android app draws the native compass image as a separate layer when the revision matches the background and the game says the compass is visible. [Unity viewport projection](https://docs.unity3d.com/560/Documentation/ScriptReference/Camera.WorldToViewportPoint.html)
4. **Keep the map steady while you play.** Update the marker as fresh samples arrive and keep the background cached until its content changes.
   When you cross a doorway within the same region, switch to that room's position on the same image.
   If the native compass only updates when the map opens or uses room-level positions, test its behavior before promising continuous within-room precision.
   An accurate within-room marker would then need the game's room-specific coordinate conversion as an additional source.

The saved image solves the region layout, style, and image size.
The compass projection supplies the separate link from game coordinates to a point on that image.
The current path contains room-local coordinates, and those coordinates alone cannot tell Android where the room sits on the region artwork.

### Cache rules for room and area changes

Treat a room load as a check for the active map area.
Use the game's quick-map area identifier for the lookup.
Key the in-memory cache by game build, save session, area, and visible map revision.
The revision changes when the game changes the artwork it would display, such as a map purchase or a normal bench update that adds rooms.
If the game has no revision counter for the rendered map, derive one from the native visible rooms, pins, and other state that changes the background.
Clear the session cache on save changes or reloads in the first version.
Reuse across game reloads only after the game supplies a stable save identity and confirms that the visible map state matches the cached image.

| Game event | Lower-screen result |
| --- | --- |
| Enter a mapped room in the same area | Reuse the current image and update the compass when a position for that room arrives. |
| Enter a dark room in an area with a map | Reuse the same image and leave the room dark. Apply the native compass visibility rule and leave the trail out of the dark room. |
| Enter a different area with a purchased map | Show the matching cached image if its map revision is current. Clear the previous area's image while rendering a cache miss. |
| Enter an area without a purchased map | Show the native no-map state and clear the image, compass, and trail from the previous area. |
| Bench updates the map | Invalidate the affected area's image once the game has committed the new visible rooms. Render the new revision when the area is shown. |

Check whether the native map has changed after loading completes.
A discovery alone does not advance the visible map revision.

#### Bench update signal

Desktop mod source shows that `GameManager.UpdateGameMap()` returns a Boolean and is associated with the game's “Map Updated” prompt.
It also reads `PlayerData.scenesMapped` as one input to room visibility.
Search for the same function and state in the installed Switch build. [Desktop map update hook](https://github.com/syyePhenomenol/MapChanger/blob/d32b807515acce3411ef4fddf97b3d6161f4875c/MapChanger/Map/BehaviourChanges.cs#L267-L280) · [Desktop mapped-room list](https://github.com/syyePhenomenol/MapChanger/blob/d32b807515acce3411ef4fddf97b3d6161f4875c/MapChanger/MonoBehaviours/BuiltInObjects/RoomSprite.cs#L63-L83)

Eden carried the bench event when the probe wrote it to the game log.
The capture path will need to compare the applied map state before assigning a regional revision.
The companion can then refresh the affected area images as soon as the revised state is available.
Compare revisions across areas because more than one area may have pending discoveries.
Test one bench sit after a new room discovery and a second sit with no new map changes.

### Load-time targets

These are prototype targets for the Thor.
See the [automatic area map test](#automatic-area-maps) for the measured first Waterways load at 640 by 360 pixels.
Start with a `1024 × 768` RGBA image for the benchmark, which uses 3 MiB before compression.
Both view modes use the same decoded image, so switching modes needs no second decode or guest render.

| Load path | Target | Work |
| --- | --- | --- |
| Same area and same revision | 0 ms of background loading | Leave the image in place. Update the marker on the next valid position sample. The current test feed delivered samples about 270 ms apart. |
| Return to another area with a decoded image in memory | 17–33 ms after the companion receives the ready area event at 60 Hz | Select the cached image and present it within two display frames. The current companion checks for updates every 55 ms. |
| New area or changed map revision with no cached image | 500 ms at the 95th percentile after the companion receives the ready area event | Render once, read back pixels, encode, transfer, decode, and display. |

Use 150 ms of the cold-load budget for rendering and readback, 100 ms for encoding, 100 ms for transfer and decoding, and up to 33 ms to present at 60 Hz.
The remaining budget covers scheduling and delivery within the image pipeline.
Report the game room-load duration and the ready event's delivery time separately.
Record when map state becomes ready in the game, when Android receives the event, and when render, image arrival, decode, and first presentation complete.
Match records by transition ID and use timestamps from the same clock when calculating a time difference.
Report the median, the 95th percentile, and the longest added gameplay frame for each load path.

### Map views and route marks

- **Uncropped.** Fit the full rendered area to the lower screen with its original aspect ratio.
- **Cropped.** Zoom the same cached image around the current mapped room and nearby visible rooms.
  Use the same crop transform for the image, compass, and trail.
  Use the full area view when the current room has no usable crop.
  Toggling the view only changes how Android draws the cached image.
- **Route.** Draw spaced dots at valid mapped positions.
  Use the native compass rule for showing route marks so they do not reveal your position when the compass is hidden.
  Use a small arrow at the newest moving point if direction is useful.
  Derive its direction from successive mapped positions inside the same room.
  Retain room ID, sample order, and time for later work on overlapping routes.
  Depth and overlapping directions can wait.

### First experiment on the Thor

1. Open the native L1 map in one area with an acquired map and record the layout and compass placement at two positions.
   Include a doorway between two mapped rooms in the same region.
2. Trace the Switch map object's region, visibility, transform, and compass fields.
   Render one map-only frame off-screen and compare it with the visible L1 reference.
   Confirm the frame contains the correct rooms and that the normal gameplay view stays on top.
3. Pin the captured frame on the lower display and walk across the same doorway.
   Verify the same-area cache hit, the cold-area load, and a return to the cached area.
   Compare both map views and confirm they use the same background.
   Verify marker alignment, gameplay input and frame time, the effect of removing Wayward Compass, a dark room before and after a bench update, and an area with no purchased map.

If a hidden render cannot isolate the map, the fallback is to capture a normal L1 view when the player opens it and refresh that cache on the next deliberate open.
That fallback still needs native compass coordinates and a way to keep the captured marker out of the cached background.
The open-source project can distribute the patch and companion code while the map pixels come from the user's running game.

## Routing backlog

- [Route to Shade](features/death-route.md) covers a return route using the current and previous lives.
- [Route here](features/route.md) covers route choices to a destination selected on the map.
