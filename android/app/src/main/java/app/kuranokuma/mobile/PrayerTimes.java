package app.kuranokuma.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Namaz vakitlerinin cihazdaki kaydı.
 * Uygulama açıldığında web tarafı ~2 aylık takvimi (AlAdhan) gönderir; böylece uygulama
 * günlerce açılmasa da her gün kendi vakitleriyle hesaplanır. Takvimde olmayan bir gün için
 * son bilinen günlük vakitler kullanılır.
 */
public final class PrayerTimes {
    static final String PREFS = "prayer_notification_state";
    static final String[] NAMES = {"İmsak", "Güneş", "Öğle", "İkindi", "Akşam", "Yatsı"};
    /** Sesli ezan bildirimi verilen vakitler (Güneş hariç 5 vakit). */
    static final String[] ALERTS = {"İmsak", "Öğle", "İkindi", "Akşam", "Yatsı"};

    public static final class Event {
        public final String name, time; public final long at;
        Event(String name, String time, long at) { this.name = name; this.time = time; this.at = at; }
    }

    private PrayerTimes() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static boolean isAlert(String name) { for (String a : ALERTS) if (a.equals(name)) return true; return false; }

    /** "İmsak 06:45 · Güneş 08:15 · ..." biçimindeki günlük satırdan bir vaktin saatini bulur. */
    static String fromDaily(String times, String wanted) {
        if (times == null) return null;
        for (String row : times.split(" · ")) {
            int k = row.lastIndexOf(' ');
            if (k > 0 && wanted.equals(row.substring(0, k).trim())) return row.substring(k + 1).trim();
        }
        return null;
    }

    private static String dayKey(Calendar c) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime()); }

    /** O günün vakitleri: önce takvim, yoksa son bilinen günlük vakitler. Dizi NAMES sırasındadır. */
    static String[] timesFor(Context context, Calendar day) {
        SharedPreferences p = prefs(context);
        String[] out = new String[NAMES.length];
        try {
            String raw = p.getString("schedule", "");
            if (!raw.isEmpty()) {
                JSONObject days = new JSONObject(raw);
                JSONArray row = days.optJSONArray(dayKey(day));
                if (row != null && row.length() == NAMES.length) {
                    for (int i = 0; i < NAMES.length; i++) out[i] = clean(row.getString(i));
                    return out;
                }
            }
        } catch (Exception ignored) {}
        String daily = p.getString("times", "");
        for (int i = 0; i < NAMES.length; i++) out[i] = clean(fromDaily(daily, NAMES[i]));
        return out;
    }

    /** "06:45 (+03)" gibi ekleri temizler. */
    private static String clean(String t) {
        if (t == null) return null;
        t = t.trim(); int sp = t.indexOf(' ');
        return sp > 0 ? t.substring(0, sp) : t;
    }

    private static long at(Calendar day, String hm) {
        if (hm == null) return -1;
        String[] parts = hm.split(":");
        if (parts.length != 2) return -1;
        try {
            Calendar c = (Calendar) day.clone();
            c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
            c.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
            c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
            return c.getTimeInMillis();
        } catch (Exception e) { return -1; }
    }

    /** after anından sonraki ilk vakit (Güneş dahil). Hiç vakit bilinmiyorsa null. */
    static Event next(Context context, long after) {
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(after);
        day.set(Calendar.HOUR_OF_DAY, 0); day.set(Calendar.MINUTE, 0); day.set(Calendar.SECOND, 0); day.set(Calendar.MILLISECOND, 0);
        for (int d = 0; d < 3; d++) {
            String[] times = timesFor(context, day);
            for (int i = 0; i < NAMES.length; i++) {
                long t = at(day, times[i]);
                if (t > after) return new Event(NAMES[i], times[i], t);
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        return null;
    }

    /** Bildirimde "tüm vakitler" görünümü için bugünün satırı. */
    static String todayLine(Context context) {
        String[] t = timesFor(context, Calendar.getInstance());
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < NAMES.length; i++) {
            if (t[i] == null) continue;
            if (b.length() > 0) b.append("  ·  ");
            b.append(NAMES[i]).append(' ').append(t[i]);
        }
        return b.toString();
    }
}
