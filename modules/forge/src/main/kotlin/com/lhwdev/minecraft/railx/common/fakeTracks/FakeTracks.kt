package com.lhwdev.minecraft.railx.common.fakeTracks

import com.lhwdev.minecraft.railx.RailXConfig
import com.lhwdev.minecraft.railx.common.asPrimary
import com.lhwdev.minecraft.railx.utils.minecraft.getBlockEntityIfLoaded
import com.simibubi.create.content.trains.track.BezierConnection
import com.simibubi.create.content.trains.track.TrackBlockEntity
import net.minecraft.world.level.Level
import java.util.*


object FakeTracks {
	val RandomizedTickSource = Random()
	
	
	fun createFakeTrackState(curve: BezierConnection): FakeTrackState {
		val primary = curve.asPrimary()
		return when {
			RailXConfig.Server.common.noFakeTracks.isFalse -> FakeTrackStateImpl(primary)
			shouldPlaceMiddleTracks -> MiddleOnlyFakeTrackState(primary)
			else -> FakeTrackState.Empty
		}
	}
	
	
	fun manageFakeTracksFor(level: Level, curve: BezierConnection, remove: Boolean) {
		val target = if(remove && !curve.primary) {
			// To maximize caching of FakeTrackState
			(level.getBlockEntityIfLoaded(curve.bePositions.second) as? TrackBlockEntity)
				?.connections?.get(curve.bePositions.first)
				?.takeIf { it.primary }
				?: curve
		} else curve // curve is primary here
		
		val state = target.fakeTrackState
		val avoidChunkLoads = RailXConfig.Server.common.noFakeTracksForUnloadedChunk.isTrue
		if(!remove && avoidChunkLoads && !state.isAllChunksLoaded(level))
			return
		
		state.placeAllFakeTracks(level, remove, loadedOnly = remove && avoidChunkLoads)
	}
}
