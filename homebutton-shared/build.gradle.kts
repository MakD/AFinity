import com.android.build.api.dsl.LibraryExtension

plugins { alias(libs.plugins.android.library) }

configure<LibraryExtension> {
    namespace = "com.makd.afinity.homebutton.shared"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig { minSdk = 34 }

    buildTypes { create("nightly") { initWith(getByName("release")) } }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies { testImplementation(libs.junit) }
