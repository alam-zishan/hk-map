package dev.hkmap.companion;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;

public final class MapService extends Service implements DisplayManager.DisplayListener {
    static final String DISPLAY_ID = "display_id";
    private static final String CHANNEL_ID = "hk-map";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = this::refresh;
    private final Runnable deadline = this::requestRefresh;
    private final SharedPreferences.OnSharedPreferenceChangeListener settingsChanged =
            (prefs, key) -> requestRefresh();
    private Context displayContext;
    private int activeDisplay = Display.INVALID_DISPLAY;
    private WindowManager windows;
    private FrameLayout window;
    private LinearLayout panel;
    private JournalView journal;
    private MapAction journalButton;
    private String journalSession;
    private SharedPreferences preferences;
    private MapSession session;
    private TelemetryServer server;
    private MapImage map;
    private TextView title;
    private String titleArea;
    private TextView routeStatus;
    private final RoomLinks links = new RoomLinks();
    private MapAction followView;
    private MapAction resetView;
    private MapAction mapMode;
    private MapAction worldButton;
    private MapAction routeHere;
    private MapAction routeShade;
    private MapAction routeChoice;
    private MapAction previousLife;
    private LinearLayout routeControls;
    private boolean visible;
    private CharSequence titleBeforePause;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(1, notification());
        preferences = getSharedPreferences(SetupActivity.PREFERENCES, MODE_PRIVATE);
        DisplayManager displays = getSystemService(DisplayManager.class);
        int displayId = intent == null ? Display.DEFAULT_DISPLAY
                : intent.getIntExtra(DISPLAY_ID, Display.DEFAULT_DISPLAY);
        Display display = displays.getDisplay(displayId);
        if (display == null || !display.isValid() || displayId == Display.DEFAULT_DISPLAY
                || !preferences.getBoolean(MapSession.ENABLED_KEY, false)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (displayId != activeDisplay) {
            // A different display can have a different density. Rebuild the views
            // and keep the current telemetry connection, artwork and trail.
            if (map != null) {
                map.clear();
                setWindowVisible(false);
                titleArea = journalSession = null;
                titleBeforePause = null;
            }
            try {
                displayContext = createWindowContext(display, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null);
            } catch (IllegalArgumentException | SecurityException | WindowManager.InvalidDisplayException unavailable) {
                stopSelf();
                return START_NOT_STICKY;
            }
            activeDisplay = displayId;
            windows = displayContext.getSystemService(WindowManager.class);
            buildPanel();
        }
        if (session == null) session = new MapSession();
        session.requestOpen();
        if (server == null) {
            try {
                server = new TelemetryServer(session, TelemetryServer.PORT, this::requestRefresh);
            } catch (IOException error) {
                Toast.makeText(this, "The map feed port is already in use.", Toast.LENGTH_SHORT).show();
                stopSelf();
                return START_NOT_STICKY;
            }
            displays.registerDisplayListener(this, handler);
            preferences.registerOnSharedPreferenceChangeListener(settingsChanged);
        }
        requestRefresh();
        return START_REDELIVER_INTENT;
    }

    @Override public void onDisplayAdded(int id) {}
    @Override public void onDisplayChanged(int id) {}

    @Override public void onDisplayRemoved(int id) {
        // Reopen from setup after reconnecting. Never move the overlay to an
        // unrelated screen, including the one running the game.
        if (id == activeDisplay) stopSelf();
    }

    private Notification notification() {
        NotificationManager notifications = getSystemService(NotificationManager.class);
        notifications.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "HK Map",
                NotificationManager.IMPORTANCE_LOW));
        PendingIntent settings = PendingIntent.getActivity(this, 0, new Intent(this, SetupActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_mapmode)
                .setContentTitle("HK Map")
                .setContentText("Listening for Hollow Knight on the second display")
                .setContentIntent(settings)
                .setOngoing(true)
                .build();
    }

    private void buildPanel() {
        window = new FrameLayout(displayContext);
        panel = new LinearLayout(displayContext);
        window.addView(panel);
        journal = new JournalView(displayContext, this::closeJournal, () -> session.atlas());
        window.addView(journal);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(new AtlasPaper(displayContext.getResources().getDisplayMetrics().density));
        panel.setPadding(dp(12), dp(8), dp(12), dp(17));
        LinearLayout bar = new LinearLayout(displayContext);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, 0, 0, dp(15));
        panel.addView(bar);

        title = new TextView(displayContext);
        title.setTextColor(SetupActivity.TEXT);
        title.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        title.setSingleLine();
        title.setAutoSizeTextTypeUniformWithConfiguration(12, 21, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        bar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        journalButton = button("Journal", () -> openJournal(null));
        journalButton.setVisibility(View.GONE);
        bar.addView(journalButton);
        worldButton = button("World", () -> map.toggleWorld());
        worldButton.setVisibility(View.GONE);
        bar.addView(worldButton);
        mapMode = button("Crop", () -> map.toggleCrop());
        mapMode.setVisibility(View.GONE);
        bar.addView(mapMode);
        followView = button("Follow", () -> map.followKnight());
        followView.setVisibility(View.GONE);
        bar.addView(followView);
        resetView = button("Reset", () -> map.resetView());
        resetView.setVisibility(View.GONE);
        bar.addView(resetView);
        try {
            links.load(getAssets().open("passages.txt"));
        } catch (IOException missing) {
            android.util.Log.w("HKMap", "Using recorded crossings only", missing);
        }

        map = new MapImage();
        panel.addView(map, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        routeStatus = new TextView(displayContext);
        routeStatus.setPadding(dp(6), 0, dp(6), dp(2));
        routeStatus.setSingleLine();
        routeStatus.setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        routeStatus.setVisibility(View.GONE);
        routeStatus.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        routeStatus.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        routeStatus.setTextColor(0xffead7ae);
        routeControls = new LinearLayout(displayContext);
        routeControls.setGravity(Gravity.CENTER);
        routeControls.setVisibility(View.GONE);
        routeControls.setPadding(dp(31), 0, dp(31), 0);
        panel.addView(routeControls, new LinearLayout.LayoutParams(-1,dp(45)));
        routeControls.addView(routeStatus, new LinearLayout.LayoutParams(0,-1,1));
        routeHere = button("Route here", () -> map.chooseDestination());
        routeShade = button("Route to Shade", () -> map.chooseShade());
        routeChoice = button("Next route", () -> map.nextChoice());
        previousLife = button("Previous life", () -> map.toggleHistory());
        routeControls.addView(routeHere);
        routeControls.addView(routeShade);
        routeControls.addView(routeChoice);
        routeControls.addView(previousLife);
    }

    private void openJournal(String area) {
        map.endGesture();
        journal.open(map.frame, titleBeforePause != null, area);
        if (journal.getVisibility() == View.VISIBLE) panel.setVisibility(View.INVISIBLE);
    }

    private void closeJournal() {
        journal.close();
        panel.setVisibility(View.VISIBLE);
        map.invalidate();
    }

    private MapAction button(String label, Runnable action) {
        MapAction button = new MapAction(displayContext, label, action);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(46), dp(44));
        params.setMargins(dp(2),0,dp(2),0);
        button.setLayoutParams(params);
        return button;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(refresh);
        handler.removeCallbacks(deadline);
        if (preferences != null) preferences.unregisterOnSharedPreferenceChangeListener(settingsChanged);
        if (server != null) {
            getSystemService(DisplayManager.class).unregisterDisplayListener(this);
            try {
                server.close();
            } catch (IOException ignored) {
                // Destroying the service also ends its map session.
            }
            server = null;
        }
        if (map != null) {
            map.clear();
            setWindowVisible(false);
        }
        super.onDestroy();
    }

    private void requestRefresh() {
        // The telemetry thread can receive a position, image and layout together.
        if (!handler.hasCallbacks(refresh)) handler.post(refresh);
    }

    private void refresh() {
        if (server == null) return;
        handler.removeCallbacks(deadline);
        if (!preferences.getBoolean(MapSession.ENABLED_KEY, false)) {
            stopSelf();
            return;
        }
        long now = System.nanoTime();
        MapSession.Frame newest = session.latestFrame(now);
        MapSession.VisibleMap view = session.visibleMap(now);
        long delay = session.nextRefreshNanos(now);
        map.track(newest);
        boolean paused = view != null && view.paused();
        MapSession.Frame active = view != null && view.pinned() ? view.frame() : null;
        String live = active != null && active.nativeState() != null ? active.nativeState().key().session() : null;
        if (!Objects.equals(journalSession, live)) {
            journalSession = live;
            journalButton.setVisibility(JournalSnapshot.liveSlot(live) > 0 ? View.VISIBLE : View.GONE);
        }
        journal.refresh(active, paused);
        boolean pauseChanged = paused != (titleBeforePause != null);
        if (pauseChanged) {
            if (paused) {
                titleBeforePause = title.getText();
                title.setText("Map paused");
                map.endGesture();
            } else {
                title.setText(titleBeforePause);
                titleBeforePause = null;
            }
            map.setAlpha(paused ? .55f : 1f);
            for (MapAction button : List.of(worldButton, mapMode, followView, resetView,
                    routeHere, routeShade, routeChoice, previousLife)) {
                button.setEnabled(!paused);
            }
        }
        if (view != null && (!paused || map.frame == null)) {
            MapSession.Frame frame = view.frame();
            String nextTitle = MapSession.frameTitle(frame);
            if (!nextTitle.equals(titleArea)) {
                titleArea = nextTitle;
                if (paused) titleBeforePause = titleArea;
                else title.setText(titleArea);
            }
            map.show(frame, view.pinned());
            if (pauseChanged) {
                map.updateControls();
                map.invalidate();
            }
        }
        boolean waiting = view == null && session.waitingToOpen();
        if (waiting && titleArea != null) {
            titleArea = null;
            map.clear();
            map.updateControls();
            map.invalidate();
        }
        if (waiting && !"HK Map Atlas".contentEquals(title.getText())) {
            title.setText("HK Map Atlas");
        }
        setWindowVisible(view != null || waiting);
        // Stationary heartbeats extend the deadline without waking the UI.
        if (delay != Long.MAX_VALUE && (view != null || newest != null && newest.roomCoordinates())) {
            delay -= System.nanoTime() - now;
            handler.postDelayed(deadline, Math.max(1, (delay + 999_999) / 1_000_000));
        }
    }

    private void setWindowVisible(boolean show) {
        if (visible == show) {
            return;
        }
        if (!show) {
            map.endGesture();
            closeJournal();
            try {
                windows.removeViewImmediate(window);
            } catch (IllegalArgumentException removed) {
                // Android may already have detached the window on display removal.
                if (window.isAttachedToWindow()) throw removed;
            }
            visible = false;
            return;
        }
        WindowManager.LayoutParams layout = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.OPAQUE);
        layout.setTitle("HK Map");
        try {
            windows.addView(window, layout);
            visible = true;
        } catch (WindowManager.BadTokenException | WindowManager.InvalidDisplayException | SecurityException unavailable) {
            stopSelf();
        }
    }

    private int dp(float value) {
        return Math.round(value * displayContext.getResources().getDisplayMetrics().density);
    }

    // The journal and pin logic handle button edges and vitals independently.
    static boolean sameRegion(MapSession.Frame prior, MapSession.Frame next) {
        return prior != null && Double.compare(prior.x(), next.x()) == 0
                && Double.compare(prior.y(), next.y()) == 0 && prior.room().equals(next.room())
                && Objects.equals(prior.nativeState(), next.nativeState());
    }

    private final class MapImage extends View {
        private static final double DEFAULT_ZOOM = 1.12;
        private static final double FOLLOW_ZOOM = DEFAULT_ZOOM * 2;
        private static final double MIN_ZOOM = 0.75;
        private static final double MAX_ZOOM = 4.0;

        private record Point(double x, double y) {}
        private record MapTouch(RegionMap.Key key, RegionMap.Viewport viewport, float x, float y) {}
        private record Fingers(float x, float y, double span) {}

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF bounds = new RectF();
        private final Path knightHead = KnightPanel.faceShape();
        private final StagInk stag = new StagInk();
        private long stagStartNanos;
        private final ArrayDeque<Point> visited = new ArrayDeque<>();
        private final LinkedHashMap<RegionMap.Key, AreaImage> bitmaps = new LinkedHashMap<>(4, 0.75f, true);
        private AreaImage bitmap;
        private String imageUri;
        private String trackRoom;
        private MapSession.Frame frame;
        private RegionMap region;
        private WorldAtlas world;
        private Thread atlasWorker;
        private int atlasCount;
        private RegionMap.Point tapPoint;
        private RoomGuide.Plan guide;
        private RoomGuide.Progress progress;
        private final Path line = new Path();
        private final Paint gold = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final List<MapSession.TrailPoint> trail = new ArrayList<>(128);
        private MapSession.TrailPoint latestTrail;
        private final Runnable fadeTrail = () -> {
            if (titleBeforePause == null && isShown()) invalidate();
        };
        private final Runnable checkAtlas = this::checkAtlas;
        private String hint = "";
        private RegionMap.Key regionKey;
        private RegionMap.Viewport viewport;
        private MapTouch touch;
        private Fingers fingers;
        private boolean dragging;
        private boolean following;
        private double zoom = DEFAULT_ZOOM;
        private RegionMap.Point viewCenter;
        private boolean pinned;
        private boolean navigable;
        private boolean cropped;
        private boolean picking;
        private boolean routingToShade, estimated;
        private boolean showHistory;
        private boolean attemptedDecode;
        private String destination;
        private List<String> matches = List.of();
        private int matchIndex;
        private List<List<String>> routes = List.of();
        private int routeIndex;

        MapImage() {
            super(displayContext);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            cropped = preferences.getBoolean("cropped-region-map", false);
        }

        void show(MapSession.Frame next, boolean pinned) {
            boolean pinChanged = this.pinned != pinned;
            this.pinned = pinned;
            if (next.nativeState() != null) {
                showRegion(next, pinChanged);
                return;
            }
            if (regionKey != null) {
                clear();
            }
            String uri = preferences.getString(MapSession.imageKey(next.area()), null);
            if (!Objects.equals(uri, imageUri)) {
                clear();
                imageUri = uri;
                if (uri != null) {
                    try {
                        ImageDecoder.Source source = ImageDecoder.createSource(getContentResolver(), Uri.parse(uri));
                        bitmap = AreaImage.full(ImageDecoder.decodeBitmap(source, (decoder, info, input) -> {
                            int longest = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                            if (longest > 2048) {
                                decoder.setTargetSampleSize((longest + 2047) / 2048);
                            }
                        }));
                    } catch (IOException | SecurityException | IllegalArgumentException unavailable) {
                        bitmap = null;
                    }
                }
            }
            if (!next.equals(frame)) {
                boolean stagTravel = MapSession.isStagTravel(next);
                if (stagTravel) {
                    if (!MapSession.isStagTravel(frame) || stagStartNanos == 0) stagStartNanos = System.nanoTime();
                } else {
                    stagStartNanos = 0;
                }
                if (frame == null || !next.room().equals(frame.room())) {
                    String area = MapSession.areaLabel(next.area());
                    setContentDescription(stagTravel ? "Travelling the Stagways"
                            : next.roomCoordinates() ? "Live route in " + area : bitmap == null
                            ? "Choose a map image for " + area + " in HK Map."
                            : "Map of " + area);
                }
                frame = next;
                invalidate();
            }
            updateControls();
        }

        private void showRegion(MapSession.Frame next, boolean pinChanged) {
            RegionMap.Key key = next.nativeState().key();
            RegionMap nextRegion = session.region(key);
            boolean regionChanged = region != nextRegion;
            if (world != null && atlasWorker == null && !handler.hasCallbacks(checkAtlas)) {
                handler.postDelayed(checkAtlas, 2000);
            }
            MapSession.TrailPoint newest = session.latestTrailPoint();
            boolean trailChanged = newest != latestTrail;
            latestTrail = newest;
            if (!regionChanged && !pinChanged && sameRegion(frame, next)) {
                frame = next; // Keep current vitals available when Journal opens.
                if (trailChanged && navigable && world == null && !showHistory
                        && panel.getVisibility() == VISIBLE) invalidate();
                return;
            }
            if (!key.equals(regionKey) || !pinned || !next.nativeState().owned()) {
                if (world != null || atlasWorker != null) leaveWorld();
            }
            if (!key.equals(regionKey)) {
                if (regionKey != null && !key.session().equals(regionKey.session())) {
                    bitmaps.clear();
                }
                bitmaps.keySet().removeIf(prior -> prior.area().equals(key.area()) && !prior.equals(key));
                resetNavigation();
                regionKey = key;
                imageUri = null;
                bitmap = null;
                viewport = null;
                attemptedDecode = false;
                resetViewport();
            }
            if (regionChanged) {
                // A layout refresh often only adds a room or a crossing.
                if (region == null || nextRegion == null || region.picture() != nextRegion.picture()) {
                    bitmap = null;
                    attemptedDecode = false;
                }
                region = nextRegion;
            }
            if (!attemptedDecode && region != null && next.nativeState().owned()) {
                attemptedDecode = true;
                bitmap = bitmaps.get(key);
                if (bitmap == null) {
                    byte[] picture = region.picture();
                    Bitmap decoded = BitmapFactory.decodeByteArray(picture, 0, picture.length);
                    if (decoded != null) {
                        bitmap = AreaImage.fromMap(decoded, region.world() != null || region.rooms().isEmpty());
                        bitmaps.put(key, bitmap);
                        while (bitmaps.size() > 2) {
                            bitmaps.remove(bitmaps.keySet().iterator().next());
                        }
                    }
                }
            }
            boolean stagTravel = MapSession.isStagTravel(next);
            boolean wasStag = MapSession.isStagTravel(frame);
            if (stagTravel) {
                if (!wasStag || stagStartNanos == 0) stagStartNanos = System.nanoTime();
            } else {
                stagStartNanos = 0;
            }
            boolean originChanged = frame == null || !frame.room().equals(next.room())
                    || Double.isNaN(frame.x()) != Double.isNaN(next.x()) || regionChanged;
            boolean lifeChanged = frame == null || frame.nativeState() == null
                    || frame.nativeState().life() != next.nativeState().life();
            boolean locationChanged = frame == null || !frame.area().equals(next.area()) || stagTravel != wasStag;
            boolean stateChanged = frame == null || !next.nativeState().equals(frame.nativeState());
            boolean hadLocation = navigable;
            String oldArrow = progress == null ? null : progress.arrow();
            frame = next;
            navigable = readyRegion() && region.tracksKnight(frame.room(), new RegionMap.Point(frame.x(), frame.y()));
            if (!pinned || lifeChanged || (world == null && !navigable && destination == null)
                    || (routingToShade && (!shadeVisible() || !destination.equals(next.nativeState().shadeRoom())))) {
                resetNavigation();
            } else if (destination != null && (originChanged || hadLocation != navigable)) {
                calculateRoutes();
            } else if (routingToShade && guide != null && !guide.target().equals(frame.nativeState().shade())) {
                rebuildGuide();
            } else if (guide != null) {
                updateProgress();
            }
            if (showHistory && !shadeVisible()) {
                showHistory = false;
            }
            if (pinChanged || originChanged || stateChanged || hadLocation != navigable
                    || !Objects.equals(oldArrow, progress == null ? null : progress.arrow())) {
                updateControls();
            }
            if (locationChanged) {
                setContentDescription(stagTravel ? "Travelling the Stagways"
                        : "Regional map of " + MapSession.areaLabel(next.area()));
            }
            if (panel.getVisibility() == VISIBLE) invalidate();
        }

        private boolean readyRegion() {
            return region != null && bitmap != null && frame != null && frame.nativeState() != null
                    && frame.nativeState().owned() && region.key().equals(frame.nativeState().key());
        }

        private boolean hasMapImage() {
            return frame != null && bitmap != null && (frame.nativeState() == null
                    ? !frame.roomCoordinates() : readyRegion());
        }

        private boolean hasPlayerPosition() {
            return hasMapImage() && !Double.isNaN(frame.x())
                    && (frame.nativeState() == null || region.world() != null || region.rooms().isEmpty() || navigable);
        }

        private boolean shadeVisible() {
            return readyRegion() && frame.nativeState().shade() != null
                    && region.contains(frame.nativeState().shadeRoom(), frame.nativeState().shade())
                    && crop().contains(frame.nativeState().shade());
        }

        private RegionMap.Bounds crop() {
            RegionMap.Bounds active = region.rooms().get(frame.room());
            return region.world() == null && cropped && active != null ? active.padded(0.13) : RegionMap.Bounds.FULL;
        }

        private RegionMap.Bounds contentBounds() {
            return world == null && readyRegion() && !region.rooms().isEmpty() ? crop() : RegionMap.Bounds.FULL;
        }

        private RegionMap.Viewport mapViewport() {
            double middleX = getWidth() * 0.5;
            double middleY = getHeight() * 0.5;
            double screenCenterY = panel.getHeight() * 0.5 - getTop();
            int imageWidth = world == null ? bitmap.getWidth() : world.width();
            int imageHeight = world == null ? bitmap.getHeight() : world.height();
            RegionMap.Bounds artwork = world == null ? bitmap.artwork() : null;
            boolean fitArt = artwork != null && contentBounds() == RegionMap.Bounds.FULL;
            RegionMap.Bounds fitBounds = fitArt ? artwork : contentBounds();
            int fitWidth = getWidth();
            int fitHeight = getHeight();
            boolean followPosition = following && hasPlayerPosition();
            double scale = following && !followPosition ? DEFAULT_ZOOM : zoom;
            if (fitArt) {
                int inset = dp(12);
                fitWidth = Math.max(1, fitWidth - 2 * inset);
                double halfHeight = Math.min(screenCenterY, fitHeight - screenCenterY);
                fitHeight = Math.max(1, (int) (2 * halfHeight) - 2 * inset);
                scale /= DEFAULT_ZOOM;
            }
            RegionMap.Viewport fitted = RegionMap.Viewport.fit(fitWidth, fitHeight, imageWidth, imageHeight, fitBounds);
            if (followPosition) {
                return fitted.centerOn(new RegionMap.Point(frame.x(), frame.y()), middleX, screenCenterY, scale);
            }
            RegionMap.Point center = viewCenter == null ? fitBounds.center() : viewCenter;
            double targetY = fitArt && viewCenter == null ? screenCenterY : middleY;
            return fitted.centerOn(center, middleX, targetY, scale).constrain(getWidth(), getHeight(), contentBounds());
        }

        private void updateControls() {
            boolean ready = world == null && pinned && readyRegion();
            worldButton.setVisibility(pinned && readyRegion() && region.world() != null ? View.VISIBLE : View.GONE);
            worldButton.action(world != null ? "Return" : atlasWorker == null ? "World" : "Drawing…");
            boolean interactive = pinned && hasMapImage();
            followView.setVisibility(interactive && world == null ? View.VISIBLE : View.GONE);
            followView.setSelected(following);
            followView.setEnabled(titleBeforePause == null && hasPlayerPosition());
            resetView.setVisibility(interactive ? View.VISIBLE : View.GONE);
            mapMode.setVisibility(ready && region.world() == null && region.rooms().containsKey(frame.room()) ? View.VISIBLE : View.GONE);
            routeControls.setVisibility(world != null || (ready && navigable) ? View.VISIBLE : View.GONE);
            routeHere.setVisibility(ready && navigable ? View.VISIBLE : View.GONE);
            routeShade.setVisibility(ready && navigable && !routingToShade && shadeVisible() ? View.VISIBLE : View.GONE);
            previousLife.setVisibility(ready && navigable && shadeVisible()
                    && session.hasPreviousTrail(regionKey) ? View.VISIBLE : View.GONE);
            routeChoice.setVisibility(ready && (routes.size() > 1 || matches.size() > 1) ? View.VISIBLE : View.GONE);
            mapMode.action(cropped ? "Full map" : "Crop");
            previousLife.action(showHistory ? "Current life" : "Previous life");
            routeHere.action(!matches.isEmpty() ? "Select room" : picking || destination != null ? "Cancel" : "Route here");
            routeChoice.action(!matches.isEmpty() ? "Next room" : "Next route");

            previousLife.setSelected(showHistory);
            String status = hint;
            if (world != null) {
                status = "Tap a name for its guide    ·    Tap the map to zoom";
                routeStatus.setGravity(Gravity.CENTER);
            } else if (!matches.isEmpty()) {
                status = "Overlapping rooms   " + (matchIndex+1) + " / " + matches.size();
            } else if (picking) {
                status = "Choose a destination";
            } else if (destination != null && navigable) {
                if (routes.isEmpty()) {
                    status = "Pinned   ·   Missing a connection on this map";
                } else {
                    List<String> route = routes.get(routeIndex);
                    int crossings = route.size()-1;
                    String label = routingToShade ? "Shade" : "Pin";
                    status = label + "    ·    " + (crossings == 0 ? "This room" :
                            crossings + (crossings == 1 ? " room" : " rooms"));
                    if (estimated) status += "    ·    Estimated";
                    if (crossings > 0 && progress != null) {
                        status = progress.arrow() + "    " + status;
                    }
                }
            }
            if (world == null) routeStatus.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            if (!status.contentEquals(routeStatus.getText())) {
                routeStatus.setTextColor(world == null && destination != null && estimated
                        && !routes.isEmpty() ? 0xffa6dfed : 0xffead7ae);
                routeStatus.setText(status);
            }
            routeStatus.setVisibility((world != null || ready) && !status.isEmpty() ? View.VISIBLE : View.GONE);
        }

        private void toggleWorld() {
            if (world == null && atlasWorker == null) loadAtlas(session.atlas());
            else leaveWorld();
            updateControls();
        }

        private void checkAtlas() {
            if (world == null || atlasWorker != null || !visible || titleBeforePause != null) return;
            List<RegionMap> maps = session.atlas();
            if (maps.size() != atlasCount) loadAtlas(maps);
        }

        private void loadAtlas(List<RegionMap> maps) {
            WorldAtlas previous = world;
            atlasWorker = new Thread(() -> {
                Thread task = Thread.currentThread();
                WorldAtlas built = WorldAtlas.compose(maps, previous);
                handler.post(() -> {
                    if (atlasWorker != task) return;
                    atlasWorker = null;
                    atlasCount = maps.size();
                    if (built != null) {
                        boolean first = world == null;
                        world = built;
                        if (first) {
                            if (titleBeforePause == null) title.setText("Hallownest");
                            else titleBeforePause = "Hallownest";
                            following = false;
                            resetNavigation();
                            resetViewport();
                        }
                        // New tiles can arrive while this worker is composing the atlas.
                        handler.postDelayed(checkAtlas, 2000);
                    } else {
                        hint = "Waiting for area artwork";
                    }
                    updateControls();
                    invalidate();
                });
            }, "HK Map world");
            atlasWorker.start();
        }

        private void stopAtlas() {
            handler.removeCallbacks(checkAtlas);
            if (atlasWorker != null) atlasWorker.interrupt();
            atlasWorker = null;
            world = null;
        }

        private void leaveWorld() {
            stopAtlas();
            if (titleArea != null) title.setText(titleArea);
            resetViewport();
        }

        private void label(TextView view, String value) {
            if (!value.contentEquals(view.getText())) {
                view.setText(value);
            }
        }

        private void resetNavigation() {
            hint = "";
            picking = false;
            touch = null;
            matches = List.of();
            destination = null;
            routes = List.of();
            guide = null;
            progress = null;
            showHistory = false;
            routingToShade = false;
        }

        private void chooseDestination() {
            if (!matches.isEmpty()) {
                setDestination(matches.get(matchIndex), false);
                return;
            }
            boolean startPicking = !picking && destination == null;
            resetNavigation();
            picking = startPicking;
            updateControls();
            invalidate();
        }

        private void setDestination(String room, boolean shade) {
            resetNavigation();
            destination = room;
            routingToShade = shade;
            calculateRoutes();
            fitGuide();
            updateControls();
            invalidate();
        }

        private void calculateRoutes() {
            routes = navigable ? links.routes(region, frame.room(), destination) : List.of();
            routeIndex = 0;
            rebuildGuide();
        }

        private void rebuildGuide() {
            guide = null;
            progress = null;
            if (routes.isEmpty()) return;
            estimated = RoomLinks.estimated(region, routes.get(routeIndex));
            RoomGuide geometry = new RoomGuide(bitmap.getWidth(), bitmap.getHeight(), bitmap::getPixel);
            guide = geometry.plan(region, routes.get(routeIndex), new RegionMap.Point(frame.x(), frame.y()),
                    routingToShade ? frame.nativeState().shade() : tapPoint);
            updateProgress();
        }

        private void updateProgress() {
            progress = navigable ? guide.locate(frame.room(), new RegionMap.Point(frame.x(), frame.y())) : null;
        }

        private void fitGuide() {
            if (guide == null || region.world() == null || getWidth() == 0 || getHeight() == 0) return;
            following = false;
            resetViewport();
            RegionMap.Viewport base = mapViewport();
            double left = 1, top = 1, right = 0, bottom = 0;
            for (RegionMap.Point p : guide.points()) {
                left = Math.min(left, p.x());
                top = Math.min(top, p.y());
                right = Math.max(right, p.x());
                bottom = Math.max(bottom, p.y());
            }
            double fit = Math.min(getWidth() * .73 / Math.max(1, base.x(right) - base.x(left)),
                    getHeight() * .68 / Math.max(1, base.y(bottom) - base.y(top)));
            zoom = Math.max(DEFAULT_ZOOM, Math.min(MAX_ZOOM, DEFAULT_ZOOM * fit));
            viewCenter = new RegionMap.Point((left + right) * .5, (top + bottom) * .5);
        }

        private void chooseShade() {
            if (navigable && shadeVisible()) {
                setDestination(frame.nativeState().shadeRoom(), true);
            }
        }

        private void nextChoice() {
            if (!matches.isEmpty()) {
                matchIndex = (matchIndex + 1) % matches.size();
            } else if (!routes.isEmpty()) {
                routeIndex = (routeIndex + 1) % routes.size();
                rebuildGuide();
                fitGuide();
            }
            updateControls();
            invalidate();
        }

        private void toggleHistory() {
            showHistory = !showHistory;
            // The previous life is immutable until the next life resets navigation.
            if (showHistory) session.trail(regionKey, true, trail);
            updateControls();
            invalidate();
        }

        private void toggleCrop() {
            cropped = !cropped;
            preferences.edit().putBoolean("cropped-region-map", cropped).apply();
            resetViewport();
            if (routingToShade && !shadeVisible()) {
                resetNavigation();
            }
            updateControls();
            invalidate();
        }

        private void resetView() {
            following = false;
            if (world != null) title.setText("Hallownest");
            resetViewport();
            updateControls();
        }

        private void followKnight() {
            following = true;
            resetViewport();
            updateControls();
        }

        private void resetViewport() {
            zoom = world != null ? 1 : following ? FOLLOW_ZOOM : DEFAULT_ZOOM;
            viewCenter = null;
            endGesture();
            invalidate();
        }

        private void endGesture() {
            fingers = null;
            touch = null;
            dragging = false;
        }

        private Fingers readFingers(MotionEvent event, int lifted) {
            int first = lifted == 0 ? 1 : 0;
            float x = event.getX(first);
            float y = event.getY(first);
            int count = event.getPointerCount() - (lifted >= 0 ? 1 : 0);
            if (count == 1) {
                return new Fingers(x, y, 0);
            }
            int second = lifted == 0 || lifted == 1 ? 2 : 1;
            float otherX = event.getX(second);
            float otherY = event.getY(second);
            return new Fingers((x + otherX) * 0.5f, (y + otherY) * 0.5f,
                    Math.max(dp(8), Math.hypot(otherX - x, otherY - y)));
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                endGesture();
                return true;
            }
            if (titleBeforePause != null) return true;
            if (!pinned || !hasMapImage() || viewport == null) {
                return super.onTouchEvent(event);
            }
            int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN -> {
                    endGesture();
                    fingers = readFingers(event, -1);
                    if (world != null || navigable) {
                        touch = new MapTouch(regionKey, viewport, event.getX(), event.getY());
                    }
                }
                case MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                    if (fingers != null) {
                        int lifted = event.getActionMasked() == MotionEvent.ACTION_POINTER_UP
                                ? event.getActionIndex() : -1;
                        fingers = readFingers(event, lifted);
                        dragging = true;
                        touch = null;
                    }
                }
                case MotionEvent.ACTION_MOVE -> {
                    if (fingers == null) {
                        break;
                    }
                    Fingers next = readFingers(event, -1);
                    if (dragging || Math.hypot(next.x() - fingers.x(), next.y() - fingers.y()) > slop) {
                        dragging = true;
                        touch = null;
                        double scale = fingers.span() > 0 ? next.span() / fingers.span() : 1;
                        double currentZoom = following && !hasPlayerPosition() ? DEFAULT_ZOOM : zoom;
                        double nextZoom = Math.max(MIN_ZOOM, Math.min(world == null ? MAX_ZOOM : 8, currentZoom * scale));
                        RegionMap.Viewport moved = mapViewport().move(fingers.x(), fingers.y(),
                                next.x(), next.y(), nextZoom / currentZoom)
                                .constrain(getWidth(), getHeight(), contentBounds());
                        zoom = nextZoom;
                        viewCenter = moved.imagePoint(getWidth() * 0.5, getHeight() * 0.5);
                        if (world != null) label(title, "Hallownest");
                        if (following) {
                            following = false;
                            updateControls();
                        }
                        fingers = next;
                        invalidate();
                    }
                }
                case MotionEvent.ACTION_UP -> {
                    MapTouch start = touch;
                    endGesture();
                    if (start != null && start.key().equals(regionKey) && (following || start.viewport().equals(viewport))
                            && Math.hypot(start.x() - event.getX(), start.y() - event.getY()) <= slop) {
                        RegionMap.Point point = start.viewport().point(event.getX(), event.getY());
                        if (world != null) {
                            String id = world.labelAt(event.getX(), event.getY(), dp(5));
                            if (id != null) {
                                openJournal(id);
                                return true;
                            }
                        }
                        if (point != null) {
                            if (world != null) {
                                WorldAtlas.Tile tile = world.hit(point);
                                if (tile != null) {
                                    title.setText(tile.name());
                                    RegionMap.Bounds art = tile.art();
                                    viewCenter = art.center();
                                    double w = viewport.x(art.right()) - viewport.x(art.left());
                                    double h = viewport.y(art.bottom()) - viewport.y(art.top());
                                    zoom = Math.min(8, zoom * .84 * Math.min(getWidth() / w, getHeight() / h));
                                }
                                invalidate();
                                return true;
                            }
                            if (shadeVisible() && Math.hypot(viewport.x(frame.nativeState().shade().x()) - event.getX(),
                                    viewport.y(frame.nativeState().shade().y()) - event.getY()) < dp(16)) {
                                chooseShade();
                                return true;
                            }
                            double radius = dp(10) * bitmap.getWidth() /
                                    (start.viewport().x(1) - start.viewport().x(0));
                            RoomLinks.Selection hit = links.select(region, point, bitmap.getWidth(),
                                    bitmap.getHeight(), radius, bitmap::getPixel);
                            if (hit == null) {
                                // A tap in the margins must not erase a working guide.
                                if (destination == null && matches.isEmpty()) {
                                    hint = "Choose a spot inside the outline";
                                    updateControls();
                                }
                                return true;
                            }
                            resetNavigation();
                            tapPoint = hit.point();
                            matches = hit.rooms();
                            matchIndex = 0;
                            if (matches.size() == 1) {
                                setDestination(matches.get(0), false);
                            } else {
                                updateControls();
                                invalidate();
                            }
                        }
                        performClick();
                    }
                }
                default -> { }
            }
            return true;
        }

        @Override
        public boolean performClick() {
            super.performClick();
            return true;
        }

        void track(MapSession.Frame next) {
            if (next == null || !Objects.equals(next.room(), trackRoom)) {
                visited.clear();
                trackRoom = next == null ? null : next.room();
            }
            if (next == null || !next.roomCoordinates() || Double.isNaN(next.x())) {
                return;
            }
            Point previous = visited.peekLast();
            if (previous == null || Math.hypot(next.x() - previous.x(), next.y() - previous.y()) >= 0.15) {
                if (visited.size() == 4096) {
                    visited.removeFirst();
                }
                visited.addLast(new Point(next.x(), next.y()));
            }
        }

        void clear() {
            stopAtlas();
            handler.removeCallbacks(fadeTrail);
            stagStartNanos = 0;
            trail.clear();
            latestTrail = null;
            navigable = false;
            bitmap = null;
            imageUri = null;
            frame = null;
            region = null;
            regionKey = null;
            viewport = null;
            attemptedDecode = false;
            bitmaps.clear();
            resetNavigation();
            following = false;
            resetViewport();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            handler.removeCallbacks(fadeTrail);
            if (frame == null) {
                paint.setColor(SetupActivity.MUTED);
                paint.setTextSize(dp(16));
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText("Waiting for an owned map in Hollow Knight", getWidth() / 2f, getHeight() / 2f, paint);
                canvas.drawText("Resume your save in Eden", getWidth() / 2f, getHeight() / 2f + dp(26), paint);
                return;
            }
            if (MapSession.isStagTravel(frame)) {
                viewport = null;
                drawStagTravel(canvas);
                return;
            }
            if (frame.nativeState() != null) {
                drawRegion(canvas);
                return;
            }
            if (frame.roomCoordinates()) {
                drawRoute(canvas);
                return;
            }
            if (bitmap == null) {
                paint.setColor(SetupActivity.MUTED);
                paint.setTextSize(dp(16));
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText("Choose a map image for " + MapSession.areaLabel(frame.area()) + " in HK Map.",
                        getWidth() / 2f, getHeight() / 2f, paint);
                return;
            }

            viewport = mapViewport();
            drawBitmap(canvas);
            if (!Double.isNaN(frame.x())) {
                drawMarker(canvas, (float) viewport.x(frame.x()), (float) viewport.y(frame.y()));
            }
        }

        private void drawStagTravel(Canvas canvas) {
            long now = System.nanoTime();
            if (stagStartNanos == 0) stagStartNanos = now;
            double elapsed = (now - stagStartNanos) / 1_000_000_000.0;
            stag.draw(canvas, getWidth(), getHeight(), elapsed);
            if (titleBeforePause == null && panel.getVisibility() == VISIBLE && isShown()) {
                handler.postDelayed(fadeTrail, StagInk.FRAME_MS);
            }
        }

        private void drawBitmap(Canvas canvas) {
            paint.setColor(0xffffffff);
            bitmap.draw(canvas, viewport, bounds, paint);
        }

        private void drawRegion(Canvas canvas) {
            if (!readyRegion()) {
                viewport = null;
                paint.setColor(SetupActivity.MUTED);
                paint.setTextSize(dp(16));
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(frame.nativeState().owned() ? "Waiting for area map" : "No map for this area",
                        getWidth() / 2f, getHeight() / 2f, paint);
                return;
            }
            viewport = mapViewport();
            if (world != null) {
                RegionMap.Point shade = shadeVisible() ? world.project(frame.area(), frame.nativeState().shade()) : null;
                RegionMap.Point knight = hasPlayerPosition()
                        ? world.project(frame.area(), new RegionMap.Point(frame.x(), frame.y())) : null;
                world.draw(canvas, viewport, displayContext.getResources().getDisplayMetrics().density, zoom,
                        getWidth(), getHeight(), shade, knight);
                float markerScale = (float) Math.min(1, .6 + zoom * .15);
                canvas.save();
                if (shade != null) {
                    float x = (float) viewport.x(shade.x()), y = (float) viewport.y(shade.y());
                    canvas.scale(markerScale, markerScale, x, y);
                    drawShade(canvas, x, y);
                }
                canvas.restore();
                if (knight != null) {
                    float x = (float) viewport.x(knight.x()), y = (float) viewport.y(knight.y());
                    canvas.save();
                    canvas.scale(markerScale, markerScale, x, y);
                    drawMarker(canvas, x, y);
                    canvas.restore();
                }
                return;
            }
            RegionMap.Bounds content = contentBounds();
            canvas.save();
            canvas.clipRect((float) viewport.x(content.left()), (float) viewport.y(content.top()),
                    (float) viewport.x(content.right()), (float) viewport.y(content.bottom()));
            drawBitmap(canvas);
            if (navigable) {
                drawRegionTrail(canvas);
                drawRoomChoices(canvas);
            }
            if (shadeVisible()) {
                RegionMap.Point shade = frame.nativeState().shade();
                drawShade(canvas, (float) viewport.x(shade.x()), (float) viewport.y(shade.y()));
            }
            canvas.restore();
            if (hasPlayerPosition()) {
                drawMarker(canvas, (float) viewport.x(frame.x()), (float) viewport.y(frame.y()));
            }
        }

        private void drawShade(Canvas canvas, float x, float y) {
            canvas.save();
            canvas.translate(x, y);
            float scale = dp(23) / 20f;
            canvas.scale(scale, scale);
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setStrokeWidth(2);
            paint.setColor(0xffc5b9e4);
            canvas.drawPath(knightHead, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff020309);
            canvas.drawPath(knightHead, paint);
            paint.setColor(0xfff0ebff);
            canvas.drawOval(-4.5f, 1, -1.3f, 5.4f, paint);
            canvas.drawOval(1.3f, 1, 4.5f, 5.4f, paint);
            canvas.restore();
        }

        private void drawRoomChoices(Canvas canvas) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            if (progress != null) drawGuide(canvas);
            else if (destination != null && !routingToShade && tapPoint != null) {
                float px = (float) viewport.x(tapPoint.x()), py = (float) viewport.y(tapPoint.y());
                paint.setColor(0xffffdc93);
                canvas.drawCircle(px,py,dp(6),paint);
                canvas.drawCircle(px,py,dp(1),paint);
            }
            if (!matches.isEmpty()) {
                drawRoom(canvas, matches.get(matchIndex), 0xfff9db9a);
            }
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawGuide(Canvas canvas) {
            line.rewind();
            float startX = (float) viewport.x(frame.x()), startY = (float) viewport.y(frame.y());
            float x = startX, y = startY;
            line.moveTo(x, y);
            for (int i = progress.next(); i < guide.points().size(); ++i) {
                RegionMap.Point p = guide.points().get(i);
                x = (float) viewport.x(p.x());
                y = (float) viewport.y(p.y());
                line.lineTo(x, y);
            }
            gold.setStyle(Paint.Style.STROKE);
            gold.setStrokeCap(Paint.Cap.ROUND);
            gold.setStrokeJoin(Paint.Join.ROUND);
            strokeGuide(canvas);
            // Keep the chevron on the same bearing as the text, even when
            // the next segment is very short at the overview zoom.
            double scale = (viewport.x(1) - viewport.x(0)) / bitmap.getWidth();
            double length = Math.hypot(progress.dx(), progress.dy()) * scale;
            if (length > 0 && (progress.next() < guide.points().size() - 1 || length > dp(23))) {
                canvas.save();
                canvas.translate(startX, startY);
                canvas.rotate((float) Math.toDegrees(Math.atan2(progress.dy(), progress.dx())));
                canvas.translate((float) Math.min(dp(35), Math.max(dp(15), length * .6)), 0);
                line.rewind();
                line.moveTo(-dp(3), -dp(4));
                line.lineTo(dp(2), 0);
                line.lineTo(-dp(3), dp(4));
                strokeGuide(canvas);
                canvas.restore();
            }
            if (!routingToShade) {
                gold.setStyle(Paint.Style.FILL);
                gold.setColor(0xff16131a);
                canvas.drawCircle(x, y, dp(6), gold);
                gold.setColor(0xfffbd78e);
                canvas.drawCircle(x, y, dp(4), gold);
            }
        }

        private void strokeGuide(Canvas canvas) {
            gold.setColor(0xdf171320);
            gold.setStrokeWidth(dp(4));
            canvas.drawPath(line, gold);
            gold.setColor(estimated ? 0xff9ce4f5 : 0xffffdc93);
            gold.setStrokeWidth(dp(2));
            canvas.drawPath(line, gold);
        }

        private void drawRoom(Canvas canvas, String room, int color) {
            RegionMap.Bounds roomBounds = region.rooms().get(room);
            paint.setColor(color);
            float x = (float) viewport.x(roomBounds.center().x());
            float y = (float) viewport.y(roomBounds.center().y());
            float r = dp(6);
            Path jewel = new Path();
            jewel.moveTo(x, y - r);
            jewel.lineTo(x + r, y);
            jewel.lineTo(x, y + r);
            jewel.lineTo(x - r, y);
            jewel.close();
            canvas.drawPath(jewel, paint);
        }

        private void drawRegionTrail(Canvas canvas) {
            long now = System.nanoTime();
            if (!showHistory) session.recent(regionKey, now, trail);
            float base = dp(1), extra = dp(.8f), edge = dp(.75f);
            int color = showHistory ? 0xd2bbff : 0xd5fbff;
            boolean drawn = false;
            for (int i = 0; i < trail.size(); ++i) {
                MapSession.TrailPoint sample = trail.get(i);
                RegionMap.Point point = sample.point();
                if (!viewport.crop().contains(point)) continue;
                double strength = showHistory ? 0.8 : sample.strength(now);
                float x = (float) viewport.x(point.x()), y = (float) viewport.y(point.y());
                float radius = base + (float) strength * extra;
                float outer = radius + edge;
                if (x < -outer || y < -outer || x > getWidth() + outer || y > getHeight() + outer) continue;
                drawn = true;
                paint.setColor((int) (190 * strength) << 24 | 0x101726);
                canvas.drawCircle(x, y, outer, paint);
                paint.setColor((int) (250 * strength) << 24 | color);
                canvas.drawCircle(x, y, radius, paint);
            }
            // One alpha step takes 72 ms. Live movement and touch still redraw immediately.
            if (drawn && !showHistory && titleBeforePause == null) handler.postDelayed(fadeTrail, 60);
        }

        private void drawRoute(Canvas canvas) {
            if (visited.isEmpty() || Double.isNaN(frame.x())) {
                return;
            }
            Point start = visited.getFirst();
            double centerX = Math.round(start.x() / 5) * 5;
            double centerY = Math.round(start.y() / 5) * 5;
            double radiusX = 15;
            double radiusY = 10;
            for (Point point : visited) {
                radiusX = Math.max(radiusX, Math.abs(point.x() - centerX) + 4);
                radiusY = Math.max(radiusY, Math.abs(point.y() - centerY) + 4);
            }
            radiusX = Math.ceil(radiusX / 5) * 5;
            radiusY = Math.ceil(radiusY / 5) * 5;
            float middleX = getWidth() / 2f;
            float middleY = getHeight() / 2f;
            float scale = (float) Math.min((middleX - dp(24)) / radiusX,
                    (middleY - dp(34)) / radiusY);
            if (scale <= 0) {
                return;
            }
            paint.setColor(0xff343343);
            paint.setStrokeWidth(dp(1));
            float grid = (float) (scale * 5 * Math.ceil(dp(32) / (scale * 5)));
            for (float x = middleX % grid; x < getWidth(); x += grid) {
                canvas.drawLine(x, 0, x, getHeight(), paint);
            }
            for (float y = middleY % grid; y < getHeight(); y += grid) {
                canvas.drawLine(0, y, getWidth(), y, paint);
            }
            paint.setColor(0xff98a6ba);
            for (Point point : visited) {
                canvas.drawCircle(middleX + (float) (point.x() - centerX) * scale,
                        middleY - (float) (point.y() - centerY) * scale, dp(2), paint);
            }
            float x = middleX + (float) (frame.x() - centerX) * scale;
            float y = middleY - (float) (frame.y() - centerY) * scale;
            drawMarker(canvas, x, y);
            paint.setColor(SetupActivity.MUTED);
            paint.setTextSize(dp(13));
            paint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText("Current room route", dp(10), getHeight() - dp(10), paint);
        }

        private void drawMarker(Canvas canvas, float x, float y) {
            canvas.save();
            canvas.translate(x, y);
            float scale = dp(20) / 20f;
            canvas.scale(scale, scale);
            paint.setStrokeWidth(2.5f);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStyle(Paint.Style.FILL_AND_STROKE);
            paint.setColor(0xff008b8b);
            canvas.drawPath(knightHead, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xfff6f3ea);
            canvas.drawPath(knightHead, paint);
            paint.setColor(SetupActivity.BACKGROUND);
            canvas.drawOval(-4.3f, 1, -1.3f, 5.3f, paint);
            canvas.drawOval(1.3f, 1, 4.3f, 5.3f, paint);
            canvas.restore();
        }
    }
}
