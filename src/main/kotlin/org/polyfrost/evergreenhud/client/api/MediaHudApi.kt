package org.polyfrost.evergreenhud.client.api

import org.polyfrost.evergreenhud.client.hud.media.MediaHud
import org.polyfrost.evergreenhud.client.utils.media.HudMedia
import org.polyfrost.mediasession.MediaFilter
import org.polyfrost.oneconfig.api.hud.v1.HudManager

/** Lets other mods show the same players as the Media Player HUD. PolyPlus looks this up by name. */
object MediaHudApi {
    /** Filter from the Media Player HUD's Sources, or null when that HUD isn't added. */
    @JvmStatic
    val filter: MediaFilter?
        get() = if (HudManager.hasHudOfType(MediaHud::class.java)) HudMedia.filter else null
}
