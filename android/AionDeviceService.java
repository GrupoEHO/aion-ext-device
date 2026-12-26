package dev.aion.ext.device;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import dev.aion.ext.AionExtHost;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Native Android device capabilities service for AION (`aion/device@1.0.0`):
 * GPS location, private key-value storage, Share Sheet, haptics, and app metadata.
 */
public final class AionDeviceService {
    private static final String PREFS_NAME = "aion_device_secure_store";

    private AionDeviceService() {}

    public static Object invoke(AionExtHost host, String method, JSONArray args) throws Exception {
        if (host == null || host.getActivity() == null) {
            throw new IllegalStateException("storage_error: Android Activity is unavailable");
        }
        Activity activity = host.getActivity();
        switch (method) {
            case "get_location":
                return getLocation(activity);
            case "secure_set": {
                String k = args != null ? args.optString(0, "") : "";
                String v = args != null ? args.optString(1, "") : "";
                if (k.isEmpty()) throw new IllegalArgumentException("storage_error: empty key");
                SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                return prefs.edit().putString(k, v).commit();
            }
            case "secure_get": {
                String k = args != null ? args.optString(0, "") : "";
                SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                return prefs.getString(k, "");
            }
            case "secure_del": {
                String k = args != null ? args.optString(0, "") : "";
                SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
                return prefs.edit().remove(k).commit();
            }
            case "share": {
                String text = args != null ? args.optString(0, "") : "";
                String title = args != null && args.length() > 1 && !args.isNull(1)
                    ? args.optString(1, "Share")
                    : "Share";
                activity.runOnUiThread(() -> {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_TEXT, text);
                    activity.startActivity(Intent.createChooser(send, title));
                });
                return true;
            }
            case "haptic": {
                String style = args != null && args.length() > 0 && !args.isNull(0)
                    ? args.optString(0, "medium")
                    : "medium";
                triggerHaptic(activity, style);
                return null;
            }
            case "app_info":
                return getAppInfo(activity);
            default:
                throw new IllegalArgumentException("Unknown aion/device method: " + method);
        }
    }

    private static JSONObject getLocation(Activity activity) throws Exception {
        boolean fine = activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED;
        boolean coarse = activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
            == PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) {
            throw new SecurityException("permission_denied: location permission not granted");
        }
        LocationManager lm = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            throw new IllegalStateException("location_unavailable: LocationManager unavailable");
        }
        Location best = null;
        for (String provider : lm.getProviders(true)) {
            Location l = lm.getLastKnownLocation(provider);
            if (l != null && (best == null || l.getAccuracy() < best.getAccuracy())) {
                best = l;
            }
        }
        if (best == null) {
            throw new IllegalStateException("location_unavailable: no cached GPS fix available");
        }
        JSONObject out = new JSONObject();
        out.put("lat", best.getLatitude());
        out.put("lng", best.getLongitude());
        out.put("accuracy_m", (double) best.getAccuracy());
        out.put("ts", best.getTime());
        return out;
    }

    @SuppressWarnings("deprecation")
    private static void triggerHaptic(Activity activity, String style) {
        Vibrator vib = (Vibrator) activity.getSystemService(Context.VIBRATOR_SERVICE);
        if (vib == null || !vib.hasVibrator()) return;
        long ms = "heavy".equalsIgnoreCase(style) ? 60L : ("light".equalsIgnoreCase(style) ? 15L : 30L);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } else {
            vib.vibrate(ms);
        }
    }

    private static JSONObject getAppInfo(Activity activity) throws Exception {
        PackageManager pm = activity.getPackageManager();
        PackageInfo info = pm.getPackageInfo(activity.getPackageName(), 0);
        CharSequence label = pm.getApplicationLabel(activity.getApplicationInfo());
        JSONObject out = new JSONObject();
        out.put("name", label != null ? label.toString() : activity.getPackageName());
        out.put("version", info.versionName != null ? info.versionName : "1.0.0");
        out.put("platform", "android");
        return out;
    }
}
