package app.kuranokuma.mobile;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/**
 * Bildirim çubuğundaki kalıcı "sıradaki vakte kalan süre" bildirimi.
 * Geri sayımı sistemin kendi sayacı (Chronometer) çizer: uygulama kapalıyken bile saniye saniye
 * doğrudur ve ön plan servisi gerekmez (servis sistem tarafından kapatılınca bildirim kayboluyordu).
 * Bildirim yalnızca vakit değişince (alarm), açılışta ve telefon yeniden başlayınca güncellenir.
 */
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

    static void post(Context context, PrayerTimes.Event next) {
        ensureChannel(context);
        boolean all = "all".equals(PrayerTimes.prefs(context).getString("mode", "next"));
        String label = "İmsak".equals(next.name) ? "Sabah (İmsak)" : next.name;
        long base = SystemClock.elapsedRealtime() + (next.at - System.currentTimeMillis());

        RemoteViews small = views(context, R.layout.prayer_status, label, next.time, base, null);
        RemoteViews big = views(context, R.layout.prayer_status, label, next.time, base, all ? PrayerTimes.todayLine(context) : null);

        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        PendingIntent open = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(label + " vakti · " + next.time)
            .setContentText(all ? PrayerTimes.todayLine(context) : "Sıradaki vakte kalan süre")
            .setStyle(new NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(small)
            .setCustomBigContentView(big)
            .setWhen(next.at).setShowWhen(false)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open);
        try { NotificationManagerCompat.from(context).notify(ID, b.build()); } catch (SecurityException ignored) {}
    }

    private static RemoteViews views(Context context, int layout, String label, String time, long base, String line) {
        RemoteViews v = new RemoteViews(context.getPackageName(), layout);
        v.setTextViewText(R.id.ps_title, label + " vaktine");
        v.setTextViewText(R.id.ps_time, time);
        v.setChronometer(R.id.ps_chrono, base, null, true);
        if (Build.VERSION.SDK_INT >= 24) v.setChronometerCountDown(R.id.ps_chrono, true);
        if (line != null) { v.setTextViewText(R.id.ps_all, line); v.setViewVisibility(R.id.ps_all, View.VISIBLE); }
        else v.setViewVisibility(R.id.ps_all, View.GONE);
        return v;
    }

    static void cancel(Context context) { NotificationManagerCompat.from(context).cancel(ID); }
}
