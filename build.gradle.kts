plugins {
    id("org.polyfrost.mod")
    kotlin("jvm")
    kotlin("plugin.compose")
}

polyfrost {
    oneconfig()
    modJson {
        property("polycompose_version", prop("deps.polycompose"))
        onlyOn("ornithe") {
            accessWidener()
            depends("osl-core", ">=0.10.0")
            depends("osl-resource-loader", ">=0.8.0")
        }
    }
}

dependencies {
    // OneConfig brings an older PolyCompose
    modImplementation("org.polyfrost:polycompose-${sc.current.project}:${polyfrost.prop("deps.polycompose")}")
    implementation(include("org.polyfrost:MediaSession:${polyfrost.prop("deps.mediasession")}") { isTransitive = false })

    // in dev runs too, so MixinTest and prodSmokeTest apply the Mend Bottles hooks to the real mod
    polyfrost.propOrNull("deps.ukus_armor_hud")?.let {
        for (mod in listOf("ukus-armor-hud:$it", "ukulib:${polyfrost.prop("deps.ukulib")}")) {
            "modCompileOnly"("maven.modrinth:$mod")
            "modLocalRuntime"("maven.modrinth:$mod")
        }
        // Loom drops the copy bundled in Ukulib when it remaps the mod
        if (sc.current.parsed < "26.1") runtimeOnly("com.moandjiezana.toml:toml4j:0.7.2") { isTransitive = false }
    }
}
