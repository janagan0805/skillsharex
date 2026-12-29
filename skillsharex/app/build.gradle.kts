import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) {
        f.inputStream().use { load(it) }
    }
}

fun normalizeBaseUrl(raw: String): String {
    val trimmed = raw.trim()
    return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
}

val debugApiBaseUrl = normalizeBaseUrl(
    (project.findProperty("API_BASE_URL_DEBUG") as String?)
        ?: System.getenv("API_BASE_URL_DEBUG")
        ?: localProps.getProperty("API_BASE_URL_DEBUG")
        ?: "http://10.0.2.2/skillsharex_backend/"
)

val releaseApiBaseUrlRaw = (project.findProperty("API_BASE_URL_RELEASE") as String?)
    ?: System.getenv("API_BASE_URL_RELEASE")
    ?: localProps.getProperty("API_BASE_URL_RELEASE")
    ?: "https://invalid.example/skillsharex_backend/"

val releaseApiBaseUrl = normalizeBaseUrl(releaseApiBaseUrlRaw)
require(releaseApiBaseUrl.startsWith("https://")) {
    "VULN-003 guard: API_BASE_URL_RELEASE must use HTTPS (got: $releaseApiBaseUrl)"
}
require(
    !Regex("""^https://(localhost|127\.|10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)""").containsMatchIn(releaseApiBaseUrl)
) {
    "VULN-003 guard: API_BASE_URL_RELEASE must not point to a LAN or loopback address"
}

android {
    namespace = "com.example.skillsharex"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.skillsharex"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$debugApiBaseUrl\"")
        }
        release {
            isMinifyEnabled = false
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.coil.compose)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.logging)
    implementation(libs.coroutines.android)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.6")
    implementation(libs.androidx.compose.ui.text)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.compose.runtime)
    implementation("androidx.multidex:multidex:2.0.1")

    // androidx.compose.material3:material3 for chatbot ui
    implementation("io.ktor:ktor-client-core:2.3.7")
    implementation("io.ktor:ktor-client-okhttp:2.3.7")
    implementation("io.ktor:ktor-client-content-negotiation:2.3.7")
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.7")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.2")
    implementation("androidx.compose.runtime:runtime-livedata:1.6.8")
    implementation(libs.accompanist.swiperefresh)


    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303")
        androidTestImplementation(libs.androidx.junit)
        androidTestImplementation(libs.androidx.espresso.core)
        androidTestImplementation(platform(libs.androidx.compose.bom))
        androidTestImplementation(libs.androidx.compose.ui.test.junit4)
        debugImplementation(libs.androidx.compose.ui.tooling)
        debugImplementation(libs.androidx.compose.ui.test.manifest)
    }
