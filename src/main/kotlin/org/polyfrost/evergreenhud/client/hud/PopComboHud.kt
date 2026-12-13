package org.polyfrost.evergreenhud.client.hud

//? if > 1.8.9
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import org.polyfrost.evergreenhud.client.ServerDamageEntityEvent
import org.polyfrost.evergreenhud.client.utils.CachedTextHud
import org.polyfrost.evergreenhud.client.utils.uniqueEntityId
import org.polyfrost.oneconfig.api.config.v1.annotations.Number
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.PacketEvent
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.event.v1.invoke.EventHandler
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import java.util.concurrent.ConcurrentLinkedQueue

class PopComboHud : CachedTextHud(
    title = "Pop Combo",
    category = Category.COMBAT,
    suffix = " pops",
    defaultText = "0",
) {
    @Slider(title = "Discard Time", description = "Reset the combo when you have not hit or popped your target for this many seconds.", min = 1F, max = 30F, step = 1F)
    var discardTime = 10F

    @Text(title = "No Pop Message")
    var noPopMessage = "0"

    @Number(title = "Minimum Pops to Show", description = "Only show the HUD once your pop combo reaches this many pops. 0 always shows.", min = 0F, max = 100F, subcategory = "Visibility")
    var minPops = 0F

    private var handlers = emptyList<EventHandler<*>>()

    // Hits and pops arrive off the client thread; they are applied on the client tick in arrival order.
    private val pending = ConcurrentLinkedQueue<() -> Unit>()

    private var targetId = -1
    private var lastActivityTime = 0L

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
                if (mc.player.let { it == null || it.health <= 0F }) {
                    pending.clear()
                    reset()
                    return@eventHandler
                }
                while (true) (pending.poll() ?: break).invoke()
                if (targetId != -1 && System.currentTimeMillis() - lastActivityTime >= discardTime * 1000L) {
                    reset()
                }
            },
            eventHandler { (attacker, target): ServerDamageEntityEvent ->
                if (attacker != mc.player || target !is Player || target == attacker) return@eventHandler
                val id = target.uniqueEntityId
                val time = System.currentTimeMillis()
                pending.add { onTargetHit(id, time) }
            },
            //? if > 1.8.9 {
            eventHandler { (packet): PacketEvent.Receive ->
                if (packet !is ClientboundEntityEventPacket || packet.eventId.toInt() != 35) return@eventHandler
                val time = System.currentTimeMillis()
                pending.add { mc.level?.let(packet::getEntity)?.let { onPop(it, time) } }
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

    private fun onTargetHit(id: Int, time: Long) {
        if (id != targetId) {
            currentPops = 0
            targetId = id
        }
        lastActivityTime = time
    }

    private fun onPop(entity: Entity, time: Long) {
        if (entity == mc.player) {
            reset()
        } else if (targetId != -1 && entity.uniqueEntityId == targetId) {
            currentPops++
            lastActivityTime = time
        }
    }

    private fun reset() {
        currentPops = 0
        targetId = -1
    }

    override fun shouldShow(): Boolean = minPops <= 0F || currentPops >= minPops.toInt()

    override fun remove() {
        super.remove()
        handlers.forEach { it.unregister() }
        handlers = emptyList()
    }
}
