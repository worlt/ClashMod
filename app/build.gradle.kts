plugins {
    kotlin("android")
    kotlin("kapt")
    id("com.android.application")
}

android {
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

dependencies {
    compileOnly(project(":hideapi"))

    implementation(project(":core"))
    implementation(project(":service"))
    implementation(project(":design"))
    implementation(project(":common"))

    implementation(libs.kotlin.coroutine)
    implementation(libs.kotlin.serialization.json)
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.coordinator)
    implementation(libs.androidx.recyclerview)
    implementation(libs.google.material)
    implementation(libs.quickie.bundled)
    implementation(libs.androidx.activity.ktx)
    implementation("org.yaml:snakeyaml:2.4")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}

tasks.getByName("clean", type = Delete::class) {
    delete(file("release"))
}

val attributionAssets = layout.buildDirectory.dir("generated/assets/attribution")
val prepareAttribution by tasks.registering(Sync::class) {
    from(rootProject.files("LICENSE", "NOTICE", "UPSTREAM.md", "PRIVACY_POLICY.md")) {
        into("legal")
    }
    into(attributionAssets)
}

// Use the audited offline snapshot, ignoring stale downloads from earlier builds.
android.sourceSets.getByName("main").assets.apply {
    setSrcDirs(listOf(rootProject.file("rules")))
    srcDir(attributionAssets)
}
tasks.named("preBuild").configure { dependsOn(prepareAttribution) }
