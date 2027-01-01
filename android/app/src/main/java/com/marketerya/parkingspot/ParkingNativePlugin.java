package com.marketerya.parkingspot;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;

@CapacitorPlugin(
    name = "ParkingNative",
    permissions = {
        @Permission(alias = "bluetooth", strings = { Manifest.permission.BLUETOOTH_CONNECT }),
        @Permission(alias = "notifications", strings = { Manifest.permission.POST_NOTIFICATIONS })
    }
)
public class ParkingNativePlugin extends Plugin {
    private static WeakReference<ParkingNativePlugin> self = new WeakReference<>(null);

    @Override
    public void load() {
        self = new WeakReference<>(this);
        Notifier.channel(getContext());
        HomeWifiService.start(getContext());
    }

    /** 집 와이파이가 끊겨서 앱이 열렸을 때: 화면에 위치 팝업을 띄우게 함 */
    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        if (intent != null && intent.getBooleanExtra("showSpot", false)) notifyListeners("showSpot", new JSObject(), true);
    }

    /** 앱이 열려 있을 때 알림에서 층을 누르면 화면에 바로 반영 */
    static void ping() {
        ParkingNativePlugin p = self.get();
        if (p != null) p.notifyListeners("pending", new JSObject());
    }

    private boolean btOk() {
        return Build.VERSION.SDK_INT < 31
            || ContextCompat.checkSelfPermission(getContext(), Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean notifOk() { return NotificationManagerCompat.from(getContext()).areNotificationsEnabled(); }

    private JSObject status() {
        Context c = getContext();
        JSObject r = new JSObject();
        r.put("carName", Store.carName(c));
        r.put("carAddress", Store.carAddress(c));
        r.put("bluetooth", btOk());
        r.put("notifications", notifOk());
        r.put("popup", Notifier.popupOk(c));
        r.put("homeWifi", !HomeWifiService.home(c).isEmpty());
        r.put("atHome", !HomeWifiService.home(c).isEmpty() && HomeWifiService.home(c).equals(HomeWifiService.current(c)));
        r.put("overlay", Settings.canDrawOverlays(c));
        try { r.put("version", c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName); } catch (Exception ignored) {}
        return r;
    }

    @PluginMethod
    public void getStatus(PluginCall call) { call.resolve(status()); }

    @PluginMethod
    public void requestPermissions(PluginCall call) {
        // only: "bluetooth" 또는 "notifications" 를 주면 그 권한만 물어봄 (첫 실행 화면에서 하나씩 묻기 위해)
        String only = call.getString("only", "");
        List<String> need = new ArrayList<>();
        if (!btOk() && !"notifications".equals(only)) need.add("bluetooth");
        if (Build.VERSION.SDK_INT >= 33 && !notifOk() && !"bluetooth".equals(only)) need.add("notifications");
        if (need.isEmpty()) { call.resolve(status()); return; }
        requestPermissionForAliases(need.toArray(new String[0]), call, "permsDone");
    }

    @PermissionCallback
    private void permsDone(PluginCall call) { call.resolve(status()); }

    @SuppressLint("MissingPermission")
    @PluginMethod
    public void pairedDevices(PluginCall call) {
        if (!btOk()) { call.reject("블루투스 권한이 필요해요"); return; }
        BluetoothManager bm = (BluetoothManager) getContext().getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter a = bm == null ? null : bm.getAdapter();
        if (a == null) { call.reject("이 휴대폰은 블루투스를 지원하지 않아요"); return; }
        JSArray list = new JSArray();
        try {
            for (BluetoothDevice d : a.getBondedDevices()) {
                JSObject o = new JSObject();
                String n = d.getName();
                o.put("name", n == null ? d.getAddress() : n);
                o.put("address", d.getAddress());
                list.put(o);
            }
        } catch (SecurityException e) { call.reject("블루투스 권한이 필요해요"); return; }
        JSObject r = new JSObject();
        r.put("devices", list);
        call.resolve(r);
    }

    @PluginMethod
    public void setCar(PluginCall call) {
        Store.setCar(getContext(), call.getString("address", ""), call.getString("name", ""));
        call.resolve(status());
    }

    @PluginMethod
    public void setFloors(PluginCall call) {
        JSArray f = call.getArray("floors", new JSArray());
        Store.setFloors(getContext(), f);
        String name = call.getString("name", "");
        if (name != null && !name.isEmpty()) Store.setHomeName(getContext(), name);
        SpotWidget.refresh(getContext());
        call.resolve();
    }

    @PluginMethod
    public void takePending(PluginCall call) {
        JSONArray a = Store.takePending(getContext());
        JSObject r = new JSObject();
        try { r.put("items", new JSArray(a.toString())); } catch (Exception e) { r.put("items", new JSArray()); }
        call.resolve(r);
    }

    /** 3초 뒤에 보내서 홈 화면이나 잠금 화면에서 팝업을 확인할 수 있게 함 */
    @PluginMethod
    public void testNotify(PluginCall call) {
        final Context c = getContext().getApplicationContext();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> Notifier.ask(c), 3000);
        call.resolve(status());
    }

    @PluginMethod
    public void setSpot(PluginCall call) {
        Store.setSpot(getContext(), call.getData().toString());
        SpotWidget.refresh(getContext());
        call.resolve();
    }

    @PluginMethod
    public void testSpot(PluginCall call) {
        final Context c = getContext().getApplicationContext();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> HomeWifiService.left(c), 3000);
        call.resolve();
    }

    @PluginMethod
    public void openNotifySettings(PluginCall call) {
        Intent i;
        if (Build.VERSION.SDK_INT >= 26) {
            i = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getContext().getPackageName())
                .putExtra(Settings.EXTRA_CHANNEL_ID, Notifier.CHANNEL);
        } else {
            i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName()));
        }
        getContext().startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        call.resolve();
    }

    /** 지금 연결된 와이파이를 집으로 저장하고 감지를 시작 */
    @PluginMethod
    public void setHomeWifi(PluginCall call) {
        if (!HomeWifiService.save(getContext())) { call.reject("와이파이에 연결돼 있지 않아요. 집 와이파이에 연결한 뒤 눌러 주세요"); return; }
        call.resolve(status());
    }

    @PluginMethod
    public void clearHomeWifi(PluginCall call) {
        HomeWifiService.clear(getContext());
        call.resolve(status());
    }

    /** '다른 앱 위에 표시' 설정 화면 (허용하면 알림뿐 아니라 앱 화면도 바로 뜸) */
    @PluginMethod
    public void openOverlaySettings(PluginCall call) {
        try {
            getContext().startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getContext().getPackageName()))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            call.resolve();
        } catch (Exception e) { call.reject("설정 화면을 열지 못했어요"); }
    }

    /** 가족과 공유 코드와 내 이름 (알림·위젯으로 저장할 때 서버로 보내는 데 씀). code 가 비면 공유 안 함 */
    @PluginMethod
    public void setFamily(PluginCall call) {
        Family.set(getContext(), call.getString("code", ""), call.getString("name", ""));
        call.resolve();
    }

    /** 무료 주차 시간 알림 맞추기. at(알림 시각)이 0이면 취소 */
    @PluginMethod
    public void setTimer(PluginCall call) {
        Context c = getContext();
        long at = 0, end = 0;
        try { at = call.getData().optLong("at", 0); end = call.getData().optLong("end", 0); } catch (Exception ignored) {}
        Store.prefs(c).edit()
            .putLong("timer_at", at)
            .putLong("timer_end", end)
            .putString("timer_title", call.getString("title", "무료 주차가 곧 끝나요"))
            .putString("timer_text", call.getString("text", ""))
            .apply();
        if (at <= 0) NotificationManagerCompat.from(c).cancel(Notifier.TIMER_ID);
        TimerReceiver.schedule(c);
        call.resolve();
    }

    /** 주차 위치를 글로 보내기 (카톡, 문자 등) */
    @PluginMethod
    public void share(PluginCall call) {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, call.getString("text", ""));
        try {
            getContext().startActivity(Intent.createChooser(i, "주차 위치 보내기").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            call.resolve();
        } catch (Exception e) { call.reject("보낼 수 있는 앱이 없어요"); }
    }

    /** Play 스토어의 이 앱 화면 열기 (별점 남기기) */
    @PluginMethod
    public void openStore(PluginCall call) {
        String pkg = getContext().getPackageName();
        try {
            getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            try {
                getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception ignored) {}
        }
        call.resolve();
    }

    @PluginMethod
    public void openAppSettings(PluginCall call) {
        Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getContext().getPackageName()))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        getContext().startActivity(i);
        call.resolve();
    }
}
