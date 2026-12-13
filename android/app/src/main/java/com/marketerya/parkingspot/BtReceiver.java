package com.marketerya.parkingspot;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.content.IntentCompat;

/** 내 차 블루투스 연결이 끊기면 층을 묻는 알림을 띄움 */
public class BtReceiver extends BroadcastReceiver {
    @SuppressLint("MissingPermission")
    @Override
    public void onReceive(Context c, Intent intent) {
        if (!BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(intent.getAction())) return;
        BluetoothDevice d = IntentCompat.getParcelableExtra(intent, BluetoothDevice.EXTRA_DEVICE, BluetoothDevice.class);
        String car = Store.carAddress(c);
        if (d == null || car.isEmpty() || !car.equalsIgnoreCase(d.getAddress())) return;
        long now = System.currentTimeMillis();
        if (now - Store.lastAsk(c) < 2 * 60 * 1000) return; // 잠깐 끊겼다 다시 붙는 경우 중복 방지
        Store.setLastAsk(c, now);
        Notifier.ask(c);
    }
}
