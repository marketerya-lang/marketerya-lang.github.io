package com.marketerya.parkingspot;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;
import org.json.JSONObject;

/** 알림이나 위젯의 층 버튼을 누르면 앱을 열지 않고 저장 */
public class FloorReceiver extends BroadcastReceiver {
    /** 층 버튼에 붙이는 동작 */
    static PendingIntent tap(Context c, String floor, int request, boolean widget) {
        Intent it = new Intent(c, FloorReceiver.class).setAction((widget ? "wpark." : "park.") + floor).putExtra("floor", floor).putExtra("widget", widget);
        return PendingIntent.getBroadcast(c, request, it, Notifier.FLAGS);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        String floor = intent.getStringExtra("floor");
        if (floor == null || floor.isEmpty()) return;
        final long now = System.currentTimeMillis();
        Store.addPending(c, floor, now);
        // 앱이 열리기 전에도 위젯과 위치 알림이 새 층을 보여주도록 바로 반영
        final JSONObject s = new JSONObject();
        try {
            s.put("floor", floor).put("pillar", "").put("place", Store.homeName(c)).put("memo", "")
                .put("t", now).put("e", now).put("by", Family.name(c)).put("until", 0).put("free", 0);
        } catch (Exception ignored) {}
        Store.setSpot(c, s.toString());
        TimerReceiver.set(c, 0, 0, "", ""); // 이전 주차의 무료 시간 알림은 취소
        if (intent.getBooleanExtra("widget", false)) {
            Toast.makeText(c.getApplicationContext(), "입차 완료 · " + floor, Toast.LENGTH_SHORT).show();
        } else {
            Notifier.saved(c, floor);
        }
        ParkingNativePlugin.ping();
        // 가족과 공유 중이면 앱을 열지 않아도 서버로 보냄
        if (!Family.code(c).isEmpty()) {
            final Context app = c.getApplicationContext();
            final PendingResult pr = goAsync();
            new Thread(() -> {
                try { Family.push(app, s); } finally { pr.finish(); }
            }).start();
        }
    }
}
