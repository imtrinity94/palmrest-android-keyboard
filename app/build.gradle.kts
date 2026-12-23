plugins { id("com.android.application") }

android {
    namespace = "com.imtrinity94.palmrest"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.imtrinity94.palmrest"
        minSdk = 28
        targetSdk = 34
        versionCode = 14
        versionName = "0.11.0"
    }
    signingConfigs {
        create("own") {
            storeFile = rootProject.file("signing/palmrest.jks")
            storePassword = "palmrest"; keyAlias = "palmrest"; keyPassword = "palmrest"
        }
    }
    buildTypes { getByName("release") { signingConfig = signingConfigs.getByName("own") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    lint { checkReleaseBuilds = false }
}
