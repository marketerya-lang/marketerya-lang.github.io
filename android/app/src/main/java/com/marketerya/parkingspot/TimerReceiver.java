package com.marketerya.parkingspot;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import androidx.core.app.NotificationManagerCompat;

/**
 * 무료 주차 시간이 끝나기 전에 알림을 보냄.
 * 정확한 알람 권한 없이 쓰는 알람이라 절전 상태에서는 몇 분 늦을 수 있음.
 * 휴대폰을 껐다 켜면 알람이 사라지므로 부팅 때 다시 맞춤.
 */
public class TimerReceiver extends BroadcastReceiver {
    static final String ACTION = "com.marketerya.parkingspot.TIMER";

    private static PendingIntent pi(Context c) {
        Intent i = new Intent(c, TimerReceiver.class).setAction(ACTION);
        return PendingIntent.getBroadcast(c, 400, i, Notifier.FLAGS);
    }

    /** 알림 시각(at)과 문구를 저장하고 알람을 맞춤. at 이 0이면 취소 */
    static void set(Context c, long at, long end, String title, String text) {
        Store.prefs(c).edit().putLong("timer_at", at).putLong("timer_end", end)
            .putString("timer_title", title).putString("timer_text", text).apply();
        if (at <= 0) NotificationManagerCompat.from(c).cancel(Notifier.TIMER_ID);
        schedule(c);
    }

    /** 저장된 시각으로 알람을 맞춤. timer_at 이 0이면 취소 */
    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(pi(c));
        SharedPreferences p = Store.prefs(c);
        long at = p.getLong("timer_at", 0), end = p.getLong("timer_end", 0), now = System.currentTimeMillis();
        if (at <= 0) return;
        if (at <= now) {
            // 알림 시각이 이미 지났으면: 아직 무료 시간 안이면 바로 알리고, 아니면 버림
            p.edit().putLong("timer_at", 0).apply();
            if (now < end) Notifier.timer(c);
            return;
        }
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c)); }
        catch (Exception e) { am.set(AlarmManager.RTC_WAKEUP, at, pi(c)); }
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        String a = intent.getAction();
        if (ACTION.equals(a)) {
            SharedPreferences p = Store.prefs(c);
            if (p.getLong("timer_at", 0) <= 0) return;
            p.edit().putLong("timer_at", 0).apply();
            Notifier.timer(c);
        } else if (Intent.ACTION_BOOT_COMPLETED.equals(a) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) {
            schedule(c);
            HomeWifiService.start(c); // 재부팅이나 앱 업데이트 뒤에도 집 와이파이 감지를 이어 감
        }
    }
}
