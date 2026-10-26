plugins { id("com.android.application"); kotlin("android") }
android {
    namespace="dev.linkos.gamepad"
    compileSdk=36
    defaultConfig { applicationId="dev.linkos.gamepad";minSdk=31;targetSdk=36;versionCode=1;versionName="1.0.0";testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner" }
    compileOptions { sourceCompatibility=JavaVersion.VERSION_21;targetCompatibility=JavaVersion.VERSION_21 }
}
kotlin { jvmToolchain(21) }
dependencies {androidTestImplementation("androidx.test:runner:1.6.2");androidTestImplementation("androidx.test.ext:junit:1.2.1")}
