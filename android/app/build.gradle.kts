plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("kapt")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Keep announcements identical to the website's versioned source; no network at runtime.
val releaseNoteAssets = tasks.register<Sync>("syncReleaseNotes") {
    from(rootProject.file("../docs/releases")) { include("*.md"); into("releases") }
    into(layout.buildDirectory.dir("generated/releaseNoteAssets"))
}
android {
    namespace = "dev.linkos.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.linkos.app"
        minSdk = 31
        targetSdk = 36
        versionCode = 47
        versionName = "0.2.44"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resValue("string", "xiaomi_island_app_id", providers.gradleProperty("linkosXiaomiIslandAppId").orElse("").get())
        resValue("string", "xiaomi_island_business", providers.gradleProperty("linkosXiaomiIslandBusiness").orElse("").get())
    }
    buildFeatures { compose = true }
    // OSGi manifests are not Android runtime resources (BC provider/tls/util jars share it).
    packaging {
        resources.excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        resources.merges += "META-INF/LICENSE.md"
    }
    sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/releaseNoteAssets"))
    // Explicit fixtures only enter the instrumentation APK, never the main application.
    providers.gradleProperty("gameTestAssets").orNull?.let { sourceSets.getByName("androidTest").assets.srcDir(it) }
    providers.gradleProperty("gamepadTestAssets").orNull?.let { sourceSets.getByName("androidTest").assets.srcDir(it) }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
    buildTypes {
        debug { manifestPlaceholders["xiaomiIslandDebug"] = "true" }
        release {
            manifestPlaceholders["xiaomiIslandDebug"] = "false"
            isMinifyEnabled = false
        }
    }
}
tasks.named("preBuild") { dependsOn(releaseNoteAssets) }
kotlin { jvmToolchain(21) }
kapt { arguments { arg("room.schemaLocation", "$projectDir/schemas") } }
dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("org.bouncycastle:bcprov-jdk18on:1.86")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    implementation(project(":core"))
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Private server TLS context only; keep the existing BC family used by :core.
    implementation("org.bouncycastle:bctls-jdk18on:1.86")
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    kapt("androidx.room:room-compiler:2.8.4")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
