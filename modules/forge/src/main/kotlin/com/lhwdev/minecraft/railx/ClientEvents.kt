package com.lhwdev.minecraft.railx

import com.lhwdev.minecraft.railx.common.PreciseTrackPlacementOverlay
import com.lhwdev.minecraft.railx.flexiTrack.CurvedFlexiTrackInteraction
import com.lhwdev.minecraft.railx.flexiTrack.FlexiTrackBlockItem
import com.lhwdev.minecraft.railx.middleTrack.CurvedMiddleTrackInteraction
import com.lhwdev.minecraft.railx.middleTrack.MiddleTrackClient
import com.lhwdev.minecraft.railx.middleTrack.MiddleTrackOutline
import com.lhwdev.minecraft.railx.middleTrack.MiddleTrackTargetingClient
import com.lhwdev.minecraft.railx.middleTrack.renderer.MiddleTrackDebugRenderer
import com.lhwdev.minecraft.railx.middleTrack.renderer.MiddleTracksRenderer
import com.lhwdev.minecraft.railx.realisticSpeed.control.RealisticSpeedHUD
import com.lhwdev.minecraft.railx.registry.key.KeyDebounceHandler
import com.lhwdev.minecraft.railx.throttle.ThrottleHUD
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.event.*
import net.neoforged.neoforge.client.gui.VanillaGuiLayers
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent


@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(Dist.CLIENT)
object ClientEvents {
	@SubscribeEvent
	fun onFramePre(event: RenderFrameEvent.Pre) {
		KeyDebounceHandler.onFrame()
	}
	
	@SubscribeEvent
	fun onTickPost(event: ClientTickEvent.Post) {
		MiddleTrackClient.clientTick()
		MiddleTrackTargetingClient.clientTick()
	}
	
	
	@SubscribeEvent
	fun onClickInput(event: InputEvent.InteractionKeyMappingTriggered) {
		var result = event.isCanceled
		
		if(!result) result = CurvedMiddleTrackInteraction.onClickInput(event)
		if(!result) result = CurvedFlexiTrackInteraction.onClickInput(event)
		
		if(result) event.isCanceled = true
	}
	
	@SubscribeEvent
	fun onRightClickBlock(event: PlayerInteractEvent.RightClickBlock) {
		if(RailXConfig.Server.flexiTrak.enabled.isTrue)
			FlexiTrackBlockItem.sendFlexiblePlacementPacket(event)
	}
	
	
	@SubscribeEvent
	fun registerGuiOverlays(event: RegisterGuiLayersEvent) {
		event.registerAbove(
			VanillaGuiLayers.EXPERIENCE_BAR,
			RailX.asResource("realistic_speed"),
			RealisticSpeedHUD
		)
		event.registerAbove(
			VanillaGuiLayers.EXPERIENCE_BAR,
			RailX.asResource("throttle_hud"),
			ThrottleHUD
		)
		event.registerAbove(
			VanillaGuiLayers.HOTBAR,
			RailX.asResource("precise_track_placement"),
			PreciseTrackPlacementOverlay
		)
	}
	
	@SubscribeEvent
	fun onPreRenderGui(event: RenderGuiEvent.Pre) {
		PreciseTrackPlacementOverlay.onPreRender(event)
	}
	
	@SubscribeEvent
	fun renderWorld(event: RenderLevelStageEvent) {
		val renderer = renderStages[event.stage] ?: return
		
		val buffer = Minecraft.getInstance().renderBuffers().bufferSource()
		renderer(event, buffer)
	}
	
	private val renderStages = mapOf<RenderLevelStageEvent.Stage, Renderer>(
		RenderLevelStageEvent.Stage.AFTER_PARTICLES to { event, buffer ->
			MiddleTrackOutline.drawCurveSelection(ms = event.poseStack, buffer, camera = event.camera.position)
			MiddleTrackTargetingClient.render(ms = event.poseStack, buffer, camera = event.camera.position)
			MiddleTrackDebugRenderer.render(event, buffer)
		},
		RenderLevelStageEvent.Stage.AFTER_ENTITIES to { event, buffer ->
			MiddleTracksRenderer.renderAll(ms = event.poseStack, buffer, camera = event.camera.position)
		},
	)
}

private typealias Renderer = (event: RenderLevelStageEvent, buffer: MultiBufferSource.BufferSource) -> Unit
