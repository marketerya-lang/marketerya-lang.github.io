package com.marketerya.parkingspot;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

/** 홈 화면 위젯: 지금 주차 위치를 보여주고, 층 버튼으로 앱을 열지 않고 저장 */
public class SpotWidget extends AppWidgetProvider {
    private static final int[] BTN = { R.id.w_b0, R.id.w_b1, R.id.w_b2 };

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c));
    }

    /** 주차 위치나 층 목록이 바뀔 때마다 부름 */
    static void refresh(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, SpotWidget.class));
            if (ids != null && ids.length > 0) m.updateAppWidget(ids, build(c));
        } catch (Exception ignored) {}
    }

    /** 화면(index.html)의 층 색과 같은 색 */
    static int colorOf(String floor) {
        String k = floor == null ? "" : floor.toUpperCase().replace(" ", "");
        switch (k) {
            case "B1": return 0xFFFFD21F;
            case "B2": return 0xFF1FA7E0;
            case "B3": return 0xFFF0636A;
            case "B4": return 0xFF36B873;
            case "B5": return 0xFFF59331;
            case "B6": return 0xFFA488F5;
            case "B7": return 0xFFFF8FC1;
            default: break;
        }
        if (k.matches("\\d+F")) {
            int[] up = { 0xFFC9D2DC, 0xFFBFE3C9, 0xFFF3D7A6, 0xFFD8C8F3 };
            try { return up[(Integer.parseInt(k.substring(0, k.length() - 1)) - 1 + 400) % 4]; } catch (Exception e) { return 0xFFD9DADE; }
        }
        return 0xFFD9DADE;
    }

    private static RemoteViews build(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_spot);
        JSONObject s = Store.spot(c);
        String floor = s.optString("floor", "");
        if (floor.isEmpty()) {
            v.setTextViewText(R.id.w_floor, "P");
            v.setTextViewTextSize(R.id.w_floor, TypedValue.COMPLEX_UNIT_SP, 40);
            v.setInt(R.id.w_tile, "setColorFilter", 0xFFFFD21F);
            v.setTextViewText(R.id.w_main, "기록된 위치 없음");
            v.setTextViewText(R.id.w_sub, "주차하면 층을 눌러 주세요");
        } else {
            v.setTextViewText(R.id.w_floor, floor);
            int n = floor.length();
            v.setTextViewTextSize(R.id.w_floor, TypedValue.COMPLEX_UNIT_SP, n <= 2 ? 40 : n == 3 ? 30 : 18);
            v.setInt(R.id.w_tile, "setColorFilter", colorOf(floor));
            String pillar = s.optString("pillar", "");
            String place = s.optString("place", "");
            v.setTextViewText(R.id.w_main, pillar.isEmpty() ? (place.isEmpty() ? "주차 위치" : place) : "기둥 " + pillar);
            long t = s.optLong("t", 0);
            String when = t > 0 ? new java.text.SimpleDateFormat("M/d HH:mm", java.util.Locale.KOREA).format(new java.util.Date(t)) + " 주차" : "";
            String sub = pillar.isEmpty() ? when : place + (when.isEmpty() ? "" : " · " + when);
            long until = s.optLong("until", 0);
            if (until > System.currentTimeMillis()) {
                sub = (pillar.isEmpty() ? "" : place + " · ") + new java.text.SimpleDateFormat("HH:mm", java.util.Locale.KOREA).format(new java.util.Date(until)) + "까지 무료";
            }
            v.setTextViewText(R.id.w_sub, sub);
        }
        JSONArray fs = Store.floors(c);
        for (int i = 0; i < BTN.length; i++) {
            if (i < fs.length()) {
                String f = fs.optString(i);
                v.setViewVisibility(BTN[i], View.VISIBLE);
                v.setTextViewText(BTN[i], f);
                v.setTextColor(BTN[i], f.equals(floor) ? Color.WHITE : colorOf(f));
                Intent it = new Intent(c, FloorReceiver.class).setAction("wpark." + f).putExtra("floor", f).putExtra("widget", true);
                v.setOnClickPendingIntent(BTN[i], PendingIntent.getBroadcast(c, 200 + i, it, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            } else {
                v.setViewVisibility(BTN[i], View.GONE);
            }
        }
        Intent open = new Intent(c, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 300, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }
}
