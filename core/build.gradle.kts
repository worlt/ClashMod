import groovy.json.JsonOutput
import android.databinding.tool.ext.capitalizeUS
import com.github.kr328.golang.GolangBuildTask
import com.github.kr328.golang.GolangPlugin

plugins {
    kotlin("android")
    id("com.android.library")
    id("kotlinx-serialization")
    id("golang-android")
}

val golangSource = file("src/main/golang/native")

golang {
    sourceSets {
        create("alpha") {
            tags.set(listOf("foss","with_gvisor","cmfa"))
            srcDir.set(file("src/foss/golang"))
        }
        create("meta") {
            tags.set(listOf("foss","with_gvisor","cmfa"))
            srcDir.set(file("src/foss/golang"))
        }
        all {
            fileName.set("libclash.so")
            packageName.set("cfa/native")
        }
    }
}

android {
    productFlavors {
        all {
            externalNativeBuild {
                cmake {
                    arguments("-DGO_SOURCE:STRING=${golangSource}")
                    arguments("-DGO_OUTPUT:STRING=${GolangPlugin.outputDirOf(project, null, null)}")
                    arguments("-DFLAVOR_NAME:STRING=$name")
                }
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }
}

dependencies {
    implementation(project(":common"))

    implementation(libs.androidx.core)
    implementation(libs.kotlin.coroutine)
    implementation(libs.kotlin.serialization.json)
}

// Leave the pinned Mihomo submodule untouched. Stop on upstream changes to the
// read sites instead of silently shipping a core that downloads missing files.
val geoOverlayDir = layout.buildDirectory.dir("generated/geo-overlay")
val mihomoRoot = file("src/foss/golang/clash")
val prepareGeoOverlay by tasks.registering {
    val sources = listOf("component/geodata/init.go", "rules/bundle/bundle.go", "component/resource/fetcher.go")
    inputs.files(sources.map { mihomoRoot.resolve(it) })
    outputs.dir(geoOverlayDir)
    doLast {
        val output = geoOverlayDir.get().asFile.apply { mkdirs() }
        fun String.insertBefore(anchor: String, addition: String): String {
            check(contains(anchor) && indexOf(anchor) == lastIndexOf(anchor)) {
                "Review Mihomo Geo overlay at $anchor"
            }
            return replace(anchor, addition + anchor)
        }
        val replacements = sources.associate { relative ->
            val source = mihomoRoot.resolve(relative)
            val generated = output.resolve(source.name)
            var text = source.readText().replace("\r\n", "\n")
                .insertBefore("import (\n", "import \"cfa/native/geoassets\"\n\n")
            when (source.name) {
                "init.go" -> {
                    for ((method, asset) in mapOf("GeoSite" to "geosite.dat", "MMDB" to "geoip.metadb", "ASN" to "ASN.mmdb")) {
                        text = text.insertBefore("\tif _, err := os.Stat(C.Path.$method()); os.IsNotExist(err) {",
                            "\tif err := geoassets.Ensure(C.Path.$method(), \"$asset\"); err != nil { return err }\n")
                    }
                }
                "bundle.go" -> text = text.insertBefore("\tr, err := sevenzip.OpenReader(C.Path.BundleMRS())",
                    "\tif err := geoassets.Ensure(C.Path.BundleMRS(), \"BundleMRS.7z\"); err != nil { return nil, err }\n")
                "fetcher.go" -> text = text.insertBefore("\t\t\tlog.Warnln(\"[Provider] %s read bundle file error: %s\", f.Name(), fErr.Error())",
                    "\t\t\tif fErr == geoassets.ErrUnavailable { return lo.Empty[V](), fErr }\n")
            }
            generated.writeText(text)
            source.absolutePath to generated.absolutePath
        }
        output.resolve("overlay.json").writeText(JsonOutput.toJson(mapOf("Replace" to replacements)))
    }
}

afterEvaluate {
    tasks.withType(GolangBuildTask::class.java).forEach { task ->
        task.inputs.dir(golangSource)
        task.dependsOn(prepareGeoOverlay)
        task.inputs.dir(geoOverlayDir)
        val args = task.args.orEmpty().toMutableList()
        check(args.firstOrNull() == "build") { "Unexpected Go build command" }
        args.add(1, "-overlay=${geoOverlayDir.get().file("overlay.json").asFile.absolutePath}")
        task.setArgs(args)
    }
}

val abis = listOf("arm64-v8a" to "Arm64V8a", "armeabi-v7a" to "ArmeabiV7a", "x86" to "X86", "x86_64" to "X8664")

androidComponents.onVariants { variant ->
    val cmakeName = if (variant.buildType == "debug") "Debug" else "RelWithDebInfo"

    abis.forEach { (abi, goAbi) ->
        tasks.configureEach {
            if (name.startsWith("buildCMake$cmakeName[$abi]")) {
                dependsOn("externalGolangBuild${variant.name.capitalizeUS()}$goAbi")
                println("Set up dependency: $name -> externalGolangBuild${variant.name.capitalizeUS()}$goAbi")
            }
        }
    }
}