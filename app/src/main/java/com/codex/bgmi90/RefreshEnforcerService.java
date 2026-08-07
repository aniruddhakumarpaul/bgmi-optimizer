package com.codex.bgmi90;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

public final class RefreshEnforcerService extends Service {
    static final String ACTION_STOP = "com.codex.bgmi90.STOP_ENFORCER";

    private static final String TAG = "BGMI90Service";
    private static final String CHANNEL_ID = "bgmi_refresh_enforcer";
    private static final int NOTIFICATION_ID = 90;
    private static final long ENFORCE_INTERVAL_MS = 1000L;
    private static final long DRIFT_REPAIR_DEBOUNCE_MS = 50L;
    private static final long MAX_RUNTIME_MS = 6L * 60L * 60L * 1000L;
    private static final int CHARGER_COOLDOWN_ENTER_TENTHS_C = 420;
    private static final int CHARGER_COOLDOWN_EXIT_TENTHS_C = 395;

    private static final String[] SECURE_PROFILE_KEYS = {
            "peak_refresh_rate",
            "min_refresh_rate",
            "user_refresh_rate",
            "POWER_PERFORMANCE_MODE_OPEN",
            "POWER_PERFORMANCE_MODE_FROMUSER",
            "POWER_BALANCED_MODE_OPEN",
            "POWER_SAVE_MODE_OPEN",
            "speed_mode",
            "gb_boosting"
    };

    private static volatile boolean lowLatencyWifiActive;
    private static volatile boolean chargerCooldownActive;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long startedAt;
    private WifiManager.WifiLock lowLatencyWifiLock;
    private ContentObserver driftObserver;

    private final Runnable enforceTask = new Runnable() {
        @Override
        public void run() {
            if (runEnforcementCycle()) {
                handler.postDelayed(this, ENFORCE_INTERVAL_MS);
            }
        }
    };

    private final Runnable immediateRepairTask = new Runnable() {
        @Override
        public void run() {
            if (!runEnforcementCycle()) {
                handler.removeCallbacks(enforceTask);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        startedAt = SystemClock.elapsedRealtime();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
        registerDriftObservers();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        handler.removeCallbacks(enforceTask);
        if (runEnforcementCycle()) {
            handler.postDelayed(enforceTask, ENFORCE_INTERVAL_MS);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(enforceTask);
        handler.removeCallbacks(immediateRepairTask);
        unregisterDriftObservers();
        releaseLowLatencyWifiLock();
        chargerCooldownActive = false;
        RefreshProfile.restoreDefaults(this);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    static boolean isLowLatencyWifiActive() {
        return lowLatencyWifiActive;
    }

    static boolean isChargerCooldownActive() {
        return chargerCooldownActive;
    }

    private void registerDriftObservers() {
        driftObserver = new ContentObserver(handler) {
            @Override
            public void onChange(boolean selfChange) {
                handler.removeCallbacks(immediateRepairTask);
                handler.postDelayed(immediateRepairTask, DRIFT_REPAIR_DEBOUNCE_MS);
            }
        };
        for (String key : SECURE_PROFILE_KEYS) {
            getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(key), false, driftObserver);
        }
        getContentResolver().registerContentObserver(
                Settings.Global.getUriFor("min_refresh_rate"), false, driftObserver);
        Log.i(TAG, "instantDriftRepair=registered debounceMs="
                + DRIFT_REPAIR_DEBOUNCE_MS);
    }

    private void unregisterDriftObservers() {
        if (driftObserver != null) {
            getContentResolver().unregisterContentObserver(driftObserver);
            driftObserver = null;
        }
    }

    private boolean runEnforcementCycle() {
        if (SystemClock.elapsedRealtime() - startedAt >= MAX_RUNTIME_MS) {
            stopSelf();
            return false;
        }

        PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        int thermalStatus = powerManager == null
                ? PowerManager.THERMAL_STATUS_NONE
                : powerManager.getCurrentThermalStatus();
        if (thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE) {
            stopSelf();
            return false;
        }

        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int temperature = battery == null
                ? 0 : battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        boolean plugged = battery != null
                && battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;

        if (!chargerCooldownActive
                && plugged
                && (thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
                || temperature >= CHARGER_COOLDOWN_ENTER_TENTHS_C)) {
            chargerCooldownActive = true;
            releaseLowLatencyWifiLock();
            RefreshProfile.restoreDefaults(this);
            updateNotification();
            Log.w(TAG, "chargerCooldown=entered tempTenthsC=" + temperature
                    + " thermal=" + thermalStatus);
            return true;
        }

        if (chargerCooldownActive) {
            if (thermalStatus <= PowerManager.THERMAL_STATUS_LIGHT
                    && temperature <= CHARGER_COOLDOWN_EXIT_TENTHS_C) {
                chargerCooldownActive = false;
                updateNotification();
                Log.i(TAG, "chargerCooldown=exited tempTenthsC=" + temperature);
            } else {
                return true;
            }
        }

        acquireLowLatencyWifiLock();
        RefreshProfile.apply(this);
        return true;
    }

    private void acquireLowLatencyWifiLock() {
        if (lowLatencyWifiLock != null && lowLatencyWifiLock.isHeld()) {
            lowLatencyWifiActive = true;
            return;
        }
        WifiManager manager =
                (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (manager == null) {
            return;
        }
        try {
            lowLatencyWifiLock = manager.createWifiLock(
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "BGMI90:low-latency");
            lowLatencyWifiLock.setReferenceCounted(false);
            lowLatencyWifiLock.acquire();
            lowLatencyWifiActive = lowLatencyWifiLock.isHeld();
            Log.i(TAG, "lowLatencyWifi=" + lowLatencyWifiActive);
        } catch (RuntimeException error) {
            lowLatencyWifiLock = null;
            lowLatencyWifiActive = false;
            Log.w(TAG, "Could not acquire low-latency Wi-Fi lock", error);
        }
    }

    private void releaseLowLatencyWifiLock() {
        if (lowLatencyWifiLock != null && lowLatencyWifiLock.isHeld()) {
            lowLatencyWifiLock.release();
        }
        lowLatencyWifiLock = null;
        lowLatencyWifiActive = false;
    }

    private void createNotificationChannel() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "BGMI refresh enforcer", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(
                    "Keeps the hardcore 90 FPS profile and low-latency Wi-Fi active.");
            manager.createNotificationChannel(channel);
        }
    }

    private void updateNotification() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(NOTIFICATION_ID, buildNotification());
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent openPendingIntent = PendingIntent.getActivity(
                this, 0, openIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Intent stopIntent = new Intent(this, RefreshEnforcerService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this, 1, stopIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        String text = chargerCooldownActive
                ? "Charger cooldown: unplug and cool below 39.5 C"
                : "Instant drift repair + 1 s PowerKeeper + low-latency Wi-Fi";
        return new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(chargerCooldownActive
                        ? "BGMI optimizer cooling down"
                        : "BGMI hardcore 90 FPS optimizer active")
                .setContentText(text)
                .setContentIntent(openPendingIntent)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(
                        null, "Stop", stopPendingIntent).build())
                .build();
    }
}