package dev.hkmap.companion;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Display;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public final class SetupActivity extends Activity {
    static final String PREFERENCES = "hk-map";
    static final int BACKGROUND = 0xff10121d;
    static final int TEXT = 0xfff2edf1;
    static final int MUTED = 0xffb6bed1;
    private static final int PICK_IMAGE = 1;

    private SharedPreferences preferences;
    private EditText area;
    private TextView imageStatus;
    private String pendingArea;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        if (state != null) {
            pendingArea = state.getString("pendingArea");
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BACKGROUND);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), dp(24), dp(24), dp(24));
        scroll.addView(content);
        setContentView(scroll);

        TextView title = label("HK Map Atlas", 30, TEXT);
        title.setTypeface(Typeface.create("serif", Typeface.NORMAL));
        content.addView(title);
        content.addView(label("Hollow Knight · " + MapSession.PROGRAM_ID, 15, MUTED));

        Switch enable = new Switch(this);
        enable.setText("Enable bottom-screen map");
        enable.setTextColor(TEXT);
        enable.setChecked(preferences.getBoolean(MapSession.ENABLED_KEY, false));
        content.addView(enable);

        content.addView(label("Open pins the first available area. Tap World to explore Hallownest. Hold L1 and click L3 to pin again.", 15, MUTED));
        Button start = new Button(this);
        start.setAllCaps(false);
        start.setText("Open on bottom screen");
        start.setEnabled(enable.isChecked());
        start.setOnClickListener(view -> openMap());
        content.addView(start);

        EditText input = new EditText(this);
        input.setHint("Optional demo area ID");
        input.setText(preferences.getString("lastArea", ""));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine(true);
        area = input;
        content.addView(input);

        Button choose = new Button(this);
        choose.setAllCaps(false);
        choose.setText("Choose demo image");
        choose.setOnClickListener(view -> chooseImage());
        content.addView(choose);

        imageStatus = label("Live maps come directly from Hollow Knight.", 15, MUTED);
        content.addView(imageStatus);
        enable.setOnCheckedChangeListener((button, enabled) -> {
            preferences.edit().putBoolean(MapSession.ENABLED_KEY, enabled).apply();
            start.setEnabled(enabled);
            if (!enabled) {
                stopService(new Intent(this, MapService.class));
            }
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("pendingArea", pendingArea);
    }

    private void chooseImage() {
        String enteredArea = area.getText().toString().trim();
        if (!MapSession.validArea(enteredArea)) {
            area.setError("Enter an area ID such as Crossroads.");
            return;
        }
        pendingArea = enteredArea;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, PICK_IMAGE);
        } catch (ActivityNotFoundException unavailable) {
            imageStatus.setText("The Android file picker is unavailable.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_IMAGE || result != RESULT_OK || data == null || pendingArea == null) {
            return;
        }
        Uri selected = data.getData();
        if (selected == null) {
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(selected, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            preferences.edit().putString(MapSession.imageKey(pendingArea), selected.toString())
                    .putString("lastArea", pendingArea).apply();
            imageStatus.setText("Saved map image for " + MapSession.areaLabel(pendingArea) + ".");
        } catch (SecurityException unavailable) {
            imageStatus.setText("Choose an image from a folder that grants read access.");
        }
    }

    private void openMap() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        DisplayManager manager = getSystemService(DisplayManager.class);
        Display[] displays;
        if (getIntent().hasExtra(MapService.DISPLAY_ID)) {
            int requested = getIntent().getIntExtra(MapService.DISPLAY_ID, Display.DEFAULT_DISPLAY);
            Display target = requested > Display.DEFAULT_DISPLAY ? manager.getDisplay(requested) : null;
            if (target == null || !target.isValid()) {
                Toast.makeText(this, "The selected secondary display is unavailable.", Toast.LENGTH_LONG).show();
                return;
            }
            displays = new Display[]{target};
        } else {
            displays = manager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION);
            if (displays.length == 0) displays = manager.getDisplays();
        }
        for (Display display : displays) {
            int displayId = display.getDisplayId();
            if (displayId == Display.DEFAULT_DISPLAY || !display.isValid()) {
                continue;
            }
            startForegroundService(new Intent(this, MapService.class).putExtra(MapService.DISPLAY_ID, displayId));
            finish();
            return;
        }
        Toast.makeText(this, "Turn on the lower display and try again.", Toast.LENGTH_SHORT).show();
    }

    private TextView label(String text, int size, int color) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(size);
        label.setTextColor(color);
        label.setPadding(0, dp(6), 0, dp(6));
        return label;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
