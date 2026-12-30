plugins { id("com.android.application") }
android {
    namespace = "id.nemovault.probe"
    compileSdk = 35
    defaultConfig {
        applicationId = if (providers.gradleProperty("abiCheckOnly").orNull == "true") "id.nemovault.abicheck" else "id.nemovault.probe"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-runtime-probe"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += providers.gradleProperty("probeAbi").orElse("x86_64").get() }
    }
    buildTypes {
        create("authProbe") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".auth"
            versionNameSuffix = "-login-beta"
            matchingFallbacks += "release"
        }
    }
    packaging { jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/libcodex_probe.so" } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
