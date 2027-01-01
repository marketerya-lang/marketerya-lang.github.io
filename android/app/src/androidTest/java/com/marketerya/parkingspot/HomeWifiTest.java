package com.marketerya.parkingspot;

import static org.junit.Assert.*;

import android.app.NotificationManager;
import android.content.Context;
import android.os.ParcelFileDescriptor;
import android.service.notification.StatusBarNotification;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

/** 와이파이를 실제로 꺼서, 집 와이파이가 끊기면 위치 알림과 앱 화면이 뜨는지 확인 */
@RunWith(AndroidJUnit4.class)
public class HomeWifiTest {
    private final Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();

    private String sh(String cmd) throws Exception {
        ParcelFileDescriptor fd = InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(cmd);
        try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(fd)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString();
        }
    }

    private String shown() {
        for (StatusBarNotification s : c.getSystemService(NotificationManager.class).getActiveNotifications())
            if (s.getId() == Notifier.SPOT_ID) return String.valueOf(s.getNotification().extras.getCharSequence("android.title"));
        return "";
    }

    private void waitWifi() throws Exception {
        for (int i = 0; i < 60 && HomeWifiService.current(c).isEmpty(); i++) Thread.sleep(1000);
        assertFalse("와이파이에 연결되지 않음", HomeWifiService.current(c).isEmpty());
    }

    private void prepare() throws Exception {
        sh("pm grant " + c.getPackageName() + " android.permission.POST_NOTIFICATIONS");
        sh("svc wifi enable");
        waitWifi();
        Store.setSpot(c, "{\"floor\":\"B2\",\"pillar\":\"C-14\",\"place\":\"우리 아파트\",\"t\":" + System.currentTimeMillis() + "}");
        c.getSystemService(NotificationManager.class).cancel(Notifier.SPOT_ID);
        assertTrue(HomeWifiService.save(c));
        Thread.sleep(4000);
        assertEquals("끊기기 전에는 알림이 없어야 함", "", shown());
    }

    @Test
    public void leavingHomeShowsSpot() throws Exception {
        sh("appops set " + c.getPackageName() + " SYSTEM_ALERT_WINDOW allow");
        prepare();
        sh("input keyevent KEYCODE_HOME");
        sh("svc wifi disable");
        for (int i = 0; i < 25 && shown().isEmpty(); i++) Thread.sleep(1000);
        assertEquals("내 차는 B2 · C-14", shown());
        Thread.sleep(4000);
        String top = sh("dumpsys activity activities");
        boolean open = false;
        for (String l : top.split("\n")) if (l.contains("ResumedActivity") && l.contains("MainActivity")) open = true;
        assertTrue("앱 화면이 앞에 떠야 함", open);
    }

    @Test
    public void otherWifiIsIgnored() throws Exception {
        prepare();
        Store.prefs(c).edit().putString("home_wifi", "1.2.3.4|[9.9.9.9]").commit(); // 지금 와이파이는 집이 아님
        c.stopService(new android.content.Intent(c, HomeWifiService.class));
        Thread.sleep(1000);
        HomeWifiService.start(c);
        Thread.sleep(3000);
        sh("svc wifi disable");
        Thread.sleep(12000);
        assertEquals("", shown());
    }

    @Test
    public void floorTapSavesSpotAndCancelsOldTimer() {
        long now = System.currentTimeMillis();
        TimerReceiver.set(c, now + 3600000, now + 4200000, "무료 주차가 곧 끝나요", "백화점");
        assertTrue(Store.prefs(c).getLong("timer_at", 0) > 0);
        new FloorReceiver().onReceive(c, new android.content.Intent().putExtra("floor", "B1"));
        assertEquals("B1", Store.spot(c).optString("floor"));
        assertEquals(0, Store.prefs(c).getLong("timer_at", -1));
        assertEquals(1, Store.takePending(c).length());
    }

    @After
    public void done() throws Exception {
        HomeWifiService.clear(c);
        sh("svc wifi enable");
    }
}
