package com.yasin.skywell;

import java.util.UUID;

/**
 * Araç ile telefon arasındaki protokolün sabitleri. Bu dosya SkyView (araç) projesine de aynen kopyalanır;
 * değişirse iki projede birlikte değiştirilir (PROTOKOL.md).
 */
public final class Proto {
    /** Protokol sürümü; QR kodunun "v" alanı */
    public static final int VERSION = 4;
    public static final int PORT = 47800;
    public static final UUID BT_ID = UUID.fromString("8ef20b31-09c8-4bb1-a9c2-38e5519a27e4");
    /** Bağlantının ilk baytı: eşleştirme mi, eşleşmiş cihaz mı */
    public static final int MODE_PAIR = 'P', MODE_DEVICE = 'D';
    /** Eşleştirme kodu süresi ve yanlış deneme hakkı */
    public static final long CODE_MS = 5 * 60_000L;
    public static final int CODE_TRIES = 5;

    /** Anahtar/değer saklama (Android'de SharedPreferences, testte HashMap) */
    public interface Kv {
        String get(String key, String def);
        void put(String key, String value);
    }

    private Proto() { }
}
