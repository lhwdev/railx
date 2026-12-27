package com.lhwdev.minecraft.railx.middleTrack

import com.lhwdev.minecraft.railx.RailXConfig
import com.lhwdev.minecraft.railx.utils.getOrNull
import com.lhwdev.minecraft.railx.utils.orFalse
import com.simibubi.create.content.trains.track.TrackBlockEntity
import dev.engine_room.flywheel.api.visualization.VisualizationManager
import net.createmod.catnip.data.WorldAttached
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.neoforged.api.distmarker.Dist
import net.neoforged.api.distmarker.OnlyIn


@OnlyIn(Dist.CLIENT)
object MiddleTrackClient {
	val LoadedTracks: WorldAttached<Set<BlockPos>> = WorldAttached { emptySet() }
	
	private var revalidateTicker = 0
	
	
	fun clientTick() {
		if(!RailXConfig.Server.middleTrack.enabled.orFalse) return
		
		if(++revalidateTicker < 5) return
		revalidateTicker = 0
		
		val level = Minecraft.getInstance().level ?: return
		GlobalConnections[level].revalidatePending()
	}
	
	/**
	 * Note: called from mixin; called after `LevelRenderer.compileSections`
	 */
	fun tick() {
		val minecraft = Minecraft.getInstance()
		val level = minecraft.level ?: return
		
		val loaded = LoadedTracks[level]
		
		if(
			RailXConfig.Server.middleTrack.enabled.getOrNull() != true ||
			VisualizationManager.supportsVisualization(level)
		) {
			if(loaded.isEmpty()) return
			
			LoadedTracks.put(level, emptySet())
			return
		}
		
		val tracks = mutableSetOf<BlockPos>()
		minecraft.levelRenderer.iterateVisibleBlockEntities { be ->
			if(be.isRemoved) return@iterateVisibleBlockEntities
			if(be is TrackBlockEntity) tracks += be.blockPos
		}
		
		LoadedTracks.put(level, tracks)
	}
}
