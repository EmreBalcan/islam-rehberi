package app.kuranokuma.mobile;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Telefon açıldığında, uygulama güncellendiğinde veya saat/saat dilimi değiştiğinde alarmı ve bildirimi yeniden kurar. */
public class PrayerNotificationReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) { PrayerAlarmScheduler.refresh(context); }
}
