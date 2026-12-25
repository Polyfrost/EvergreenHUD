package org.polyfrost.evergreenhud.client.compat

//? if = 1.8.9 {
/*import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack

@JvmDefaultWithoutCompatibility
interface ItemStackCompat {
    val hoverName: Component
        get() = Component.fromLegacy((this as ItemStack).legacyHoverName)
}
*///?}
