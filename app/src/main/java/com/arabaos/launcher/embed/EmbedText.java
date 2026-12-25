package com.arabaos.launcher.embed;

/** Android 9 "am stack list" çıktısından uygulamanın hangi ekranda olduğunu okur (saf fonksiyon, test edilir) */
final class EmbedText {
    private EmbedText() {}
    /** Bileşen adının sonundaki işaret: tarayıcı YouTube Music adresiyle açılsın */
    static final String WEB = "|muzik";
    /** Aracın kendi uygulaması zorla durdurulmaz (arka plandaki işi bozulmasın) */
    static boolean vendor(String pkg) { return pkg.equals("com.skycar.airseatassistor"); }
    /** Uygulamayı verilen ekranda açan komut. Zorla durdurulmayanlar temiz görevle (CLEAR_TASK) açılır. */
    static String start(int user, int display, String component, boolean web) {
        String pkg = component.substring(0, component.indexOf('/'));
        return "am start --user " + user + " --display " + display + " -f " + (vendor(pkg) || web ? "0x10008000" : "0x10000000")
            + (web ? " -a android.intent.action.VIEW -d https://music.youtube.com" : "") + " -n '" + component + "'";
    }
    private static final String NUM = "-?[0-9]{1,3}\\.[0-9]{1,8}";
    /** Yalnızca SkyView'un kurduğu Yandex rota bağlantıları kabuğa geçer; başka her şey reddedilir */
    static boolean routeOk(String pkg, String uri) {
        return pkg.equals("ru.yandex.yandexnavi") && uri.matches("yandexnavi://build_route_on_map\\?lat_to=" + NUM + "&lon_to=" + NUM)
            || pkg.equals("ru.yandex.yandexmaps") && uri.matches("yandexmaps://maps\\.yandex\\.ru/\\?rtext=~" + NUM + "," + NUM + "&rtt=auto");
    }
    /** Rota bağlantısını, uygulamanın açık olduğu ekranda açan komut (uygulama yeniden başlatılmaz) */
    static String route(int user, int display, String pkg, String uri) {
        return "am start --user " + user + " --display " + display + " -f 0x10000000 -a android.intent.action.VIEW -d '" + uri + "' -p " + pkg + " 2>&1";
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
