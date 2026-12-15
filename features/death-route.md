# Shade recovery

Offer **Route to Shade** on the pinned lower map after the Knight respawns from a death that left an active Shade.
Show the action only while the Shade is on a visible room in a purchased map and its native marker falls inside the displayed crop or full area view.
The action shows guidance on request.
Keep the current life's trail and the previous life's trail.

## Companion status

Atlas 0.4.2 projects the active Shade from the game into the current owned map. The Thor displayed the correct marker and a four-room guide to an existing Shade in Crystal Peak. The relay infers life changes from health. The **Previous life** button appeared after a respawn on the Thor. The full trail, Jiji and recovery still need live verification.
The guide tolerates 12 capture pixels of movement past the active room during a crossing. A pinned map can hold the previous position for up to 750 ms when the marker drops out. A change of life or Shade cancels the hold immediately. The Shade still has to be inside its mapped room.
See [current features](../FEATURES.md) for evidence and source locations. The remaining sections describe design goals and earlier research.

## What the game can tell us

Team Cherry describes the Shade as what remains of the Knight after a death and confirms that Jiji can summon it away from the death location. [Team Cherry's Shade description](https://www.teamcherry.com.au/blog/a-hrefhttpteamcherrycomauoctober-update-the-mystic-jiji-titlelink-to-october-update-the-mystic-jijioctober-update-the-mystic-jijia)

The desktop Modding API for Hollow Knight 1.5.78.11833 calls `BeforePlayerDeadHook` before the original `GameManager.PlayerDead` routine and `AfterPlayerDeadHook` after the routine completes.
It also exposes save-load and scene-change events.
Use this order as a reference when tracing the Switch death and respawn paths. [Desktop game version](https://github.com/hk-modding/api/blob/3ea7ee5e6919bbb60da4d8c32851422141fe759c/hollowknight.version) · [Death wrapper](https://github.com/hk-modding/api/blob/3ea7ee5e6919bbb60da4d8c32851422141fe759c/Assembly-CSharp/Patches/GameManager.cs#L57-L64) · [Desktop hook reference](https://hk-modding.github.io/api/api/Modding.ModHooks.html)

HKMirror exposes the desktop game's `PlayerData.shadeScene`, `shadeMapZone`, `shadePositionX`, `shadePositionY`, and `shadeMapPos`.
It also exposes `GameMap.shadeMarker` and `PositionCompass(bool posShade)`.
Inspect the native marker's visibility and placement after the game updates it.
The saved world position, map position, and last recorded position of the Knight each need separate checks. [Shade fields](https://github.com/TheMulhima/HKMirror/blob/5a948bcdd28dcbec4fc1acaafc19621e14eef625/HKMirror/PlayerDataAccess.cs#L244-L307) · [Native marker](https://github.com/TheMulhima/HKMirror/blob/5a948bcdd28dcbec4fc1acaafc19621e14eef625/HKMirror/Reflections/InstanceClasses/Classes/GameMap.cs#L217-L221) · [Native compass method](https://github.com/TheMulhima/HKMirror/blob/5a948bcdd28dcbec4fc1acaafc19621e14eef625/HKMirror/Reflections/InstanceClasses/Classes/GameMap.cs#L474-L477)

The desktop Hollownest Save Editor uses the literal `None` to detect a cleared Shade and notes that the other fields can retain old coordinates.
Treat this value as a candidate until the Switch build confirms how the game creates, moves, and clears a Shade. [Desktop save reader](https://github.com/Chace-Berry/Hollownest-Save-Editor/blob/main/src/main.rs#L2657-L2671)

As of 2026-11-28, stock Eden `1f6734c` and Switch Build ID `155C8506C654FB4DB14CC3AA668D029E` have verified room and player position telemetry.
Death events, Shade fields, native marker projection, and map visibility on that build remain open. [Thor measurements](../work-explanation.md#2-prove-the-connection-and-find-the-live-position) · [Native map proposal](../work-explanation.md#how-the-background-and-live-marker-fit-together)

## Track two lives

- Start a trail when a save is ready for play.
  Store ordered segments by room and area.
  Start a new segment at a room transition, respawn, warp, or sample gap so a line cannot cross the gap.
- On a confirmed life-ending death, freeze the current trail as the previous trail once and discard the older trail.
  Start the next trail with the first valid post-respawn position.
  Use a death event ID to ignore duplicates and keep hazard resets from ending a life.
  A confirmed death without a Shade can still end a trail.
- Keep both trails in Android memory for the active save session.
  Keep segment endpoints and transition order when reducing the number of dots on long trails.
  Use a memory limit and show when history is partial if that limit or a feed gap removes data.
  An existing Shade can offer help after a reload if the game confirms it, with history available from the new session onward.
- Draw historical dots only where the native map shows the room and the trail has a verified map position.
  Follow the [planned Wayward Compass rule](../work-explanation.md#map-views-and-route-marks) for Knight positions and trail dots.
  Keep the Shade marker under its own native visibility rule.
  Reuse the background's crop and revision for all overlays.
  A normal bench update can make a room eligible after the game adds it to the map.

## Show recovery guidance

1. Read death, respawn, and current Shade state from the game through the existing patch and relay.
   Pair snapshots with a save session and sequence number.
   Use a complete fresh snapshot after reconnects and suppress actions on stale or incomplete state.
2. Require a confirmed unresolved Shade, a live post-respawn Knight, a matching map revision, a visible Shade room, and a native marker within the displayed map bounds.
   A player can switch from the cropped view to the full area view to reach an off-screen marker.
   Keep the view where the player put it.
3. On tap, use the current position and the Shade destination with the [route planner](route.md).
   Use the Shade's room or verified room section for search and the native marker for display.
   If the planner cannot confirm a route, offer **Last life** when the map can show eligible dots from the previous trail.
   Leave a visible gap where data is missing.
   Keep historical dots distinct from route guidance because the earlier path can use a one-way door or a now-closed passage.
4. Close recovery guidance when the game clears, replaces, or moves the Shade, when its marker leaves the visible map, or when the session ends.
   Recheck the action against the updated state before accepting another tap.
   Keep Hollow Knight's normal rules for death, respawn, and recovery.
   Read game state and draw the guidance in Android so game saves stay under the game's control.

## First proof

1. For the first Thor test, use a disposable normal-mode save in one purchased area.
   Trace one ordinary death from the last live sample through respawn.
   Compare the Shade room and projected marker with the native map.
   Confirm that the two trails stop and start in the correct rooms.
2. Recover the Shade, then die twice before recovery to verify that only the newest Shade and the two latest lives remain.
   Check one hazard reset and one special case with no new Shade.
   Verify the native state after a reload before relying on that state for recovery.
3. Check a Shade in a dark room, a room outside the crop, and a room within the full view.
   Confirm that purchase and bench updates control map visibility and that removing Wayward Compass hides player dots as planned.
   Verify route and last-life behavior using the same lower-screen map without changing Eden or editing a save.

## Open decisions

- Should two-life history survive quitting and reloading the same save?
  Start with session-only history and restore only the live Shade state on reload.
- Should the map automatically change views to show a Shade outside the current crop?
  Keep the crop in place and let the player select the full area map.
- When a route is available, should **Last life** appear beside it?
  Show the planned route first and offer **Last life** as a separate view.
