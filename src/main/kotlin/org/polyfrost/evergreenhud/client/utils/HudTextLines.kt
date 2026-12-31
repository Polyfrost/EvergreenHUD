package org.polyfrost.evergreenhud.client.utils

import org.polyfrost.compose.render.FontManager
import org.polyfrost.compose.render.PolyFont
import org.polyfrost.oneconfig.api.hud.v1.Hud
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

fun Hud.applyCase(text: String, caseType: Int = this.caseType): String = when (caseType) {
    1 -> text.uppercase()
    2 -> text.lowercase()
    else -> text
}

private val STYLE_RESET = Regex("§[0-9a-fA-FrR]|\\R")

/** The § codes for this HUD's bold, italic and underline, which the Minecraft font has no separate faces for */
fun Hud.mcStyleCodes(): String = buildString(6) {
    if (textBold) append("§l")
    if (textItalic) append("§o")
    if (textUnderline) append("§n")
}

/** [text] in this HUD's bold, italic and underline, for drawing and measuring it in the Minecraft font */
fun Hud.mcStyled(text: String): String = withMcStyle(text, mcStyleCodes())

// a color code or a new line turns the style off, so it is repeated after each one
internal fun withMcStyle(text: String, codes: String): String =
    if (codes.isEmpty() || text.isEmpty()) text else codes + STYLE_RESET.replace(text) { it.value + codes }

private const val FALLBACK_CAP_HEIGHT = 0.7f

private val capHeightRatios = ConcurrentHashMap<String, Float>()

val PolyFont.capHeight: Float
    get() = size * capHeightRatios.getOrPut(name) { FontManager.fontData(name)?.let(::readCapHeightRatio) ?: FALLBACK_CAP_HEIGHT }

private fun readCapHeightRatio(data: ByteArray): Float? = runCatching {
    val buf = ByteBuffer.wrap(data)
    var head = -1
    var os2 = -1
    for (i in 0 until (buf.getShort(4).toInt() and 0xFFFF)) {
        val record = 12 + i * 16
        when (String(data, record, 4, Charsets.US_ASCII)) {
            "head" -> head = buf.getInt(record + 8)
            "OS/2" -> os2 = buf.getInt(record + 8)
        }
    }
    if (head < 0 || os2 < 0 || (buf.getShort(os2).toInt() and 0xFFFF) < 2) return null
    val unitsPerEm = buf.getShort(head + 18).toInt() and 0xFFFF
    val capHeight = buf.getShort(os2 + 88).toInt()
    if (unitsPerEm == 0 || capHeight <= 0) null else capHeight.toFloat() / unitsPerEm
}.getOrNull()
