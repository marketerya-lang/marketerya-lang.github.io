package com.marketerya.parkingspot;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 알림의 층 버튼을 누르면 앱을 열지 않고 저장 */
public class FloorReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        String floor = intent.getStringExtra("floor");
        if (floor == null || floor.isEmpty()) return;
        Store.addPending(c, floor, System.currentTimeMillis());
        Notifier.saved(c, floor);
        ParkingNativePlugin.ping();
    }
}
