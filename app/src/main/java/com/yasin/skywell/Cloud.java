package com.yasin.skywell;

import java.io.*;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/**
 * Firebase Auth (anonim oturum) + Realtime Database (REST). Sunucuya yalnızca şifreli metin gider.
 * Oturum (uid) kalıcıdır: yenileme anahtarı Kv'de saklanır, böylece araç ve telefon her açılışta aynı
 * kimlikle bağlanır ve veritabanı kuralları aracı/kullanıcıyı tanır. SSL denetimi hiçbir zaman kapatılmaz.
 */
public final class Cloud {
    /** Kayıt: şifreli metin ve sunucunun yazma zamanı (ms, Firebase saati) */
    public static final class Rec {
        public final String data;
        public final long serverTime;
        Rec(String data, long serverTime) { this.data = data; this.serverTime = serverTime; }
    }

    private final String db, apiKey;
    private final Proto.Kv kv;
    private String token;
    private long expires;

    public Cloud(String db, String apiKey, Proto.Kv kv) {
        this.db = db.trim().replaceAll("/+$", "");
        this.apiKey = apiKey.trim();
        this.kv = kv;
    }

    public static boolean valid(String db, String key) {
        return db != null && key != null && db.trim().startsWith("https://") && !key.trim().isEmpty();
    }

    /** Bu cihazın Firebase kimliği (gerekirse oturum açar) */
    public String uid() throws Exception { token(); return kv.get("bulut.uid", ""); }

    /** Şifreli metni sunucu zamanıyla yazar */
    public void put(String path, String sealed) throws Exception {
        putRaw(path, new JSONObject().put("d", sealed).put("t", new JSONObject().put(".sv", "timestamp")).toString());
    }

    public void putRaw(String path, String json) throws Exception { request("PUT", url(path), json, "application/json"); }

    public void delete(String path) throws Exception { request("DELETE", url(path), null, null); }

    /** Kayıt yoksa null */
    public Rec get(String path) throws Exception {
        String r = getRaw(path);
        if (r == null) return null;
        JSONObject o = new JSONObject(r);
        return new Rec(o.getString("d"), o.optLong("t"));
    }

    /** Ham JSON; kayıt yoksa null */
    public String getRaw(String path) throws Exception {
        String r = request("GET", url(path), null, null).trim();
        return r.equals("null") ? null : r;
    }

    private String url(String path) throws Exception { return db + "/" + path + ".json?auth=" + token(); }

    private synchronized String token() throws Exception {
        if (token != null && System.nanoTime() / 1_000_000L < expires) return token;
        String refresh = kv.get("bulut.yenile", "");
        if (!refresh.isEmpty()) {
            try {
                JSONObject r = new JSONObject(request("POST", "https://securetoken.googleapis.com/v1/token?key=" + apiKey,
                        "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refresh, "UTF-8"), "application/x-www-form-urlencoded"));
                remember(r.getString("id_token"), r.getString("refresh_token"), r.getString("user_id"));
                return token;
            } catch (IOException e) {
                // Oturum silinmiş/iptal edilmişse (400) yeni oturum açılır; ağ hatasıysa yukarı bildirilir
                if (!String.valueOf(e.getMessage()).contains("HTTP 400")) throw e;
            }
        }
        JSONObject r = new JSONObject(request("POST", "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=" + apiKey,
                "{\"returnSecureToken\":true}", "application/json"));
        remember(r.getString("idToken"), r.getString("refreshToken"), r.getString("localId"));
        return token;
    }

    private void remember(String id, String refresh, String uid) {
        token = id;
        expires = System.nanoTime() / 1_000_000L + 50 * 60_000L;
        kv.put("bulut.yenile", refresh);
        kv.put("bulut.uid", uid);
    }

    /** Oturumu unut (eşleşme sıfırlanınca) */
    public static void forget(Proto.Kv kv) { kv.put("bulut.yenile", ""); kv.put("bulut.uid", ""); }

    private static String request(String method, String url, String body, String type) throws IOException {
        HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
        try {
            c.setRequestMethod(method);
            c.setConnectTimeout(10_000);
            c.setReadTimeout(15_000);
            if (body != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", type);
                try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            }
            int code = c.getResponseCode();
            if (code == 401 || code == 403) throw new IOException("Firebase HTTP " + code + " (yetki yok: kurallar ya da eşleşme)");
            if (code != 200) throw new IOException("Firebase HTTP " + code);
            try (InputStream i = c.getInputStream()) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[4096]; int n;
                while ((n = i.read(buf)) > 0) b.write(buf, 0, n);
                return b.toString("UTF-8");
            }
        } finally { c.disconnect(); }
    }
}
