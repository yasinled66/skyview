import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.arabaos.launcher"
    compileSdk = 35

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        applicationId = "com.arabaos.launcher"
        minSdk = 28
        // -Ptarget28: Android 9 (API 28) için alternatif teşhis derlemesi; paket adı ve imza aynı
        targetSdk = if (project.hasProperty("target28")) 28 else 35
        versionCode = (project.findProperty("otaTestCode") as String?)?.toInt() ?: 69 // otaTestCode: yalnızca güncelleme testi
        versionName = "0.9.59" + if (project.hasProperty("target28")) "-a9" else ""
        // Araç ekranları ARM işlemcili: diğer işlemci türlerinin kodunu koymayarak APK küçülür
        // Bilgisayardaki emülatörde denemek için: gradle assembleDebug -Pemulator
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            if (project.hasProperty("emulator")) abiFilters += "x86_64"
        }
        // Güncellemelerin alındığı yer: GitHub'daki son sürümün skyview.json dosyası
        val repo = (project.findProperty("skyviewRepo") as String?) ?: "yasinled66/skyview"
        buildConfigField("long", "BUILD_TIME", "${System.currentTimeMillis()}L")
        buildConfigField("String", "UPDATE_JSON_URL",
            "\"https://github.com/$repo/releases/latest/download/skyview.json\"")
        manifestPlaceholders["netConfig"] =
            if (project.hasProperty("emulator")) "@xml/network_security_config_emu" else "@xml/network_security_config"
    }
    // Emülatör testinde, bilgisayarın HTTPS tarayıcısına güvenen ağ ayarı da eklenir (araç APK'sına girmez)
    if (project.hasProperty("emulator")) {
        sourceSets["main"].res.srcDir("src/emu/res")
    }

    // Tek, kalıcı imza anahtarı. Güncellemelerin araçtaki sürümün üstüne kurulabilmesi için
    // her sürüm bununla imzalanır. Şifreler kodda değil: önce ortam değişkenleri (GitHub Actions
    // Secrets), yoksa signing/keystore.properties (yalnızca bu bilgisayarda, git'e girmez).
    val signProps = Properties().apply {
        val p = rootProject.file("signing/keystore.properties")
        if (p.exists()) p.inputStream().use { load(it) }
    }
    fun signValue(env: String, key: String): String? =
        System.getenv(env)?.takeIf { it.isNotBlank() } ?: signProps.getProperty(key)
    val ksFile = rootProject.file(signValue("SKYVIEW_KEYSTORE", "storeFile") ?: "signing/skyview.keystore")
    val canSign = ksFile.exists() && signValue("SKYVIEW_STORE_PASSWORD", "storePassword") != null
    signingConfigs {
        if (canSign) create("skyview") {
            storeFile = ksFile
            storePassword = signValue("SKYVIEW_STORE_PASSWORD", "storePassword")
            keyAlias = signValue("SKYVIEW_KEY_ALIAS", "keyAlias") ?: "androiddebugkey"
            keyPassword = signValue("SKYVIEW_KEY_PASSWORD", "keyPassword")
        }
    }

    buildTypes {
        getByName("debug") {
            if (canSign) signingConfig = signingConfigs.getByName("skyview")
        }
        release {
            isMinifyEnabled = false
            if (canSign) signingConfig = signingConfigs.getByName("skyview")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false // sürüm derlemesini hızlandırır
    }
    testOptions { unitTests.isIncludeAndroidResources = true }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("org.conscrypt:conscrypt-android:2.5.3")
    implementation("com.google.zxing:core:3.5.3") // SKYAyça telefon eşleştirme QR kodu
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Harita (açık kaynak, anahtar gerektirmez)
    implementation("org.maplibre.gl:android-sdk:11.8.0")
    // Yandex MapKit (full: harita, canlı trafik, rota, arama). Anahtar koda gömülmez, kullanıcı Ayarlar'dan girer
    implementation("com.yandex.android:maps.mobile:4.45.0-full")
    implementation("com.squareup.okhttp3:okhttp:4.12.0") // MapLibre ile aynı sürüm; harita bağlantısına güven denetimi vermek için

    // İnternet radyosu çalar (Google, açık kaynak)
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")

    // İnternetsiz konuşma tanıma (açık kaynak, Apache 2.0)
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    implementation("com.alphacephei:vosk-android:0.3.47@aar")

    // Yalnızca testler: APK'ya girmez
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // Android'in org.json sınıfları birim testinde boştur
    testImplementation("org.robolectric:robolectric:4.14.1") // ekran kartlarını Android 9 ölçüleriyle denemek için
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest") // yalnızca deneme derlemesi
}
