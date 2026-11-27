plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "br.com.uemg.prog3.voicelog"
    compileSdk = 36

    defaultConfig {
        applicationId = "br.com.uemg.prog3.voicelog"
        minSdk = 24 // MediaRecorder.pause()/resume() exigem API 24+
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
}

dependencies {

    implementation(libs.appcompat)
    implementation(libs.material)
    // Mantenha aqui a linha de "activity" que já funciona no seu projeto
    // (a declaração direta "androidx.activity:activity:1.9.3" que você usou).
    implementation("androidx.activity:activity:1.9.3")
    implementation(libs.constraintlayout)
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    // NOVA: "passar páginas" do diário
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
