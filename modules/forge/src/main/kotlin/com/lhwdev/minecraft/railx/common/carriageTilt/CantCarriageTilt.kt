package com.lhwdev.minecraft.railx.common.carriageTilt

import com.lhwdev.minecraft.railx.flexiTrack.FlexiDirection
import com.lhwdev.minecraft.railx.utils.math.*
import net.minecraft.world.phys.Vec3


object CantCarriageTilt {
	@JvmStatic
	fun calculateRollDegrees(leading: FlexiDirection?, trailing: FlexiDirection?): Float {
		val up = calculateUp(
			leadingUp = leading?.normalToReferenceUp(),
			trailingUp = trailing?.normalToReferenceUp(),
		) ?: return 0f
		
		return atan2(up.x, up.y).degF
	}
	
	private fun FlexiDirection.normalToReferenceUp(): Vec3? {
		val tangent = tangent
		val side = Vec3(-tangent.z, 0.0, tangent.x).normalize()
		if(side == Vec3.ZERO) return null
		
		val gradeUp = side.cross(tangent).normalize()
		return Vec3(normal.dot(side), normal.dot(gradeUp), 0.0)
			.normalize()
			.takeIf { it != Vec3.ZERO }
	}
	
	@JvmStatic
	fun fromLegacyRollDegrees(degrees: Double): FlexiDirection {
		val angle = degrees.degree
		return FlexiDirection.Two(Vec3(1.0, 0.0, 0.0), Vec3(0.0, cos(angle), sin(angle)))
	}
	
	@JvmStatic
	fun calculateUp(leadingUp: Vec3?, trailingUp: Vec3?): Vec3? {
		val sum = when {
			leadingUp == null -> trailingUp
			trailingUp == null -> leadingUp
			FlexiDirection.Flat.isFlat(leadingUp) && FlexiDirection.Flat.isFlat(trailingUp) -> return leadingUp
			else -> leadingUp.add(trailingUp)
		} ?: return null
		
		return sum.normalize().takeIf { it != Vec3.ZERO }
	}
	
	@JvmStatic
	fun calculateBogeyRollDegrees(
		leading: FlexiDirection,
		trailing: FlexiDirection,
		yawDegrees: Float,
		pitchDegrees: Float,
	): Float {
		val up = calculateUp(leading.normal, trailing.normal) ?: return 0f
		
		// Undo original rotation
		val local = up
			.yRot(-yawDegrees * DegToRad.toFloat())
			.xRot(pitchDegrees * DegToRad.toFloat())
		
		if(local.x * local.x + local.y * local.y < 1.0e-9) return 0f
		
		return atan2(local.x, local.y).degF
	}
}
