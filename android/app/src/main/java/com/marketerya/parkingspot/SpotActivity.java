package com.marketerya.parkingspot;

import android.app.Activity;
import android.os.Bundle;

/**
 * 화면 없이 주차 위치 알림만 띄우고 바로 닫히는 실행 아이콘 ("주차위치 알림").
 * 삼성 루틴: 집 와이파이 연결 해제 → 앱 열기 → 주차위치 알림
 */
public class SpotActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Notifier.spot(this);
        // 가족과 공유 중이면 서버의 최신 위치를 확인해서, 가족이 더 나중에 주차했으면 알림을 고쳐 보냄
        if (!Family.code(this).isEmpty()) {
            final android.content.Context app = getApplicationContext();
            new Thread(() -> {
                try {
                    org.json.JSONObject r = Family.get(app);
                    if (r != null && r.optLong("t", 0) > Store.spot(app).optLong("t", 0) + 999 && !r.optString("floor", "").isEmpty()) {
                        Store.setSpot(app, r.toString());
                        SpotWidget.refresh(app);
                        Notifier.spot(app);
                    }
                } catch (Exception ignored) {}
            }).start();
        }
        finish();
    }
}
