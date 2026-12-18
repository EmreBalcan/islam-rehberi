package app.kuranokuma.mobile;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/**
 * Bildirim çubuğundaki kalıcı "sıradaki vakte kalan süre" bildirimi (eski sade görünüm:
 * "Öğle vaktine 2 saat 15 dk"). Saniye saymaz; dakikada bir yenilenir.
 * Yenileme alarmı uyandırmayan (RTC) türdendir: ekran kapalıyken telefonu hiç uyandırmaz,
 * ekran açılınca bekleyen yenileme hemen çalışır. Böylece pil tüketimi yok denecek kadar azdır.
 */
public final class PrayerStatus {
    static final String CHANNEL = "prayer_status_v2";
    static final int ID = 41;
    static final String TICK = "app.kuranokuma.mobile.PRAYER_TICK";
    private PrayerStatus() {}

    /** Dakikalık yenileme alarmını alan alıcı. */
    public static class Tick extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (!PrayerTimes.prefs(context).getBoolean("enabled", false)) { cancel(context); return; }
            PrayerTimes.Event next = PrayerTimes.next(context, System.currentTimeMillis() + 1000);
            if (next != null) post(context, next);
        }
    }

    static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Namaz vakti geri sayımı", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Sıradaki namaz vaktine kalan süre");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    static void post(Context context, PrayerTimes.Event next) {
        ensureChannel(context);
        boolean all = "all".equals(PrayerTimes.prefs(context).getString("mode", "next"));
        String label = "İmsak".equals(next.name) ? "Sabah" : next.name;
        long left = Math.max(0, next.at - System.currentTimeMillis());
        long min = (left + 59999) / 60000;
        String duration = min >= 60 ? (min / 60) + " saat " + (min % 60) + " dk" : min + " dk";
        String title = label + " vaktine " + duration;
        String text = all ? PrayerTimes.todayLine(context) : label + " · " + next.time;

        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        PendingIntent open = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
            .setWhen(System.currentTimeMillis()).setShowWhen(false)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open);
        try { NotificationManagerCompat.from(context).notify(ID, b.build()); } catch (SecurityException ignored) {}

        // Gösterilen dakika değiştiği an yeniden çiz (vakte kalan süreye hizalı).
        long wait = left > 0 ? ((left - 1) % 60000) + 1 : 60000;
        scheduleTick(context, System.currentTimeMillis() + wait);
    }

    private static PendingIntent tickIntent(Context context) {
        Intent i = new Intent(context, Tick.class).setAction(TICK);
        return PendingIntent.getBroadcast(context, 7302, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * Ekran açıkken: tam dakikasında çalışan alarm (telefon zaten uyanık, ek pil harcamaz).
     * Ekran kapalıyken: telefonu UYANDIRMAYAN alarm; ekran açıldığı an çalışır ve bildirim
     * hemen güncellenir. Böylece ekran kapalıyken hiç pil harcanmaz.
     */
    private static void scheduleTick(Context context, long at) {
        AlarmManager m = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (m == null) return;
        PendingIntent pi = tickIntent(context);
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        boolean screenOn = pm == null || pm.isInteractive();
        boolean exact = Build.VERSION.SDK_INT < 31 || m.canScheduleExactAlarms();
        try {
            if (screenOn) {
                if (exact) m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                else m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                if (exact) m.setExact(AlarmManager.RTC, at, pi); else m.set(AlarmManager.RTC, at, pi);
            }
        } catch (SecurityException e) { m.set(AlarmManager.RTC, at, pi); }
        scheduleBackup(context, m);
    }

    /** Yedek: dakikalık zincir bir yerde koparsa (telefon süreci öldürdüyse) 15 dakikada bir, uyandırmadan yeniden başlatır. */
    private static void scheduleBackup(Context context, AlarmManager m) {
        Intent i = new Intent(context, Tick.class).setAction(TICK + "_BACKUP");
        PendingIntent pi = PendingIntent.getBroadcast(context, 7303, i, PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) return;
        pi = PendingIntent.getBroadcast(context, 7303, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        m.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_FIFTEEN_MINUTES,
            AlarmManager.INTERVAL_FIFTEEN_MINUTES, pi);
    }

    static void cancel(Context context) {
        NotificationManagerCompat.from(context).cancel(ID);
        AlarmManager m = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (m == null) return;
        m.cancel(tickIntent(context));
        Intent i = new Intent(context, Tick.class).setAction(TICK + "_BACKUP");
        PendingIntent b = PendingIntent.getBroadcast(context, 7303, i, PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (b != null) { m.cancel(b); b.cancel(); }
    }
}
