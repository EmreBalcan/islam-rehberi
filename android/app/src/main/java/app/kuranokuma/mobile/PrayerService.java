package app.kuranokuma.mobile;

import android.app.Notification;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;

/**
 * Kalıcı vakit bildirimini taşıyan ön plan servisi (her Android telefonda çalışır, ek izin istemez).
 *
 * Güncelleme sistemin kendi "dakika geçti" sinyaliyle (ACTION_TIME_TICK) yapılır: sistem bunu
 * zaten her dakikanın başında gönderir, uygulama ayrıca sayaç/alarm çalıştırmaz. Telefon uykudayken
 * sinyal gelmez (pil harcanmaz); ekran açıldığı an (SCREEN_ON) bildirim hemen düzeltilir.
 * Sistem servisi kapatırsa START_STICKY ile yeniden başlatılır.
 */
public class PrayerService extends Service {
    private boolean registered;

    private final BroadcastReceiver ticker = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { update(); }
    };

    static void start(Context context) {
        Intent i = new Intent(context, PrayerService.class);
        try { ContextCompat.startForegroundService(context, i); }
        catch (Exception e) {
            // Bazı durumlarda Android arka plandan servis başlatmaya izin vermez: bildirimi yine de göster.
            PrayerTimes.Event next = PrayerTimes.next(context, System.currentTimeMillis() + 1000);
            if (next != null) PrayerStatus.post(context, next);
        }
    }

    static void stop(Context context) {
        context.stopService(new Intent(context, PrayerService.class));
        PrayerStatus.cancel(context);
    }

    @Override public void onCreate() {
        super.onCreate();
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_DATE_CHANGED);
        ContextCompat.registerReceiver(this, ticker, f, ContextCompat.RECEIVER_NOT_EXPORTED);
        registered = true;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!PrayerTimes.prefs(this).getBoolean("enabled", false)) { stopSelf(); return START_NOT_STICKY; }
        PrayerTimes.Event next = PrayerTimes.next(this, System.currentTimeMillis() + 1000);
        if (next == null) { stopSelf(); return START_NOT_STICKY; }
        Notification n = PrayerStatus.build(this, next);
        try {
            int type = Build.VERSION.SDK_INT >= 34 ? ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE : 0;
            ServiceCompat.startForeground(this, PrayerStatus.ID, n, type);
        } catch (Exception e) {
            PrayerStatus.post(this, next);
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private void update() {
        if (!PrayerTimes.prefs(this).getBoolean("enabled", false)) { stopSelf(); return; }
        PrayerTimes.Event next = PrayerTimes.next(this, System.currentTimeMillis() + 1000);
        if (next == null) return;
        try { NotificationManagerCompat.from(this).notify(PrayerStatus.ID, PrayerStatus.build(this, next)); }
        catch (SecurityException ignored) {}
    }

    /** Uygulama son kullanılanlardan kaydırılıp kapatılınca servisi hemen yeniden başlat. */
    @Override public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        if (PrayerTimes.prefs(this).getBoolean("enabled", false)) start(getApplicationContext());
    }

    @Override public void onDestroy() {
        if (registered) { try { unregisterReceiver(ticker); } catch (Exception ignored) {} registered = false; }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
