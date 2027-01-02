plugins { id("com.android.application") }

android {
    namespace = "local.leaf"
    compileSdk = 35
    buildToolsVersion = "35.0.0"
    defaultConfig {
        applicationId = providers.gradleProperty("leveApplicationId").get()
        minSdk = 26
        targetSdk = 35
        versionCode = 22
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    val fullAbi = providers.gradleProperty("fullAbi").getOrElse("arm64-v8a")
    require(fullAbi in setOf("arm64-v8a", "x86_64")) { "Unsupported Full ABI: $fullAbi" }
    flavorDimensions += "edition"
    productFlavors {
        create("lite") { dimension = "edition" }
        create("full") {
            dimension = "edition"
            ndk { abiFilters += fullAbi }
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    testOptions.managedDevices.devices {
        for (level in listOf(26, 31, 35)) {
            create<com.android.build.api.dsl.ManagedVirtualDevice>("pixelApi$level") {
                device = "Pixel 2"
                apiLevel = level
                systemImageSource = "aosp"
            }
        }
    }
    testOptions.unitTests.all {
        it.workingDir = file("src/main")
        it.enableAssertions = true
        it.maxHeapSize = "768m"
        it.systemProperty("file.encoding", "UTF-8")
    }
}

dependencies {
    add("fullImplementation", files("libs/onnxruntime-android-1.22.0.aar"))
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
