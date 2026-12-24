package dev.hkmap.companion;

import dev.hkmap.companion.MapSession.Frame;
import dev.hkmap.companion.MapSession.NativeState;

public final class MapRedrawTest {
    private static final RegionMap.Key KEY = new RegionMap.Key("Live_1_1", "Crystal_Peak", "1");
    private static final NativeState ACTIVE = new NativeState(KEY, true, 1, null, null);

    private static Frame sample(String room, double x, double y, NativeState state) {
        return new Frame(state.key().area(), room, x, y, false, false, false, state, null);
    }

    private static void check(Frame prior, Frame next, boolean redraw, String reason) {
        if (MapService.sameRegion(prior, next) == redraw) throw new AssertionError(reason);
    }

    public static void main(String[] args) {
        Frame baseline = sample("Mines_18", .25, .5, ACTIVE);
        check(null, baseline, true, "First frame");
        check(baseline, sample("Mines_18", .25, .5, ACTIVE), false, "Stationary");
        KnightJournal.Vitals vitals = new KnightJournal.Vitals(5, 7, 7, 0, 33, 66, 0, 33, 99);
        check(baseline, new Frame(KEY.area(), "Mines_18", .25, .5, false, false, false, ACTIVE, vitals),
                false, "Vitals update only the journal");
        check(baseline, new Frame(KEY.area(), "Mines_18", .25, .5, true, false, false, ACTIVE, null),
                false, "Buttons with no change to the pin");
        check(baseline, sample("Mines_18", .2500001, .5, ACTIVE), true, "Small horizontal movement");
        check(baseline, sample("Mines_18", .25, .5000001, ACTIVE), true, "Small vertical movement");
        check(baseline, sample("Mines_11", .25, .5, ACTIVE), true, "Room change");

        Frame missing = sample("Mines_18", Double.NaN, Double.NaN, ACTIVE);
        check(baseline, missing, true, "Lost marker");
        check(missing, missing, false, "Repeated missing marker");
        check(missing, baseline, true, "Restored marker");
        check(missing, sample("Mines_18", Double.NaN, Double.NaN,
                new NativeState(KEY, false, 1, null, null)), true, "Lost map");
        check(baseline, sample("Mines_18", .25, .5, new NativeState(KEY, true, 2, null, null)), true, "New life");
        RegionMap.Key revision = new RegionMap.Key(KEY.session(), KEY.area(), "2");
        check(baseline, sample("Mines_18", .25, .5, new NativeState(revision, true, 1, null, null)),
                true, "Changed map");
        NativeState shade = new NativeState(KEY, true, 1, "Mines_11", new RegionMap.Point(.5, .5));
        Frame shaded = sample("Mines_18", .25, .5, shade);
        check(baseline, shaded, true, "Shade appeared");
        check(shaded, sample("Mines_18", .25, .5,
                new NativeState(KEY, true, 1, "Mines_11", new RegionMap.Point(.5, .6))), true, "Shade moved");
        check(shaded, baseline, true, "Shade disappeared");
        NativeState unowned = new NativeState(new RegionMap.Key("Live_1_1", "Unknown", "1"), false, 1, null, null);
        Frame stag = sample(MapSession.STAG_TRAVEL_SCENE, Double.NaN, Double.NaN, unowned);
        check(baseline, stag, true, "Entering Stagways redraws");
        check(stag, sample(MapSession.STAG_TRAVEL_SCENE, Double.NaN, Double.NaN, unowned),
                false, "Repeated Stagways heartbeats do not force extra region resets");
        check(stag, baseline, true, "Arriving from Stagways redraws");
        System.out.println("Regional redraw checks passed.");
    }
}
