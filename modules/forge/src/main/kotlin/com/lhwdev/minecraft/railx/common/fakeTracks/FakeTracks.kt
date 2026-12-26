package com.lhwdev.minecraft.railx.common.fakeTracks

import com.lhwdev.minecraft.railx.RailXConfig
import com.simibubi.create.content.trains.track.BezierConnection
import net.minecraft.world.level.Level
import java.util.*


object FakeTracks {
	val RandomizedTickSource = Random()
	
	
	fun createFakeTrackState(curve: BezierConnection): FakeTrackState {
		return when {
			RailXConfig.Server.common.noFakeTracks.isFalse -> FakeTrackStateImpl(curve)
			shouldPlaceMiddleTracks -> MiddleOnlyFakeTrackState(curve)
			else -> FakeTrackState.Empty
		}
	}
	
	
	fun manageFakeTracksFor(level: Level, curve: BezierConnection, remove: Boolean) {
		val state = curve.fakeTrackState
		val avoidChunkLoads = RailXConfig.Server.common.noFakeTracksForUnloadedChunk.isTrue
		if(!remove && avoidChunkLoads && !state.isAllChunksLoaded(level))
			return
		
		state.placeAllFakeTracks(level, remove, loadedOnly = remove && avoidChunkLoads)
	}
}
