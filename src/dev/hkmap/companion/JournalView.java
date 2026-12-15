package dev.hkmap.companion;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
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

final class JournalView extends LinearLayout {
    private static final int LIGHT = 0xffedf1fa, GOLD = 0xffecd4a1, FAINT = 0xffa7aec5, BLUE = 0xffa0dedf;
    private static final List<String> PAGES = List.of("Knight", "Progress", "Abilities", "Inventory", "Charms", "Bosses", "NPCs", "Areas");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)
            .withZone(ZoneId.systemDefault());
    private final float unit;
    private final LinearLayout tabs, content, bossTools;
    private boolean infoMode;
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
    private long nextRead;

    JournalView(Context context, Runnable leave) {
        super(context);
        this.leave = leave;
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
        bossTools = horizontal();
        bossTools.setPadding(0, 0, dp(5), dp(4));
        knight = new KnightPanel(context);
        sheet.addView(knight, new LayoutParams(-1, 0, 1));
        sheet.addView(bossTools);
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

    void open(MapSession.Frame frame, boolean paused) {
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
        nextRead = 0;
        setVisibility(VISIBLE);
        render();
        refresh(frame, paused);
    }

    void close() {
        session = null;
        readings = null;
        knight.clear();
        infoMode = false;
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
            if (page.equals("Knight")) updateKnight();
        }
        if (!area.equals(frame.area())) {
            area = frame.area();
            if (page.equals("Areas")) render();
        }
        if (busy || SystemClock.uptimeMillis() < nextRead) return;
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
                        : "Start the journal reader on the Thor with tools/start-journal.sh. Atlas will retry automatically."));
            }
        }, "hk-map-journal").start();
    }

    private void publish(String requested, JournalSnapshot next, String problem) {
        busy = false;
        if (!requested.equals(session)) return;
        nextRead = SystemClock.uptimeMillis() + 5000;
        if (!Objects.equals(saved, next) || !Objects.equals(error, problem)) {
            saved = next;
            error = problem;
            render();
        }
    }

    private void select(String name) {
        if (!page.equals(name)) infoMode = false;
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
            stamp.setText("Slot " + slot + (error == null ? "   ·   Reading save…" : "   ·   Save unavailable"));
        }
    }

    private void render() {
        scroll.scrollTo(0, 0);
        content.removeAllViews();
        bossTools.removeAllViews();
        bossTools.setVisibility(GONE);
        boolean showKnight = page.equals("Knight") && (saved != null || readings != null);
        knight.setVisibility(showKnight ? VISIBLE : GONE);
        scroll.setVisibility(showKnight ? GONE : VISIBLE);
        if (saved != null) {
            stamp.setText("Slot " + saved.slot() + "   ·   Saved " + DATE.format(Instant.ofEpochSecond(saved.savedAt())));
        }
        if (showKnight) {
            updateKnight();
            return;
        }
        if (saved == null) {
            stamp.setText(slot > 0 ? "Slot " + slot : "");
            content.addView(text(error == null ? "Reading your last save…" : error, 16, LIGHT));
            return;
        }
        Map<String, String> data = saved.data();
        List<JournalEntry> entries = switch (page) {
            case "Abilities" -> KnightJournal.abilities(data);
            case "Charms" -> KnightJournal.charms(data);
            case "Bosses" -> BossJournal.switchBosses(data, infoMode);
            case "NPCs" -> NpcJournal.npcs(data);
            case "Areas" -> AreaJournal.areas(data, area);
            case "Inventory" -> KnightJournal.inventory(data);
            default -> KnightJournal.progress(data);
        };
        if (page.equals("Progress")) overview(entries);
        if (page.equals("Bosses")) {
            long known = entries.stream().filter(row -> row.state() != JournalEntry.State.UNKNOWN).count();
            bossTools.setVisibility(VISIBLE);
            bossTools.addView(text(known + " of " + entries.size() + " confirmed", 16, LIGHT), flexible());
            TextView toggle = text(infoMode ? "Info mode   On" : "Info mode   Off", 14, infoMode ? GOLD : LIGHT);
            toggle.setGravity(Gravity.CENTER);
            toggle.setBackground(surface(true));
            toggle.setSelected(infoMode);
            toggle.setOnClickListener(v -> {
                infoMode = !infoMode;
                render();
            });
            bossTools.addView(toggle, new LayoutParams(dp(116), dp(39)));
            TextView note = text(infoMode ? "Hints show unconfirmed names. Progress stays the same."
                    : "Info mode reveals names and clues. Attempts and times are unknown.", 13, FAINT);
            note.setPadding(0, dp(3), 0, dp(6));
            content.addView(note);
        }
        String group = null;
        boolean feature = page.equals("Areas") || page.equals("Bosses") || page.equals("NPCs");
        for (JournalEntry entry : entries) {
            if (!entry.group().equals(group)) {
                addHeading(entry.group(), group != null);
                group = entry.group();
            }
            addEntry(entry, feature);
            feature = false;
        }
    }

    private void overview(List<JournalEntry> profile) {
        LinearLayout totals = horizontal();
        totals.setPadding(0, dp(3), 0, dp(12));
        for (String key : List.of("Grubs rescued", "Seals broken", "Charms")) {
            for (JournalEntry entry : profile) {
                if (!entry.name().equals(key)) continue;
                LinearLayout block = column();
                block.setGravity(Gravity.CENTER);
                block.addView(text(entry.value(), 20, GOLD), wrap());
                block.addView(text(key, 13, FAINT), wrap());
                if (totals.getChildCount() > 0) {
                    View divider = new View(getContext());
                    divider.setBackgroundColor(0x617d8296);
                    totals.addView(divider, new LayoutParams(1, dp(30)));
                }
                totals.addView(block, flexible());
            }
        }
        content.addView(totals);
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
            case "Bosses", "Abilities", "Inventory", "Charms", "NPCs" -> true;
            default -> false;
        };
        boolean hidden = entry.name().equals("???") ||
                (page.equals("Bosses") && entry.state() == JournalEntry.State.UNKNOWN);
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
            icon = new JournalArt(getContext(), page, entry.name());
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
        TextView note = text(entry.detail(), 14, 0xffc5ccdd);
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
