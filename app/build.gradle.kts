plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace = "com.harunkaplan.whatsappmesaj"; compileSdk = 35
 defaultConfig { applicationId = "com.harunkaplan.whatsappmesaj"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "0.1.0" } }
kotlin { jvmToolchain(17) }
