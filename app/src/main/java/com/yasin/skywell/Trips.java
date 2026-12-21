package com.yasin.skywell;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/**
 * Güzergâh geçmişi aracın içinde tutulur: [enlem, boylam, zaman] noktaları, en az 40 m'de bir,
 * en fazla 15000 nokta (yaklaşık 600 km). Zaman, araç saati yanlışsa GPS saatidir (çağıran verir).
 * Bu dosya SkyView projesine de aynen kopyalanır.
 */
public final class Trips {
    private static final int MAX = 15_000;
    private static final float MIN_M = 40;
    private final File file;
    private final ArrayDeque<JSONArray> points = new ArrayDeque<>();
    private long saved;

    public Trips(Context c) {
        file = new File(c.getFilesDir(), "guzergah.json");
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            JSONArray a = new JSONArray(b.toString("UTF-8"));
            for (int i = 0; i < a.length(); i++) points.add(a.getJSONArray(i));
        } catch (Exception ignored) { }
    }

    public synchronized void add(double lat, double lon, long time) { add(lat, lon, time, null); }

    /** soc: batarya % (yalnızca araçtan güncel okunmuşsa); yoksa nokta 3 elemanlı kalır */
    public synchronized void add(double lat, double lon, long time, Integer soc) {
        JSONArray last = points.peekLast();
        if (last != null) {
            float[] d = new float[1];
            android.location.Location.distanceBetween(last.optDouble(0), last.optDouble(1), lat, lon, d);
            if (d[0] < MIN_M) return;
        }
        try { JSONArray p = new JSONArray().put(lat).put(lon).put(time); if (soc != null) p.put(soc.intValue()); points.add(p); } catch (JSONException ignored) { return; }
        while (points.size() > MAX) points.removeFirst();
        long now = System.nanoTime() / 1_000_000L;
        if (now - saved > 30_000) save();
    }

    public synchronized void save() {
        saved = System.nanoTime() / 1_000_000L;
        try (OutputStream o = new FileOutputStream(file)) { o.write(json().getBytes(StandardCharsets.UTF_8)); }
        catch (IOException ignored) { }
    }

    public synchronized String json() { return new JSONArray(points).toString(); }
    public synchronized int size() { return points.size(); }
    public synchronized void clear() { points.clear(); save(); }
}
