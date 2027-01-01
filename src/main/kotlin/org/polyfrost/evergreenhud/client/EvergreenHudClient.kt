@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.evergreenhud.client

import net.fabricmc.api.ClientModInitializer
import net.minecraft.core.BlockPos
//? if > 1.8.9 {
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket
//?} else
//import net.minecraft.network.protocol.game.ClientboundEntityEventPacket
//? if > 1.8.9
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.Entity
//? if > 1.8.9 {
import net.minecraft.world.level.block.BedBlock
import net.minecraft.world.level.block.state.properties.BedPart
import net.minecraft.world.phys.BlockHitResult
//?}
import org.polyfrost.evergreenhud.client.config.GlobalConfig
import org.polyfrost.evergreenhud.client.hooks.KeyframeSync
import org.polyfrost.evergreenhud.client.hooks.EnderChestTracker
import org.polyfrost.evergreenhud.client.hooks.PlayerPreviewOffscreen
import org.polyfrost.evergreenhud.client.hud.ArmorHud
import org.polyfrost.evergreenhud.client.hud.BiomeHud
import org.polyfrost.evergreenhud.client.hud.BlockAboveHud
import org.polyfrost.evergreenhud.client.hud.CCounterHud
import org.polyfrost.evergreenhud.client.hud.ComboHud
import org.polyfrost.evergreenhud.client.hud.CpsHud
import org.polyfrost.evergreenhud.client.hud.CustomImageHud
import org.polyfrost.evergreenhud.client.hud.CustomTextHud
import org.polyfrost.evergreenhud.client.hud.DayHud
import org.polyfrost.evergreenhud.client.hud.EntityCounterHud
import org.polyfrost.evergreenhud.client.hud.FacingHud
import org.polyfrost.evergreenhud.client.hud.FpsHud
import org.polyfrost.evergreenhud.client.hud.InGameTimeHud
import org.polyfrost.evergreenhud.client.hud.InventoryHud
import org.polyfrost.evergreenhud.client.hud.ItemCounterHud
import org.polyfrost.evergreenhud.client.hud.ItemTrackerHud
import org.polyfrost.evergreenhud.client.hud.LoreHud
import org.polyfrost.evergreenhud.client.hud.MemoryHud
import org.polyfrost.evergreenhud.client.hud.PingHud
import org.polyfrost.evergreenhud.client.hud.PlaceCountHud
import org.polyfrost.evergreenhud.client.hud.PlayTimeHud
import org.polyfrost.evergreenhud.client.hud.PlayerHeadHud
import org.polyfrost.evergreenhud.client.hud.PlayerPreviewHud
import org.polyfrost.evergreenhud.client.hud.PopComboHud
import org.polyfrost.evergreenhud.client.hud.PositionHud
import org.polyfrost.evergreenhud.client.hud.ReachHud
import org.polyfrost.evergreenhud.client.hud.ResourcePackHud
import org.polyfrost.evergreenhud.client.hud.SaturationHud
import org.polyfrost.evergreenhud.client.hud.ServerAddressHud
import org.polyfrost.evergreenhud.client.hud.ShaderHud
import org.polyfrost.evergreenhud.client.hud.SocialStatsHud
import org.polyfrost.evergreenhud.client.hud.SpeedHud
import org.polyfrost.evergreenhud.client.hud.TpsHud
import org.polyfrost.evergreenhud.client.hud.WeatherHud
import org.polyfrost.evergreenhud.client.hud.item.VanillaTextures
import org.polyfrost.evergreenhud.client.hud.battery.BatteryHud
import org.polyfrost.evergreenhud.client.utils.battery.Battery
import org.polyfrost.evergreenhud.client.hud.clock.ClockHud
import org.polyfrost.evergreenhud.client.hud.clock.DigitalClockHud
import org.polyfrost.evergreenhud.client.hud.direction.DirectionHud
import org.polyfrost.evergreenhud.client.hud.keystrokes.KeystrokesHud
import org.polyfrost.evergreenhud.client.hud.media.LyricsHud
import org.polyfrost.evergreenhud.client.hud.media.MediaHud
import org.polyfrost.evergreenhud.client.hud.mouse.MouseStrokesHud
import org.polyfrost.evergreenhud.client.hud.mouse.MouseTurnTracker
import org.polyfrost.evergreenhud.client.hud.potion.PotionEffectsHud
import org.polyfrost.evergreenhud.client.hud.shape.ShapeHud
import org.polyfrost.evergreenhud.client.utils.FrameTimeHelper
import org.polyfrost.evergreenhud.client.utils.shaders.ShaderMod
import org.polyfrost.evergreenhud.client.utils.SaturationTracker
import org.polyfrost.evergreenhud.client.utils.settledAttackHandler
import org.polyfrost.evergreenhud.client.utils.uniqueEntityId
import org.polyfrost.mediasession.MediaService
import org.polyfrost.oneconfig.api.event.v1.EventManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.AttackEntityEvent
import org.polyfrost.oneconfig.api.event.v1.events.PacketEvent
//? if > 1.8.9
import org.polyfrost.oneconfig.api.event.v1.events.PlayerInteractEvent
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.TextHud
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.utils.v1.dsl.mc
import java.lang.ref.WeakReference
//? if > 1.8.9
import java.util.concurrent.ConcurrentHashMap

object EvergreenHudClient : ClientModInitializer {
    override fun onInitializeClient() {
        FrameTimeHelper.initialize()
        PlayerPreviewOffscreen.initialize()
        VanillaTextures.initialize()
        EnderChestTracker.initialize()
        SaturationTracker.initialize()
        MouseTurnTracker.initialize()
        KeyframeSync.initialize()
        GlobalConfig.preload()

        val huds = listOf<() -> Hud>(
            ::ArmorHud,
            ::BiomeHud, ::BlockAboveHud, ::CCounterHud,
            ::ClockHud, ::DigitalClockHud, ::ComboHud, ::CpsHud,
            ::CustomImageHud, ::CustomTextHud,
            ::DayHud, ::DirectionHud, ::EntityCounterHud, ::FacingHud, ::FpsHud,
            ::InGameTimeHud, ::InventoryHud, ::ItemCounterHud, ::ItemTrackerHud,
            ::KeystrokesHud,
            ::LoreHud, ::MemoryHud, ::MouseStrokesHud,
            ::PingHud, ::PlaceCountHud, ::PlayerHeadHud, ::PlayerPreviewHud,
            ::PlayTimeHud, ::PositionHud, ::PotionEffectsHud, ::ReachHud,
            ::ResourcePackHud, ::SaturationHud, ::ServerAddressHud,
            ::ShapeHud, ::SocialStatsHud, ::SpeedHud, ::TpsHud, ::WeatherHud,
        )

        huds.forEach { register(it) }
        //? if > 1.8.9
        register(::PopComboHud)

        register(::BatteryHud) { Battery.isSupported() }
        register(::MediaHud) { MediaService.isSupported() }
        register(::LyricsHud) { MediaService.isSupported() }
        register(::ShaderHud) { ShaderMod.isSupported() }

        registerBlockPositionChangedEvent()
        registerServerDamageEntityEvent()
    }

    private fun register(factory: () -> Hud, supported: () -> Boolean = { true }) {
        HudManager.registerLater(GlobalConfig.id, GlobalConfig.iconPath, supported) {
            factory().also { if (it is TextHud) it.staticWidth = false }
        }
    }

    private fun registerBlockPositionChangedEvent() {
        var lastPos = BlockPos.ZERO
        eventHandler { _: TickEvent.End ->
            val player = mc.player ?: return@eventHandler
            val pos = player.blockPosition()
            if (pos != lastPos) {
                lastPos = pos
                EventManager.INSTANCE.post(BlockPositionChangedEvent(pos))
            }
        }
    }

    private const val ATTACK_CORRELATION_WINDOW_MS = 1000L

    private const val DUPLICATE_HURT_WINDOW_MS = 50L

    @Volatile
    private var lastAttacker: WeakReference<Entity>? = null

    @Volatile
    private var lastTargetId = -1

    @Volatile
    private var lastAttackTime = 0L

    private fun registerServerDamageEntityEvent() {
        settledAttackHandler { event: AttackEntityEvent ->
            if (event.cancelled || mc.player?.isSpectator == true) return@settledAttackHandler
            val target = event.getTarget<Any>() as? Entity ?: return@settledAttackHandler
            lastAttacker = (event.getPlayer<Any>() as? Entity)?.let(::WeakReference)
            lastTargetId = target.uniqueEntityId
            lastAttackTime = System.currentTimeMillis()
        }

        //? if > 1.8.9 {
        eventHandler { event: PlayerInteractEvent ->
            if (event.cancelled || event.action != PlayerInteractEvent.Action.RIGHT || event.type != PlayerInteractEvent.Type.BLOCK) return@eventHandler
            val hit = mc.hitResult as? BlockHitResult ?: return@eventHandler
            val now = System.currentTimeMillis()
            usedBlocks.values.removeIf { now - it > ATTACK_CORRELATION_WINDOW_MS }
            usedBlocks[explosionPos(hit.blockPos)] = now
        }
        //?}

        eventHandler { (packet): PacketEvent.Receive ->
            //? if > 1.8.9 {
            when (packet) {
                is ClientboundDamageEventPacket -> postServerDamage(packet.entityId, causeId(packet))
                is ClientboundHurtAnimationPacket -> postServerDamage(packet.id, causeId = -1)
            }
            //?} else {
            /*if (packet is ClientboundEntityEventPacket && packet.event.toInt() == 2) {
                val target = packet.getEntity(mc.level ?: return@eventHandler) ?: return@eventHandler
                postServerDamage(target.uniqueEntityId, causeId = -1)
            }
            *///?}
        }
    }

    //? if > 1.8.9 {
    private val usedBlocks = ConcurrentHashMap<BlockPos, Long>()

    /** Beds explode at their head whichever half was used */
    private fun explosionPos(pos: BlockPos): BlockPos {
        val state = mc.level?.getBlockState(pos) ?: return pos
        if (state.block !is BedBlock || state.getValue(BedBlock.PART) == BedPart.HEAD) return pos
        return pos.relative(BedBlock.getConnectedDirection(state))
    }

    /** Respawn anchor and bed explosions name no attacker, so one at a block the player just used counts as theirs */
    private fun causeId(packet: ClientboundDamageEventPacket): Int {
        if (!packet.sourceType.`is`(DamageTypes.BAD_RESPAWN_POINT)) return packet.sourceCauseId
        val source = packet.sourcePosition.orElse(null) ?: return packet.sourceCauseId
        val usedAt = usedBlocks[BlockPos.containing(source)] ?: return packet.sourceCauseId
        if (System.currentTimeMillis() - usedAt > ATTACK_CORRELATION_WINDOW_MS) return packet.sourceCauseId
        return mc.player?.id ?: packet.sourceCauseId
    }
    //?}

    @Volatile
    private var lastPostedTargetId = -1

    @Volatile
    private var lastPostedTime = 0L

    private fun postServerDamage(targetId: Int, causeId: Int) {
        val world = mc.level ?: return
        val target = world.getEntity(targetId) ?: return
        val now = System.currentTimeMillis()

        val attacker = world.getEntity(causeId)
            ?: lastAttacker?.get()?.takeIf {
                lastTargetId == targetId && now - lastAttackTime <= ATTACK_CORRELATION_WINDOW_MS
            }

        if (targetId == lastPostedTargetId && now - lastPostedTime <= DUPLICATE_HURT_WINDOW_MS) {
            return
        }
        lastPostedTargetId = targetId
        lastPostedTime = now

        if (lastTargetId == targetId) {
            lastAttacker = null
            lastTargetId = -1
        }

        EventManager.INSTANCE.post(ServerDamageEntityEvent(attacker, target))
    }
}
