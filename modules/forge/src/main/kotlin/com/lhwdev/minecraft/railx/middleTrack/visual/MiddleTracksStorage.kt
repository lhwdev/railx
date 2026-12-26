package com.lhwdev.minecraft.railx.middleTrack.visual

import com.lhwdev.minecraft.railx.common.from
import com.lhwdev.minecraft.railx.common.rendering.CommonTrackVisual
import com.lhwdev.minecraft.railx.common.to
import com.lhwdev.minecraft.railx.flywheel.bc
import com.lhwdev.minecraft.railx.flywheel.visuals
import com.lhwdev.minecraft.railx.middleTrack.ConnectionMiddleState
import com.simibubi.create.content.trains.track.BezierConnection
import com.simibubi.create.content.trains.track.TrackVisual
import dev.engine_room.flywheel.api.visualization.VisualizationContext
import dev.engine_room.flywheel.impl.visualization.storage.BlockEntityStorage
import dev.engine_room.flywheel.impl.visualization.storage.Storage


class MiddleTracksStorage(private val blockEntities: BlockEntityStorage) : Storage<ConnectionMiddleState>() {
	override fun willAccept(obj: ConnectionMiddleState): Boolean =
		true
	
	override fun createRaw(
		visualizationContext: VisualizationContext,
		obj: ConnectionMiddleState,
		partialTick: Float,
	): MiddleTrackVisual = MiddleTrackVisual(
		visualizationContext,
		connection = obj,
		willRender = ::willRender,
	)
	
	fun willRender(curve: BezierConnection): Boolean {
		val alreadyRendered = when(val visual = blockEntities.visualAtPos(curve.from.asLong())) {
			is TrackVisual -> visual.visuals.any { it.bc.key == curve.key }
			is CommonTrackVisual -> visual.isRenderingBezier(curve.from, curve.to)
			
			// Addons might provide yet another visual, it's safe to disable middleTrack for them.
			else -> visual != null
		}
		return !alreadyRendered
	}
}
