plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
}

// Real advertising is opt-in for release builds. Debug always uses official sample IDs.
val sampleApp = "ca-app-pub-3940256099942544~3347511713"
val sampleBanner = "ca-app-pub-3940256099942544/6300978111"
val sampleInterstitial = "ca-app-pub-3940256099942544/1033173712"
val sampleNative = "ca-app-pub-3940256099942544/2247696110"
val sampleRewarded = "ca-app-pub-3940256099942544/5224354917"
val liveAds = providers.environmentVariable("ADMOB_ENABLED").orNull == "true"
fun liveId(key: String, sample: String, separator: String): String {
    if (!liveAds) return sample
    val value = providers.environmentVariable(key).orNull.orEmpty().trim()
    require(Regex("ca-app-pub-[0-9]{16}" + separator + "[0-9]{10}").matches(value) && !value.startsWith("ca-app-pub-3940256099942544")) {
        "Live AdMob requires a real valid " + key
    }
    return value
}
val releaseAppId = liveId("ADMOB_APP_ID", sampleApp, "~")
val releaseBanner = liveId("ADMOB_BANNER_ID", sampleBanner, "/")
val releaseInterstitial = liveId("ADMOB_INTERSTITIAL_ID", sampleInterstitial, "/")
val releaseNative = liveId("ADMOB_NATIVE_ID", sampleNative, "/")
val releaseRewarded = liveId("ADMOB_REWARDED_ID", sampleRewarded, "/")
fun quoted(value: String) = "\"" + value + "\""

android {
    namespace = "com.moyassin.storageanalyzer"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.moyassin.storageanalyzer"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "1.5"
    }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = sampleApp
            buildConfigField("boolean", "ADMOB_LIVE", "false")
            buildConfigField("String", "ADMOB_BANNER", quoted(sampleBanner))
            buildConfigField("String", "ADMOB_INTERSTITIAL", quoted(sampleInterstitial))
            buildConfigField("String", "ADMOB_NATIVE", quoted(sampleNative))
            buildConfigField("String", "ADMOB_REWARDED", quoted(sampleRewarded))
        }
        release {
            manifestPlaceholders["admobAppId"] = releaseAppId
            buildConfigField("boolean", "ADMOB_LIVE", liveAds.toString())
            buildConfigField("String", "ADMOB_BANNER", quoted(releaseBanner))
            buildConfigField("String", "ADMOB_INTERSTITIAL", quoted(releaseInterstitial))
            buildConfigField("String", "ADMOB_NATIVE", quoted(releaseNative))
            buildConfigField("String", "ADMOB_REWARDED", quoted(releaseRewarded))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.05.01"))
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.google.android.gms:play-services-ads:24.7.0")
    implementation("androidx.media3:media3-transformer:1.6.1")
    implementation("androidx.media3:media3-effect:1.6.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("com.google.android.ump:user-messaging-platform:3.2.0")
    implementation("com.android.billingclient:billing:8.2.1")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    kapt("androidx.room:room-compiler:2.7.2")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    testImplementation("junit:junit:4.13.2")
}
