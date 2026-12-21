package com.yasin.skywell;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** QR ile paylaşılan 256 bit anahtar; her ileti AES-GCM ile şifrelenir ve doğrulanır. */
public final class Secure {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final byte[] key;

    public Secure(byte[] key) {
        if (key.length != 32) throw new IllegalArgumentException("anahtar 32 bayt olmalı");
        this.key = key.clone();
    }

    public static byte[] random(int n) { byte[] b = new byte[n]; RANDOM.nextBytes(b); return b; }
    public static String encode(byte[] b) { return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    public static byte[] decode(String s) { return Base64.getUrlDecoder().decode(s); }

    /** context: iletinin türü/oturumu; başka yere kopyalanan ileti açılmaz */
    public byte[] seal(String text, String context) throws GeneralSecurityException {
        byte[] iv = random(12);
        Cipher c = cipher(Cipher.ENCRYPT_MODE, iv, context);
        byte[] ct = c.doFinal(text.getBytes(StandardCharsets.UTF_8));
        byte[] out = new byte[12 + ct.length];
        System.arraycopy(iv, 0, out, 0, 12);
        System.arraycopy(ct, 0, out, 12, ct.length);
        return out;
    }

    public String open(byte[] data, String context) throws GeneralSecurityException {
        if (data.length < 28) throw new GeneralSecurityException("kısa ileti");
        byte[] iv = java.util.Arrays.copyOf(data, 12);
        return new String(cipher(Cipher.DECRYPT_MODE, iv, context).doFinal(data, 12, data.length - 12), StandardCharsets.UTF_8);
    }

    private Cipher cipher(int mode, byte[] iv, String context) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        c.updateAAD(context.getBytes(StandardCharsets.UTF_8));
        return c;
    }

    /** Buluttaki tahmin edilemez klasör adı (anahtarı açığa vermez) */
    public String channel() {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            d.update("kanal".getBytes(StandardCharsets.UTF_8));
            return encode(d.digest(key)).substring(0, 32);
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
