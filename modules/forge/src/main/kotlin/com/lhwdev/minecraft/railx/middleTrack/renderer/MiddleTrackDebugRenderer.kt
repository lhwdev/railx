package com.lhwdev.minecraft.railx.middleTrack.renderer


import com.lhwdev.minecraft.railx.RailXConfig
import com.lhwdev.minecraft.railx.middleTrack.GlobalConnections
import com.lhwdev.minecraft.railx.middleTrack.MiddleTrackBlockEntity
import com.lhwdev.minecraft.railx.middleTrack.visual.MiddleTrackVisualManager
import com.lhwdev.minecraft.railx.utils.minecraft.getBlockEntityIfLoaded
import com.lhwdev.minecraft.railx.utils.orFalse
import com.simibubi.create.content.trains.track.TrackBlockEntity
import dev.engine_room.flywheel.api.visualization.VisualizationManager
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.LevelRenderer
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.core.BlockPos
import net.minecraft.world.level.chunk.status.ChunkStatus
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.client.event.RenderLevelStageEvent
import com.simibubi.create.AllBlocks as CreateBlocks


internal object MiddleTrackDebugRenderer {
	const val CurveTint = 0xff66d9ff.toInt()
	
	val enabled: Boolean
		get() = RailXConfig.Client.common.debugFakeTracks.orFalse
	
	fun render(event: RenderLevelStageEvent, buffer: MultiBufferSource.BufferSource) {
		if(!enabled) return
		val minecraft = Minecraft.getInstance()
		val level = minecraft.level ?: return
		val camera = event.camera.position
		
		val lines = RenderType.lines()
		val vertices = buffer.getBuffer(lines)
		
		val active = activeEntries(level, camera)
		
		fun outline(pos: BlockPos, red: Float, green: Float, blue: Float, inflate: Double = 0.0) {
			val box = AABB(pos).inflate(inflate)
			if(!event.frustum.isVisible(box)) return
			LevelRenderer.renderLineBox(
				event.poseStack, vertices, box.move(-camera.x, -camera.y, -camera.z), red, green, blue, 1f,
			)
		}
		
		val cameraBlock = event.camera.blockPosition
		val chunkX = cameraBlock.x shr 4
		val chunkZ = cameraBlock.z shr 4
		val distance = minecraft.options.effectiveRenderDistance
		for(x in chunkX - distance..chunkX + distance) {
			for(z in chunkZ - distance..chunkZ + distance) {
				val chunk = level.chunkSource.getChunk(x, z, ChunkStatus.FULL, false) ?: continue
				val minX = (x shl 4).toDouble()
				val minZ = (z shl 4).toDouble()
				val bounds = AABB(
					minX, level.minBuildHeight.toDouble(), minZ,
					minX + 16, level.maxBuildHeight.toDouble(), minZ + 16,
				)
				if(!event.frustum.isVisible(bounds)) continue
				for(be in chunk.blockEntities.values) {
					if(be.isRemoved) continue
					when {
						be is MiddleTrackBlockEntity && be.blockPos !in active ->
							outline(be.blockPos, .25f, .8f, 1f)
						
						CreateBlocks.FAKE_TRACK.has(be.blockState) ->
							outline(be.blockPos, 1f, .45f, .15f)
					}
				}
			}
		}
		
		for(pos in active) outline(pos, 1f, .9f, .2f, inflate = .04)
		buffer.endBatch(lines)
	}
	
	private fun activeEntries(level: ClientLevel, camera: Vec3): Set<BlockPos> {
		if(!RailXConfig.Server.middleTrack.enabled.orFalse) return emptySet()
		if(!VisualizationManager.supportsVisualization(level)) return emptySet()
		
		val manager = MiddleTrackVisualManager.get(level) ?: return emptySet()
		val entries = HashSet<BlockPos>()
		for(connection in GlobalConnections[level]) {
			if(!manager.willRender(connection)) continue
			
			for(pos in connection.allMiddles) {
				if(pos == connection.from) continue
				
				val be = level.getBlockEntityIfLoaded(pos) ?: continue
				if(be.isRemoved) continue
				val valid = when(be) {
					is MiddleTrackBlockEntity -> be.connections.any(connection::matches)
					is TrackBlockEntity -> pos == connection.to && be.connections[connection.from]?.primary == false
					else -> false
				}
				if(!valid) continue
				entries.add(pos)
			}
		}
		return entries
	}
}
