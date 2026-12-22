import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

plugins { alias(libs.plugins.android.application) }

val helperVersionName = project.property("homebutton.versionName") as String
val helperVersionCode = project.property("homebutton.versionCode") as String

base { archivesName.set("afinity-home-button-v${helperVersionName}") }

configure<ApplicationExtension> {
    namespace = "com.makd.afinity.homebutton"
    compileSdk = 37
    compileSdkMinor = 2

    val keyPropertiesFile = rootProject.file("key.properties")
    val hasReleaseKeystore = keyPropertiesFile.exists()

    signingConfigs {
        create("release") {
            if (hasReleaseKeystore) {
                val keyProperties = Properties().apply { load(keyPropertiesFile.inputStream()) }
                storeFile = file(keyProperties["storeFile"] as String)
                storePassword = keyProperties["storePassword"] as String
                keyAlias = keyProperties["keyAlias"] as String
                keyPassword = keyProperties["keyPassword"] as String
            }
        }
    }

    defaultConfig {
        applicationId = "com.makd.afinity.homebutton"
        minSdk = 30
        targetSdk = 37
        versionCode = helperVersionCode.toInt()
        versionName = helperVersionName
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig =
                if (hasReleaseKeystore) signingConfigs.getByName("release")
                else signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint { fatal += "NewApi" }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":homebutton-shared"))
    implementation(libs.kotlinx.coroutines.android)
}
