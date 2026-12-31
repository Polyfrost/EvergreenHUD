package org.polyfrost.evergreenhud.client.hud

import org.polyfrost.evergreenhud.client.ServerChangedEvent
import org.polyfrost.evergreenhud.client.utils.CachedTextHud
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.utils.v1.dsl.mc

class ServerAddressHud : CachedTextHud(
    id = "server_ip.json",
    title = "Server Address",
    category = Category.INFO,
    prefix = "IP: ",
) {
    @Switch(title = "evergreenhud.server_address.show_in_single_player")
    var showInSinglePlayer = true

    @Text(title = "evergreenhud.server_address.no_server_text")
    var noServerText = "127.0.0.1"

    override val defaultText: String by ::noServerText

    private var handler: EventHandler<*>? = null

    override fun setup() {
        super.setup()
        if (!isReal) {
            updateWithText(EXAMPLE_ADDRESS)
            return
        }

        handler = eventHandler { (ip, _, _): ServerChangedEvent ->
            applyServer(ip)
        }

        applyServer(mc.currentServer?.ip)

        updateWhenChanged("showInSinglePlayer")
        updateWhenChanged("noServerText")
    }

    override fun remove() {
        super.remove()
        handler?.unregister()
        handler = null
    }

    private fun applyServer(ip: String?) {
        updateWithText(ip)
    }

    override fun showsLive(): Boolean = showInSinglePlayer || !mc.hasSingleplayerServer()

    override fun getText(): String? = if (isReal) super.getText() else EXAMPLE_ADDRESS

    private companion object {
        private const val EXAMPLE_ADDRESS = "polyfrost.org"
    }
}
