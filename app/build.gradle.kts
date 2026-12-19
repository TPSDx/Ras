plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose"); id("com.google.devtools.ksp") }
android {
  namespace = "ru.raspisanie"; compileSdk = 35
  defaultConfig { applicationId = "ru.raspisanie"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0" }
  signingConfigs { getByName("debug") { storeFile = file("debug.keystore") } }
  buildFeatures { compose = true }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
}
dependencies {
  testImplementation("junit:junit:4.13.2")
  implementation(platform("androidx.compose:compose-bom:2024.10.01"))
  implementation("androidx.compose.material3:material3")
  implementation("androidx.activity:activity-compose:1.9.3")
  implementation("androidx.glance:glance-appwidget:1.1.1")
  implementation("androidx.room:room-ktx:2.6.1"); ksp("androidx.room:room-compiler:2.6.1")
  implementation("androidx.exifinterface:exifinterface:1.3.7")
  implementation("cz.adaptech.tesseract4android:tesseract4android:4.7.0")
}
