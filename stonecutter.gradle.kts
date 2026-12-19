plugins {
    id("dev.kikugie.stonecutter")
    id("org.polyfrost.mod.root")
}

stonecutter active "26.4-fabric" /* [SC] DO NOT EDIT */

polyfrost {
    replacements {
        legacyNames()
    }
    format { ratchetFrom = "origin/oneconfig" }
}

stonecutter parameters {
    replacements {
        // OneConfig's stand-in, except where vanilla's own component is imported under an alias
        string(eval(current.version, "= 1.8.9")) {
            replace(
                "import net.minecraft.network.chat.Component\n",
                "import org.polyfrost.oneconfig.internal.legacy.chat.Component\n",
            )
            replace(
                "import net.minecraft.network.chat.Component;",
                "import org.polyfrost.oneconfig.internal.legacy.chat.Component;",
            )
        }

        string(current.parsed < "26.3") {
            replace("com.mojang.renderpearl.api.buffers", "com.mojang.blaze3d.buffers")
            replace("com.mojang.renderpearl.api.textures", "com.mojang.blaze3d.textures")
            replace("com.mojang.renderpearl.api.GpuFormat", "com.mojang.blaze3d.GpuFormat")
        }
    }
}
