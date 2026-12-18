plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.lagradost.api"
    compileSdk = 35

    defaultConfig {
        minSdk = 24
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


    lint {
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // Interface default methods + DefaultImpls bridges, so plugin bytecode
        // compiled against CloudStream resolves either calling convention.
        freeCompilerArgs.add("-Xjvm-default=all-compatibility")
        freeCompilerArgs.add("-opt-in=kotlinx.serialization.ExperimentalSerializationApi")
        freeCompilerArgs.add("-opt-in=com.lagradost.cloudstream3.InternalAPI")
        freeCompilerArgs.add("-opt-in=com.lagradost.cloudstream3.Prerelease")
    }
}

dependencies {
    api(libs.okhttp)
    api(libs.coroutines.android)
    api(libs.serialization.json)
    api(libs.jsoup)

    implementation(libs.androidx.annotation)
    implementation(libs.jackson.kotlin)
    implementation(libs.datetime)
    implementation(libs.ktor.http)
    implementation(libs.nicehttp)
    implementation(libs.rhino)
    implementation(libs.kotlin.reflect)
    implementation(libs.newpipe)
}
