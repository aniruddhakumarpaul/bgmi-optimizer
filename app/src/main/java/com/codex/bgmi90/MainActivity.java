package com.codex.bgmi90;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public final class MainActivity extends Activity {
    private static final String BGMI_PACKAGE = "com.pubg.imobile";
    private static final long PROFILE_PRIME_DELAY_MS = 800L;

    private TextView statusView;
    private TextView temperatureView;
    private TextView thermalView;
    private TextView performanceView;
    private TextView memoryView;
    private TextView networkView;
    private Button launchButton;
    private Handler launchHandler;
    private boolean launchPending;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(8, 17, 31));
        getWindow().setNavigationBarColor(Color.rgb(8, 17, 31));
        launchHandler = new Handler(Looper.getMainLooper());
        setContentView(createContent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!launchPending && launchButton != null) {
            launchButton.setEnabled(true);
            launchButton.setText("LAUNCH BGMI: HARDCORE 120 HZ / 90 FPS");
        }
        refreshStatus();
    }

    private View createContent() {
        ScrollView scroll = new ScrollView(this);
        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(8, 17, 31), Color.rgb(12, 39, 50)});
        scroll.setBackground(background);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), dp(44), dp(24), dp(32));
        scroll.addView(content);

        TextView eyebrow = text("POCO F5 HARDCORE PROFILE", 12, Color.rgb(49, 230, 161));
        eyebrow.setTypeface(Typeface.DEFAULT_BOLD);
        content.addView(eyebrow);

        TextView title = text("BGMI 90", 38, Color.WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, dp(8), 0, dp(4));
        content.addView(title);

        TextView subtitle = text(
                "120 Hz panel, 90 FPS target, 0.8 competitive render scale.",
                16, Color.rgb(190, 207, 218));
        subtitle.setPadding(0, 0, 0, dp(28));
        content.addView(subtitle);

        statusView = cardText();
        temperatureView = cardText();
        thermalView = cardText();
        performanceView = cardText();
        memoryView = cardText();
        networkView = cardText();
        content.addView(statusView);
        content.addView(temperatureView);
        content.addView(thermalView);
        content.addView(performanceView);
        content.addView(memoryView);
        content.addView(networkView);

        launchButton = button("LAUNCH BGMI: HARDCORE 120 HZ / 90 FPS", true);
        launchButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                launchBgmi();
            }
        });
        content.addView(launchButton);

        Button stopEnforcer = button("STOP BGMI OPTIMIZER", false);
        stopEnforcer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                stopRefreshEnforcer();
            }
        });
        content.addView(stopEnforcer);

        Button displaySettings = button("OPEN DISPLAY SETTINGS", false);
        displaySettings.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(Settings.ACTION_DISPLAY_SETTINGS));
            }
        });
        content.addView(displaySettings);

        TextView note = text(
                "ADB installs the 90 FPS Game Mode profile and grants the secure-settings permission. " +
                "The hardcore profile uses a 0.8 render scale and full ART speed compilation. " +
                "Launch primes Performance/Game Turbo for 0.8 seconds before opening BGMI. " +
                "Instant drift repair plus a 1-second PowerKeeper watchdog holds 90 FPS and " +
                "low-latency Wi-Fi, and pauses boosting if charger heat reaches 42 C. " +
                "Stop it here or from its notification; it automatically stops after six hours or severe heat.",
                13, Color.rgb(151, 173, 186));
        note.setPadding(0, dp(20), 0, 0);
        content.addView(note);
        return scroll;
    }

    private void launchBgmi() {
        if (launchPending) {
            return;
        }

        final Intent launchIntent = getPackageManager().getLaunchIntentForPackage(BGMI_PACKAGE);
        if (launchIntent == null) {
            Toast.makeText(this, "BGMI is not installed", Toast.LENGTH_LONG).show();
            return;
        }

        final boolean profileApplied = RefreshProfile.apply(this);
        try {
            startForegroundService(new Intent(this, RefreshEnforcerService.class));
        } catch (RuntimeException error) {
            Toast.makeText(this, "BGMI optimizer could not start", Toast.LENGTH_LONG).show();
            return;
        }

        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        launchPending = true;
        launchButton.setEnabled(false);
        launchButton.setText("PRIMING HARDCORE PROFILE...");
        launchHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                launchPending = false;
                launchButton.setEnabled(true);
                launchButton.setText("LAUNCH BGMI: HARDCORE 120 HZ / 90 FPS");
                try {
                    startActivity(launchIntent);
                    if (!profileApplied) {
                        Toast.makeText(MainActivity.this,
                                "Vendor control unavailable; ADB profile fallback is active",
                                Toast.LENGTH_LONG).show();
                    }
                } catch (RuntimeException error) {
                    stopService(new Intent(MainActivity.this,
                            RefreshEnforcerService.class));
                    Toast.makeText(MainActivity.this, "BGMI could not be opened",
                            Toast.LENGTH_LONG).show();
                }
            }
        }, PROFILE_PRIME_DELAY_MS);
    }

    private void stopRefreshEnforcer() {
        stopService(new Intent(this, RefreshEnforcerService.class));
        Toast.makeText(this, "BGMI optimizer stopped", Toast.LENGTH_SHORT).show();
        refreshStatus();
    }

    private void refreshStatus() {
        if (statusView == null) {
            return;
        }
        float peak = Settings.Secure.getFloat(getContentResolver(),
                "peak_refresh_rate", 0.0f);
        boolean installed = getPackageManager().getLaunchIntentForPackage(BGMI_PACKAGE) != null;
        statusView.setText(String.format(Locale.US,
                "DISPLAY / GAME PROFILE\n%.0f Hz · 90 FPS · 0.8 scale", peak));
        temperatureView.setText(String.format(Locale.US, "BATTERY / CHARGER\n%.1f °C · %s",
                readBatteryTemperature(), isPluggedIn() ? "connected" : "unplugged"));
        thermalView.setText("THERMAL GUARD\n" + thermalLabel());
        int performance = Settings.Secure.getInt(getContentResolver(),
                "POWER_PERFORMANCE_MODE_OPEN", 0);
        performanceView.setText("PERFORMANCE MODE\n"
                + (performance == 1 ? "Active" : "Inactive"));
        ActivityManager.MemoryInfo memory = readMemoryInfo();
        memoryView.setText(String.format(Locale.US, "AVAILABLE RAM\n%.1f GB%s",
                memory.availMem / (1024.0f * 1024.0f * 1024.0f),
                memory.lowMemory ? " · pressure high" : " · healthy"));
        networkView.setText("NETWORK / DRIFT REPAIR\n"
                + (RefreshEnforcerService.isChargerCooldownActive()
                ? "Cooling · unplug charger"
                : RefreshEnforcerService.isLowLatencyWifiActive()
                ? "Low latency · instant repair active" : "Armed on launch"));
        statusView.setAlpha(installed ? 1.0f : 0.55f);
    }

    private ActivityManager.MemoryInfo readMemoryInfo() {
        ActivityManager manager =
                (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
        if (manager != null) {
            manager.getMemoryInfo(info);
        }
        return info;
    }

    private boolean isPluggedIn() {
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return battery != null
                && battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    private float readBatteryTemperature() {
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) {
            return 0.0f;
        }
        return battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0f;
    }

    private String thermalLabel() {
        PowerManager manager = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (manager == null) {
            return "Protection active";
        }
        switch (manager.getCurrentThermalStatus()) {
            case PowerManager.THERMAL_STATUS_NONE:
                return "Cool · protection active";
            case PowerManager.THERMAL_STATUS_LIGHT:
                return "Light load · protection active";
            case PowerManager.THERMAL_STATUS_MODERATE:
                return "Moderate · cooling advised";
            case PowerManager.THERMAL_STATUS_SEVERE:
                return "Hot · pause or add cooling";
            case PowerManager.THERMAL_STATUS_CRITICAL:
            case PowerManager.THERMAL_STATUS_EMERGENCY:
            case PowerManager.THERMAL_STATUS_SHUTDOWN:
                return "Critical · stop gaming";
            default:
                return "Protection active";
        }
    }

    private TextView cardText() {
        TextView view = text("", 16, Color.WHITE);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(dp(18), dp(14), dp(18), dp(14));
        GradientDrawable card = new GradientDrawable();
        card.setColor(Color.rgb(18, 48, 61));
        card.setCornerRadius(dp(14));
        card.setStroke(dp(1), Color.rgb(42, 81, 91));
        view.setBackground(card);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(76));
        params.setMargins(0, 0, 0, dp(12));
        view.setLayoutParams(params);
        return view;
    }

    private Button button(String label, boolean primary) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);
        button.setTextColor(primary ? Color.rgb(8, 17, 31) : Color.WHITE);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(primary ? Color.rgb(49, 230, 161) : Color.TRANSPARENT);
        shape.setCornerRadius(dp(14));
        shape.setStroke(dp(1), primary
                ? Color.rgb(49, 230, 161) : Color.rgb(91, 125, 135));
        button.setBackground(shape);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(58));
        params.setMargins(0, dp(10), 0, 0);
        button.setLayoutParams(params);
        return button;
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setLineSpacing(0.0f, 1.15f);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}