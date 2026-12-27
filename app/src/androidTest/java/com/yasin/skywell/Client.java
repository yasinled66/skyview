package com.yasin.skywell;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Telefon tarafı protokol: eşleştirme ve eşleşmiş cihaz olarak konuşma (Wi-Fi ve Bluetooth için ortak). */
public final class Client {
    private Client() { }

    /**
     * QR'daki geçici anahtar ve araç ekranındaki kodla eşleşir. Başarılıysa {"ok":true,"cihaz","anahtar","arac"},
     * değilse {"ok":false,"hata"} döner.
     */
    public static JSONObject pair(InputStream in, OutputStream out, byte[] pairKey, String code, String name, String uid) throws Exception {
        out.write(Proto.MODE_PAIR); out.flush();
        Link l = Link.open(in, out, new Secure(pairKey), false);
        l.send(new JSONObject().put("kod", code).put("ad", name).put("uid", uid == null ? "" : uid).toString());
        return new JSONObject(l.receive());
    }

    /** Eşleşmiş cihaz olarak oturum açar; araç bu cihazı listeden kaldırdıysa hata verir */
    public static Link open(InputStream in, OutputStream out, String deviceId, byte[] key) throws Exception {
        byte[] id = deviceId.getBytes(StandardCharsets.UTF_8);
        if (id.length < 1 || id.length > 64) throw new IOException("geçersiz cihaz kimliği");
        out.write(Proto.MODE_DEVICE); out.write(id.length); out.write(id); out.flush();
        return Link.open(in, out, new Secure(key), false);
    }
}
