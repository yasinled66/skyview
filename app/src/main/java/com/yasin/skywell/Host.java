package com.yasin.skywell;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothServerSocket;
import android.bluetooth.BluetoothSocket;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/**
 * Araç tarafı sunucu: aynı Wi-Fi (TCP), Bluetooth (RFCOMM) ve Firebase. Telefon yalnızca okur;
 * tek istisna telefonda hazırlanan rotadır ve o da araçta kullanıcı onayıyla açılır. Araca (CAN/araç
 * servisine) yazan hiçbir komut yoktur. Bu dosya SkyView projesine de aynen kopyalanır.
 */
public final class Host {
    public interface Source {
        /** Anlık paket (JSON) */
        String packet();
        /** Güzergâh geçmişi (JSON dizi) */
        String history();
        /** Telefondan gelen rota isteği; aracın ekranında kullanıcıya sorulur */
        void route(Devices.Device from, String json);
        /** Bilinmeyen istek (ör. "tarama"); desteklenmiyorsa null */
        String extra(String command);
        /** Güvenilir şimdiki zaman (araç saati yanlışsa GPS saati) */
        long now();
    }

    public volatile String wifiState = "kapalı", btState = "kapalı", cloudState = "ayarlanmadı";
    private final Devices devices;
    private final Source src;
    private final Cloud cloud;
    private final Proto.Kv kv;
    private volatile boolean running;
    private final ExecutorService threads = Executors.newCachedThreadPool();
    private final Semaphore clients = new Semaphore(4);
    private volatile ServerSocket tcp;
    private volatile BluetoothServerSocket bt;

    /** cloud: Firebase ayarlı değilse null */
    public Host(Devices devices, Source src, Cloud cloud, Proto.Kv kv) {
        this.devices = devices; this.src = src; this.cloud = cloud; this.kv = kv;
    }

    /** Saat atlamasından etkilenmeyen sayaç (ms) */
    public static long mono() { return System.nanoTime() / 1_000_000L; }

    public boolean running() { return running; }

    /** Yalnızca birim testi: sunucu iş parçacıklarını açmadan serve() çalışsın */
    void markRunning() { running = true; }

    public void start(boolean bluetooth) {
        running = true;
        threads.execute(this::wifi);
        if (bluetooth) threads.execute(this::bluetooth);
        if (cloud != null) threads.execute(this::cloudLoop); else cloudState = "ayarlanmadı";
    }

    public void stop() {
        running = false;
        try { if (tcp != null) tcp.close(); } catch (IOException ignored) { }
        try { if (bt != null) bt.close(); } catch (IOException ignored) { }
        threads.shutdownNow();
        wifiState = "kapalı"; btState = "kapalı"; if (cloud != null) cloudState = "kapalı";
    }

    /** Bir bağlantıyı baştan sona yürütür (Wi-Fi ve Bluetooth için ortak; testlerde doğrudan çağrılır) */
    public void serve(InputStream i, OutputStream o) throws Exception {
        DataInputStream in = new DataInputStream(i);
        int mode = in.read();
        if (mode == Proto.MODE_PAIR) {
            byte[] k = devices.pairKey(mono());
            if (k == null) throw new IOException("eşleştirme açık değil");
            Link l = Link.open(in, o, new Secure(k), true);
            JSONObject q = new JSONObject(l.receive());
            Devices.Device d = devices.pair(q.optString("kod"), q.optString("ad"), q.optString("uid"), mono(), src.now());
            if (d == null) {
                l.send(new JSONObject().put("ok", false).put("hata", "Kod yanlış ya da süresi doldu").toString());
                return;
            }
            l.send(Devices.reply(d, devices.vehicleId()).toString());
            return;
        }
        if (mode != Proto.MODE_DEVICE) throw new IOException("geçersiz bağlantı");
        int n = in.readUnsignedByte();
        if (n < 1 || n > 64) throw new IOException("geçersiz cihaz");
        byte[] idb = new byte[n];
        in.readFully(idb);
        String id = new String(idb, StandardCharsets.UTF_8);
        byte[] k = devices.keyOf(id);
        if (k == null) throw new IOException("eşleşmemiş cihaz");
        Link l = Link.open(in, o, new Secure(k), true);
        while (running) {
            String q = l.receive();
            Devices.Device d = devices.find(id);
            if (d == null) return; // bağlıyken listeden kaldırıldı
            devices.seen(id, src.now());
            if ("canli".equals(q)) l.send(src.packet());
            else if ("gecmis".equals(q)) l.send(src.history());
            else if (q.startsWith("hedef ")) { src.route(d, q.substring(6)); l.send("ok"); }
            else { String x = src.extra(q); l.send(x == null ? "{}" : x); }
        }
    }

    private void wifi() {
        while (running) {
            try {
                tcp = new ServerSocket(Proto.PORT);
                wifiState = "hazır";
                while (running) {
                    Socket s = tcp.accept();
                    if (!clients.tryAcquire()) { s.close(); continue; }
                    threads.execute(() -> {
                        try (Socket c = s) { c.setSoTimeout(20_000); serve(c.getInputStream(), c.getOutputStream()); }
                        catch (Exception ignored) { }
                        finally { clients.release(); }
                    });
                }
            } catch (Exception e) {
                if (!running) return;
                wifiState = "açılamadı: " + e.getClass().getSimpleName();
                try { if (tcp != null) tcp.close(); } catch (IOException ignored) { }
                if (!sleep(10_000)) return;
            }
        }
    }

    private void bluetooth() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null) { btState = "Bluetooth yok"; return; }
        while (running) {
            try {
                if (!a.isEnabled()) { btState = "Bluetooth kapalı"; if (!sleep(5000)) return; continue; }
                if (bt == null) bt = a.listenUsingRfcommWithServiceRecord("SKYAyca", Proto.BT_ID);
                btState = "hazır";
                BluetoothSocket s = bt.accept();
                btState = "telefon bağlı";
                threads.execute(() -> {
                    try (BluetoothSocket c = s) { serve(c.getInputStream(), c.getOutputStream()); }
                    catch (Exception ignored) { }
                });
            } catch (Exception e) {
                if (!running) return;
                btState = "açılamadı: " + e.getClass().getSimpleName();
                try { if (bt != null) bt.close(); } catch (IOException ignored) { }
                bt = null;
                if (!sleep(10_000)) return;
            }
        }
    }

    /** Firebase yolları (kurallar firebase-kurallari.json'da) */
    static String base(String vehicleId) { return "araclar/" + vehicleId + "/"; }

    private void cloudLoop() {
        long history = 0, requests = 0;
        boolean claimed = false;
        while (running) {
            try {
                String base = base(devices.vehicleId());
                if (!claimed) {
                    cloud.putRaw(base + "sahip", JSONObject.quote(cloud.uid()));
                    claimed = true;
                }
                List<Devices.Device> list = devices.list();
                syncDevices(base, list);
                String packet = src.packet();
                boolean sendHistory = mono() - history > 120_000;
                String past = sendHistory ? trimHistory(src.history(), 5000) : null;
                int n = 0;
                for (Devices.Device d : list) {
                    if (d.uid.isEmpty()) continue;
                    Secure s = new Secure(Secure.decode(d.key));
                    cloud.put(base + "veri/" + d.uid + "/canli", Secure.encode(s.seal(packet, "bulut-canli|" + d.id)));
                    if (past != null) cloud.put(base + "veri/" + d.uid + "/gecmis", Secure.encode(s.seal(past, "bulut-gecmis|" + d.id)));
                    n++;
                }
                if (sendHistory) history = mono();
                if (mono() - requests > 10_000) {
                    requests = mono();
                    for (Devices.Device d : list) {
                        if (d.uid.isEmpty()) continue;
                        Cloud.Rec r = cloud.get(base + "istek/" + d.uid + "/hedef");
                        if (r == null) continue;
                        cloud.delete(base + "istek/" + d.uid + "/hedef");
                        try { src.route(d, new Secure(Secure.decode(d.key)).open(Secure.decode(r.data), "bulut-hedef|" + d.id)); }
                        catch (Exception ignored) { } // açılamayan istek yok sayılır
                    }
                }
                cloudState = n == 0 ? "hazır (internetten bağlı telefon yok)" : "gönderiliyor (" + n + " telefon)";
                if (!sleep(5000)) return;
            } catch (Exception e) {
                cloudState = "hata: " + e.getMessage();
                claimed = false;
                if (!sleep(15_000)) return;
            }
        }
    }

    /** Firebase'deki yetkili telefon listesini araçtaki listeyle eşitler; kaldırılan telefonun verisi silinir */
    private void syncDevices(String base, List<Devices.Device> list) throws Exception {
        Set<String> want = new HashSet<>();
        for (Devices.Device d : list) if (!d.uid.isEmpty()) want.add(d.uid);
        Set<String> known = new HashSet<>();
        JSONArray a = new JSONArray(kv.get("bulut.cihazlar", "[]"));
        for (int i = 0; i < a.length(); i++) known.add(a.getString(i));
        if (want.equals(known)) return;
        for (String u : want) if (!known.contains(u)) cloud.putRaw(base + "cihazlar/" + u, "true");
        for (String u : known) if (!want.contains(u)) {
            cloud.delete(base + "veri/" + u);
            cloud.delete(base + "istek/" + u);
            cloud.delete(base + "cihazlar/" + u);
        }
        kv.put("bulut.cihazlar", new JSONArray(want).toString());
    }

    /** Geçmişin yalnızca son [max] noktası (Firebase kaydı boyut sınırı için) */
    static String trimHistory(String json, int max) {
        try {
            JSONArray a = new JSONArray(json);
            if (a.length() <= max) return json;
            JSONArray out = new JSONArray();
            for (int i = a.length() - max; i < a.length(); i++) out.put(a.get(i));
            return out.toString();
        } catch (JSONException e) { return "[]"; }
    }

    private boolean sleep(long ms) {
        try { Thread.sleep(ms); return running; } catch (InterruptedException e) { return false; }
    }
}
