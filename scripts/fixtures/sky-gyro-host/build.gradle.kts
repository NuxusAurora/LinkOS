plugins { id("com.android.application") version "8.13.2";kotlin("android") version "2.2.21" }
layout.buildDirectory=File(providers.gradleProperty("testOutput").get())
android {
    namespace="dev.linkos.skygyro.tests"
    compileSdk=36
    defaultConfig { applicationId="dev.linkos.skygyro.tests";minSdk=31;targetSdk=36;versionCode=1;versionName="1" }
    sourceSets.getByName("main").assets.srcDir(providers.gradleProperty("fixtureAssets").get())
    compileOptions { sourceCompatibility=JavaVersion.VERSION_21;targetCompatibility=JavaVersion.VERSION_21 }
}
kotlin { jvmToolchain(21) }
dependencies {
    implementation("androidx.test:runner:1.6.2");implementation("androidx.test.ext:junit:1.2.1")
    // Instrumentation code shares the production host's class loader: match its lifecycle ABI.
    implementation("androidx.lifecycle:lifecycle-common:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity:1.11.0")
    implementation("androidx.collection:collection:1.5.0")
    implementation("androidx.savedstate:savedstate:1.3.3")
}
