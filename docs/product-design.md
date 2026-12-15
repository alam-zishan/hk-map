# HK Map product design

HK Map gives Hollow Knight a dedicated map screen on the AYN Thor.
You can pin the game's own area map to the lower display, release L1, and keep playing on the upper display.
The lower map stays open and updates the Knight's position.

This document records the 0.3.8 design. See [current features](../FEATURES.md) for the live Atlas build.
The [architecture and run guide](architecture.md) explains the implementation and installation.

## The player experience

1. Open your save in stock Eden with HK Map set up on the Thor.
2. Hold **L1** to preview the map.
3. While you hold **L1**, click the left stick (**L3**) to pin it.
4. Release **L1** and continue to move, jump, or attack on the upper display.
5. On the lower touchscreen, drag to pan, pinch to zoom, or tap **Follow Knight** to zoom to twice the overview scale and keep the marker centered.
6. Tap **Reset** to fit the area map again.
7. Click **L3** or tap **Unpin** to return the lower display to the app underneath, such as Cocoon.

The overview fits the visible artwork and labels around the screen center.
The Knight head maintains its size as the map zooms.
The header shows the area name, such as **Ancient Basin**.
A drag or pinch switches Follow Knight to manual control.
Follow Knight stays selected as you move between areas during the same game session.
A game restart clears the pin.

## Map rules

| Situation | Result |
| --- | --- |
| You own the map for a supported area | The lower display shows the game's room shapes, labels, and map pins. |
| You enter a room that the game has yet to map | The room uses the game's current map visibility and dark fills. |
| You sit at a bench and the game updates its mapped-room list | The changed list revision makes the patch eligible to capture a new image. |
| You have the map but have yet to equip Wayward Compass | The area image is available and the Knight marker stays hidden. |
| You enter a supported area for which you own the map | A matching image appears from cache or the game makes a new one. |
| You enter an unowned or unsupported area | The regional view shows **No map for this area**. |

The game decides map ownership and room visibility.
That preserves the normal reasons to buy a map, explore, and sit at a bench.
The companion briefly shows **Waiting for area map** when the area is owned and its image is still on the way.

## Why we chose this design

| Approach | What it gives us | Why we chose the current approach |
| --- | --- | --- |
| Keep L1 pressed or mirror the upper screen | A quick way to see the game's own map. | Holding L1 leaves Hollow Knight in its map input mode, which limits jumping and attacking. A mirror also carries the rest of the upper-screen image. |
| Capture a frame when the player opens L1 | A snapshot of the exact visible view. | The first working capture included the HUD and a fixed copy of the Knight marker. Each new area needed an open map to supply the next image. |
| Use a static image and calculate the marker | A background that is simple to package and draw. | A static atlas needs separate room geometry, coordinate calibration, and rules for ownership and discovered rooms. The game already has all three. |
| Add a map integration to an Eden fork | A place to add a second output or a custom data interface. | A fork would ask users to install a custom emulator. Stock Eden already loads a title-scoped patch, which gives HK Map access to the game's map state. |
| Render the game's own map in a private camera | A fresh native image when map content changes and a small live marker update as the player moves. | This preserves the game's visual and progression rules and lets the companion keep the map open independently of L1. |

## What is ready

The native regional map works in Ancient Basin and Royal Waterways on the tested Switch build and stock Eden.
The Thor tests covered live tracking, pin and unpin, touch gestures, Follow Knight, Reset, and a transition between the two areas.
In the Thor timing test, the 1920 × 1080 Royal Waterways map appeared within 1.07 seconds on first entry and 0.15 seconds on cached re-entry. [Test history](../work-explanation.md#sharper-map-frames-and-knight-marker)

The source is public and the current setup requires a workstation, build tools, and ADB.
The player must install the APK and three game patches, grant overlay permission, and start the relay again after a reboot.
Compatibility evidence comes from one Thor and one game and emulator combination. [Requirements](architecture.md#requirements)

The demo feed exercises room cropping, route selection, and recovery after death with generated data.
Live routing needs verified room boundaries and passable exits from the Switch game.
Live Shade recovery also needs a verified death event and Shade position.
Configurable button bindings and coverage of other areas are future work. [Route design](../features/route.md) · [Shade design](../features/death-route.md)
