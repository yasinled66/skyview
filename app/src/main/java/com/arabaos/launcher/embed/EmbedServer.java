package com.arabaos.launcher.embed;

import android.content.Context;
import android.content.ContextWrapper;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Kullanıcının araçta onayladığı ADB kabuğunda çalışan küçük yardımcı (yalnızca Android 9).
 * Seçilen uygulamayı sanal bir ekranda açar; görüntüsü SkyView'un verdiği yüzeye çizilir, dokunuşlar oraya iletilir.
 * Yalnızca SkyView'un kendi kullanıcı numarasından gelen istekleri kabul eder; SkyView kapanınca kendisi de kapanır.
 */
public final class EmbedServer extends Binder {
    static final int OPEN = 1, SURFACE = 2, TOUCH = 3, BACK = 4, CLOSE = 5, REGION = 6, ROUTE = 7;
    // PUBLIC | PRESENTATION | OWN_CONTENT_ONLY | SUPPORTS_TOUCH | DESTROY_CONTENT_ON_REMOVAL
    private static final int FLAGS = 1 | 2 | 8 | 64 | 256;

    static final String REFUSED = "Araç, uygulamayı içeride açmaya izin vermedi";

    private static final class Slot { VirtualDisplay display; Object forwarder; String pkg, component; boolean web; }

    private final int client;
    private final DisplayManager displays;
    private final Object input;
    private final Map<String, Slot> slots = new HashMap<>();

    private EmbedServer(int client, DisplayManager displays, Object input) { this.client = client; this.displays = displays; this.input = input; }

    public static void main(String[] args) {
        try {
            int uid = Integer.parseInt(args[0]);
            System.out.println("asama: yardimci calisti");
            Looper.prepareMainLooper();
            Class<?> at = Class.forName("android.app.ActivityThread");
            Context system = (Context) at.getMethod("getSystemContext").invoke(at.getMethod("systemMain").invoke(null));
            Context shell = new ContextWrapper(system) {
                @Override public String getPackageName() { return "com.android.shell"; }
                @Override public String getOpPackageName() { return "com.android.shell"; }
            };
            Constructor<DisplayManager> k = DisplayManager.class.getDeclaredConstructor(Context.class);
            k.setAccessible(true);
            Object input = Class.forName("android.hardware.input.InputManager").getMethod("getInstance").invoke(null);
            System.out.println("asama: sistem hazir");
            EmbedServer server = new EmbedServer(uid, k.newInstance(shell), input);
            IBinder app = hello(args[1], args[2], uid / 100000, server);
            if (app == null) { android.util.Log.e("SKYA_EMBED", "SkyView yanıt vermedi (kullanıcı " + uid / 100000 + ")"); System.out.println("asama: SkyView yanit vermedi"); System.exit(2); return; }
            app.linkToDeath(() -> System.exit(0), 0);
            System.out.println("asama: baglandi");
            Looper.loop();
        } catch (Throwable e) {
            android.util.Log.e("SKYA_EMBED", "yardımcı başlamadı", e);
            Throwable c = e; while (c.getCause() != null) c = c.getCause();
            System.out.println("hata: " + c);
            System.exit(1);
        }
    }

    /** Kendini SkyView'a tanıtır; tek kullanımlık anahtar tutmazsa SkyView bağlantıyı reddeder */
    private static IBinder hello(String authority, String token, int user, IBinder me) throws Exception {
        Object am = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null);
        Object holder = Class.forName("android.app.IActivityManager").getMethod("getContentProviderExternal", String.class, int.class, IBinder.class)
            .invoke(am, authority, user, new Binder());
        if (holder == null) return null;
        Object provider = holder.getClass().getField("provider").get(holder);
        Bundle b = new Bundle();
        b.putBinder("server", me);
        Bundle r = (Bundle) Class.forName("android.content.IContentProvider").getMethod("call", String.class, String.class, String.class, Bundle.class)
            .invoke(provider, "com.android.shell", "hello", token, b);
        return r == null ? null : r.getBinder("app");
    }

    @Override protected boolean onTransact(int code, Parcel in, Parcel out, int flags) {
        if (Binder.getCallingUid() != client) return false;
        long id = Binder.clearCallingIdentity();
        try {
            String name = in.readString();
            switch (code) {
                case OPEN: {
                    String component = in.readString();
                    int w = in.readInt(), h = in.readInt(), dpi = in.readInt();
                    Surface s = in.readInt() == 1 ? Surface.CREATOR.createFromParcel(in) : null;
                    String error = open(name, component, w, h, dpi, s);
                    out.writeNoException(); out.writeString(error);
                    return true;
                }
                case SURFACE: {
                    int w = in.readInt(), h = in.readInt(), dpi = in.readInt();
                    Surface s = in.readInt() == 1 ? Surface.CREATOR.createFromParcel(in) : null;
                    synchronized (slots) {
                        Slot x = slots.get(name);
                        if (x != null) { if (s != null) x.display.resize(w, h, dpi); x.display.setSurface(s); }
                    }
                    out.writeNoException();
                    return true;
                }
                case TOUCH: {
                    MotionEvent e = MotionEvent.CREATOR.createFromParcel(in);
                    e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                    Slot x; synchronized (slots) { x = slots.get(name); }
                    if (e.getActionMasked() != MotionEvent.ACTION_MOVE) android.util.Log.i("SKYA_EMBED", "iletiliyor " + e.getActionMasked() + " cihaz " + e.getDeviceId() + " ekran " + (x == null ? -1 : x.display.getDisplay().getDisplayId()) + " gecikme " + (android.os.SystemClock.uptimeMillis() - e.getEventTime()));
                    if (x != null && !Boolean.TRUE.equals(x.forwarder.getClass().getMethod("forwardEvent", InputEvent.class).invoke(x.forwarder, e)))
                        android.util.Log.w("SKYA_EMBED", "dokunuş iletilemedi " + e.getActionMasked());
                    e.recycle();
                    return true;
                }
                case REGION: {
                    // Android'in ActivityView'da kullandığı yol: bu alana dokunmak SkyView penceresini öne almaz
                    Object window = Class.forName("android.view.IWindow$Stub").getMethod("asInterface", IBinder.class).invoke(null, in.readStrongBinder());
                    Object session = Class.forName("android.view.WindowManagerGlobal").getMethod("getWindowSession").invoke(null);
                    Class.forName("android.view.IWindowSession").getMethod("updateTapExcludeRegion", Class.forName("android.view.IWindow"), int.class, int.class, int.class, int.class, int.class)
                        .invoke(session, window, name.hashCode(), in.readInt(), in.readInt(), in.readInt(), in.readInt());
                    android.util.Log.i("SKYA_EMBED", "odak alanı ayarlandı");
                    return true;
                }
                case ROUTE: {
                    String uri = in.readString(), answer = "Uygulama içeride açık değil";
                    Slot x; synchronized (slots) { x = slots.get(name); }
                    if (x != null && EmbedText.routeOk(x.pkg, uri, x.web)) {
                        int display = x.display.getDisplay().getDisplayId();
                        if (stackOf(x.pkg, display) >= 0) answer = sh(x.web ? EmbedText.song(client / 100000, display, x.component, uri) : EmbedText.route(client / 100000, display, x.pkg, uri)).trim();
                    }
                    boolean bad = !answer.startsWith("Starting") || answer.contains("Error") || answer.contains("Exception");
                    android.util.Log.i("SKYA_EMBED", "rota " + (bad ? "gönderilemedi" : "gönderildi"));
                    out.writeNoException(); out.writeString(bad ? "Rota gönderilemedi" : "");
                    return true;
                }
                case BACK: {
                    // Geri tuşu odaktaki ekrana gider. SkyView'un düğmesine basınca odak SkyView'dadır; önce uygulamaya verilir.
                    Slot x; synchronized (slots) { x = slots.get(name); }
                    int stack = x == null ? -1 : stackOf(x.pkg, x.display.getDisplay().getDisplayId());
                    android.util.Log.i("SKYA_EMBED", "geri istendi " + stack);
                    if (stack < 0) return true;
                    Object am = Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null);
                    Class.forName("android.app.IActivityManager").getMethod("setFocusedStack", int.class).invoke(am, stack);
                    for (int i = 0; i < 15; i++) {
                        Thread.sleep(80);
                        String focus = sh("dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'");
                        if (focus.contains(x.pkg + "/")) { sh("input keyevent " + KeyEvent.KEYCODE_BACK); break; }
                        if (i == 4) { // Köşeye iptal edilen bir dokunuş: hiçbir şeye basmaz, yalnızca odağı bu ekrana alır
                            long t = android.os.SystemClock.uptimeMillis();
                            for (int action : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL}) {
                                MotionEvent e = MotionEvent.obtain(t, t, action, 1f, 1f, 0); e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                                x.forwarder.getClass().getMethod("forwardEvent", InputEvent.class).invoke(x.forwarder, e); e.recycle();
                            }
                        }
                        if (i == 14) android.util.Log.w("SKYA_EMBED", "geri: odak alınamadı " + stack + " " + focus);
                    }
                    return true;
                }
                case CLOSE: {
                    synchronized (slots) { Slot x = slots.remove(name); if (x != null) { cancel(x); x.display.release(); } }
                    out.writeNoException();
                    return true;
                }
                default: return false;
            }
        } catch (Throwable e) {
            android.util.Log.e("SKYA_EMBED", "istek " + code, e);
            if (code == OPEN || code == ROUTE) { out.setDataPosition(0); out.writeNoException(); out.writeString("Yardımcı hatası: " + e.getClass().getSimpleName()); return true; }
            return code == TOUCH || code == BACK || code == SURFACE || code == CLOSE || code == REGION;
        } finally { Binder.restoreCallingIdentity(id); }
    }

    /** Basılı kalmış parmak varsa uygulamaya "vazgeçildi" der (ör. koltuk düğmesi basılıyken alan kapanırsa) */
    private static void cancel(Slot x) {
        try {
            long t = android.os.SystemClock.uptimeMillis();
            MotionEvent e = MotionEvent.obtain(t, t, MotionEvent.ACTION_CANCEL, 0f, 0f, 0); e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
            x.forwarder.getClass().getMethod("forwardEvent", InputEvent.class).invoke(x.forwarder, e); e.recycle(); Thread.sleep(60);
        } catch (Exception e) { android.util.Log.w("SKYA_EMBED", "iptal iletilemedi", e); }
    }

    private String open(String name, String target, int w, int h, int dpi, Surface s) throws Exception {
        boolean web = target.contains(EmbedText.WEB); // tarayıcı, yalnızca YouTube Music adresiyle ya da tek bir şarkıyla açılır
        String component = EmbedText.component(target), page = EmbedText.page(target);
        if (web && page == null) return "Adres geçersiz";
        if (!component.matches("[A-Za-z0-9_.$]+/[A-Za-z0-9_.$]+")) return "Uygulama adı geçersiz";
        String pkg = component.substring(0, component.indexOf('/'));
        Slot x;
        synchronized (slots) {
            x = slots.get(name);
            if (x != null && !x.pkg.equals(pkg)) { x.display.release(); slots.remove(name); x = null; }
            if (x == null) {
                x = new Slot(); x.pkg = pkg; x.component = component; x.web = web;
                x.display = displays.createVirtualDisplay("SkyView " + name, w, h, dpi, s, FLAGS);
                if (x.display == null) return "Sanal ekran açılamadı";
                x.forwarder = input.getClass().getMethod("createInputForwarder", int.class).invoke(input, x.display.getDisplay().getDisplayId());
                slots.put(name, x);
            } else { x.display.resize(w, h, dpi); x.display.setSurface(s); }
        }
        int display = x.display.getDisplay().getDisplayId();
        if (stackOf(pkg, display) >= 0) return "";
        // Ana ekranda açık kalan kopya sanal ekrana taşınmaz; önce kapatılır
        int user = client / 100000; // araç, sürücüyü 0 dışında bir kullanıcıyla çalıştırabilir
        boolean vendor = EmbedText.vendor(pkg);
        String start = EmbedText.start(user, display, component, page), started = "";
        // Önce kabuk yetkisiyle; olmazsa ve araçta hazır "su" varsa yalnızca bu açma komutu onunla yinelenir
        // Tarayıcı ilk denemede kapatılmaz (oturumu yeni açılmış olabilir); ana ekrandaki kopyasında kalırsa kapatılıp yeniden açılır
        int n = 0;
        for (String as : web ? new String[]{"", "", "su 0 "} : new String[]{"", "su 0 "}) {
            if (!as.isEmpty() && sh("command -v su").trim().isEmpty()) { started += " · araçta su yok"; break; }
            if (!vendor && !(web && n++ == 0)) sh("am force-stop --user " + user + " " + pkg);
            started += (as.isEmpty() ? " kabuk: " : " · su: ") + sh((as.isEmpty() ? "" : "timeout 8 ") + as + start).trim();
            for (int i = 0; i < 20; i++) { Thread.sleep(400); if (stackOf(pkg, display) >= 0) { if (web && !stays(pkg, display)) break; android.util.Log.i("SKYA_EMBED", "açıldı: " + (as.isEmpty() ? "kabuk" : "su")); return ""; } }
        }
        synchronized (slots) { slots.remove(name); }
        x.display.release();
        int at = EmbedText.displayOf(sh("am stack list"), pkg);
        String why = started.contains("Error") || started.contains("Exception") ? "Uygulama başlatılamadı" : at < 0 ? "Uygulama açıldıktan sonra kapandı" : web ? EmbedText.ESCAPED : REFUSED;
        String answer = started.trim();
        return why + "\nekran " + display + " istendi, uygulama " + (at < 0 ? "yok" : "ekran " + at + " üzerinde") + " · " + (answer.length() > 500 ? answer.substring(answer.length() - 500) : answer);
    }

    /** Tarayıcı açılış adımından sonra da burada mı kaldı; ana ekrandaki kopyasına döndüyse hayır */
    private static boolean stays(String pkg, int display) throws Exception {
        Thread.sleep(2500);
        boolean ok = EmbedText.only(sh("am stack list"), pkg, display);
        if (!ok) android.util.Log.i("SKYA_EMBED", "tarayıcı ana ekrandaki kopyasında kaldı");
        return ok;
    }

    /** Uygulamanın verilen ekrandaki yığın numarası; yoksa -1 */
    private static int stackOf(String pkg, int display) throws Exception { return EmbedText.stackOf(sh("am stack list"), pkg, display); }

    private static String sh(String c) throws Exception {
        java.lang.Process p = new ProcessBuilder("sh", "-c", c).redirectErrorStream(true).start();
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n;
        try (InputStream in = p.getInputStream()) { while ((n = in.read(b)) > 0) o.write(b, 0, n); }
        return o.toString();
    }
}
