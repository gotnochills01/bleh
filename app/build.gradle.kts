plugins {
    alias(libs.plugins.android.application)
}

fun String.asBuildConfigString(): String = "\"${replace("\\", "\\\\").replace("\"", "\\\"")}\""

val productionApiBaseUrl = providers.gradleProperty("mahilaApiBaseUrl").orNull
    ?: providers.environmentVariable("MAHILA_API_BASE_URL").orNull
    ?: ""
val normalizedProductionApiBaseUrl = productionApiBaseUrl.trim().let {
    if (it.isEmpty() || it.endsWith("/")) it else "$it/"
}
val developmentApiBaseUrl = providers.gradleProperty("mahilaDevApiBaseUrl").orNull
    ?: providers.environmentVariable("MAHILA_DEV_API_BASE_URL").orNull
    ?: "http://127.0.0.1:8080/"
val normalizedDevelopmentApiBaseUrl = developmentApiBaseUrl.trim().let {
    if (it.endsWith("/")) it else "$it/"
}
if (normalizedProductionApiBaseUrl.isNotEmpty()
    && !normalizedProductionApiBaseUrl.matches(Regex("https://[^\\s]+/"))) {
    throw GradleException("MAHILA_API_BASE_URL must be an HTTPS URL ending in a path or host")
}
if (!normalizedDevelopmentApiBaseUrl.matches(Regex("https?://[^\\s]+/"))) {
    throw GradleException("MAHILA_DEV_API_BASE_URL must be an HTTP or HTTPS URL ending in a path or host")
}

android {
    namespace = "com.example.mahila"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.mahila"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BACKEND_BASE_URL", normalizedDevelopmentApiBaseUrl.asBuildConfigString())
        manifestPlaceholders["usesCleartextTraffic"] = "true"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "BACKEND_BASE_URL", normalizedDevelopmentApiBaseUrl.asBuildConfigString())
            manifestPlaceholders["usesCleartextTraffic"] = "true"
        }
        release {
            buildConfigField("String", "BACKEND_BASE_URL", normalizedProductionApiBaseUrl.asBuildConfigString())
            manifestPlaceholders["usesCleartextTraffic"] = "false"
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

tasks.register("verifyProductionApiEndpoint") {
    doLast {
        if (normalizedProductionApiBaseUrl.isEmpty()) {
            throw GradleException("Set MAHILA_API_BASE_URL to the deployed HTTPS API endpoint before building a release APK.")
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn("verifyProductionApiEndpoint")
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.retrofit)
    implementation(libs.converter.gson)
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation("org.osmdroid:osmdroid-android:6.1.20")

    testImplementation(libs.junit)
    testImplementation("androidx.test:core:1.5.0")
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
