package com.lhwdev.minecraft.railx.utils.math

import com.lhwdev.minecraft.utils.vectors.setLerp
import com.lhwdev.minecraft.utils.vectors.setMul
import com.simibubi.create.content.trains.track.BezierConnection
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import org.joml.Vector3d
import kotlin.math.sqrt


/**
 * Optimized for repeated invocation.
 */
open class Bezier3d(
	start: Vec3 = Vec3.ZERO,
	end: Vec3 = Vec3.ZERO,
	startHandle: Vec3 = Vec3.ZERO,
	endHandle: Vec3 = Vec3.ZERO,
) {
	companion object {
		fun from(bc: BezierConnection): Bezier3d =
			Bezier3d().also { it.setFrom(bc) }
		
		fun interpolateNormal(bc: BezierConnection): Vector3dInterpolation =
			if(bc.normals.first closeTo bc.normals.second) {
				Vector3dLerp(bc.normals.first, bc.normals.second)
			} else {
				Vector3dSlerp(bc.normals.first, bc.normals.second)
			}
	}
	
	var start: Vec3 = start
		protected set
	
	var end: Vec3 = end
		protected set
	
	var startHandle: Vec3 = startHandle
		protected set
	
	var endHandle: Vec3 = endHandle
		protected set
	
	
	protected val t1 = Vector3d()
	protected val t2 = Vector3d()
	protected val t3 = Vector3d()
	
	
	fun setFrom(bc: BezierConnection) {
		val origin = Vec3.atLowerCornerOf(bc.bePositions.first)
		val handleLength = bc.handleLength
		
		start = bc.starts.first
			.subtract(origin)
			.add(0.0, (3 / 16f).toDouble(), 0.0)
		end = bc.starts.second
			.subtract(origin)
			.add(0.0, (3 / 16f).toDouble(), 0.0)
		startHandle = bc.axes.first
			.scale(handleLength)
			.add(start)
		endHandle = bc.axes.second
			.scale(handleLength)
			.add(end)
	}
	
	open fun positionTo(t: Double, dest: Vector3d = Vector3d()): Vector3d {
		t1.setLerp(start, startHandle, t)
		t2.setLerp(startHandle, endHandle, t)
		t3.setLerp(endHandle, end, t)
		t1.lerp(t2, t)
		t2.lerp(t3, t)
		return dest.setLerp(t1, t2, t)
	}
	
	open fun derivativeTo(t: Double, dest: Vector3d = Vector3d()): Vector3d {
		dest.setMul(start, -3 * t * t + 6 * t - 3)
		dest.add(t1.setMul(startHandle, 9 * t * t - 12 * t + 3))
		dest.add(t1.setMul(endHandle, -9 * t * t + 6 * t))
		return dest.add(t1.setMul(end, 3 * t * t))
	}
	
	open fun tangentTo(t: Double, dest: Vector3d = Vector3d()): Vector3d =
		derivativeTo(t, dest).normalizeOrZero()
}


open class Bezier3dWithNormal(val normals: Vector3dInterpolation) : Bezier3d() {
	companion object {
		fun from(bc: BezierConnection): Bezier3dWithNormal {
			val normals = interpolateNormal(bc)
			return Bezier3dWithNormal(normals)
				.also { it.setFrom(bc) }
		}
	}
	
	/**
	 * Can be directly used for [FlexiDirection.normal][com.lhwdev.minecraft.railx.flexiTrack.FlexiDirection.normal].
	 * Guaranteed to be perpendicular to direction.
	 *
	 * @see faceNormalTo
	 */
	open fun normalTo(t: Double, dest: Vector3d = Vector3d()): Vector3d {
		// See BezierConnection.getNormal
		val faceNormal = faceNormalTo(t, dest)
		val normal = hNormalTo(t, faceNormal, dest = t3)
		return dest.cross(normal)
	}
	
	/**
	 * Same to [BezierConnection.Segment.faceNormal], axis of direction.
	 *
	 * @see normalTo
	 */
	fun faceNormalTo(t: Double, dest: Vector3d = Vector3d()): Vector3d =
		normals.interpolateTo(t, dest)
	
	/**
	 * `normal cross tangent`, same to [BezierConnection.Segment.normal].
	 * Think of right hand.
	 */
	open fun hNormalTo(
		t: Double,
		faceNormal: Vector3d,
		dest: Vector3d = Vector3d(),
	): Vector3d {
		derivativeTo(t, dest = t3).normalizeOrZero()
		return dest.set(faceNormal)
			.cross(t3)
			.normalizeOrZero()
	}
}


/** Should work in interoperable with [BezierConnection.rasterise] or related functions. */
class CreateBezier3dWithNormal(curve: BezierConnection) :
	Bezier3dWithNormal(normals = Vector3dCreateSlerp(curve.normals.first, curve.normals.second)) {
	
	init {
		setFrom(curve)
	}
	
	override fun positionTo(t: Double, dest: Vector3d): Vector3d {
		val parameter = t.toFloat().toDouble()
		t1.setLerpCreate(start, startHandle, parameter)
		t2.setLerpCreate(startHandle, endHandle, parameter)
		t3.setLerpCreate(endHandle, end, parameter)
		t1.lerpCreate(t2, parameter)
		t2.lerpCreate(t3, parameter)
		return dest.set(t1).lerpCreate(t2, parameter)
	}
	
	override fun derivativeTo(t: Double, dest: Vector3d): Vector3d {
		val p = t.toFloat()
		return dest.setMul(start, (-3 * p * p + 6 * p - 3).toDouble())
			.add(t1.setMul(startHandle, (9 * p * p - 12 * p + 3).toDouble()))
			.add(t1.setMul(endHandle, (-9 * p * p + 6 * p).toDouble()))
			.add(t1.setMul(end, (3 * p * p).toDouble()))
	}
	
	override fun tangentTo(t: Double, dest: Vector3d): Vector3d =
		derivativeTo(t, dest).normalizeCreate()
	
	override fun hNormalTo(t: Double, faceNormal: Vector3d, dest: Vector3d): Vector3d {
		val tangent = tangentTo(t, dest = t3)
		return dest.setCrossCreate(faceNormal, tangent).normalizeCreate()
	}
	
	override fun normalTo(t: Double, dest: Vector3d): Vector3d {
		val faceNormal = faceNormalTo(t, dest)
		val lateral = hNormalTo(t, faceNormal, dest = t2)
		return dest.setCrossCreate(t3, lateral)
	}
	
	private fun Vector3d.setLerpCreate(from: Vec3, to: Vec3, t: Double): Vector3d = set(
		Mth.lerp(t, from.x, to.x),
		Mth.lerp(t, from.y, to.y),
		Mth.lerp(t, from.z, to.z)
	)
	
	private fun Vector3d.lerpCreate(to: Vector3d, t: Double): Vector3d =
		add((to.x - x) * t, (to.y - y) * t, (to.z - z) * t)
	
	private fun Vector3d.setCrossCreate(a: Vector3d, b: Vector3d): Vector3d =
		set(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x)
	
	private fun Vector3d.normalizeCreate(): Vector3d {
		val length = sqrt(x * x + y * y + z * z)
		return if(length < 1e-4) zero() else set(x / length, y / length, z / length)
	}
}
