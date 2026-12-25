// SPDX-License-Identifier: GPL-3.0-only
import groovy.json.JsonOutput

plugins {
    alias(libs.plugins.fabric.loom)
}

base { archivesName = "veyra" }

repositories {
    maven("https://repo.viaversion.com") {
        name = "ViaVersion"
        content {
            includeGroupAndSubgroups("com.viaversion")
            includeGroup("net.raphimc")
            includeGroupAndSubgroups("net.lenni0451")
        }
    }
}

dependencies {
    minecraft(libs.minecraft)
    implementation(libs.fabric.loader)
    implementation(libs.fabric.api)
    // The launcher installs it next to VEYRA. The player can turn it off.
    compileOnly(libs.viafabricplus.api)
}

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "veyra-test"
        enableGameTests = false
        enableClientGameTests = true
        eula = false
    }
}

dependencies { "gametestRuntimeOnly"(libs.viafabricplus) }

// Without this the title's music would start before the test can turn it off.
tasks.named("deleteGameTestRunDir") {
    val options = layout.buildDirectory.file("run/clientGameTest/options.txt")
    doLast {
        options.get().asFile.apply { parentFile.mkdirs() }.writeText("soundCategory_master:0.0\n")
    }
}

// The game needs to be told about each size of a font. These follow `ui/Type.java` and `ui/Scale.java`; a test checks it.
val fonts = tasks.register("fonts") {
    val folder = layout.buildDirectory.dir("fonts")
    outputs.dir(folder)
    doLast {
        val scales = listOf(0.75, 1.0, 1.5, 2.0, 3.0, 4.0)
        val sizes = mapOf(400 to listOf(13, 15), 600 to listOf(13, 15, 17))
        val into = folder.get().dir("assets/veyra/font").asFile
        into.mkdirs()
        for ((weight, list) in sizes) {
            for (pixels in list.flatMap { size -> scales.map { Math.round(size * it).toInt() } }.toSet()) {
                val providers = listOf("latin", "latin_ext").map {
                    mapOf("type" to "ttf", "file" to "veyra:figtree_${it}_$weight.ttf", "size" to pixels)
                }
                into.resolve("w${weight}_$pixels.json")
                    .writeText(JsonOutput.toJson(mapOf("providers" to providers)))
            }
        }
        // The game's own menus: a single size, as sharp as each scale of the interface allows. See `menu/Skin.java`.
        for (weight in listOf(400, 600)) {
            for (scale in 2..10) {
                val providers = listOf("latin", "latin_ext").map {
                    mapOf(
                        "type" to "ttf",
                        "file" to "veyra:figtree_${it}_$weight.ttf",
                        "size" to 8.5,
                        "oversample" to scale,
                    )
                } + mapOf("type" to "reference", "id" to "minecraft:default")
                into.resolve("menu${weight}_$scale.json")
                    .writeText(JsonOutput.toJson(mapOf("providers" to providers)))
            }
        }
    }
}

sourceSets.main { resources.srcDir(fonts) }

tasks.processResources {
    val version = project.version
    inputs.property("version", version)
    filesMatching("fabric.mod.json") { expand("version" to version) }
}
