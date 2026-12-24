plugins { id("com.android.application") }

android {
    namespace = "com.imtrinity94.palmrest"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.imtrinity94.palmrest"
        minSdk = 28
        targetSdk = 36
        versionCode = 33
        versionName = "0.21.2"
    }
    signingConfigs {
        create("own") {
            // The private key is never in this repo. The release build gets it from GitHub secrets.
            System.getenv("PALMREST_KEY_FILE")?.let {
                storeFile = file(it)
                storeType = "PKCS12"
                storePassword = System.getenv("PALMREST_KEY_PASSWORD")
                keyAlias = "palmrest"
                keyPassword = System.getenv("PALMREST_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName(if (System.getenv("PALMREST_KEY_FILE") != null) "own" else "debug")
        }
    }
    // direct: the APK on GitHub. play: the bundle for Google Play, without photo access.
    flavorDimensions += "store"
    productFlavors {
        create("direct") { dimension = "store" }
        create("play") { dimension = "store" }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    lint { checkReleaseBuilds = false }
}
