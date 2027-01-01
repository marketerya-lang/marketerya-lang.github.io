package com.marketerya.parkingspot;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;

/** 앱이 꺼져 있을 때 알림에서 저장한 층을 잠시 보관 (앱이 열리면 화면 쪽으로 넘김) */
final class Store {
    private static final String NAME = "parking_native";
    private Store() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(NAME, Context.MODE_PRIVATE); }

    static String carAddress(Context c) { return prefs(c).getString("car_address", ""); }
    static String carName(Context c) { return prefs(c).getString("car_name", ""); }
    static void setCar(Context c, String address, String name) {
        prefs(c).edit().putString("car_address", address).putString("car_name", name).apply();
    }

    static JSONArray floors(Context c) {
        try { return new JSONArray(prefs(c).getString("floors", "[\"B1\",\"B2\"]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    static void setFloors(Context c, JSONArray floors) { prefs(c).edit().putString("floors", floors.toString()).apply(); SpotWidget.refresh(c); }

    /** 집 주차장 이름 (알림이나 위젯에서 저장할 때 장소 이름으로 씀) */
    static String homeName(Context c) { return prefs(c).getString("home_name", "우리 아파트"); }
    static void setHomeName(Context c, String name) { prefs(c).edit().putString("home_name", name).apply(); }

    static synchronized void addPending(Context c, String floor, long t) {
        try {
            JSONArray a = new JSONArray(prefs(c).getString("pending", "[]"));
            JSONObject o = new JSONObject();
            o.put("floor", floor);
            o.put("t", t);
            a.put(o);
            prefs(c).edit().putString("pending", a.toString()).apply();
        } catch (Exception ignored) {}
    }

    static synchronized JSONArray takePending(Context c) {
        JSONArray a;
        try { a = new JSONArray(prefs(c).getString("pending", "[]")); } catch (Exception e) { a = new JSONArray(); }
        prefs(c).edit().putString("pending", "[]").apply();
        return a;
    }

    /** 현재 주차 위치 (화면에서 저장할 때마다 넘겨받음) */
    static JSONObject spot(Context c) {
        try { return new JSONObject(prefs(c).getString("spot", "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    static void setSpot(Context c, String json) { prefs(c).edit().putString("spot", json).apply(); SpotWidget.refresh(c); }

    static long lastAsk(Context c) { return prefs(c).getLong("last_ask", 0); }
    static void setLastAsk(Context c, long t) { prefs(c).edit().putLong("last_ask", t).apply(); }
}
