package com.yasin.skywell;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import org.json.*;

/**
 * Araç tarafı: eşleşmiş telefonlar. Her telefonun kendi anahtarı vardır; telefon listeden kaldırılınca
 * anahtarı silinir ve bir daha bağlanamaz. Eşleştirme için QR'daki geçici anahtar ve araç ekranındaki
 * tek kullanımlık 6 haneli kod birlikte gerekir.
 */
public final class Devices {
    public static final class Device {
        public final String id, name, uid;
        public final long added;
        public long seen;
        final String key;

        Device(String id, String name, String key, String uid, long added, long seen) {
            this.id = id; this.name = name; this.key = key; this.uid = uid; this.added = added; this.seen = seen;
        }

        JSONObject json() throws JSONException {
            return new JSONObject().put("id", id).put("ad", name).put("anahtar", key).put("uid", uid).put("eklendi", added).put("gorulme", seen);
        }
    }

    /** Ekranda gösterilecek eşleştirme bilgisi */
    public static final class Offer {
        public final String code, pairKey;
        public final long until;
        Offer(String code, String pairKey, long until) { this.code = code; this.pairKey = pairKey; this.until = until; }
    }

    private static final SecureRandom RANDOM = new SecureRandom();
    private final Proto.Kv kv;
    private final List<Device> list = new ArrayList<>();
    private String code, pairKey;
    private long codeUntil;
    private int tries;

    public Devices(Proto.Kv kv) {
        this.kv = kv;
        try {
            JSONArray a = new JSONArray(kv.get("cihazlar", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                list.add(new Device(o.getString("id"), o.optString("ad"), o.getString("anahtar"), o.optString("uid"), o.optLong("eklendi"), o.optLong("gorulme")));
            }
        } catch (JSONException ignored) { }
    }

    /** Aracın kalıcı kimliği (Firebase'deki klasör adı) */
    public synchronized String vehicleId() {
        String id = kv.get("arac", "");
        if (id.isEmpty()) { id = Secure.encode(Secure.random(12)); kv.put("arac", id); }
        return id;
    }

    public synchronized List<Device> list() { return new ArrayList<>(list); }

    public synchronized Device find(String id) {
        for (Device d : list) if (d.id.equals(id)) return d;
        return null;
    }

    /** Bilinmeyen ya da kaldırılmış cihazda null */
    public synchronized byte[] keyOf(String id) {
        Device d = find(id);
        return d == null ? null : Secure.decode(d.key);
    }

    public synchronized boolean remove(String id) {
        Device d = find(id);
        if (d == null) return false;
        list.remove(d);
        save();
        return true;
    }

    public synchronized void seen(String id, long wallClock) {
        Device d = find(id);
        if (d != null && wallClock - d.seen > 60_000) { d.seen = wallClock; save(); }
    }

    /** Yeni kod ve geçici anahtar; öncekiler geçersiz olur. now: saat atlamasından etkilenmeyen sayaç (ms) */
    public synchronized Offer offer(long now) {
        code = String.format(Locale.US, "%06d", RANDOM.nextInt(1_000_000));
        pairKey = Secure.encode(Secure.random(32));
        codeUntil = now + Proto.CODE_MS;
        tries = 0;
        return new Offer(code, pairKey, codeUntil);
    }

    public synchronized void cancelOffer() { code = null; pairKey = null; }

    public synchronized boolean offering(long now) { return code != null && now < codeUntil; }

    /** Süresi dolmamış eşleştirme anahtarı, yoksa null */
    public synchronized byte[] pairKey(long now) {
        if (code == null || now >= codeUntil) return null;
        return Secure.decode(pairKey);
    }

    /**
     * Kod doğruysa cihazı ekler ve döner. Kod tek kullanımlıktır; 5 yanlış denemede iptal olur.
     * name: telefonun adı, uid: telefonun Firebase kimliği (yoksa boş)
     */
    public synchronized Device pair(String given, String name, String uid, long now, long wallClock) {
        if (code == null || now >= codeUntil) return null;
        boolean ok = given != null && MessageDigest.isEqual(given.trim().getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            if (++tries >= Proto.CODE_TRIES) cancelOffer();
            return null;
        }
        cancelOffer();
        String clean = name == null ? "Telefon" : name.replaceAll("[\\p{Cntrl}]", "").trim();
        if (clean.isEmpty()) clean = "Telefon";
        if (clean.length() > 40) clean = clean.substring(0, 40);
        String u = uid == null ? "" : uid.trim();
        if (!u.matches("[A-Za-z0-9]{1,128}")) u = "";
        Device d = new Device(Secure.encode(Secure.random(9)), clean, Secure.encode(Secure.random(32)), u, wallClock, wallClock);
        list.add(d);
        save();
        return d;
    }

    /** Eşleştirme yanıtı: telefonun saklayacağı bilgiler */
    public static JSONObject reply(Device d, String vehicleId) throws JSONException {
        return new JSONObject().put("ok", true).put("cihaz", d.id).put("anahtar", d.key).put("arac", vehicleId);
    }

    private void save() {
        JSONArray a = new JSONArray();
        try { for (Device d : list) a.put(d.json()); } catch (JSONException ignored) { }
        kv.put("cihazlar", a.toString());
    }
}
