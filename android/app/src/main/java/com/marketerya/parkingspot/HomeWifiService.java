package com.marketerya.parkingspot;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.RouteInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import org.json.JSONObject;

/**
 * 집 와이파이가 끊기는 순간을 앱이 직접 감지 (삼성 루틴 불필요).
 * 안드로이드는 꺼져 있는 앱에 와이파이 끊김을 알려 주지 않아서, 켜 두는 동안 상태 표시줄에 작은 알림이 남음.
 * 와이파이 이름은 위치 권한이 있어야 읽을 수 있으므로, 대신 공유기 주소와 DNS 조합으로 집인지 구분함.
 */
public class HomeWifiService extends Service {
    private static final String CHANNEL = "home_watch";
    private static final int ID = 1010;
    /** 공유기가 잠깐 끊겼다 붙는 경우를 거르는 시간 */
    private static final long WAIT = 6000;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Network> homeNets = new HashSet<>(); // main 스레드에서만 사용
    private ConnectivityManager.NetworkCallback cb;
    private PowerManager.WakeLock lock;

    // ── 설정 ──
    static String home(Context c) { return Store.prefs(c).getString("home_wifi", ""); }

    /** 지금 연결된 와이파이를 구분하는 값. 와이파이가 아니면 빈 문자열 */
    static String current(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        if (cm == null) return "";
        for (Network n : cm.getAllNetworks()) {
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            if (nc == null || !nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue;
            String f = print(cm.getLinkProperties(n));
            if (!f.isEmpty()) return f;
        }
        return "";
    }

    private static String print(LinkProperties lp) {
        if (lp == null) return "";
        String gw = "";
        for (RouteInfo r : lp.getRoutes()) {
            InetAddress g = r.getGateway();
            if (r.isDefaultRoute() && g instanceof Inet4Address && !g.isAnyLocalAddress()) gw = g.getHostAddress();
        }
        Set<String> dns = new TreeSet<>();
        for (InetAddress a : lp.getDnsServers()) if (a instanceof Inet4Address) dns.add(a.getHostAddress());
        if (gw.isEmpty()) {
            // IPv4 공유기 주소가 없는 드문 경우: 내 주소의 앞부분으로 대신함
            for (LinkAddress a : lp.getLinkAddresses()) {
                if (!(a.getAddress() instanceof Inet4Address)) continue;
                String h = a.getAddress().getHostAddress();
                if (h != null) gw = h.substring(0, h.lastIndexOf('.'));
            }
        }
        return gw.isEmpty() ? "" : gw + "|" + dns;
    }

    static boolean save(Context c) {
        String f = current(c);
        if (f.isEmpty()) return false;
        Store.prefs(c).edit().putString("home_wifi", f).apply();
        c.stopService(new Intent(c, HomeWifiService.class));
        return start(c);
    }

    static void clear(Context c) {
        Store.prefs(c).edit().remove("home_wifi").apply();
        c.stopService(new Intent(c, HomeWifiService.class));
    }

    static boolean start(Context c) {
        if (home(c).isEmpty()) return false;
        try { ContextCompat.startForegroundService(c, new Intent(c, HomeWifiService.class)); return true; }
        catch (Exception e) { return false; }
    }

    // ── 감지 ──
    @Override
    public void onCreate() {
        super.onCreate();
        foreground();
        PowerManager pm = getSystemService(PowerManager.class);
        lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "parkingspot:leave");
        lock.setReferenceCounted(false);
        cb = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onLinkPropertiesChanged(Network n, LinkProperties lp) {
                final String f = print(lp);
                main.post(() -> {
                    if (!f.isEmpty() && f.equals(home(HomeWifiService.this))) {
                        homeNets.add(n);
                        main.removeCallbacks(leave); // 금방 다시 붙었으면 취소
                    }
                });
            }

            @Override
            public void onLost(Network n) {
                lock.acquire(30000); // 화면이 꺼져 있어도 아래 기다림이 밀리지 않게
                main.post(() -> {
                    if (!homeNets.remove(n) || !homeNets.isEmpty()) return;
                    main.removeCallbacks(leave);
                    main.postDelayed(leave, WAIT);
                });
            }
        };
        NetworkRequest rq = new NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build();
        getSystemService(ConnectivityManager.class).registerNetworkCallback(rq, cb);
    }

    private final Runnable leave = () -> left(getApplicationContext());

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        foreground();
        if (home(this).isEmpty()) { stopSelf(); return START_NOT_STICKY; }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        main.removeCallbacks(leave);
        try { getSystemService(ConnectivityManager.class).unregisterNetworkCallback(cb); } catch (Exception ignored) {}
        if (lock != null && lock.isHeld()) lock.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    private void foreground() {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "집 와이파이 감지 중 표시", NotificationManager.IMPORTANCE_MIN);
        ch.setDescription("집을 나설 때 알림을 켜 둔 동안 보이는 작은 알림이에요. 꺼도 기능은 그대로 돼요");
        ch.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        Intent open = new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Notification n = new NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_park)
            .setContentTitle("집을 나설 때 주차 위치를 알려 드려요")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(PendingIntent.getActivity(this, 500, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
            .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(ID, n);
    }

    // ── 집을 나섰을 때 ──
    /** 알림을 띄우고, '다른 앱 위에 표시'가 허용돼 있으면 주차 위치 화면도 바로 엶 */
    static void left(Context c) {
        if (Store.spot(c).optString("floor", "").isEmpty()) return; // 기록된 위치가 없으면 조용히
        Notifier.spot(c);
        if (Settings.canDrawOverlays(c)) {
            try {
                c.startActivity(new Intent(c, MainActivity.class).putExtra("showSpot", true)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            } catch (Exception ignored) {}
        }
        refreshFamily(c);
    }

    /** 가족이 더 나중에 주차했으면 알림을 최신 위치로 고침 */
    static void refreshFamily(Context c) {
        if (Family.code(c).isEmpty()) return;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                JSONObject r = Family.get(app);
                if (r != null && r.optLong("t", 0) > Store.spot(app).optLong("t", 0) + 999 && !r.optString("floor", "").isEmpty()) {
                    Store.setSpot(app, r.toString());
                    SpotWidget.refresh(app);
                    Notifier.spot(app);
                }
            } catch (Exception ignored) {}
        }).start();
    }
}
