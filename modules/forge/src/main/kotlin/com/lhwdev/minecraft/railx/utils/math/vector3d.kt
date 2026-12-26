package com.lhwdev.minecraft.railx.utils.math

import com.lhwdev.minecraft.utils.vectors.set
import com.lhwdev.minecraft.utils.vectors.setLerp
import com.lhwdev.minecraft.utils.vectors.setMul
import net.createmod.catnip.math.VecHelper
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import org.joml.Vector3d
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sin
import kotlin.math.sqrt


fun Vector3d.normalizeOrZero(): Vector3d {
	val length = lengthSquared()
	return if(length < 1e-8) zero() else mul(1.0 / sqrt(length))
}


interface Vector3dInterpolation {
	fun interpolateTo(t: Double, dest: Vector3d = Vector3d()): Vector3d
}

class Vector3dLerp(private val from: Vec3, private val to: Vec3) : Vector3dInterpolation {
	override fun interpolateTo(t: Double, dest: Vector3d): Vector3d =
		dest.setLerp(from, to, t)
}

class Vector3dSlerp(private val from: Vec3, private val to: Vec3) : Vector3dInterpolation {
	private val theta = acos(from.dot(to))
	private val inverseSinTheta = 1.0 / sin(theta)
	
	override fun interpolateTo(t: Double, dest: Vector3d): Vector3d {
		val first = sin((1 - t) * theta)
		val second = sin(theta * t)
		return dest.set(
			(from.x * first + to.x * second) * inverseSinTheta,
			(from.y * first + to.y * second) * inverseSinTheta,
			(from.z * first + to.z * second) * inverseSinTheta,
		)
	}
}

/**
 * Variant that is similar to [Vector3dSlerp] but reproduces
 * [VecHelper.slerp][net.createmod.catnip.math.VecHelper.slerp], including its bugs.
 *
 * @see CreateBezier3dWithNormal
 */
class Vector3dCreateSlerp(private val from: Vec3, private val to: Vec3) : Vector3dInterpolation {
	// See VecHelperFixMixin
	private val constant = abs(from.dot(to) - 1) < 0.001
	private val theta = if(constant) 0.0 else acos(from.dot(to))
	private val inverseSinTheta = if(constant) 1.0 else (1 / Mth.sin(theta.toFloat())).toDouble()
	
	override fun interpolateTo(t: Double, dest: Vector3d): Vector3d {
		if(constant) return dest.set(VecHelper.lerp(t.toFloat(), from, to))
		val parameter = t.toFloat()
		val second = Mth.sin((theta * parameter).toFloat()).toDouble()
		
		// It does not definitely match original formula of slerp, but reproduces VecHelper.slerp as-is
		return dest.setMul(from, Mth.sin(1 - parameter) * theta)
			.add(to.x * second, to.y * second, to.z * second)
			.mul(inverseSinTheta)
	}
}
