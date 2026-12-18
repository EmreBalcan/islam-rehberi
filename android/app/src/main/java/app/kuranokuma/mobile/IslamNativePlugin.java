package app.kuranokuma.mobile;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(name = "IslamNative", permissions = {
    @Permission(alias = "location", strings = {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}),
    @Permission(alias = "notifications", strings = {Manifest.permission.POST_NOTIFICATIONS})
})
public class IslamNativePlugin extends Plugin {

    // ---- Konum ----
    @PluginMethod public void getLocation(PluginCall call) {
        if (getPermissionState("location") != PermissionState.GRANTED) { requestPermissionForAlias("location", call, "locationReady"); return; }
        resolveLocation(call);
    }
    @PermissionCallback private void locationReady(PluginCall call) {
        if (getPermissionState("location") == PermissionState.GRANTED) resolveLocation(call); else call.reject("Konum izni verilmedi");
    }
    private void resolveLocation(PluginCall call) {
        LocationManager lm = (LocationManager) getContext().getSystemService(Context.LOCATION_SERVICE);
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                String provider = lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER : LocationManager.NETWORK_PROVIDER;
                lm.getCurrentLocation(provider, null, getContext().getMainExecutor(), l -> { if (l == null) fallback(call, lm); else ok(call, l); });
            } else fallback(call, lm);
        } catch (Exception e) { fallback(call, lm); }
    }
    private void fallback(PluginCall call, LocationManager lm) {
        try {
            Location a = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER), b = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            Location l = a != null ? a : b;
            if (l == null) call.reject("Konum bulunamadı; GPS'i açın"); else ok(call, l);
        } catch (SecurityException e) { call.reject("Konum izni gerekli"); }
    }
    private void ok(PluginCall call, Location l) {
        JSObject o = new JSObject(); o.put("latitude", l.getLatitude()); o.put("longitude", l.getLongitude()); o.put("accuracy", l.getAccuracy()); call.resolve(o);
    }

    // ---- Namaz vakti bildirimleri ----
    @PluginMethod public void setPrayerNotification(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 33 && getPermissionState("notifications") != PermissionState.GRANTED) { requestPermissionForAlias("notifications", call, "notificationReady"); return; }
        startNotification(call);
    }
    @PermissionCallback private void notificationReady(PluginCall call) {
        if (getPermissionState("notifications") == PermissionState.GRANTED) startNotification(call); else call.reject("Bildirim izni verilmedi");
    }
    private void startNotification(PluginCall call) {
        android.content.SharedPreferences.Editor e = PrayerTimes.prefs(getContext()).edit()
            .putBoolean("enabled", true)
            .putString("mode", call.getString("mode", "next"))
            .putString("times", call.getString("times", ""));
        String schedule = call.getString("schedule", null);
        if (schedule != null && !schedule.isEmpty()) e.putString("schedule", schedule);
        e.apply();
        PrayerAlarmScheduler.refresh(getContext());
        call.resolve();
    }
    @PluginMethod public void stopPrayerNotification(PluginCall call) {
        PrayerTimes.prefs(getContext()).edit().putBoolean("enabled", false).apply();
        PrayerAlarmScheduler.cancel(getContext()); PrayerStatus.cancel(getContext());
        call.resolve();
    }
    /** Pil optimizasyonundan muaf mı? Değilse bazı telefonlar alarmları geciktirebilir. */
    @PluginMethod public void getBatteryStatus(PluginCall call) {
        PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
        JSObject o = new JSObject();
        o.put("ignoring", Build.VERSION.SDK_INT < 23 || (pm != null && pm.isIgnoringBatteryOptimizations(getContext().getPackageName())));
        call.resolve(o);
    }
    @PluginMethod public void requestBatteryExemption(PluginCall call) {
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getContext().getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) { call.reject("Pil ayarı açılamadı"); }
    }

    // ---- Üretici "otomatik başlatma" izni (Xiaomi, Huawei, Oppo, Vivo...) ----
    private static final String[][] AUTOSTART = {
        {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
        {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
        {"com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"},
        {"com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
        {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
        {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
        {"com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"},
        {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
        {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"},
        {"com.letv.android.letvsafe", "com.letv.android.letvsafe.AutobootManageActivity"},
        {"com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"},
    };
    private Intent autostartIntent() {
        for (String[] c : AUTOSTART) {
            Intent i = new Intent().setComponent(new android.content.ComponentName(c[0], c[1])).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (i.resolveActivity(getContext().getPackageManager()) != null) return i;
        }
        return null;
    }
    @PluginMethod public void getAutostartInfo(PluginCall call) {
        JSObject o = new JSObject();
        o.put("available", autostartIntent() != null);
        o.put("brand", Build.MANUFACTURER);
        call.resolve(o);
    }
    @PluginMethod public void openAutostartSettings(PluginCall call) {
        try {
            Intent i = autostartIntent();
            if (i == null) i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(i);
            call.resolve();
        } catch (Exception e) {
            try {
                getContext().startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                call.resolve();
            } catch (Exception e2) { call.reject("Ayar açılamadı"); }
        }
    }

    // ---- Widget ----
    @PluginMethod public void setWidgetPreferences(PluginCall call) {
        android.content.SharedPreferences.Editor e = getContext().getSharedPreferences("hourly_widget", Context.MODE_PRIVATE).edit()
            .putBoolean("showArabic", call.getBoolean("showArabic", true))
            .putBoolean("showTafsir", call.getBoolean("showTafsir", false))
            .putString("mealEdition", call.getString("mealEdition", "tr.yazir"));
        String theme = call.getString("theme", null);
        if (theme != null) e.putString("theme", theme);
        e.apply();
        HourlyVerseWidgetProvider.refreshAll(getContext());
        call.resolve();
    }
    /** Uygulama teması değişince widget da aynı temaya geçer ("gunduz" veya "gece"). */
    @PluginMethod public void setAppTheme(PluginCall call) {
        getContext().getSharedPreferences("hourly_widget", Context.MODE_PRIVATE).edit().putString("theme", call.getString("theme", "gunduz")).apply();
        HourlyVerseWidgetProvider.rerender(getContext());
        call.resolve();
    }
    @PluginMethod public void updateHourlyVerse(PluginCall call) {
        HourlyVerseWidgetProvider.applyVerse(getContext(), call.getString("hourKey", ""), call.getInt("globalNumber", 1),
            call.getString("reference", "Saatlik ayet"), call.getString("arabic", ""), call.getString("turkish", ""));
        call.resolve();
    }
}
