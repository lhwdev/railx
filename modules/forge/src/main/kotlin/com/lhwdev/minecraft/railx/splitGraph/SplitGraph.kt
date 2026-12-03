package com.lhwdev.minecraft.railx.splitGraph

import com.lhwdev.minecraft.railx.RailXConfig


object SplitGraph {
	@get:JvmStatic
	val enabled: Boolean
		get() = RailXConfig.Server.spec.isLoaded && RailXConfig.Server.splitGraph.enabled.get()
	
	@get:JvmStatic
	val removePrevious: Boolean
		get() = RailXConfig.Server.spec.isLoaded && RailXConfig.Server.splitGraph.removePrevious.get()
	
	@JvmStatic
	fun keepSavedData(): Boolean {
		if(enabled || !removePrevious) return true
		if(RailwayServerGlobals.savedData != null) RailwayServerGlobals.removedSplitData = true
		return false
	}
	
	fun register() {
		// SplitGraphTrainSync
	}
}
