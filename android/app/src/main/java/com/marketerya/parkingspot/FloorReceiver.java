package com.marketerya.parkingspot;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;
import org.json.JSONObject;

/** 알림이나 위젯의 층 버튼을 누르면 앱을 열지 않고 저장 */
public class FloorReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String floor = intent.getStringExtra("floor");
        if (floor == null || floor.isEmpty()) return;
        final long now = System.currentTimeMillis();
        Store.addPending(c, floor, now);
        // 앱이 열리기 전에도 위젯과 위치 알림이 새 층을 보여주도록 바로 반영
        final JSONObject s = new JSONObject();
        try {
            s.put("floor", floor);
            s.put("pillar", "");
            s.put("place", Store.homeName(c));
            s.put("memo", "");
            s.put("t", now);
            Store.setSpot(c, s.toString());
        } catch (Exception ignored) {}
        SpotWidget.refresh(c);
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
                try {
                    s.put("e", now);
                    s.put("by", Family.name(app));
                    s.put("until", 0);
                    s.put("free", 0);
                    Family.push(app, s);
                } catch (Exception ignored) {
                } finally { pr.finish(); }
            }).start();
        }
    }
}
