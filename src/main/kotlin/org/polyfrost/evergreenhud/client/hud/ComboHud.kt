package org.polyfrost.evergreenhud.client.hud

import org.polyfrost.evergreenhud.client.ServerDamageEntityEvent
import org.polyfrost.evergreenhud.client.utils.CachedTextHud
import org.polyfrost.evergreenhud.client.utils.uniqueEntityId
import org.polyfrost.oneconfig.api.config.v1.annotations.Number
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.utils.v1.dsl.mc

class ComboHud : CachedTextHud(
    title = "Combo",
    category = Category.COMBAT,
    suffix = " hits",
    defaultText = "0",
) {
    @Slider(title = "evergreenhud.combo.discard_time", min = 1F, max = 10F, step = 1F)
    var discardTime = 2F

    @Text(title = "evergreenhud.combo.no_hit_message")
    var noHitMessage = "0"

    @Number(title = "evergreenhud.combo.min_combo", description = "evergreenhud.combo.min_combo.description", min = 0F, max = 100F, subcategory = "evergreenhud.category.visibility")
    var minCombo = 0F

    private var lastHitTime = 0L
    private var lastAttackId = -1
    private var handlers = emptyList<EventHandler<*>>()

    private var currentCombo = 0
        set(value) {
            if (field == value) return
            field = value
            if (value == 0) updateWithText(noHitMessage)
            else updateWithText(value)
        }

    override fun getText(): String? = if (isReal) super.getText() else "4"

    override fun setup() {
        super.setup()

        handlers = listOf(
            eventHandler<TickEvent.Start> {
                if (currentCombo == 0) return@eventHandler
                if (System.currentTimeMillis() - lastHitTime >= discardTime * 1000L) {
                    currentCombo = 0
                    lastAttackId = -1
                }
            },
            eventHandler { (attacker, target): ServerDamageEntityEvent ->
                if (target == mc.player) {
                    currentCombo = 0
                    return@eventHandler
                }

                if (attacker != mc.player) {
                    return@eventHandler
                }

                if (target.uniqueEntityId == lastAttackId) {
                    currentCombo++
                } else {
                    currentCombo = 1
                }

                lastHitTime = System.currentTimeMillis()
                lastAttackId = target.uniqueEntityId
            },
        )

        if (isReal) {
            updateWhenChanged("noHitMessage")
            updateWhenChanged("minCombo")
        }
    }

    override fun showsLive(): Boolean = minCombo <= 0F || currentCombo >= minCombo.toInt()

    override fun remove() {
        super.remove()
        handlers.forEach { it.unregister() }
        handlers = emptyList()
    }
}
