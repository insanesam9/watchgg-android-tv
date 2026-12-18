plugins {
    id("aiostreams.android.application")
}

/** Copies the offline fallback page under `web/`, beside the assets libraries bring. */
abstract class BundleWebApp : DefaultTask() {
    @get:InputDirectory
    abstract val source: DirectoryProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    init {
        outputs.upToDateWhen { false }
    }

    @TaskAction
    fun bundle() {
        val target = output.get().asFile.resolve("web")
        output.get().asFile.deleteRecursively()
        source.get().asFile.copyRecursively(target)
    }
}

val bundleWebApp = tasks.register<BundleWebApp>("bundleWebApp") {
    source.set(projectDir.resolve("src/main/fallback-web"))
    output.set(layout.buildDirectory.dir("generated/webApp"))
}

android {
    namespace = "io.github.viren070.aiostreams"

    defaultConfig {
        applicationId = "online.watchgg.tv"
        versionName = providers.gradleProperty("aiostreams.version")
            .orElse(providers.fileContents(rootProject.layout.projectDirectory.file("version.txt")).asText.map(String::trim))
            .get()
        versionCode = providers.gradleProperty("aiostreams.versionCode").map(String::toInt).getOrElse(1)
        val webUrl = providers.gradleProperty("watchgg.webUrl")
            .getOrElse("https://watchgg.online/")
        buildConfigField("String", "WEB_URL", "\"$webUrl\"")
        val feed = providers.gradleProperty("aiostreams.updateFeed")
            .getOrElse("https://github.com/insanesam9/watchgg-android-tv/releases/download")
        buildConfigField("String", "UPDATE_FEED", "\"$feed\"")
        resValue("string", "app_name", "WatchGG")
        val inspectable = providers.gradleProperty("aiostreams.inspectable").getOrElse("false")
        buildConfigField("boolean", "INSPECTABLE", inspectable)
    }

    // One APK per processor: libmpv for all of them would quadruple the download.
    splits {
        abi {
            isEnable = true
            reset()
            include(*shippedAbis.toTypedArray())
            isUniversalApk = false
        }
    }

    signingConfigs {
        create("release") {
            providers.environmentVariable("ANDROID_KEYSTORE").orNull?.let { keystore ->
                storeFile = file(keystore)
                storePassword = providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("ANDROID_KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("ANDROID_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            resValue("string", "app_name", "WatchGG Debug")
            val debugWebUrl = providers.gradleProperty("aiostreams.webUrl")
                .getOrElse("https://watchgg.online/")
            buildConfigField("String", "WEB_URL", "\"$debugWebUrl\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
        }
    }

    buildFeatures {
        buildConfig = true
        resValues = true
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(bundleWebApp, BundleWebApp::output)
    }
}

dependencies {
    implementation(project(":bridge"))
    implementation(project(":playback"))
    implementation(project(":mpv"))
    implementation(project(":exoplayer"))
    implementation(project(":downloads"))
    implementation(libs.androidx.activity)
    implementation(libs.androidx.core)
    implementation(libs.androidx.media3.datasource)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.tvprovider)
    implementation(libs.androidx.webkit)
    implementation(libs.okhttp)
}
