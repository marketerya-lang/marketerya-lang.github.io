package com.marketerya.parkingspot;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** 앱이 보내는 모든 알림 */
final class Notifier {
    static final String CHANNEL = "park_alert";
    static final int ID = 1001;
    static final int SPOT_ID = 1002;
    static final int TIMER_ID = 1003;
    static final int FLAGS = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    private Notifier() {}

    // ── 공통 ──
    static void channel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.deleteNotificationChannel("park"); // 예전 버전 채널 정리
        NotificationChannel ch = new NotificationChannel(CHANNEL, "주차 알림", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("주차한 층 묻기, 주차 위치 알림, 무료 주차 시간 알림");
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[] { 0, 250, 120, 250 });
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    /** 팝업(헤드업)으로 뜰 수 있는 설정인지 */
    static boolean popupOk(Context c) {
        channel(c);
        NotificationChannel ch = c.getSystemService(NotificationManager.class).getNotificationChannel(CHANNEL);
        return ch != null && ch.getImportance() >= NotificationManager.IMPORTANCE_HIGH;
    }

    /** 누르면 앱을 여는 동작 (알림, 위젯, 집 와이파이 감지 표시가 같이 씀) */
    static PendingIntent openApp(Context c) {
        return PendingIntent.getActivity(c, 0, openIntent(c), FLAGS);
    }
    static Intent openIntent(Context c) {
        return new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    static String time(String pattern, long t) { return new SimpleDateFormat(pattern, Locale.KOREA).format(new Date(t)); }
    /** "12/22 08:42 주차". 시각이 없으면 빈 문자열 */
    static String parkedAt(long t) { return t > 0 ? time("M/d HH:mm", t) + " 주차" : ""; }

    private static NotificationCompat.Builder base(Context c, String title, String text) {
        channel(c);
        return new NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_park)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(c))
            .setAutoCancel(true);
    }

    /** 소리·진동과 함께 화면 위로 뜨는 알림 */
    private static NotificationCompat.Builder alert(Context c, String title, String text, String category) {
        return base(c, title, text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(category);
    }

    @SuppressLint("MissingPermission")
    private static void show(Context c, int id, NotificationCompat.Builder b) {
        NotificationManagerCompat m = NotificationManagerCompat.from(c);
        if (!m.areNotificationsEnabled()) return;
        try { m.notify(id, b.build()); } catch (SecurityException ignored) {}
    }

    // ── 알림 종류 ──
    /** 차 블루투스가 끊겼을 때: 층 버튼이 달린 알림 */
    static void ask(Context c) {
        NotificationCompat.Builder b = alert(c, "주차했어요? 몇 층인가요?", "층을 누르면 바로 저장돼요", NotificationCompat.CATEGORY_REMINDER);
        JSONArray fs = Store.floors(c);
        for (int i = 0; i < Math.min(3, fs.length()); i++) {
            String f = fs.optString(i);
            b.addAction(0, f, FloorReceiver.tap(c, f, 100 + i, false));
        }
        show(c, ID, b);
    }

    static void saved(Context c, String floor) {
        show(c, ID, base(c, "입차 완료 · " + floor, "눌러서 기둥 번호를 추가할 수 있어요")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setSilent(true));
    }

    /** 집을 나설 때: 지금 주차 위치 */
    static void spot(Context c) {
        JSONObject s = Store.spot(c);
        String floor = s.optString("floor", "");
        String title = "기록된 주차 위치가 없어요", text = "주차하면 층을 눌러 기록해 두세요";
        if (!floor.isEmpty()) {
            title = "내 차는 " + join(floor, s.optString("pillar", ""));
            text = join(s.optString("place", ""), parkedAt(s.optLong("t", 0)), s.optString("memo", ""));
        }
        show(c, SPOT_ID, alert(c, title, text, NotificationCompat.CATEGORY_REMINDER));
    }

    /** 무료 주차 시간이 끝나기 전 */
    static void timer(Context c) {
        SharedPreferences p = Store.prefs(c);
        show(c, TIMER_ID, alert(c, p.getString("timer_title", "무료 주차가 곧 끝나요"), p.getString("timer_text", ""), NotificationCompat.CATEGORY_ALARM));
    }

    /** 빈 것은 빼고 " · " 로 이음 */
    static String join(String... parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty()) continue;
            if (b.length() > 0) b.append(" · ");
            b.append(p);
        }
        return b.toString();
    }
}
