plugins { id("com.android.application") }

android {
    namespace = "com.imtrinity94.palmrest"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.imtrinity94.palmrest"
        minSdk = 28
        targetSdk = 34
        versionCode = 24
        versionName = "0.18.1"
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
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    lint { checkReleaseBuilds = false }
}
