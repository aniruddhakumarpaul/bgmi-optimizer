package com.codex.bgmi90;

import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.util.Log;

final class RefreshProfile {
    static final int DISPLAY_HZ = 120;
    static final int BGMI_FPS = 90;
    private static final int STOCK_BGMI_FPS = 60;
    private static final String TAG = "BGMI90Profile";
    private static final String BGMI_PACKAGE = "com.pubg.imobile";
    private static final String POWERKEEPER_PACKAGE = "com.miui.powerkeeper";
    private static final String ACTION_OVERRIDE_GAME_REFRESH =
            "com.xiaomi.joyose.OVERRIDE_GAME_FRESHRATE";

    private RefreshProfile() {
    }

    static boolean apply(Context context) {
        boolean settingsApplied = applySettings(context);
        boolean performanceApplied = applyPerformanceMode(context);
        boolean gamePolicySent = sendGameRefreshOverride(context, BGMI_FPS);
        Log.i(TAG, "apply settings=" + settingsApplied
                + " performance=" + performanceApplied
                + " gamePolicy=" + gamePolicySent);
        return settingsApplied && performanceApplied && gamePolicySent;
    }

    static void restoreDefaults(Context context) {
        sendGameRefreshOverride(context, STOCK_BGMI_FPS);
        restoreBalancedMode(context);
    }

    private static boolean applySettings(Context context) {
        try {
            putSecureFloatIfDifferent(context, "peak_refresh_rate", DISPLAY_HZ);
            putSecureFloatIfDifferent(context, "min_refresh_rate", DISPLAY_HZ);
            putSecureIntIfDifferent(context, "user_refresh_rate", DISPLAY_HZ);

            float globalMinimum = Settings.Global.getFloat(
                    context.getContentResolver(), "min_refresh_rate", 0.0f);
            if (Math.abs(globalMinimum - DISPLAY_HZ) > 0.1f) {
                Settings.Global.putFloat(
                        context.getContentResolver(), "min_refresh_rate", DISPLAY_HZ);
            }
            return true;
        } catch (SecurityException | IllegalArgumentException error) {
            Log.e(TAG, "Could not apply refresh settings", error);
            return false;
        }
    }

    private static boolean applyPerformanceMode(Context context) {
        try {
            putSecureIntIfDifferent(context, "POWER_PERFORMANCE_MODE_FROMUSER", 1);
            putSecureIntIfDifferent(context, "POWER_BALANCED_MODE_OPEN", 0);
            putSecureIntIfDifferent(context, "POWER_SAVE_MODE_OPEN", 0);
            putSecureIntIfDifferent(context, "speed_mode", 1);
            putSecureIntIfDifferent(context, "gb_boosting", 1);
            putSecureIntIfDifferent(context, "POWER_PERFORMANCE_MODE_OPEN", 1);
            return true;
        } catch (SecurityException | IllegalArgumentException error) {
            Log.e(TAG, "Could not activate HyperOS Performance Mode", error);
            return false;
        }
    }

    private static void restoreBalancedMode(Context context) {
        try {
            Settings.Secure.putInt(context.getContentResolver(), "POWER_PERFORMANCE_MODE_OPEN", 0);
            Settings.Secure.putInt(context.getContentResolver(),
                    "POWER_PERFORMANCE_MODE_FROMUSER", 0);
            Settings.Secure.putInt(context.getContentResolver(), "POWER_BALANCED_MODE_OPEN", 1);
            Settings.Secure.putInt(context.getContentResolver(), "speed_mode", 0);
            Settings.Secure.putInt(context.getContentResolver(), "gb_boosting", 0);
        } catch (SecurityException | IllegalArgumentException error) {
            Log.e(TAG, "Could not restore HyperOS Balanced Mode", error);
        }
    }

    private static void putSecureIntIfDifferent(Context context, String key, int value) {
        if (Settings.Secure.getInt(
                context.getContentResolver(), key, Integer.MIN_VALUE) != value) {
            Settings.Secure.putInt(context.getContentResolver(), key, value);
        }
    }

    private static void putSecureFloatIfDifferent(Context context, String key, float value) {
        float current = Settings.Secure.getFloat(
                context.getContentResolver(), key, Float.NaN);
        if (Float.isNaN(current) || Math.abs(current - value) > 0.1f) {
            Settings.Secure.putFloat(context.getContentResolver(), key, value);
        }
    }

    private static boolean sendGameRefreshOverride(Context context, int refreshRate) {
        try {
            Intent intent = new Intent(ACTION_OVERRIDE_GAME_REFRESH);
            intent.setPackage(POWERKEEPER_PACKAGE);
            intent.putExtra("override_pkg_name", BGMI_PACKAGE);
            intent.putExtra("override_freshrate", refreshRate);
            context.sendBroadcast(intent);
            return true;
        } catch (RuntimeException error) {
            Log.w(TAG, "HyperOS game refresh override unavailable", error);
            return false;
        }
    }
}