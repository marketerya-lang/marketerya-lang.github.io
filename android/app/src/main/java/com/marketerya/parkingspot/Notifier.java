package com.marketerya.parkingspot;

import android.annotation.SuppressLint;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import org.json.JSONArray;

final class Notifier {
    static final String CHANNEL = "park_alert";
    static final int ID = 1001;
    private Notifier() {}

    static void channel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            nm.deleteNotificationChannel("park"); // 예전 버전 채널 정리
            NotificationChannel ch = new NotificationChannel(CHANNEL, "주차 알림", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("주차한 층 묻기, 주차 위치 알림, 무료 주차 시간 알림");
            ch.enableVibration(true);
            ch.setVibrationPattern(new long[] { 0, 250, 120, 250 });
            ch.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
    }

    private static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    @SuppressLint("MissingPermission")
    private static void post(Context c, NotificationCompat.Builder b) {
        NotificationManagerCompat m = NotificationManagerCompat.from(c);
        if (!m.areNotificationsEnabled()) return;
        try { m.notify(ID, b.build()); } catch (SecurityException ignored) {}
    }

    /** 차 블루투스가 끊겼을 때: 층 버튼이 달린 알림 */
    static void ask(Context c) {
        channel(c);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_park)
            .setContentTitle("주차했어요? 몇 층인가요?")
            .setContentText("층을 누르면 바로 저장돼요")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openApp(c))
            .setAutoCancel(true);
        JSONArray fs = Store.floors(c);
        for (int i = 0; i < Math.min(3, fs.length()); i++) {
            String f = fs.optString(i);
            Intent it = new Intent(c, FloorReceiver.class).setAction("park." + f).putExtra("floor", f);
            PendingIntent pi = PendingIntent.getBroadcast(c, 100 + i, it, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            b.addAction(0, f, pi);
        }
        post(c, b);
    }

    /** 집을 나설 때: 지금 주차 위치를 알림으로 */
    static void spot(Context c) {
        channel(c);
        org.json.JSONObject s = Store.spot(c);
        String floor = s.optString("floor", "");
        String title, text;
        if (floor.isEmpty()) {
            title = "기록된 주차 위치가 없어요";
            text = "주차하면 층을 눌러 기록해 두세요";
        } else {
            String pillar = s.optString("pillar", "");
            title = "내 차는 " + floor + (pillar.isEmpty() ? "" : " · " + pillar);
            long t = s.optLong("t", 0);
            String when = t > 0 ? new java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.KOREA).format(new java.util.Date(t)) + " 주차" : "";
            String memo = s.optString("memo", "");
            text = s.optString("place", "") + (when.isEmpty() ? "" : " · " + when) + (memo.isEmpty() ? "" : " · " + memo);
        }
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_park)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openApp(c))
            .setAutoCancel(true);
        NotificationManagerCompat m = NotificationManagerCompat.from(c);
        if (!m.areNotificationsEnabled()) return;
        try { m.notify(SPOT_ID, b.build()); } catch (SecurityException ignored) {}
    }
    static final int SPOT_ID = 1002;
    static final int TIMER_ID = 1003;

    /** 무료 주차 시간이 끝나기 전 알림 */
    @SuppressLint("MissingPermission")
    static void timer(Context c) {
        channel(c);
        android.content.SharedPreferences p = Store.prefs(c);
        String text = p.getString("timer_text", "");
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_park)
            .setContentTitle(p.getString("timer_title", "무료 주차가 곧 끝나요"))
            .setContentText(text)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openApp(c))
            .setAutoCancel(true);
        NotificationManagerCompat m = NotificationManagerCompat.from(c);
        if (!m.areNotificationsEnabled()) return;
        try { m.notify(TIMER_ID, b.build()); } catch (SecurityException ignored) {}
    }

    /** 팝업(헤드업)으로 뜰 수 있는 설정인지 */
    static boolean popupOk(Context c) {
        if (Build.VERSION.SDK_INT < 26) return true;
        channel(c);
        NotificationChannel ch = c.getSystemService(NotificationManager.class).getNotificationChannel(CHANNEL);
        return ch != null && ch.getImportance() >= NotificationManager.IMPORTANCE_HIGH;
    }

    static void saved(Context c, String floor) {
        channel(c);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_park)
            .setContentTitle("입차 완료 · " + floor)
            .setContentText("눌러서 기둥 번호를 추가할 수 있어요")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp(c))
            .setAutoCancel(true)
            .setSilent(true);
        post(c, b);
    }
}
