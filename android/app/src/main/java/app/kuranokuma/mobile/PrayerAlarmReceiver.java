package app.kuranokuma.mobile;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/** Vakit girdiğinde çalışır: ezan bildirimini gösterir, kalıcı bildirimi ve sıradaki alarmı yeniler. */
public class PrayerAlarmReceiver extends BroadcastReceiver {
    public static final String CHANNEL = "prayer_alerts_v4";
    /** Alarm bundan daha geç gelirse (ör. telefon kapalıydı) sesli bildirim verilmez. */
    private static final long LATE_LIMIT = 20 * 60 * 1000L;

    private static Uri sound(Context c) { return Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.ezan_notification); }

    static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Ezan vakti bildirimleri", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Sabah, öğle, ikindi, akşam ve yatsı vakitlerinde sesli bildirim");
        ch.enableVibration(true);
        ch.setSound(sound(c), new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        nm.createNotificationChannel(ch);
    }

    @Override public void onReceive(Context context, Intent intent) {
        SharedPreferences p = PrayerTimes.prefs(context);
        if (p.getBoolean("enabled", false)) {
            String name = intent.getStringExtra("name");
            long at = intent.getLongExtra("at", 0);
            long late = System.currentTimeMillis() - at;
            String key = name + "@" + at;
            if (name != null && PrayerTimes.isAlert(name) && late < LATE_LIMIT && late > -60000 && !key.equals(p.getString("lastAlertKey", ""))) {
                p.edit().putString("lastAlertKey", key).apply();
                alert(context, name, intent.getStringExtra("time"));
            }
        }
        PrayerAlarmScheduler.refresh(context);
    }

    private static void alert(Context context, String name, String time) {
        ensureChannel(context);
        String label = "İmsak".equals(name) ? "Sabah namazı (İmsak)" : name;
        Intent launch = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        PendingIntent open = PendingIntent.getActivity(context, 42, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_prayer)
            .setContentTitle(label + " vakti girdi")
            .setContentText((time != null ? time + " · " : "") + "Namaz vaktiniz geldi.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setSound(sound(context))
            .setContentIntent(open);
        try { NotificationManagerCompat.from(context).notify(4200 + Math.abs(name.hashCode() % 500), b.build()); }
        catch (SecurityException ignored) {}
    }
}
