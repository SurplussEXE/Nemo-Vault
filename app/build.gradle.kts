plugins { id("com.android.application") }
android {
    namespace = "id.nemovault.probe"
    compileSdk = 35
    defaultConfig {
        applicationId = if (providers.gradleProperty("abiCheckOnly").orNull == "true") "id.nemovault.abicheck" else "id.nemovault.probe"
        minSdk = 26
        targetSdk = 35
        versionCode = providers.gradleProperty("nemoVersionCode").orElse("1").get().toInt()
        versionName = providers.gradleProperty("nemoVersion").orElse("0.1.0-runtime-probe").get()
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
        create("chatProbe") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".chat"
            versionNameSuffix = "-chat-beta"
            matchingFallbacks += "release"
        }
        create("teamProbe") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".team"
            versionNameSuffix = "-team-beta"
            matchingFallbacks += "release"
        }
        create("workProbe") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".work"
            versionNameSuffix = "-work-beta"
            matchingFallbacks += "release"
        }
        create("studioProbe") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".studio"
            versionNameSuffix = "-studio-beta"
            matchingFallbacks += "release"
        }
        create("agentsProbe") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".agents"
            versionNameSuffix = "-agents-beta"
            matchingFallbacks += "release"
        }
        create("trainProbe") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".train"
            versionNameSuffix = "-train-beta"
            matchingFallbacks += "release"
        }
        create("brainProbe") {
            initWith(getByName("release"))
            isDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".brain"
            versionNameSuffix = "-brain-beta"
            matchingFallbacks += "release"
        }
    }
    sourceSets.getByName("chatProbe").java.srcDir("src/authProbe/java")
    sourceSets.getByName("brainProbe").java.srcDirs("src/authProbe/java", "src/chatProbe/java")
    sourceSets.maybeCreate("testBrainProbe").java.srcDir("src/testChatProbe/java")
    sourceSets.getByName("trainProbe").java.srcDirs("src/authProbe/java", "src/chatProbe/java")
    sourceSets.maybeCreate("testTrainProbe").java.srcDir("src/testChatProbe/java")
    sourceSets.getByName("agentsProbe").java.srcDirs("src/authProbe/java", "src/chatProbe/java")
    sourceSets.maybeCreate("testAgentsProbe").java.srcDir("src/testChatProbe/java")
    sourceSets.getByName("studioProbe").java.srcDirs("src/authProbe/java", "src/chatProbe/java")
    sourceSets.maybeCreate("testStudioProbe").java.srcDir("src/testChatProbe/java")
    sourceSets.getByName("workProbe").java.srcDirs("src/authProbe/java", "src/chatProbe/java")
    sourceSets.maybeCreate("testWorkProbe").java.srcDir("src/testChatProbe/java")
    sourceSets.getByName("teamProbe").java.srcDirs("src/authProbe/java", "src/chatProbe/java")
    sourceSets.maybeCreate("testTeamProbe").java.srcDir("src/testChatProbe/java")
    packaging { jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/libcodex_probe.so" } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.xerial:sqlite-jdbc:3.46.1.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
