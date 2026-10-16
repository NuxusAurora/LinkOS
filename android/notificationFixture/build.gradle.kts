plugins { id("com.android.application"); kotlin("android") }
android {
    namespace="dev.linkos.notificationfixture"
    compileSdk=36
    defaultConfig { applicationId="dev.linkos.notificationfixture";minSdk=31;targetSdk=36;versionCode=1;versionName="1" }
    compileOptions {sourceCompatibility=JavaVersion.VERSION_21;targetCompatibility=JavaVersion.VERSION_21}
}
kotlin {jvmToolchain(21)}
