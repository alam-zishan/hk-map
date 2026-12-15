# Routes to a tapped map spot

Tap a visible spot on the pinned lower map to select its room and see up to three ways to reach it.
Keep touch on the lower display and gamepad control with Hollow Knight in stock Eden.
[Shade recovery](death-route.md) can use the same planner with the Shade as the destination.

## Companion status

Atlas 0.7.0 searches for up to three paths. [RoomLinks](../src/dev/hkmap/companion/RoomLinks.java#L34) prefers recorded crossings in gold. To fill gaps it filters 772 directed pairs to the current native map’s visible rooms. Unwalked links produce blue **Estimated** guides. No links are added in reverse or written back to the relay. The estimate does not test doors, switches, inventory or movement requirements. An isolated point stays pinned even if Atlas cannot connect it.

[Tap selection](../src/dev/hkmap/companion/RoomLinks.java#L65) uses the transform at touch-down. On a near miss it searches for visible ink within 10 dp, capped at 24 image pixels. Blank space keeps the old route. Secondary `_b` sprites can resolve to the main room. Nested rooms prefer the smaller footprint. Use the crossed arrows to cycle remaining overlaps and the check mark to select one. The same planner serves taps and the active Shade.

[The offline table](../assets/passages.txt) is a reduced, readable adjacency list derived from [RandomizerMod's vanilla targets](https://github.com/homothetyhk/RandomizerMod/blob/cad3d5a7b73ed3ddf4af43795b20c23ced14bb4c/RandomizerMod/Resources/Data/transitions.json) under [LGPL 2.1](../assets/LICENSE-RandomizerMod.txt). [The converter](../tools/prepare-passages.py) verifies the pinned input hash, skips null targets, self-loops and area changes, removes duplicates and omits all logic and gate names. To refresh from that local file run `python3 tools/prepare-passages.py path/to/transitions.json > build/passages.txt` and compare with the bundled version. The Android build and app work offline.

On the Thor, a tap toward Resting Grounds gave a five-room estimated path. The Shade had a recorded four-room path and an estimated two-room path. These are map observations. The player’s ability to travel every exit remains unverified.
The line and arrow use the same live position. Each movement projects onto segments up to the current room’s exit. The outgoing segment takes priority within a 12-pixel buffer at 1920 × 1080. Reversing restores earlier bends. A nearby segment in another room cannot advance the route. At a doorway the Knight can move up to 12 capture pixels past the current room while the game updates its room ID. The arrow points through the door. If the marker briefly vanishes, a pinned map holds the last valid position for up to 750 ms. Room discovery still uses exact bounds. When a straight line or single bend crosses a gap, the renderer also checks two bends around a shaft.
Turns are estimates. Door IDs, access rules and cross-area paths remain open.
See [current features](../FEATURES.md) for evidence and source locations. The remaining sections describe design goals and earlier research.

## Sources for the room graph

| Source | What it can tell us |
| --- | --- |
| The user's installed Switch game | Prefer native transition objects and confirm actual crossings in the target build. Desktop HKMirror exposes `TransitionPoint.targetScene` and `entryPoint`, and TangledMapView reads the target scene and entry gate from `GameManager.BeginSceneTransition`. Native rules can also depend on door or event state. [Transition fields](https://github.com/TheMulhima/HKMirror/blob/5a948bcdd28dcbec4fc1acaafc19621e14eef625/HKMirror/Reflections/InstanceClasses/Classes/TransitionPoint.cs#L68-L78) · [Desktop transition observer](https://github.com/sirbrialliance/TangledMapView/blob/ebd62fe81f75bc686186defdd6914b5c72a25838/Mod/TangledMapViewMod.cs#L83-L91) |
| Randomizer 4 desktop data | The vanilla target table links named exits to named entrances. Separate transition logic encodes entry-dependent movement and ability requirements. Use these as research references and check each supported edge in vanilla Switch gameplay. Skip randomizer assumptions about keys, optional tricks, and passages outside the table's scope. [Transition format](https://github.com/homothetyhk/RandomizerMod/blob/cad3d5a7b73ed3ddf4af43795b20c23ced14bb4c/RandomizerMod/RandomizerData/TransitionDef.cs#L5-L16) · [Vanilla targets](https://github.com/homothetyhk/RandomizerMod/blob/cad3d5a7b73ed3ddf4af43795b20c23ced14bb4c/RandomizerMod/Resources/Data/transitions.json) · [Gate logic](https://github.com/homothetyhk/RandomizerMod/blob/cad3d5a7b73ed3ddf4af43795b20c23ced14bb4c/RandomizerMod/Resources/Logic/transitions.json) |
| Desktop map tools | MapChanger groups multiple sprites by selectable scene. RandoMapMod supports selecting a room, finding a route, and updating guidance at transitions. Use them as references for matching taps and showing the next exit. [Room groups](https://github.com/syyePhenomenol/MapChanger/blob/d32b807515acce3411ef4fddf97b3d6161f4875c/MapChanger/Map/BuiltInObjects.cs#L68-L101) · [Desktop route interaction](https://github.com/syyePhenomenol/RandoMapMod#transition-mode) |

As of 2026-11-28, the Thor prototype has verified room IDs and the Knight's room-local X and Y on stock Eden `1f6734c` with Switch Build ID `155C8506C654FB4DB14CC3AA668D029E`.
Exact gate IDs, current door state, ability reads, and native map hit regions need Switch verification. [Thor measurements](../work-explanation.md#2-prove-the-connection-and-find-the-live-position)

Build the first graph from a small set of manually verified vanilla crossings.
Expand it with read-only observations from the player's game and independently verified passage rules.
The current build includes the reduced reference table above. No source game images or third-party route instructions ship with the app.
The [native map proposal](../work-explanation.md#how-the-background-and-live-marker-fit-together) gets map pixels from the player's running game.

## Resolve the tap

1. Capture the map key and crop transform at the start of the tap.
   Convert lower-screen coordinates to the original map image with the inverse draw transform.
   Ignore drags, controls, letterboxing, and taps outside the displayed map.
   Cancel the tap if the map revision or view changes before touch-up.
2. Hit-test the projected shape of each visible room from that same map revision.
   Include each room's visible sprites and allow a small touch tolerance close to the shape.
   Empty and dark areas leave the destination unchanged.
3. If two visible rooms fit the tap, highlight the choices and let the player confirm one.
   Use the game's active room variant when multiple scene IDs share the same shape and their active variant is known.
   If a divided room cannot be mapped to the correct section, ask for a visible entrance choice if available or show that routing there is unavailable.
   Keep the selected room highlighted when the player changes the zoom.
4. Use the live room and confirmed section for the route start.
   Start with the current image's purchased area.
   Keep the Wayward Compass rule from the [native map proposal](../work-explanation.md#map-views-and-route-marks), including any route cue that could reveal the Knight's hidden position.

## Find routes the player can take

- Use a directed graph with named entrances and exits or verified room sections as nodes.
  Represent travel between rooms and movement inside a room as separate directed edges.
  A one-way drop has one edge, and separated platforms or sides of a gate have separate sections.
  An observed crossing confirms the direction taken, with reverse travel subject to its own rule.
- Evaluate each edge against fresh game state.
  Check directional abilities, doors, levers, boss gates, and the active room variant where they matter.
  Start with already open passages and abilities the player has.
  Leave unknown requirements, unopened locks, key spending, advanced skips, warps, and transit out of the first version.
  A later transport edge needs verified stops, direction, access, and any cost.
- Search the rooms visible in the purchased area's full map, through passages the player has used or the native map already exposes.
  Crop the highlights with the image and use the same graph for both views.
  A room that stays dark until a bench update stays outside the routing graph.
  Filter the graph before search so a hidden shortcut cannot affect results, names, route counts, or failure messages.
  If no path remains, mark the pin and explain that a connection is missing from this map.
- Find the first route with Dijkstra's algorithm, charging one step for a room crossing and using fewer internal steps to break ties.
  Search for additional loop-free paths from branches along that route.
  Prefer a different first exit or a different sequence of rooms and drop duplicate or nearly identical paths.
  Set a search limit and return up to two alternatives ordered by crossings.
  Show the crossing count for each available route.
- Draw the selected route with visible room and door marks.
  Use a schematic room highlight where the map cannot place a door accurately.
  Show the next exit in text and advance on the matching crossing.
  If the player takes another exit, or the map or game state changes, recheck the selected destination against fresh state.
  Hide guidance during gaps and clear it when the player cancels, arrives, or changes saves.

## First proof

1. Use fixtures for a small loop with two valid paths, a one-way drop, a split room, a locked door, and a passage with an ability requirement.
   Check that a shorter path through a dark room cannot change the result and that a single available path returns one option.
2. On the target Switch build, verify a small connected part of one purchased area using read-only game data.
   Confirm the room sprite bounds and gate IDs with actual crossings.
   Include a turn, a doorway with a reverse path, and one passage whose availability changes with game state.
3. Tap a room in both full and cropped views and check that both select the same room.
   Check overlapping rooms, blank space, and a dark room before and after a normal bench update.
   Walk both displayed routes, take an unexpected exit, and verify that the next instruction follows the room you reach.
   Confirm that upper-screen controls and normal save behavior continue while the lower map receives touch.

## Open decisions

- Should a tap select a room or try to guide to the exact spot inside it?
  Start with the room or a verified room section and add more detail when the Switch map supports it.
- Should the planner suggest opening known locks with keys you already carry?
  Start with open passages and owned movement abilities.
- Should routes cross other purchased areas or use Stags and trams?
  Start with walking routes within the displayed area and expand after verifying area boundaries and transport rules.
