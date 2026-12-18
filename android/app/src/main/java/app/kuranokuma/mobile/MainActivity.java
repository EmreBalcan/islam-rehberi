package app.kuranokuma.mobile;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override public void onCreate(Bundle savedInstanceState) {
        registerPlugin(IslamNativePlugin.class);
        super.onCreate(savedInstanceState);
        // Uygulama her açıldığında alarm ve kalıcı bildirim yeniden kurulur (sistem kaldırmışsa geri gelir).
        PrayerAlarmScheduler.refresh(this);
    }
}
