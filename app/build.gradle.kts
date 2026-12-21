plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}

val releaseKeystorePath = providers.environmentVariable("ANDROID_KEYSTORE_FILE").orNull
val releaseStorePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull
val releaseKeyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").orNull
val releaseKeyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull
val releaseSigningConfigured = listOf(
 releaseKeystorePath,
 releaseStorePassword,
 releaseKeyAlias,
 releaseKeyPassword
).all { !it.isNullOrBlank() }

android {
 namespace = "com.mdfcut.app"
 compileSdk = 35
 defaultConfig {
  applicationId = "com.mdfcut.app"
  minSdk = 26
  targetSdk = 35
  versionCode = 60
  versionName = "0.16.5"
  testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
 }
 signingConfigs {
  create("release") {
   if (releaseSigningConfigured) {
    storeFile = file(requireNotNull(releaseKeystorePath))
    storePassword = requireNotNull(releaseStorePassword)
    keyAlias = requireNotNull(releaseKeyAlias)
    keyPassword = requireNotNull(releaseKeyPassword)
   }
  }
 }
 buildTypes {
  getByName("release") {
   isMinifyEnabled = false
   if (releaseSigningConfigured) {
    signingConfig = signingConfigs.getByName("release")
   }
  }
 }
 compileOptions {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
 }
 kotlinOptions {
  jvmTarget = "17"
 }
 buildFeatures { compose = true }
}

dependencies {
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.activity:activity-compose:1.10.0")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
 implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
 implementation("androidx.core:core-ktx:1.15.0")
 testImplementation("junit:junit:4.13.2")
 androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
 androidTestImplementation("androidx.compose.ui:ui-test-junit4")
 androidTestImplementation("androidx.test.ext:junit:1.2.1")
 androidTestImplementation("androidx.test:runner:1.6.2")
 debugImplementation("androidx.compose.ui:ui-tooling")
 debugImplementation("androidx.compose.ui:ui-test-manifest")
}


tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
 testLogging {
  showStandardStreams = true
  events("passed", "failed", "skipped")
 }
}
