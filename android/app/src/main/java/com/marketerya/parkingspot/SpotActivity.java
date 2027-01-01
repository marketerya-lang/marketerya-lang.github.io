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
        HomeWifiService.refreshFamily(this);
        finish();
    }
}
