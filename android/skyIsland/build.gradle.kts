plugins { id("com.android.application"); kotlin("android") }
android {
 namespace="dev.linkos.skyisland"
 compileSdk=36
 defaultConfig { applicationId="dev.linkos.skyisland";minSdk=31;targetSdk=36;versionCode=7;versionName="1.6.0";testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner" }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_21;targetCompatibility=JavaVersion.VERSION_21 }
}
kotlin { jvmToolchain(21) }
dependencies {testImplementation("junit:junit:4.13.2");androidTestImplementation("androidx.test:runner:1.6.2");androidTestImplementation("androidx.test.ext:junit:1.2.1")}
