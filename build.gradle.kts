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
}
