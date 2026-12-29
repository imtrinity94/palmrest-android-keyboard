plugins { id("com.android.application") }
android {
    namespace = "com.example.boxes"; compileSdk = 36
    defaultConfig { applicationId = "com.example.boxes"; minSdk = 30; targetSdk = 35; versionCode = 1; versionName = "1" }
    flavorDimensions += "w"
    productFlavors { create("form") { dimension = "w"; applicationIdSuffix = ".form" }; create("fill") { dimension = "w"; applicationIdSuffix = ".fill" } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
}
dependencies { implementation("androidx.autofill:autofill:1.1.0") }
