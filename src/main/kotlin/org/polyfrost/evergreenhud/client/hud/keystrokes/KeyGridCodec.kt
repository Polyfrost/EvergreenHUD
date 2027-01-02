package org.polyfrost.evergreenhud.client.hud.keystrokes

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import org.polyfrost.oneconfig.utils.v1.JsonUtils
import org.slf4j.LoggerFactory

private const val FORMAT_VERSION = 1

/** Stores a layout as JSON so it fits in one config value. Only a custom key keeps its bind, and unreadable data falls back to the default layout. */
object KeyGridCodec {
    private val LOGGER = LoggerFactory.getLogger("EvergreenHUD/Keystrokes")

    fun defaultRows(): List<GridRow> = LegacyLayout.rows(
        MODE_NORMAL,
        arrayOf(ROW_MOVEMENT, ROW_SPACEBAR, ROW_MOUSE),
        defaultBind(),
        "",
        DEFAULT_KEY_SIZE,
        DEFAULT_KEY_SIZE,
        CPS_NONE,
    )

    fun encode(rows: List<GridRow>): String {
        val root = JsonObject()
        root.addProperty("version", FORMAT_VERSION)
        root.add("rows", JsonArray().also { array ->
            for (row in rows) array.add(JsonObject().also { json ->
                json.addProperty("align", row.align.id())
                if (row.static) {
                    json.addProperty("static", true)
                    json.addProperty("width", row.width)
                }
                json.add("keys", JsonArray().also { keys -> row.keys.forEach { keys.add(encodeKey(it)) } })
            })
        })
        return root.toString()
    }

    fun decode(data: String): List<GridRow> {
        if (data.isBlank()) return defaultRows()
        return try {
            val root = JsonUtils.parse(data).asJsonObject
            root.getAsJsonArray("rows")?.map { element ->
                val json = element.asJsonObject
                GridRow(
                    json.getAsJsonArray("keys")?.mapNotNull { decodeKey(it.asJsonObject) }.orEmpty(),
                    enumOf<RowAlign>(json.get("align")?.asString) ?: RowAlign.CENTER,
                ).also {
                    it.static = json.get("static")?.asBoolean ?: false
                    it.width = json.get("width")?.asFloat ?: DEFAULT_ROW_WIDTH
                }
            } ?: defaultRows()
        } catch (e: Exception) {
            LOGGER.error("Failed to read the keystrokes layout, it will be reset", e)
            defaultRows()
        }
    }

    private fun encodeKey(key: GridKey): JsonObject = JsonObject().also { json ->
        json.addProperty("preset", key.preset.id())
        json.addProperty("label", key.label)
        json.addProperty("width", key.width)
        json.addProperty("height", key.height)
        json.addProperty("fill", key.fill)
        json.addProperty("bar", key.bar)
        json.addProperty("cps", key.cps)
        if (key.preset == KeyPreset.CUSTOM) json.add("bind", JsonObject().also { bind ->
            bind.add("keys", JsonArray().also { array -> key.bind.keyCodes?.forEach { array.add(it) } })
            bind.add("mouse", JsonArray().also { array -> key.bind.mouseBtns?.forEach { array.add(it) } })
            bind.addProperty("mods", key.bind.mods.toInt())
        })
    }

    private fun decodeKey(json: JsonObject): GridKey? {
        val preset = enumOf<KeyPreset>(json.get("preset")?.asString) ?: return null
        return GridKey.of(
            preset,
            fill = json.get("fill")?.asBoolean ?: false,
            bar = json.get("bar")?.asBoolean ?: false,
            width = json.get("width")?.asFloat ?: DEFAULT_KEY_SIZE,
            height = json.get("height")?.asFloat ?: DEFAULT_KEY_SIZE,
            cps = json.get("cps")?.asInt ?: CPS_NONE,
        ).also { key ->
            key.label = json.get("label")?.asString ?: ""
            json.getAsJsonObject("bind")?.let { bind ->
                fun ints(name: String) = bind.getAsJsonArray(name)?.map { it.asInt }?.toIntArray() ?: IntArray(0)
                key.bind = defaultBind().copyWith(ints("keys"), ints("mouse"), (bind.get("mods")?.asInt ?: 0).toByte())
            }
        }
    }

    private fun Enum<*>.id() = name.lowercase()

    private inline fun <reified E : Enum<E>> enumOf(id: String?): E? = enumValues<E>().firstOrNull { it.name.equals(id, ignoreCase = true) }
}
