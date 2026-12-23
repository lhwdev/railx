package com.lhwdev.minecraft.railx.flexiTrack.graph

import net.minecraft.world.phys.Vec3


@Suppress("FunctionName")
interface ITrackNodeLocation {
	@Deprecated(
		message = "not mixin compatible name, will removed in further release",
		replaceWith = ReplaceWith($$"`railx$getVecLocation`()")
	)
	fun getVecLocation(): Vec3? =
		`railx$getVecLocation`()
	
	@Deprecated(
		message = "not mixin compatible name, will removed in further release",
		replaceWith = ReplaceWith($$"`railx$setVecLocation`(value)")
	)
	fun setVecLocation(value: Vec3?) {
		`railx$setVecLocation`(value)
	}
	
	fun `railx$getVecLocation`(): Vec3?
	
	fun `railx$setVecLocation`(value: Vec3?)
}
