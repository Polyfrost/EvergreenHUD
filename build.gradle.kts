plugins {
    id("org.polyfrost.mod")
    kotlin("jvm")
    kotlin("plugin.compose")
}

polyfrost {
    oneconfig()
    modJson {
        property("polycompose_version", prop("deps.polycompose"))
        onlyOn("ornithe") { accessWidener() }
    }
}

// unobfuscated versions have nothing to remap, and already come with modTestRuntimeOnly
if (sc.current.parsed < "26.1") loom.createRemapConfigurations(sourceSets.test.get())

dependencies {
    implementation(include("org.polyfrost:MediaSession:${polyfrost.prop("deps.mediasession")}") { isTransitive = false })

    // on the test classpath so MixinTest applies the Mend Bottles hooks to the real mod
    polyfrost.propOrNull("deps.ukus_armor_hud")?.let {
        for (mod in listOf("ukus-armor-hud:$it", "ukulib:${polyfrost.prop("deps.ukulib")}")) {
            "modCompileOnly"("maven.modrinth:$mod")
            "modTestRuntimeOnly"("maven.modrinth:$mod")
        }
    }
}
