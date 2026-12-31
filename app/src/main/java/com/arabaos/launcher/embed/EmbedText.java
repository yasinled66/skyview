package com.arabaos.launcher.embed;

/** Android 9 "am stack list" çıktısından uygulamanın hangi ekranda olduğunu okur (saf fonksiyon, test edilir) */
final class EmbedText {
    private EmbedText() {}
    /** Bileşen adının sonundaki işaret: tarayıcı YouTube Music adresiyle açılsın. Arkasında adres varsa o şarkıyla açılır. */
    static final String WEB = "|muzik";
    /** Yalnızca o tarayıcının davranışı; aracın gömmeyi reddettiği anlamına gelmez */
    static final String ESCAPED = "Bu tarayıcı içeride açılmadı, ana ekranda açıldı";
    private static final String HOME = "https://music.youtube.com";
    /** Hedefin bileşen adı (işaret ve adres olmadan) */
    static String component(String target) { int i = target.indexOf(WEB); return i < 0 ? target : target.substring(0, i); }
    /** Tarayıcıya verilecek adres; tarayıcı hedefi değilse ya da adres tanınmıyorsa null */
    static String page(String target) {
        int i = target.indexOf(WEB);
        if (i < 0) return null;
        String uri = target.substring(i + WEB.length());
        return uri.isEmpty() ? HOME : songOk(uri) ? uri : null;
    }
    /** Yalnızca YouTube'un tek bir şarkı ya da video sayfası */
    static boolean songOk(String uri) { return uri.matches("https://(music|www)\\.youtube\\.com/watch\\?v=[A-Za-z0-9_-]{11}"); }
    /** Tarayıcı her şarkıda yeni sekme açmasın, SkyView'un açtığı sekmeyi kullansın */
    private static final String TAB = " --es com.android.browser.application_id com.arabaos.launcher";
    /** Aracın kendi uygulaması zorla durdurulmaz (arka plandaki işi bozulmasın) */
    static boolean vendor(String pkg) { return pkg.equals("com.skycar.airseatassistor") || pkg.equals("com.coolwell.ai.skyhvac"); }
    /** Uygulamayı verilen ekranda açan komut. Aracın kendi uygulamaları temiz görevle (CLEAR_TASK) açılır; tarayıcının sekmeleri korunur, açık penceresi bu ekrana taşınır. */
    static String start(int user, int display, String component, String page) {
        String pkg = component.substring(0, component.indexOf('/'));
        return "am start --user " + user + " --display " + display + " -f " + (vendor(pkg) ? "0x10008000" : "0x10000000")
            + (page != null ? " -a android.intent.action.VIEW -d '" + page + "'" + TAB : "") + " -n '" + component + "'";
    }
    private static final String NUM = "-?[0-9]{1,3}\\.[0-9]{1,8}";
    /** Yalnızca SkyView'un kurduğu Yandex rota ve (oturumlu tarayıcıda) YouTube şarkı bağlantıları kabuğa geçer; başka her şey reddedilir */
    static boolean routeOk(String pkg, String uri, boolean web) {
        if (web) return pkg.matches("[A-Za-z0-9_.]+") && songOk(uri);
        return pkg.equals("ru.yandex.yandexnavi") && uri.matches("yandexnavi://build_route_on_map\\?lat_to=" + NUM + "&lon_to=" + NUM + "(&lat_via_0=" + NUM + "&lon_via_0=" + NUM + ")?")
            || pkg.equals("ru.yandex.yandexmaps") && uri.matches("yandexmaps://maps\\.yandex\\.ru/\\?rtext=~" + NUM + "," + NUM + "(~" + NUM + "," + NUM + ")?&rtt=auto");
    }
    /** Bu tarayıcılar adresi bir ara adımla açar ve asıl pencere ana ekrana kaçar; adres doğrudan ana penceresine verilir */
    static boolean direct(String pkg) { return pkg.startsWith("com.opera.") || pkg.equals("com.android.chrome") || pkg.equals("com.microsoft.emmx") || pkg.equals("com.brave.browser"); }
    /** Şarkıyı, tarayıcının içeride açık penceresine veren komut */
    static String song(int user, int display, String component, String uri) { return start(user, display, component, uri) + " 2>&1"; }
    /** Rota bağlantısını, uygulamanın açık olduğu ekranda açan komut (uygulama yeniden başlatılmaz) */
    static String route(int user, int display, String pkg, String uri) {
        return "am start --user " + user + " --display " + display + " -f 0x10000000 -a android.intent.action.VIEW -d '" + uri + "'" + " -p " + pkg + " 2>&1";
    }
    /** "input" komutu ekran numarası kabul ediyor mu (Android 9'un kendisinde yok, bazı araç yazılımlarında var) */
    static boolean inputTakesDisplay(String usage) { return java.util.regex.Pattern.compile("(^|[\\s\\[])-d\\s*[<\\[]?\\s*(DISPLAY|display)").matcher(usage).find(); }
    /** Uygulamanın bulunduğu ekran; açık değilse -1 */
    static int displayOf(String text, String pkg) {
        for (String l : text.split("\n")) {
            int d = l.indexOf("displayId=");
            if (d < 0 || !l.trim().startsWith("Stack id=")) continue;
            try { int n = Integer.parseInt(l.substring(d + 10).split("[^0-9]")[0]); if (stackOf(text, pkg, n) >= 0) return n; } catch (RuntimeException e) { /* bozuk satır */ }
        }
        return -1;
    }
    /** Uygulama yalnızca bu ekranda mı. Tarayıcının açılış adımı burada görünüp asıl penceresi ana ekrandaki eski kopyasına gidebilir. */
    static boolean only(String text, String pkg, int display) {
        if (stackOf(text, pkg, display) < 0) return false;
        for (String l : text.split("\n")) {
            int d = l.indexOf("displayId=");
            if (d < 0 || !l.trim().startsWith("Stack id=")) continue;
            try { int n = Integer.parseInt(l.substring(d + 10).split("[^0-9]")[0]); if (n != display && stackOf(text, pkg, n) >= 0) return false; } catch (RuntimeException e) { /* bozuk satır */ }
        }
        return true;
    }
    static int stackOf(String text, String pkg, int display) {
        int stack = -1, shown = -1;
        for (String raw : text.split("\n")) {
            String l = raw.trim();
            if (l.startsWith("Stack id=")) {
                try {
                    stack = Integer.parseInt(l.substring(9).split("[^0-9]")[0]);
                    int d = l.indexOf("displayId=");
                    shown = d < 0 ? -1 : Integer.parseInt(l.substring(d + 10).split("[^0-9]")[0]);
                } catch (RuntimeException e) { stack = -1; shown = -1; }
            } else if (l.startsWith("taskId=") && shown == display && l.contains(": " + pkg + "/")) return stack;
        }
        return -1;
    }
}
