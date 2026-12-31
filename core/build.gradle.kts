import java.util.Properties

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { stream ->
            load(stream)
        }
    }
}

android {
    namespace = "com.catflix.core"
    compileSdk = 36

    defaultConfig {
        minSdk = 26

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")

        buildConfigField("String", "SUBDL_API_KEY", "\"${localProperties.getProperty("SUBDL_API_KEY", "")}\"")
        buildConfigField("String", "TRAKT_CLIENT_ID", "\"${localProperties.getProperty("TRAKT_CLIENT_ID", "QmIq1HpwFO-kRpthCv6rjJAwvcPZqiSiOY85yJWkrjQ")}\"")
        buildConfigField("String", "TRAKT_CLIENT_SECRET", "\"${localProperties.getProperty("TRAKT_CLIENT_SECRET", "")}\"")
        buildConfigField("String", "TRAKT_REDIRECT_URI", "\"${localProperties.getProperty("TRAKT_REDIRECT_URI", "https://deinvis.github.io/catflix/auth/trakt/")}\"")
        buildConfigField("String", "SIMKL_CLIENT_ID", "\"${localProperties.getProperty("SIMKL_CLIENT_ID", "f4ac5a33c07709d4e9bb0ad4c153f347afd14a96e9f3addd27bac8ac97f464e2")}\"")
        buildConfigField("String", "SIMKL_CLIENT_SECRET", "\"${localProperties.getProperty("SIMKL_CLIENT_SECRET", "")}\"")
        buildConfigField("String", "TMDB_API_KEY", "\"${localProperties.getProperty("TMDB_API_KEY", "")}\"")
        buildConfigField("String", "FREEKZ_KEY_TOKEN", "\"${localProperties.getProperty("FREEKZ_KEY_TOKEN", "")}\"")
        buildConfigField("String", "SUPABASE_URL", "\"${localProperties.getProperty("SUPABASE_URL", "")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${localProperties.getProperty("SUPABASE_ANON_KEY", "")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${localProperties.getProperty("GOOGLE_WEB_CLIENT_ID", "190917593659-h4alkgq78tuh2bk50lkb56odoi17rc3p.apps.googleusercontent.com")}\"")
        buildConfigField("String", "STATIC_CATALOG_BASE_URL", "\"${localProperties.getProperty("STATIC_CATALOG_BASE_URL", "https://thearcreactorguy.github.io/Euthopiar-Catalogs")}\"")
        buildConfigField("boolean", "IS_SIDELOAD_BUILD", (localProperties.getProperty("IS_SIDELOAD_BUILD", "true").trim().lowercase() == "true").toString())
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs = listOf("-Xskip-metadata-version-check")
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(2)
        }
    }
}

dependencies {
    api(files("libs/quickjs-kt.jar"))
    compileOnly(files("libs/lib-nuvio-engine-android-0.1.6.aar"))
    testImplementation(files("libs/lib-nuvio-engine-android-0.1.6.aar"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.jsoup)
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.16.1")
    // kxml2 só é necessário no compilador e nos testes de JVM: o Android já
    // traz `org.kxml2.io.KXmlParser` no framework. Empacotar de novo duplica
    // `org.xmlpull.v1` e quebra o R8 no release.
    compileOnly("net.sf.kxml:kxml2:2.3.0")
    testImplementation("net.sf.kxml:kxml2:2.3.0")
    implementation("com.dylibso.chicory:runtime:1.0.0")
    compileOnly(platform(libs.androidx.compose.bom))
    compileOnly("androidx.compose.runtime:runtime")
    testImplementation("junit:junit:4.13.2")
}