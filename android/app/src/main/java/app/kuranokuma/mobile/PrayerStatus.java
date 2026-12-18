package app.kuranokuma.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/** Kalıcı vakit bildiriminin görünümü: "Öğle vaktine 2 saat 15 dk" / "Öğle · 12:30". */
public final class PrayerStatus {
    static final String CHANNEL = "prayer_status_v2";
    static final int ID = 41;
    private PrayerStatus() {}

    static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Namaz vakti geri sayımı", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Sıradaki namaz vaktine kalan süre");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    static Notification build(Context context, PrayerTimes.Event next) {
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
        return new NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
            .setWhen(System.currentTimeMillis()).setShowWhen(false)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .build();
    }

    /** Servis başlatılamadığında yedek: bildirimi doğrudan gösterir. */
    static void post(Context context, PrayerTimes.Event next) {
        try { NotificationManagerCompat.from(context).notify(ID, build(context, next)); } catch (SecurityException ignored) {}
    }

    static void cancel(Context context) { NotificationManagerCompat.from(context).cancel(ID); }
}
