package com.arabaos.launcher.embed;

/** Android 9 "am stack list" çıktısından uygulamanın hangi ekranda olduğunu okur (saf fonksiyon, test edilir) */
final class EmbedText {
    private EmbedText() {}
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
