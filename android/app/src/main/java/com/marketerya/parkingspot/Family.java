package com.marketerya.parkingspot;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/**
 * 가족과 공유: 초대 코드를 아는 사람끼리 지금 주차 위치를 서버에 맞춰 둠.
 * 화면(index.html)의 rpc() 와 같은 서버 함수를 부름. 네트워크를 쓰므로 반드시 백그라운드 스레드에서 호출.
 */
final class Family {
    private static final String BASE = "https://zytqrlbuhxnjdduqpstr.supabase.co/rest/v1/rpc/";
    private static final String KEY = "sb_publishable_v6avAoBKikssb96gv_LN2g_vcvvlqst"; // 공개용 키 (화면 코드에도 들어 있음)
    private Family() {}

    static String code(Context c) { return Store.prefs(c).getString("fam_code", ""); }
    static String name(Context c) { return Store.prefs(c).getString("fam_name", ""); }
    static void set(Context c, String code, String name) {
        Store.prefs(c).edit().putString("fam_code", code).putString("fam_name", name).apply();
    }

    private static String call(String fn, JSONObject body) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(BASE + fn).openConnection();
        try {
            h.setConnectTimeout(6000);
            h.setReadTimeout(6000);
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setRequestProperty("apikey", KEY);
            h.setRequestProperty("Content-Type", "application/json");
            try (OutputStream o = h.getOutputStream()) { o.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            if (h.getResponseCode() / 100 != 2) throw new Exception("http " + h.getResponseCode());
            try (InputStream in = h.getInputStream()) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[2048];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
                return new String(b.toByteArray(), StandardCharsets.UTF_8);
            }
        } finally { h.disconnect(); }
    }

    /** 내 주차 위치를 서버로. 실패해도 조용히 넘어감 (앱을 열면 화면 쪽에서 다시 보냄) */
    static void push(Context c, JSONObject spot) {
        String code = code(c);
        if (code.isEmpty()) return;
        try { call("park_share_set", new JSONObject().put("p_code", code).put("p_spot", spot)); } catch (Exception ignored) {}
    }

    /** 가족이 올린 최신 위치. 없거나 실패하면 null */
    static JSONObject get(Context c) {
        String code = code(c);
        if (code.isEmpty()) return null;
        try {
            String r = call("park_share_get", new JSONObject().put("p_code", code)).trim();
            return r.startsWith("{") ? new JSONObject(r) : null;
        } catch (Exception e) { return null; }
    }
}
