package com.yasin.skywell;

import java.io.*;
import java.security.GeneralSecurityException;

/**
 * Wi-Fi ve Bluetooth için ortak oturum. İki taraf birer rastgele sayı yollar; sonraki her ileti
 * bu sayılara ve sıra numarasına bağlı şifrelenir, eski kayıt tekrar oynatılamaz.
 */
public final class Link {
    static final int MAX = 1 << 20;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final Secure secure;
    private final String session, mine, theirs;
    private long sent, received;

    private Link(DataInputStream in, DataOutputStream out, Secure s, String session, boolean server) {
        this.in = in; this.out = out; this.secure = s; this.session = session;
        this.mine = server ? "arac" : "telefon";
        this.theirs = server ? "telefon" : "arac";
    }

    /** Anahtarı bilmeyen karşı taraf burada hata alır */
    public static Link open(InputStream i, OutputStream o, Secure s, boolean server) throws IOException, GeneralSecurityException {
        DataInputStream in = new DataInputStream(i);
        DataOutputStream out = new DataOutputStream(o);
        byte[] my = Secure.random(16), other = new byte[16];
        out.write(my); out.flush();
        in.readFully(other);
        String session = Secure.encode(server ? my : other) + "." + Secure.encode(server ? other : my);
        Link l = new Link(in, out, s, session, server);
        l.send("merhaba");
        if (!"merhaba".equals(l.receive())) throw new GeneralSecurityException("eşleşme doğrulanamadı");
        return l;
    }

    public void send(String text) throws IOException, GeneralSecurityException {
        byte[] b = secure.seal(text, session + "|" + mine + "|" + sent++);
        out.writeInt(b.length); out.write(b); out.flush();
    }

    public String receive() throws IOException, GeneralSecurityException {
        int n = in.readInt();
        if (n < 28 || n > MAX) throw new IOException("geçersiz ileti boyu");
        byte[] b = new byte[n];
        in.readFully(b);
        return secure.open(b, session + "|" + theirs + "|" + received++);
    }
}
