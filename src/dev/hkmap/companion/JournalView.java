package dev.hkmap.companion;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

final class JournalView extends LinearLayout {
    private static final int LIGHT = 0xffedf1fa, GOLD = 0xffecd4a1, FAINT = 0xffa7aec5, BLUE = 0xffa0dedf;
    private static final List<String> PAGES = List.of("Knight", "Progress", "Abilities", "Inventory", "Charms", "Bosses", "NPCs", "Areas");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)
            .withZone(ZoneId.systemDefault());
    private final float unit;
    private final LinearLayout tabs, content, tools;
    private boolean progressDetails, hints, areaList, areaBosses, showNotes;
    private String selectedArea;
    private final Supplier<List<RegionMap>> atlas;
    private final TextView stamp;
    private static final String COLLAPSED_KEY = "journal.collapsed";
    private final ScrollView scroll, rail;
    private final View rule;
    private final LinearLayout toggle;
    private final TextView heading;
    private final KnightPanel knight;
    private KnightJournal.Vitals readings;
    private boolean collapsed, paused;
    private final Runnable leave;
    private String page = "Knight";
    private String session, area;
    private int slot;
    private JournalSnapshot saved;
    private String error;
    private boolean busy;
    private final Runnable readSave = this::requestSnapshot;

    JournalView(Context context, Runnable leave, Supplier<List<RegionMap>> atlas) {
        super(context);
        this.leave = leave;
        this.atlas = atlas;
        unit = getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setBackground(new AtlasPaper(unit));
        setPadding(dp(15), dp(8), dp(15), dp(16));
        setClickable(true);
        LinearLayout header = horizontal();
        toggle = horizontal();
        toggle.setGravity(Gravity.CENTER);
        toggle.setBackground(surface(true));
        toggle.setOnClickListener(v -> {
            collapse(!collapsed);
            context.getSharedPreferences(SetupActivity.PREFERENCES, Context.MODE_PRIVATE)
                    .edit().putBoolean(COLLAPSED_KEY, collapsed).apply();
        });
        header.addView(toggle, new LayoutParams(dp(40),dp(40)));
        heading = text("Field Journal", 21, LIGHT);
        heading.setPadding(dp(9), 0, 0, 0);
        header.addView(heading, wrap());
        stamp = text("", 13, FAINT);
        stamp.setGravity(Gravity.CENTER);
        header.addView(stamp, flexible());
        TextView back = text("‹   Map", 16, GOLD);
        back.setGravity(Gravity.CENTER);
        back.setBackground(surface(true));
        back.setOnClickListener(v -> leave.run());
        header.addView(back, new LayoutParams(dp(80), dp(40)));
        addView(header, new LayoutParams(-1, dp(44)));

        LinearLayout book = horizontal();
        book.setPadding(0, dp(22), 0, dp(23));
        addView(book, new LayoutParams(-1, 0, 1));
        tabs = column();
        rail = new ScrollView(context);
        rail.addView(tabs);
        rail.setVerticalScrollBarEnabled(false);
        book.addView(rail, new LayoutParams(dp(119), -1));
        rule = new View(context);
        rule.setBackgroundColor(0x446b7792);
        LayoutParams border = new LayoutParams(1,-1);
        border.setMargins(dp(10), 0, dp(12), dp(15));
        book.addView(rule, border);
        scroll = new ScrollView(context);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(dp(19));
        scroll.setScrollBarStyle(SCROLLBARS_OUTSIDE_OVERLAY);
        content = column();
        content.setPadding(0, 0, dp(5), dp(28));
        scroll.addView(content);
        LinearLayout sheet = column();
        tools = horizontal();
        tools.setPadding(0, 0, dp(5), dp(4));
        knight = new KnightPanel(context);
        sheet.addView(knight, new LayoutParams(-1, 0, 1));
        sheet.addView(tools);
        sheet.addView(scroll, new LayoutParams(-1, 0, 1));
        book.addView(sheet, new LayoutParams(0, -1, 1));
        collapse(context.getSharedPreferences(SetupActivity.PREFERENCES, Context.MODE_PRIVATE)
                .getBoolean(COLLAPSED_KEY, false));
        select(page);
        setVisibility(GONE);
    }

    private void collapse(boolean hide) {
        collapsed = hide;
        rail.setVisibility(hide ? GONE : VISIBLE);
        rule.setVisibility(hide ? GONE : VISIBLE);
        heading.setText(hide ? page : "Field Journal");
        toggle.removeAllViews();
        toggle.addView(new JournalGlyph(getContext(), hide ? "Expand" : "Collapse", GOLD),
                new LayoutParams(dp(27), dp(27)));
        toggle.setContentDescription(hide ? "Show journal menu" : "Hide journal menu");
    }

    void open(MapSession.Frame frame, boolean paused, String focusArea) {
        if (frame == null || frame.nativeState() == null) return;
        String nextSession = frame.nativeState().key().session();
        int nextSlot = JournalSnapshot.liveSlot(nextSession);
        if (nextSlot == 0) return;
        session = nextSession;
        slot = nextSlot;
        area = frame.area();
        readings = frame.vitals();
        this.paused = paused;
        saved = null;
        error = null;
        setVisibility(VISIBLE);
        selectedArea = focusArea;
        areaList = areaBosses = showNotes = false;
        if (focusArea != null) select("Areas");
        else render();
        requestSnapshot();
    }

    void close() {
        removeCallbacks(readSave);
        session = null;
        readings = null;
        knight.clear();
        hints = false;
        saved = null;
        content.removeAllViews();
        setVisibility(GONE);
    }

    void refresh(MapSession.Frame frame, boolean paused) {
        if (getVisibility() != VISIBLE) return;
        if (frame == null || frame.nativeState() == null || !session.equals(frame.nativeState().key().session())) {
            leave.run();
            return;
        }
        if (!Objects.equals(readings, frame.vitals()) || this.paused != paused) {
            readings = frame.vitals();
            this.paused = paused;
            if (page.equals("Knight")) {
                if (saved == null && (readings != null) != (knight.getVisibility() == VISIBLE)) render();
                else updateKnight();
            }
        }
        if (!area.equals(frame.area())) {
            area = frame.area();
            if (page.equals("Areas")) render();
        }
    }

    private void requestSnapshot() {
        if (busy || session == null) return;
        busy = true;
        String requested = session;
        int requestedSlot = slot;
        new Thread(() -> {
            try {
                JournalSnapshot snapshot = JournalReader.load(requestedSlot);
                post(() -> publish(requested, snapshot, null));
            } catch (IOException | SecurityException problem) {
                post(() -> publish(requested, null, "Save unavailable".equals(problem.getMessage())
                        ? "Waiting for a complete save from this slot. Atlas will retry automatically."
                        : "Run python3 setup.py start on your computer to reconnect the journal. Atlas will retry automatically."));
            }
        }, "hk-map-journal").start();
    }

    private void publish(String requested, JournalSnapshot next, String problem) {
        busy = false;
        if (!requested.equals(session)) {
            requestSnapshot();
            return;
        }
        postDelayed(readSave, 5000);
        if (!Objects.equals(saved, next) || !Objects.equals(error, problem)) {
            saved = next;
            error = problem;
            render();
        }
    }

    private void select(String name) {
        if (!page.equals(name)) {
            progressDetails = hints = false;
            if (!name.equals("Areas")) selectedArea = null;
            areaList = areaBosses = showNotes = false;
        }
        page = name;
        if (collapsed) heading.setText(page);
        tabs.removeAllViews();
        for (String label : PAGES) {
            boolean selected = label.equals(page);
            int ink = selected ? GOLD : LIGHT;
            LinearLayout tab = horizontal();
            tab.setPadding(dp(5), 0, dp(3), 0);
            tab.addView(new JournalGlyph(getContext(), label, ink), new LayoutParams(dp(27),dp(27)));
            TextView caption = text(label, 15, ink);
            caption.setPadding(dp(6), 0, 0, 0);
            caption.setSingleLine();
            caption.setAutoSizeTextTypeUniformWithConfiguration(11, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            caption.setIncludeFontPadding(false);
            caption.setGravity(Gravity.CENTER_VERTICAL);
            tab.addView(caption, new LayoutParams(0, -1, 1));
            tab.setBackground(surface(selected));
            tab.setSelected(selected);
            tab.setOnClickListener(v -> select(label));
            LayoutParams params = new LayoutParams(-1, dp(41));
            params.bottomMargin = dp(2);
            tabs.addView(tab, params);
        }
        render();
    }

    private void updateKnight() {
        knight.update(KnightJournal.status(saved == null ? Map.of() : saved.data(), readings), paused);
        if (saved == null && readings != null) {
            stamp.setText(error == null ? "Reading save…" : "Save unavailable");
        }
    }

    private void render() {
        scroll.scrollTo(0, 0);
        content.removeAllViews();
        tools.removeAllViews();
        tools.setVisibility(GONE);
        boolean overview = page.equals("Progress") && !progressDetails;
        scroll.setVerticalScrollBarEnabled(!overview);
        content.setPadding(0,0,dp(5),overview ? 0 : dp(28));
        boolean showKnight = page.equals("Knight") && (saved != null || readings != null);
        knight.setVisibility(showKnight ? VISIBLE : GONE);
        scroll.setVisibility(showKnight ? GONE : VISIBLE);
        if (saved != null) {
            stamp.setText("Saved " + DATE.format(Instant.ofEpochSecond(saved.savedAt())));
        }
        if (showKnight) {
            updateKnight();
            return;
        }
        if (page.equals("Areas") && (saved != null || error != null)) {
            if (saved == null) stamp.setText("Save unavailable");
            areaPage(saved != null ? saved.data() : Map.of());
            return;
        }
        if (saved == null) {
            stamp.setText("");
            content.addView(text(error == null ? "Reading your last save…" : error, 16, LIGHT));
            return;
        }
        Map<String, String> data = saved.data();
        List<JournalEntry> entries = switch (page) {
            case "Abilities" -> KnightJournal.abilities(data);
            case "Charms" -> KnightJournal.charms(data);
            case "Bosses" -> BossJournal.switchBosses(data, hints);
            case "NPCs" -> NpcJournal.npcs(data, hints);
            case "Inventory" -> KnightJournal.inventory(data);
            default -> KnightJournal.progress(data);
        };
        if (page.equals("Progress")) {
            TextView flip = control(overview ? "Journey details   ›" : "‹   Overview",14,false,() -> {
                progressDetails = !progressDetails;
                render();
            });
            if (overview) {
                content.addView(new ProgressPanel(getContext(), entries), new LayoutParams(-1,dp(303)));
                content.addView(flip, new LayoutParams(-1,dp(40)));
                return;
            }
            tools.setVisibility(VISIBLE);
            tools.addView(flip,new LayoutParams(-1,dp(35)));
        }
        if (page.equals("Bosses") || page.equals("NPCs")) {
            long known = entries.stream().filter(row -> row.state() == JournalEntry.State.YES
                    || row.state() == JournalEntry.State.SEEN).count();
            tools.setVisibility(VISIBLE);
            tools.addView(text(known + " of " + entries.size() + " confirmed", 16, LIGHT), flexible());
            TextView toggle = text(hints ? "Hints   On" : "Hints   Off", 14, hints ? GOLD : LIGHT);
            toggle.setGravity(Gravity.CENTER);
            toggle.setBackground(surface(true));
            toggle.setSelected(hints);
            toggle.setOnClickListener(v -> {
                hints = !hints;
                render();
            });
            tools.addView(toggle, new LayoutParams(dp(116), dp(39)));
        }
        String group = null;
        boolean feature = page.equals("Bosses") || page.equals("NPCs");
        for (JournalEntry entry : entries) {
            if (!entry.group().equals(group)) {
                addHeading(entry.group(), group != null);
                group = entry.group();
            }
            addEntry(entry, feature);
            feature = false;
        }
    }

    private TextView control(String label, int size, boolean active, Runnable action) {
        TextView button = text(label, size, active ? GOLD : FAINT);
        button.setGravity(Gravity.CENTER);
        button.setBackground(surface(active));
        button.setSelected(active);
        button.setSingleLine();
        button.setAutoSizeTextTypeUniformWithConfiguration(11, size, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        button.setOnClickListener(v -> action.run());
        return button;
    }

    private void focus(AreaJournal.Guide guide) {
        selectedArea = guide.here() ? null : guide.id();
        showNotes = areaList = areaBosses = false;
        render();
    }

    private void areaPage(Map<String,String> data) {
        Set<String> owned = atlas.get().stream().map(m -> m.key().area()).collect(Collectors.toSet());
        var guides = AreaJournal.guides(data, area, owned);
        if (guides.isEmpty()) {
            content.addView(text("No areas charted yet",16,FAINT));
            return;
        }
        var guide = guides.stream().filter(g -> g.id().equals(selectedArea))
                .findFirst().orElse(guides.get(0));
        int n = guides.size(), index = guides.indexOf(guide);
        tools.setVisibility(VISIBLE);
        TextView back = control("‹",25,false,() -> focus(guides.get((index+n-1)%n)));
        back.setContentDescription("Previous area");
        tools.addView(back,new LayoutParams(dp(36),dp(40)));
        TextView select = control(areaList ? "Choose an area   ▴" : guide.name() + "   ▾",19,true,() -> {
            areaList = !areaList;
            render();
        });
        tools.addView(select,new LayoutParams(0,dp(40),1));
        TextView next = control("›",25,false,() -> focus(guides.get((index+1)%n)));
        next.setContentDescription("Next area");
        tools.addView(next,new LayoutParams(dp(36),dp(40)));
        if (areaList) {
            for (var entry : guides) {
                String label = entry.name() + (entry.here() ? "    ·    Here" : "");
                content.addView(control(label,16,entry==guide,() -> focus(entry)), new LayoutParams(-1,dp(42)));
            }
            return;
        }

        LinearLayout line = horizontal();
        line.setPadding(dp(5),0,0,0);
        line.addView(new JournalGlyph(getContext(),"Areas",BLUE),new LayoutParams(dp(23),dp(23)));
        String state = (guide.here() ? "Here   ·   " : "") + (guide.mapped() ? "Map owned" : "Map unconfirmed");
        TextView summary = text(state,13,BLUE);
        summary.setPadding(dp(7),0,0,0);
        line.addView(summary,flexible());
        line.addView(control(showNotes ? "Notes   −" : "Notes   +",13,false,() -> {
            showNotes = !showNotes;
            render();
        }), new LayoutParams(dp(82),dp(36)));
        content.addView(line);
        if (showNotes) {
            TextView note = text(guide.summary(),14,LIGHT);
            note.setPadding(dp(6),dp(3),dp(6),dp(9));
            content.addView(note);
        }
        LinearLayout filters = horizontal();
        filters.setPadding(0,dp(2),0,dp(5));
        filters.addView(control("Wildlife",14,!areaBosses,() -> {
            areaBosses = false;
            render();
        }),new LayoutParams(0,dp(35),1));
        filters.addView(control("Bosses",14,areaBosses,() -> {
            areaBosses = true;
            render();
        }),new LayoutParams(0,dp(35),1));
        content.addView(filters);
        if (areaBosses && guide.bosses().isEmpty()) {
            content.addView(text("No confirmed encounters here yet.",14,FAINT));
        }
        for (var entry : areaBosses ? guide.bosses() : guide.wildlife()) addEntry(entry,false);
    }

    private void addHeading(String group, boolean gap) {
        LinearLayout heading = horizontal();
        heading.setPadding(dp(4), dp(gap ? 16 : 2), dp(4), dp(4));
        TextView name = text(group.toUpperCase(Locale.US), 12, GOLD);
        name.setLetterSpacing(.12f);
        heading.addView(name);
        View rule = new View(getContext());
        rule.setBackgroundColor(0x517d8296);
        LayoutParams params = new LayoutParams(0, 1, 1);
        params.leftMargin = dp(10);
        heading.addView(rule, params);
        content.addView(heading);
    }

    private void addEntry(JournalEntry entry, boolean open) {
        boolean art = switch (page) {
            case "Bosses", "Abilities", "Inventory", "Charms", "NPCs", "Areas" -> true;
            default -> false;
        };
        boolean hidden = entry.name().equals("???") ||
                entry.value().equals("Hint");
        int tint = switch (entry.state()) {
            case YES -> GOLD;
            case SEEN -> BLUE;
            case NO, UNKNOWN -> FAINT;
            case INFO -> LIGHT;
        };
        LinearLayout row = horizontal();
        row.setBackground(surface(false));
        View icon = null;
        if (hidden) {
            row.addView(new JournalGlyph(getContext(), "???", FAINT), new LayoutParams(dp(34), dp(34)));
        } else if (art) {
            String artPage = page.equals("Areas") ? (areaBosses ? "Bosses" : "Wildlife") : page;
            icon = new JournalArt(getContext(), artPage, entry.name());
            icon.setAlpha(entry.state() == JournalEntry.State.NO ? .67f : 1f);
            int size = dp(open ? 80 : 38);
            row.addView(icon, new LayoutParams(size, size));
        }
        View drawing = icon;
        LinearLayout labels = column();
        row.addView(labels, flexible());
        LinearLayout summary = horizontal();
        summary.setMinimumHeight(dp(art ? 48 : 43));
        summary.setPadding(dp(4), dp(4), dp(4), dp(4));
        TextView name = text(entry.name(), 16, entry.state() == JournalEntry.State.UNKNOWN ? FAINT : LIGHT);
        name.setPadding(dp(art || hidden ? 4 : 1), 0, dp(6), 0);
        summary.addView(name, flexible());
        TextView value = text(entry.value(), 14, tint);
        value.setMaxWidth(dp(140));
        value.setGravity(Gravity.END);
        summary.addView(value);
        TextView arrow = text(open ? "−" : "+", 18, FAINT);
        arrow.setGravity(Gravity.END);
        summary.addView(arrow, new LayoutParams(dp(24), -2));
        labels.addView(summary);
        String detail = entry.detail();
        if (page.equals("Areas") && !areaBosses) {
            detail += switch (entry.value()) {
                case "Defeated" -> " A defeat is recorded in this save. It may have been in another area.";
                case "Field note" -> " The game does not track a defeat for this entry.";
                default -> " This save has no confirmed defeat. Sightings are not tracked.";
            };
        }
        TextView note = text(detail, 14, 0xffc5ccdd);
        note.setLineSpacing(dp(1), 1.05f);
        note.setPadding(dp(art || hidden ? 8 : 5), 0, dp(12), dp(10));
        note.setVisibility(open ? VISIBLE : GONE);
        labels.addView(note);
        row.setOnClickListener(v -> {
            boolean expand = note.getVisibility() == GONE;
            note.setVisibility(expand ? VISIBLE : GONE);
            arrow.setText(expand ? "−" : "+");
            if (drawing != null) {
                int size = dp(expand ? 80 : 38);
                drawing.setLayoutParams(new LayoutParams(size, size));
                drawing.setAlpha(expand || entry.state() != JournalEntry.State.NO ? 1f : .67f);
            }
            if (expand) row.post(() -> {
                int over = row.getBottom() - scroll.getScrollY() - scroll.getHeight() + dp(10);
                if (over > 0) scroll.smoothScrollBy(0, Math.min(over, row.getTop() - scroll.getScrollY()));
            });
        });
        content.addView(row);
        View line = new View(getContext());
        line.setBackgroundColor(0x266b7792);
        content.addView(line, new LayoutParams(-1,1));
    }

    private int dp(int n) { return Math.round(unit * n); }
    private LayoutParams flexible() { return new LayoutParams(0,-2,1); }
    private LayoutParams wrap() { return new LayoutParams(-2,-2); }
    private LinearLayout column() {
        LinearLayout view = new LinearLayout(getContext());
        view.setOrientation(VERTICAL);
        return view;
    }
    private LinearLayout horizontal() {
        LinearLayout view = new LinearLayout(getContext());
        view.setBaselineAligned(false);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }
    private TextView text(String label, int size, int color) {
        TextView view = new TextView(getContext());
        view.setTypeface(Typeface.SERIF);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setText(label);
        return view;
    }
    private RippleDrawable surface(boolean selected) {
        GradientDrawable face = new GradientDrawable();
        face.setCornerRadius(dp(9));
        face.setColor(selected ? 0x88293348 : 0x00000000);
        if (selected) face.setStroke(1, 0xff8e826d);
        return new RippleDrawable(ColorStateList.valueOf(0x558da6bf), face, null);
    }
}
