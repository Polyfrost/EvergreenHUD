package org.polyfrost.evergreenhud.client.hud

//? if > 1.8.9
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket
import net.minecraft.world.entity.player.Player
import org.polyfrost.evergreenhud.client.utils.CachedTextHud
import org.polyfrost.oneconfig.api.config.v1.annotations.Number
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.PacketEvent
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.utils.v1.dsl.mc

class PopComboHud : CachedTextHud(
    title = "Pop Combo",
    category = Category.COMBAT,
    suffix = " pops",
    defaultText = "0",
) {
    @Slider(title = "Max Distance", description = "Only count totem pops of players within this many blocks of you.", min = 4F, max = 64F, step = 1F)
    var maxDistance = 16F

    @Text(title = "No Pop Message")
    var noPopMessage = "0"

    @Number(title = "Minimum Pops to Show", description = "Only show the HUD once your pop combo reaches this many pops. 0 always shows.", min = 0F, max = 100F, subcategory = "Visibility")
    var minPops = 0F

    private var handlers = emptyList<EventHandler<*>>()

    @Volatile
    private var pendingPops = 0

    @Volatile
    private var pendingReset = false

    private var currentPops = 0
        set(value) {
            if (field == value) return
            field = value
            if (value == 0) updateWithText(noPopMessage)
            else updateWithText(value)
        }

    override fun getText(): String? = if (isReal) super.getText() else "3"

    override fun setup() {
        super.setup()

        handlers = listOf(
            eventHandler<TickEvent.Start> {
                val player = mc.player
                if (player == null || player.health <= 0F || pendingReset) {
                    pendingReset = false
                    pendingPops = 0
                    currentPops = 0
                    return@eventHandler
                }
                if (pendingPops > 0) {
                    currentPops += pendingPops
                    pendingPops = 0
                }
            },
            //? if > 1.8.9 {
            eventHandler { (packet): PacketEvent.Receive ->
                if (packet !is ClientboundEntityEventPacket || packet.eventId.toInt() != 35) return@eventHandler
                val self = mc.player ?: return@eventHandler
                val popped = packet.getEntity(mc.level ?: return@eventHandler) as? Player ?: return@eventHandler
                if (popped == self) {
                    pendingReset = true
                } else if (popped.distanceTo(self) <= maxDistance) {
                    pendingPops++
                }
            },
            //?}
        )

        if (isReal) {
            updateWithText(noPopMessage)
            addCallback("noPopMessage") { message: String ->
                if (currentPops == 0) updateWithText(message)
                false
            }
            updateWhenChanged("minPops")
        }
    }

    override fun shouldShow(): Boolean = minPops <= 0F || currentPops >= minPops.toInt()

    override fun remove() {
        super.remove()
        handlers.forEach { it.unregister() }
        handlers = emptyList()
    }
}
