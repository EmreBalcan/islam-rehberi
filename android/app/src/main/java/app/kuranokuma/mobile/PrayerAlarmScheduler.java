package app.kuranokuma.mobile;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Sıradaki namaz vakti için TEK bir alarm kurar.
 * setAlarmClock, Android'in Doze/pil tasarrufu modlarında ertelenmeyen tek alarm türüdür
 * (setExactAndAllowWhileIdle bazı telefonlarda bir saate kadar gecikebiliyordu).
 */
public final class PrayerAlarmScheduler {
    static final String ACTION = "app.kuranokuma.mobile.PRAYER_TIME";
    private PrayerAlarmScheduler() {}

    /** Bildirimler açıksa sıradaki vakte alarm kurar ve kalıcı bildirimi yeniler. */
    public static void refresh(Context context) {
        if (!PrayerTimes.prefs(context).getBoolean("enabled", false)) { cancel(context); PrayerService.stop(context); return; }
        PrayerTimes.Event next = PrayerTimes.next(context, System.currentTimeMillis() + 1000);
        if (next == null) return;
        schedule(context, next);
        PrayerService.start(context);
        clearOldTicks(context);
    }

    static void schedule(Context context, PrayerTimes.Event e) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        Intent i = new Intent(context, PrayerAlarmReceiver.class).setAction(ACTION)
            .putExtra("name", e.name).putExtra("time", e.time).putExtra("at", e.at);
        PendingIntent pi = PendingIntent.getBroadcast(context, 7300, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            boolean exact = Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms();
            if (exact) {
                Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
                PendingIntent show = PendingIntent.getActivity(context, 7301, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                manager.setAlarmClock(new AlarmManager.AlarmClockInfo(e.at, show), pi);
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, e.at, pi);
            }
        } catch (SecurityException ex) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, e.at, pi);
        }
    }

    /** 2.5–2.6 sürümlerinin kurduğu dakikalık/yedek alarmları temizler (artık sistemin dakika sinyali kullanılıyor). */
    private static void clearOldTicks(Context context) {
        AlarmManager m = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (m == null) return;
        android.content.ComponentName old = new android.content.ComponentName(context.getPackageName(), "app.kuranokuma.mobile.PrayerStatus$Tick");
        String[] actions = {"app.kuranokuma.mobile.PRAYER_TICK", "app.kuranokuma.mobile.PRAYER_TICK_BACKUP"};
        int[] codes = {7302, 7303};
        for (int k = 0; k < 2; k++) {
            PendingIntent pi = PendingIntent.getBroadcast(context, codes[k], new Intent(actions[k]).setComponent(old), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pi != null) { m.cancel(pi); pi.cancel(); }
        }
    }

    static void cancel(Context context) {
        AlarmManager manager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (manager == null) return;
        Intent i = new Intent(context, PrayerAlarmReceiver.class).setAction(ACTION);
        manager.cancel(PendingIntent.getBroadcast(context, 7300, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }
}
