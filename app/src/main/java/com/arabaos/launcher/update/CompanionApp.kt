package com.arabaos.launcher.update

import android.os.Build

// Only these immutable, signed artifacts may be installed. The APKs are not bundled.
// Publisher fingerprints: yandex.com/.well-known/assetlinks.json and
// Digital Asset Links for music.youtube.com (Android 9 signing certificate).
private const val YANDEX_CERT = "aca405ded8b25cb2e8c6da69425d2b4307d087c1276fc06ad5942731ccc51dba"

enum class CompanionApp(
    val label: String, val pkg: String, val version: String, val size: Long,
    val url: String, val hash: String, val signer: String, val navKey: String? = null
) {
    MAPS("Yandex Haritalar", "ru.yandex.yandexmaps", "29.8.1", 278229497L,
        "https://pool.apk.aptoide.com/actolov/ru-yandex-yandexmaps-739494320-75703443-caab53ab7529440e8213f92d4b1226c9.apk",
        "c697a18730fac1585f3f151fd2c72b81fcbd6a230b44d64480d8ec5917d65fa3", YANDEX_CERT, "yandexmaps"),
    NAVI("Yandex Navigasyon", "ru.yandex.yandexnavi", "18.4.0", 124863111L,
        "https://pool.apk.aptoide.com/appstorize/ru-yandex-yandexnavi-737073834-67659438-a0512e64b9d26b61bcbda249ff922704.apk",
        "d854674b065684064887ef465652f1ea7e55223df88e7bbccd8a1b2e021b8d54", YANDEX_CERT, "yandexnavi"),
    MUSIC("YouTube Music", "com.google.android.apps.youtube.music", "9.51.51", 75378027L,
        "https://pool.apk.aptoide.com/market2019arabic/com-google-android-apps-youtube-music-95151240-78041499-032715f061adaae5cc1ab34b2c02c364.apk",
        "1515835915b7c1bc6d29fa8afcf2d50de3ffb7e08035e64c76cff9fcbc16aa00", "a2a1ad7ba7f41dfca4514e2afeb90691719af6d0fdbed4b09bbf0ed897701ceb"),
    // Mozilla'nın kendi sunucusu; YouTube Music'te oturum açmak için. Özet ve imza yayın akışında (tools/verify-firefox.sh) doğrulanır.
    FIREFOX("Firefox", "org.mozilla.firefox", "162.0.2", 139301019L,
        "https://ftp.mozilla.org/pub/fenix/releases/162.0.2/android/fenix-162.0.2-android-arm64-v8a/fenix-162.0.2.multi.android-arm64-v8a.apk",
        "1443acb8c0fdb4eb47252d44baf71a9b3fb17506f58bbb731a1d748f60aad13d", "a78b62a5165b4494b2fead9e76a280d22d937fee6251aece599446b2ea319b04"),
    // Opera'nın kendi arşivi. Android 9'da kurulabilen son sürüm (32 bit). tools/verify-firefox.sh doğrular.
    OPERA("Opera", "com.opera.browser", "90.7", 162314148L,
        "https://get.geo.opera.com/pub/opera/android/9000/Opera_90_7_4752_84935_Generic_Opera_arm7_LZMA.apk",
        "2e0e61b9ac3f672b3589362926aee3644ea13159023aa032a517c844c296cb81", "5d6afbf87f652af04647ada0df634cf22370900b164b09d50bd23aa2cb5285b8");

    fun supports(abis: List<String> = Build.SUPPORTED_ABIS.toList()): Boolean =
        if (this == OPERA) "armeabi-v7a" in abis else "arm64-v8a" in abis || (this == MAPS && "armeabi-v7a" in abis)
}
